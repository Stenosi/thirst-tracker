package com.stenosi.thirsttracker.ui

import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import com.stenosi.thirsttracker.sensors.TiltProvider
import com.stenosi.thirsttracker.water.GlassScene
import com.stenosi.thirsttracker.water.WaterView

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()
    private lateinit var tilt: TiltProvider
    private lateinit var water: WaterView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        tilt = TiltProvider(this)
        water = WaterView(this, tilt.input, GlassScene())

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
        tilt.start()
        viewModel.refresh()
    }

    override fun onPause() {
        tilt.stop()
        water.onPause()
        super.onPause()
    }
}
