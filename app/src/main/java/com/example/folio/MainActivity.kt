package com.example.folio

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.folio.ui.FolioAppUi
import com.example.folio.ui.FolioViewModel
import com.example.folio.ui.WidgetOpen
import com.example.folio.notify.ReminderKind
import com.example.folio.widget.WidgetActionActivity
import java.time.LocalDate
import com.example.folio.ui.theme.FolioTheme
import com.example.folio.ui.theme.paletteFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {
    private val vm: FolioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        // El manifiesto arranca con Theme.Folio.Splash (logo sobre fondo blanquecino); aquí se quita.
        setTheme(R.style.Theme_Folio)
        super.onCreate(savedInstanceState)
        // Lee el diseño guardado antes de pintar, para no mostrar un tema y luego cambiarlo.
        val initialDesign = runBlocking { (application as FolioApplication).settings.design.first() }
        openFromWidget(intent)
        setContent {
            val design by vm.design.collectAsStateWithLifecycle(initialDesign)
            LaunchedEffect(design) {
                val style = if (paletteFor(design).isDark) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(this@MainActivity, Manifest.permission.POST_NOTIFICATIONS) !=
                    PackageManager.PERMISSION_GRANTED
                ) {
                    permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            FolioTheme(design) {
                FolioAppUi(vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openFromWidget(intent)
    }

    /** Un toque en el texto de un widget, o su botón +, llega aquí con lo que hay que abrir. */
    private fun openFromWidget(intent: Intent?) {
        if (intent?.hasExtra(WidgetActionActivity.OPEN_DAY) != true) return
        val kind = intent.getStringExtra(WidgetActionActivity.OPEN_KIND)?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
        vm.widgetOpen.value = WidgetOpen(
            kind,
            intent.getLongExtra(WidgetActionActivity.OPEN_ID, 0),
            intent.getLongExtra(WidgetActionActivity.OPEN_DAY, LocalDate.now().toEpochDay()),
        )
        intent.removeExtra(WidgetActionActivity.OPEN_DAY)
    }
}
