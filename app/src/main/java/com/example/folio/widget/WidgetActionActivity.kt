package com.example.folio.widget

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Bundle
import com.example.folio.FolioApplication
import com.example.folio.MainActivity
import com.example.folio.notify.ReminderKind
import kotlinx.coroutines.launch

/**
 * Recibe los toques de las listas de los widgets. Es una actividad sin ventana (Theme.NoDisplay)
 * porque una lista de widget solo admite una plantilla de toque, y abrir la app desde ahí
 * tiene que ser una actividad: la casilla marca y se cierra sin verse; el texto abre el editor.
 */
class WidgetActionActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val kind = intent.getStringExtra(EXTRA_KIND)?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
        val id = intent.getLongExtra(EXTRA_ID, 0)
        val day = intent.getLongExtra(EXTRA_DAY, 0)
        when (intent.getStringExtra(EXTRA_ACTION)) {
            ACTION_TOGGLE -> if (kind != null && id != 0L) {
                val app = application as FolioApplication
                app.appScope.launch {
                    toggleFromWidget(app, kind, id, day)
                    refreshWidgets(app)
                }
            }

            ACTION_OPEN -> if (kind != null) startActivity(openItemIntent(this, kind, id, day))
        }
        finish()
    }

    companion object {
        const val EXTRA_ACTION = "widget_action"
        const val EXTRA_KIND = "widget_kind"
        const val EXTRA_ID = "widget_id"
        const val EXTRA_DAY = "widget_day"
        const val ACTION_TOGGLE = "toggle"
        const val ACTION_OPEN = "open"

        /** Extras que MainActivity entiende para abrir un editor al llegar desde un widget. */
        const val OPEN_KIND = "com.example.folio.open.kind"
        const val OPEN_ID = "com.example.folio.open.id"
        const val OPEN_DAY = "com.example.folio.open.day"

        /** null en OPEN_KIND con un día = "crear algo nuevo ese día". */
        fun openItemIntent(context: Context, kind: ReminderKind?, id: Long, day: Long): Intent =
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(OPEN_KIND, kind?.name)
                .putExtra(OPEN_ID, id)
                .putExtra(OPEN_DAY, day)

        /** Botón "+": abre la app con el selector de "nuevo" para ese día. */
        fun newItem(context: Context, day: Long, requestCode: Int): PendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            openItemIntent(context, null, 0, day),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** Plantilla de los toques de las listas; cada fila completa los extras. */
        fun rowTemplate(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, WidgetActionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE,
        )

        fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            1,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        fun fillIn(action: String, kind: ReminderKind, id: Long, day: Long): Intent = Intent()
            .putExtra(EXTRA_ACTION, action)
            .putExtra(EXTRA_KIND, kind.name)
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_DAY, day)
    }
}
