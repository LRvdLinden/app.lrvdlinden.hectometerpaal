/*!
 * © 2027 PixelForges. Alle rechten voorbehouden.
 * Deze code (geheel of gedeeltelijk) is eigendom van PixelForges en mag niet
 * worden gekopieerd, hergebruikt, aangepast of verspreid zonder voorafgaande
 * schriftelijke toestemming.
 * Toestemming aanvragen: https://pixelforges.nl (contactformulier) of hallo@pixelforges.nl
 *
 * © 2027 PixelForges. All rights reserved.
 * This code (in whole or in part) is the property of PixelForges and may not be
 * copied, reused, modified or distributed without prior written permission.
 * Request permission: https://pixelforges.nl (contact form) or hallo@pixelforges.nl
 */
package app.lrvdlinden.hectometerpaal

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val a get() = application as PaalvinderApp
    override fun onCreate(b: Bundle?) {
        installSplashScreen(); super.onCreate(b); enableEdgeToEdge()
        if (b == null) a.staat.link(intent?.data)
        Werk.plan(this)
        lifecycleScope.launch { repeatOnLifecycle(Lifecycle.State.STARTED) { a.staat.onderhoud(); a.staat.haalBerichten() } }
        setContent {
            val s = a.staat; var splash by remember { mutableStateOf(b == null) }
            PaalvinderThema(s.weergave) {
                val donker = K.donker || splash; SideEffect { WindowCompat.getInsetsController(window, window.decorView).apply { isAppearanceLightStatusBars = !donker; isAppearanceLightNavigationBars = !donker } }
                Hoofd(s, a.hier, a.palen)
                AnimatedVisibility(splash, enter = EnterTransition.None, exit = fadeOut(tween(300))) { Splash() }
                LaunchedEffect(Unit) { delay(1150); splash = false }
            }
        }
    }
    override fun onStart() { super.onStart(); if (a.staat.welkomKlaar) a.hier.start("app") }
    override fun onStop() { a.hier.stop("app"); super.onStop() }
    override fun onNewIntent(i: Intent) { super.onNewIntent(i); setIntent(i); a.staat.link(i.data) }
}

/** Begint zoals het startscherm van Android (groen vlak): het bord klapt op langs de weg en telt door tot de paal van het icoon. */
@Composable fun Splash(begin: Float = 0f) { val op = remember { Animatable(begin) }; var hm by remember { mutableIntStateOf(if (begin > 0) 865 else 845) }
    LaunchedEffect(Unit) { launch { op.animateTo(1f, spring(.6f, 260f)) }; while (hm < 865) { delay(50); hm += 2 } }
    Box(Modifier.fillMaxSize().background(Groen).clearAndSetSemantics { }, Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxWidth().height(155.dp)) { drawRect(Asfalt); drawRect(Color.White.copy(alpha = .9f), size = Size(size.width, 5.dp.toPx())); var x = -40.dp.toPx() - 100.dp.toPx() * op.value.coerceIn(0f, 1f); while (x < size.width) { drawRect(Color.White, Offset(x, size.height * .5f), Size(46.dp.toPx(), 6.dp.toPx())); x += 80.dp.toPx() } }
        Column(Modifier.padding(bottom = 150.dp), horizontalAlignment = Alignment.CenterHorizontally) { Bord(BordTekst("A1", 1, hm), Modifier.width(270.dp).graphicsLayer { transformOrigin = TransformOrigin(.5f, 1f); rotationX = -88f * (1 - op.value); cameraDistance = 14f * density })
            Row(horizontalArrangement = Arrangement.spacedBy(130.dp)) { repeat(2) { Box(Modifier.size(13.dp, 190.dp).background(Color(0xFFC7CFCA))) } } } } }
