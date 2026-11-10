package com.example.folio.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.folio.ui.theme.AppDesign
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("folio_settings")

class SettingsStore(private val context: Context) {
    private val designKey = stringPreferencesKey("design")
    private val seededKey = booleanPreferencesKey("seeded")
    private val syncUidKey = stringPreferencesKey("sync_uid")
    private val syncSchemaKey = intPreferencesKey("sync_schema")

    val design: Flow<AppDesign> = context.dataStore.data.map { prefs ->
        prefs[designKey]?.let { name -> AppDesign.entries.firstOrNull { it.name == name } }
            ?: AppDesign.PAPEL
    }

    suspend fun setDesign(design: AppDesign) {
        context.dataStore.edit { it[designKey] = design.name }
    }

    suspend fun isSeeded(): Boolean = context.dataStore.data.first()[seededKey] == true

    suspend fun markSeeded() {
        context.dataStore.edit { it[seededKey] = true }
    }

    /** Cuenta con la que este celular ya hizo su primera sincronización. */
    suspend fun syncUid(): String? = context.dataStore.data.first()[syncUidKey]

    suspend fun setSyncUid(uid: String?) {
        context.dataStore.edit { if (uid == null) it.remove(syncUidKey) else it[syncUidKey] = uid }
    }

    /** Versión de la base de datos con la que se sincronizó por última vez (0 = antes de existir). */
    suspend fun syncSchema(): Int = context.dataStore.data.first()[syncSchemaKey] ?: 0

    suspend fun setSyncSchema(version: Int) {
        context.dataStore.edit { it[syncSchemaKey] = version }
    }
}
