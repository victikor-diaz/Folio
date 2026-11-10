package com.example.folio

import android.app.Application
import com.example.folio.data.FolioDatabase
import com.example.folio.data.Seed
import com.example.folio.data.SettingsStore
import com.example.folio.notify.Notifications
import com.example.folio.notify.ReminderScheduler
import com.example.folio.sync.CloudSync
import com.example.folio.widget.refreshWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

@OptIn(FlowPreview::class)
class FolioApplication : Application() {
    val db by lazy { FolioDatabase.build(this) }
    val settings by lazy { SettingsStore(this) }
    val scheduler by lazy { ReminderScheduler(this) }
    val sync by lazy { CloudSync(this) }
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        Notifications.createChannels(this)
        appScope.launch {
            if (!settings.isSeeded()) {
                Seed.run(db)
                settings.markSeeded()
            }
            sync.start()
            scheduler.rescheduleAll(db)
        }
        // El widget se repinta cada vez que cambia algo (desde la app, un aviso o la nube).
        appScope.launch {
            combine(
                db.projects().observe(),
                db.tasks().observe(),
                db.routines().observe(),
                db.routines().observeLogs(),
                db.events().observe(),
            ) { _, _, _, _, _ -> }.debounce(500).collect { refreshWidgets(this@FolioApplication) }
        }
    }
}
