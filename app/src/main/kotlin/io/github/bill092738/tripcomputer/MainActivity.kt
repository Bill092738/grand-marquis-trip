package io.github.bill092738.tripcomputer

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import io.github.bill092738.tripcomputer.data.Night
import io.github.bill092738.tripcomputer.ui.AppTheme
import io.github.bill092738.tripcomputer.ui.LocalBeep
import io.github.bill092738.tripcomputer.ui.MainScreen
import io.github.bill092738.tripcomputer.ui.MainViewModel
import io.github.bill092738.tripcomputer.ui.dimByLight
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as App).startInEnglish()
        enableEdgeToEdge()
        showSpeedWhileVisible()
        setContent {
            val settings by vm.settings.collectAsStateWithLifecycle()
            val live by vm.live.collectAsStateWithLifecycle()
            val dark = settings.night == Night.ALWAYS || isSystemInDarkTheme()
            LaunchedEffect(dark) {
                val clear = android.graphics.Color.TRANSPARENT
                val bars = SystemBarStyle.auto(clear, clear) { dark }
                enableEdgeToEdge(bars, bars)
            }
            val keepOn = settings.keepScreenOn && live.trip != null
            LaunchedEffect(keepOn) {
                if (keepOn) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            LaunchedEffect(settings.dimByLight) {
                if (settings.dimByLight) repeatOnLifecycle(Lifecycle.State.RESUMED) { dimByLight(this@MainActivity) }
            }
            AppTheme(dark) { CompositionLocalProvider(LocalBeep provides (application as App).buzzer::play) { MainScreen(vm) } }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.checkSetup()
        vm.goOn()
    }

    /** Without a trip there is no service to pass on the fixes. */
    private fun showSpeedWhileVisible() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                combine(vm.live, vm.setup) { live, setup -> live.trip == null && setup.location }
                    .distinctUntilChanged()
                    .collectLatest { if (it) (application as App).fixes.collect(vm.tracker::onFix) }
            }
        }
    }
}
