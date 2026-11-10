package com.example.folio.sync

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.room.withTransaction
import com.example.folio.FolioApplication
import com.example.folio.R
import com.example.folio.data.DB_VERSION
import com.example.folio.data.RoutineLog
import com.example.folio.notify.ReminderKind
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Sincroniza Room con Firestore para que todos los celulares con la misma cuenta de Google
 * vean lo mismo. Room sigue siendo la fuente de la interfaz; esto solo copia cambios en
 * ambos sentidos. Funciona sin conexión: Firestore guarda las escrituras y las envía después.
 */
class CloudSync(private val app: FolioApplication) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()
    private val mutex = Mutex()
    private var job: Job? = null
    private var uid: String? = null

    /** Último estado en el que Room y la nube coincidían. */
    private var known: Map<String, Doc> = emptyMap()

    private val _email = MutableStateFlow(auth.currentUser?.email)
    val email: StateFlow<String?> = _email

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error

    fun start() {
        auth.addAuthStateListener { onUser(it.currentUser?.uid) }
    }

    suspend fun signIn(activity: Context) {
        _error.value = null
        val option = GetSignInWithGoogleOption.Builder(activity.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            error("Credencial inesperada: ${credential.type}")
        }
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
    }

    suspend fun signOut(context: Context) {
        auth.signOut()
        app.settings.setSyncUid(null)
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }

    /** Vuelve a intentar, por ejemplo tras fallar la primera sincronización sin internet. */
    fun retry() {
        val id = uid ?: return
        _error.value = null
        job?.cancel()
        job = app.appScope.launch { run(id) }
    }

    private fun onUser(newUid: String?) {
        _email.value = auth.currentUser?.email
        if (newUid == uid) return
        uid = newUid
        job?.cancel()
        job = newUid?.let { id -> app.appScope.launch { run(id) } }
    }

    @OptIn(FlowPreview::class)
    private suspend fun run(uid: String) {
        val items = firestore.collection("users").document(uid).collection("items")
        try {
            if (app.settings.syncUid() != uid) {
                firstSync(items)
                app.settings.setSyncUid(uid)
            } else {
                known = items.get(Source.CACHE).await().toDocs()
                if (app.settings.syncSchema() != DB_VERSION) recoverNewFields()
            }
            app.settings.setSyncSchema(DB_VERSION)
            push(items)
            coroutineScope {
                val db = app.db
                launch {
                    merge(
                        db.projects().observe(),
                        db.tasks().observe(),
                        db.routines().observe(),
                        db.routines().observeLogs(),
                        db.events().observe(),
                        db.schedule().observeSubjects(),
                        db.schedule().observeSessions(),
                    ).debounce(400).collect { push(items) }
                }
                remoteChanges(items).conflate().collect { pull(items) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("CloudSync", "sync failed", e)
            _error.value = describe(e)
        }
    }

    /**
     * Primera vez de esta cuenta en este celular: si la nube ya tiene datos, reemplazan a los
     * locales (así no se duplican los proyectos iniciales); si está vacía, se sube lo local.
     */
    private suspend fun firstSync(items: CollectionReference) = mutex.withLock {
        val remote = items.get(Source.SERVER).await().toDocs()
        if (remote.isEmpty()) {
            known = emptyMap()
            return@withLock
        }
        val db = app.db
        db.tasks().ids().forEach { app.scheduler.cancel(ReminderKind.TASK, it) }
        db.routines().ids().forEach { app.scheduler.cancel(ReminderKind.ROUTINE, it) }
        db.events().ids().forEach { app.scheduler.cancel(ReminderKind.EVENT, it) }
        db.clearAllTables()
        apply(emptyMap(), remote)
        known = remote
    }

    /**
     * Tras actualizar la app: la versión anterior guardó en Room los documentos de la nube sin
     * los campos que no conocía (p. ej. la foto), y subirlos tal cual los borraría de la nube.
     * Se rellena cada campo vacío en Room con el de la nube; lo que Room sí tiene se conserva
     * y se sube después, así un celular que aún tenga el dato lo devuelve a la nube.
     */
    private suspend fun recoverNewFields() = mutex.withLock {
        val local = app.db.snapshot()
        val filled = local.mapValues { (key, doc) ->
            val remote = known[key]
            if (remote == null || docType(key) == LOGS) doc
            else doc + remote.filter { (k, v) -> v != null && doc[k] == null && k in doc }
        }
        apply(local, filled)
    }

    /** Sube a Firestore lo que cambió en Room desde la última vez. */
    private suspend fun push(items: CollectionReference) = mutex.withLock {
        val local = app.db.snapshot()
        val writes = mutableListOf<(com.google.firebase.firestore.WriteBatch) -> Unit>()
        for ((key, doc) in local) {
            val old = known[key]
            if (doc == old) continue
            val ref = items.document(key)
            if (docType(key) == LOGS) {
                // Unir/quitar días en vez de reemplazar: así dos celulares marcando días
                // distintos sin conexión no se pisan.
                val added = doc.days() - old?.days().orEmpty()
                val removed = old?.days().orEmpty() - doc.days()
                writes += {
                    it.set(
                        ref,
                        mapOf("type" to LOGS, "routineId" to doc["routineId"], "days" to FieldValue.arrayUnion(*added.toTypedArray())),
                        SetOptions.merge(),
                    )
                }
                if (removed.isNotEmpty()) {
                    writes += { it.set(ref, mapOf("days" to FieldValue.arrayRemove(*removed.toTypedArray())), SetOptions.merge()) }
                }
            } else {
                // merge: un celular con una versión vieja no borra campos que no conoce.
                writes += { it.set(ref, doc, SetOptions.merge()) }
            }
        }
        for (key in known.keys - local.keys) writes += { it.delete(items.document(key)) }

        // Sin await: sin conexión el commit no termina hasta volver a tener red.
        writes.chunked(400).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { it(batch) }
            batch.commit().addOnFailureListener { e -> _error.value = describe(e) }
        }
        if (writes.isNotEmpty()) _error.value = null
        known = local
    }

    /** Trae a Room lo que cambió en la nube (desde otro celular). */
    private suspend fun pull(items: CollectionReference) = mutex.withLock {
        // Se lee la caché en vez de usar el evento, porque ya incluye las escrituras propias
        // más recientes y nunca está atrasada respecto a `known`.
        val remote = items.get(Source.CACHE).await().toDocs()
        apply(known, remote)
        known = remote
    }

    private suspend fun apply(before: Map<String, Doc>, after: Map<String, Doc>) {
        val changed = (before.keys + after.keys).filter { before[it] != after[it] }
        if (changed.isEmpty()) return
        val byType = changed.groupBy { docType(it) }
        val db = app.db
        val scheduler = app.scheduler
        val toSchedule = mutableListOf<() -> Unit>()

        db.withTransaction {
            fun keys(type: String) = byType[type].orEmpty()

            // Primero lo que se borra (las marcas antes que su rutina), luego lo nuevo.
            for (key in keys(EVENT)) if (after[key] == null) {
                db.events().deleteById(docId(key)); toSchedule += { scheduler.cancel(ReminderKind.EVENT, docId(key)) }
            }
            for (key in keys(TASK)) if (after[key] == null) {
                db.tasks().deleteById(docId(key)); toSchedule += { scheduler.cancel(ReminderKind.TASK, docId(key)) }
            }
            for (key in keys(ROUTINE)) if (after[key] == null) {
                db.routines().deleteById(docId(key)); toSchedule += { scheduler.cancel(ReminderKind.ROUTINE, docId(key)) }
            }
            for (key in keys(CLASS)) if (after[key] == null) db.schedule().deleteSession(docId(key))
            for (key in keys(SUBJECT)) if (after[key] == null) db.schedule().deleteSubject(docId(key))
            keys(PROJECT).filter { after[it] == null }.map(::docId).takeIf { it.isNotEmpty() }
                ?.let { db.projects().deleteAll(it) }

            for (key in keys(PROJECT)) after[key]?.let { db.projects().upsert(it.toProject()) }
            for (key in keys(ROUTINE)) after[key]?.toRoutine()?.let { db.routines().upsert(it); toSchedule += { scheduler.schedule(it) } }
            for (key in keys(TASK)) after[key]?.toTask()?.let { db.tasks().upsert(it); toSchedule += { scheduler.schedule(it) } }
            for (key in keys(EVENT)) after[key]?.toEvent()?.let { db.events().upsert(it); toSchedule += { scheduler.schedule(it) } }
            for (key in keys(SUBJECT)) after[key]?.let { db.schedule().upsertSubject(it.toSubject()) }
            for (key in keys(CLASS)) after[key]?.let { db.schedule().upsertSession(it.toClassSession()) }

            for (key in keys(LOGS)) {
                val routineId = docId(key)
                val now = after[key]?.days().orEmpty()
                val was = before[key]?.days().orEmpty()
                (was - now).forEach { db.routines().deleteLog(routineId, it) }
                if (db.routines().get(routineId) != null) {
                    (now - was).forEach { db.routines().insertLog(RoutineLog(routineId, it)) }
                }
            }
        }
        toSchedule.forEach { it() }
    }

    private fun remoteChanges(items: CollectionReference) = callbackFlow {
        val registration = items.addSnapshotListener { _, e -> if (e != null) close(e) else trySend(Unit) }
        awaitClose { registration.remove() }
    }

    private fun QuerySnapshot.toDocs(): Map<String, Doc> =
        documents.filter { docType(it.id) in TYPES }.associate { it.id to normalize(it.data.orEmpty()) }

    private fun describe(e: Throwable): String = when {
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
            "Firestore rechazó el acceso: revisa las reglas de seguridad."
        e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
            "No se pudo llegar a Firestore: revisa tu internet o que la base de datos esté creada en Firebase."
        else -> e.message ?: e.javaClass.simpleName
    }
}
