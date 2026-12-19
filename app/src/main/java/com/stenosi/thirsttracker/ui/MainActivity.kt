package com.stenosi.thirsttracker.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.stenosi.thirsttracker.sensors.TiltProvider
import com.stenosi.thirsttracker.system.Language
import com.stenosi.thirsttracker.water.GlassScene
import com.stenosi.thirsttracker.water.WaterView

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var tilt: TiltProvider
    private lateinit var water: WaterView
    private var resumed = false

    /** Testi, numeri e date nella lingua scelta. */
    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(Language.wrap(newBase))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        tilt = TiltProvider(this)
        water = WaterView(this, tilt.input, GlassScene())

        // Sensori accesi solo se servono: in Risparmio o con "Movimento" spento restano fermi.
        lifecycleScope.launch {
            viewModel.preferences.collect { p ->
                if (p == null) return@collect
                tilt.enabled = p.motion
                if (resumed) if (p.motion) tilt.start() else tilt.stop()
            }
        }

        val colors = darkColorScheme(primary = Color(0xFF8BE0FF), onPrimary = Color(0xFF00243A))
        setContent {
            MaterialTheme(colorScheme = colors) {
                CompositionLocalProvider(LocalGlassScene provides water.glass) {
                    MainScreen(viewModel, water)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val scale = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        water.setReducedMotion(scale == 0f)
        water.onResume()
        resumed = true
        tilt.start()
        viewModel.refresh()
    }

    /** Il risparmio energetico si può accendere anche con l'app aperta. */
    private val powerChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = readPowerSaving()
    }

    private fun readPowerSaving() {
        val power = getSystemService(Context.POWER_SERVICE) as PowerManager
        viewModel.setPhoneSaving(power.isPowerSaveMode)
    }

    override fun onStart() {
        super.onStart()
        registerReceiver(powerChanges, IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        readPowerSaving()
    }

    override fun onStop() {
        unregisterReceiver(powerChanges)
        super.onStop()
    }

    override fun onPause() {
        resumed = false
        tilt.stop()
        water.onPause()
        super.onPause()
    }
}
