package com.stenosi.thirsttracker.ui

import android.app.Activity
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stenosi.thirsttracker.R
import com.stenosi.thirsttracker.domain.Container
import com.stenosi.thirsttracker.domain.Tracker
import com.stenosi.thirsttracker.water.WaterSimulation
import com.stenosi.thirsttracker.water.WaterView
import java.util.Locale
import kotlinx.coroutines.delay

private val textShadow = TextStyle(shadow = Shadow(Color(0xCC00101F), blurRadius = 18f))
private const val IDLE_MILLIS = 6_000L

private enum class Panel { NONE, SETTINGS, ADD, HISTORY }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MainScreen(viewModel: MainViewModel, water: WaterView) {
    val state by viewModel.tracker.collectAsStateWithLifecycle()
    val preferenceState by viewModel.preferences.collectAsStateWithLifecycle()
    val update by viewModel.update.collectAsStateWithLifecycle()
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    var closing by remember { mutableStateOf(false) }
    var awake by remember { mutableStateOf(true) }
    var touches by remember { mutableIntStateOf(0) }
    var pours by remember { mutableIntStateOf(0) }
    val view = LocalView.current
    // Al primo caricamento il livello compare già; dopo, l'acqua bevuta si versa.
    val shown = remember(water) { intArrayOf(-1) }

    LaunchedEffect(state?.todayMl, state?.goalMl) {
        val t = state ?: return@LaunchedEffect
        val fill = WaterSimulation.fillFor(t.todayMl, t.goalMl)
        val first = shown[0] < 0
        water.setFill(fill, pouredMl = if (first) 0 else t.todayMl - shown[0], snap = first)
        shown[0] = t.todayMl
    }
    LaunchedEffect(preferenceState) {
        val p = preferenceState ?: return@LaunchedEffect
        water.haptics = p.haptics
        water.fluidity = p.fluidity
        water.setBehaviour(p.view, p.motion)
    }
    // Senza tocchi per un po' resta solo l'acqua; muovere il telefono non fa tornare i comandi.
    LaunchedEffect(touches, panel, preferenceState?.autoHide) {
        if (preferenceState?.autoHide == false) awake = true
        if (panel != Panel.NONE || preferenceState?.autoHide != true) return@LaunchedEffect
        delay(IDLE_MILLIS)
        awake = false
    }
    // Anche le barre di sistema spariscono, e tornano al tocco.
    LaunchedEffect(awake) {
        val window = (view.context as? Activity)?.window ?: return@LaunchedEffect
        val bars = WindowCompat.getInsetsController(window, view)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (awake) bars.show(WindowInsetsCompat.Type.systemBars()) else bars.hide(WindowInsetsCompat.Type.systemBars())
    }

    // Dissolvenza con messa a fuoco: rapida quando tornano, lenta quando se ne vanno.
    val focus by animateFloatAsState(if (awake) 1f else 0f, tween(if (awake) 220 else 900), label = "focus")
    val soften = Modifier
        .blur((18 * (1f - focus)).dp, BlurredEdgeTreatment.Unbounded)
        .graphicsLayer { alpha = focus }

    Box(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    awaitPointerEvent(PointerEventPass.Initial)
                    touches++
                }
            }
        },
    ) {
        AndroidView(factory = { water }, modifier = Modifier.fillMaxSize())

        val tracker = state ?: return@Box
        val preferences = preferenceState ?: return@Box
        val units = preferences.units
        val locale = LocalConfiguration.current.locales[0]
        // Con un pannello aperto i comandi si fanno da parte.
        val aside by animateFloatAsState(
            if (panel == Panel.NONE || closing) 1f else 0f, tween(110), label = "controls",
        )
        val controls = aside * focus

        fun tick() {
            if (preferences.haptics) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
        }
        fun add(ml: Int, container: Container) {
            tick()
            if (!tracker.reached && tracker.todayMl + ml >= tracker.goalMl) water.celebrate()
            viewModel.add(ml, container)
        }
        fun open(next: Panel) {
            tick()
            closing = false
            panel = next
        }
        val close = { panel = Panel.NONE }

        Row(
            Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(horizontal = 20.dp, vertical = 12.dp).then(soften),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            GlassButton(
                "streak", { open(Panel.HISTORY) }, Modifier.height(50.dp),
                visibility = controls, label = stringResource(R.string.history_button),
            ) {
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (tracker.reached) R.drawable.ic_flame_on else R.drawable.ic_flame)
                    Spacer(Modifier.width(6.dp))
                    Text("${tracker.streak()}", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            GlassButton(
                "options", { open(Panel.SETTINGS) }, Modifier.size(50.dp),
                visibility = controls, label = stringResource(R.string.options),
            ) { Icon(R.drawable.ic_tune) }
        }

        Column(
            Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .padding(top = 84.dp).then(soften).graphicsLayer { alpha = aside },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val headline = if (tracker.goalInMl) {
                units.number(tracker.todayMl, locale)
            } else {
                stringResource(R.string.of_goal_glasses, glasses(tracker, locale), tracker.goal)
            }
            val detail = if (tracker.goalInMl) {
                stringResource(R.string.of_amount, units.number(tracker.goalMl, locale) + " " + units.unit)
            } else {
                units.amount(tracker.todayMl, locale)
            }
            Text(headline, color = Color.White, fontSize = 56.sp, fontWeight = FontWeight.Light, style = textShadow)
            Text(detail, color = Color(0xFFCDEBFA), fontSize = 18.sp, style = textShadow)
            if (tracker.reached) {
                Text(
                    stringResource(R.string.goal_reached),
                    color = Color(0xFFB6FFE0), fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    style = textShadow, modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        Row(
            Modifier.align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                .fillMaxWidth().padding(horizontal = 32.dp, vertical = 14.dp).then(soften),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            val undoLabel = stringResource(R.string.undo)
            Action(undoLabel, controls) {
                GlassButton(
                    "undo", { tick(); viewModel.undo() }, Modifier.size(62.dp),
                    enabled = tracker.todayMl > 0, visibility = controls, label = undoLabel, repeats = true,
                ) { Icon(R.drawable.ic_undo) }
            }
            Action(stringResource(R.string.glass_label, units.amount(tracker.glassMl, locale)), controls) {
                GlassButton(
                    "add",
                    {
                        pours++
                        add(tracker.glassMl, Container.GLASS)
                    },
                    Modifier.size(92.dp), radius = 46.dp,
                    visibility = controls, label = stringResource(R.string.add_glass_description),
                ) { if (preferences.show3d) PouringGlass(pours, 78.dp) else Icon(R.drawable.ic_glass, 42) }
            }
            Action(stringResource(R.string.more), controls) {
                GlassButton(
                    "more", { open(Panel.ADD) }, Modifier.size(62.dp),
                    visibility = controls, label = stringResource(R.string.more_description),
                ) {
                    if (preferences.show3d) {
                        ContainerImage(tracker.lastBottle(), 0.6f, 56.dp, 56.dp, ButtonBottleLook)
                    } else {
                        Icon(R.drawable.ic_bottle)
                    }
                }
            }
        }

        // A comandi nascosti il primo tocco serve solo a farli tornare.
        if (!awake) {
            Box(
                Modifier.fillMaxSize()
                    .clickable(remember { MutableInteractionSource() }, indication = null) { awake = true },
            )
        }

        val closingNow = { closing = true }
        when (panel) {
            Panel.SETTINGS -> SettingsSheet(tracker, preferences, update, viewModel, closingNow, close)
            Panel.ADD -> AddSheet(tracker, preferences, viewModel::glassSize, closingNow, close) { ml, c ->
                add(ml, c)
            }
            Panel.HISTORY -> HistorySheet(tracker, units, closingNow, close)
            Panel.NONE -> Unit
        }
    }
}

/** Un comando con la sua etichetta sotto. */
@Composable
private fun Action(label: String, visibility: Float, button: @Composable () -> Unit) {
    Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        button()
        Text(
            label, color = Color.White, fontSize = 12.sp, style = textShadow, maxLines = 1, softWrap = false,
            modifier = Modifier.padding(top = 6.dp).graphicsLayer { alpha = visibility },
        )
    }
}

@Composable
private fun Icon(id: Int, size: Int = 24) {
    Image(painterResource(id), contentDescription = null, modifier = Modifier.size(size.dp))
}

private fun glasses(tracker: Tracker, locale: Locale): String {
    if (tracker.todayMl % tracker.glassMl == 0) return "${tracker.todayMl / tracker.glassMl}"
    // Per difetto: l'obiettivo deve comparire solo quando è davvero raggiunto.
    return String.format(locale, "%.1f", (tracker.todayMl * 10 / tracker.glassMl) / 10f)
}
