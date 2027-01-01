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

import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import org.osmdroid.config.Configuration
import org.osmdroid.events.DelayedMapListener
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay

private object Pdok : OnlineTileSourceBase("pdok-standaard", 6, 19, 256, ".png", arrayOf("https://service.pdok.nl/brt/achtergrondkaart/wmts/v2_0/standaard/EPSG:3857/"), "Kaart: PDOK, Kadaster") {
    override fun getTileURLString(i: Long) = baseUrl + MapTileIndex.getZoom(i) + "/" + MapTileIndex.getX(i) + "/" + MapTileIndex.getY(i) + ".png"
}
private val DONKER = floatArrayOf(-.62f, 0f, 0f, 0f, 190f, 0f, -.64f, 0f, 0f, 190f, 0f, 0f, -.62f, 0f, 190f, 0f, 0f, 0f, 1f, 0f)

/** Alle bordjes en meldingen in één laag: snel, ook met veel palen in beeld. */
private class PaalLaag(c: android.content.Context, val tik: (BordTekst) -> Unit) : Overlay() {
    var palen = emptyList<Paal>(); var meldingen = emptyList<Melding>(); var hier: Pair<Double, Double>? = null; var ik: Int? = null
    private val d = c.resources.displayMetrics.density; private val punt = Point(); private val verf = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tekst = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = ResourcesCompat.getFont(c, R.font.overpass_black); color = -1 }
    private fun plek(m: MapView, la: Double, lo: Double) = m.projection.toPixels(GeoPoint(la, lo), punt)
    override fun draw(c: Canvas, m: MapView, schaduw: Boolean) { if (schaduw) return
        hier?.let { plek(m, it.first, it.second); val x = punt.x.toFloat(); val y = punt.y.toFloat(); verf.color = 0x332A6FDB; c.drawCircle(x, y, 22 * d, verf); verf.color = -1; c.drawCircle(x, y, 10 * d, verf); verf.color = 0xFF2A6FDB.toInt(); c.drawCircle(x, y, 7 * d, verf) }
        for (p in palen) { plek(m, p.lat, p.lon); val x = punt.x.toFloat(); val y = punt.y.toFloat(); val t = p.bord.km + if (p.bord.letter.isEmpty()) "" else " " + p.bord.letter; val groot = p.id == ik; tekst.textSize = (if (groot) 17 else 12.5f).toFloat() * d
            val b = tekst.measureText(t) / 2 + 5 * d; val h = tekst.textSize * .72f; verf.color = -1; c.drawRoundRect(RectF(x - b - 1.3f * d, y - h - 1.3f * d, x + b + 1.3f * d, y + h + 1.3f * d), 6 * d, 6 * d, verf); verf.color = Groen.toArgb(); c.drawRoundRect(RectF(x - b, y - h, x + b, y + h), 5 * d, 5 * d, verf); c.drawText(t, x, y + tekst.textSize * .36f, tekst) }
        for (q in meldingen) { plek(m, q.la, q.lo); val x = punt.x.toFloat(); val y = punt.y - 22 * d; verf.color = -1; c.drawCircle(x, y, 15 * d, verf); verf.color = q.kleur.toArgb(); c.drawCircle(x, y, 13 * d, verf); tekst.textSize = 18 * d; c.drawText(if (q.soort == "dicht") "–" else "!", x, y + tekst.textSize * .36f, tekst) }
    }
    override fun onSingleTapConfirmed(e: MotionEvent, m: MapView): Boolean {
        fun ver(la: Double, lo: Double, op: Float) = plek(m, la, lo).let { Math.hypot((it.x - e.x).toDouble(), (it.y - op - e.y).toDouble()) }
        val a = meldingen.map { it.bord to ver(it.la, it.lo, 22 * d) }.minByOrNull { it.second }?.takeIf { it.second < 24 * d } ?: palen.map { it.bord to ver(it.lat, it.lon, 0f) }.minByOrNull { it.second }?.takeIf { it.second < 32 * d } ?: return false
        tik(a.first); return true }
}

@Composable fun KaartBeeld(s: Staat, h: Hier, palen: Palen, m: Modifier) { val c = LocalContext.current; val donker = K.donker
    val kaart = remember { Configuration.getInstance().apply { userAgentValue = "Paalvinder/${BuildConfig.VERSION_NAME}"; osmdroidBasePath = c.filesDir; osmdroidTileCache = c.cacheDir.resolve("kaart") }
        MapView(c).apply { setTileSource(Pdok); isTilesScaledToDpi = true; setMultiTouchControls(true); zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER); minZoomLevel = 7.0; maxZoomLevel = 19.5; setScrollableAreaLimitDouble(BoundingBox(54.2, 8.2, 50.2, 2.4)); val p = h.plek ?: Midden.plek; controller.setZoom(Midden.zoom); controller.setCenter(GeoPoint(p.first, p.second)) } }
    val laag = remember { PaalLaag(c) { s.open = palen.zoek(it) } }; var vak by remember { mutableStateOf<BoundingBox?>(null) }
    DisposableEffect(Unit) { fun meld() { if (kaart.width > 0) { vak = kaart.boundingBox; Midden.plek = kaart.mapCenter.latitude to kaart.mapCenter.longitude; Midden.zoom = kaart.zoomLevelDouble } }
        kaart.overlays.add(laag); kaart.addMapListener(DelayedMapListener(object : MapListener { override fun onScroll(e: ScrollEvent?): Boolean { meld(); return false }; override fun onZoom(e: ZoomEvent?): Boolean { meld(); return false } }, 200)); kaart.addOnFirstLayoutListener { _, _, _, _, _ -> meld() }; kaart.onResume(); onDispose { kaart.onPause(); kaart.onDetach() } }
    LaunchedEffect(s.naar) { s.naar?.let { (a, b, z) -> kaart.controller.animateTo(GeoPoint(a, b), z, 600L); s.naar = null } }
    LaunchedEffect(Unit) { s.laadMeldingen() }
    val zicht = remember(vak) { vak?.takeIf { it.latitudeSpan < .5 }?.let { palen.inVak(it.latSouth, it.lonWest, it.latNorth, it.lonEast, 60) }.orEmpty() }
    Box(m) { AndroidView({ kaart }, Modifier.fillMaxSize()) { v -> v.overlayManager.tilesOverlay.setColorFilter(if (donker) ColorMatrixColorFilter(DONKER) else null); v.overlayManager.tilesOverlay.loadingBackgroundColor = if (donker) 0xFF1C2420.toInt() else 0xFFE8EBE7.toInt()
            laag.palen = zicht; laag.meldingen = if ((vak?.latitudeSpan ?: 9.0) < 1.2) s.meldingen.orEmpty() else emptyList(); laag.hier = h.plek; laag.ik = h.paal?.id; v.invalidate() }
        if ((vak?.latitudeSpan ?: 0.0) >= .5) Text("Zoom in om palen te zien", Modifier.align(Alignment.BottomStart).padding(14.dp, 34.dp).clip(CircleShape).background(K.vlak).padding(14.dp, 9.dp), fontWeight = FontWeight.SemiBold)
        Klein("Kaart: PDOK, Kadaster", Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(5.dp)).background(K.vlak.copy(alpha = .8f)).padding(6.dp, 1.dp)) } }
private object Midden { var plek = 52.184 to 6.009; var zoom = 14.0 }

@Composable fun KaartScherm(s: Staat, h: Hier, palen: Palen, kaart: @Composable (Modifier) -> Unit) { var q by remember { mutableStateOf("") }; val f = LocalFocusManager.current; val l = remember(q) { palen.zoek(q) }; val vraag = rememberLocatieVraag(s, h)
    fun kies(t: Treffer) { f.clearFocus(); q = ""; when (t) { is Treffer.OpPaal -> { s.naar = Triple(t.p.lat, t.p.lon, 16.0); s.open = t.p }; is Treffer.OpPlaats -> s.naar = Triple(t.p.lat, t.p.lon, 14.5); is Treffer.OpWeg -> palen.paal(t.w.begin + t.w.aantal / 2).let { s.naar = Triple(it.lat, it.lon, 14.0); s.open = it } } }
    Box(Modifier.fillMaxSize()) { kaart(Modifier.fillMaxSize())
        Column(Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(14.dp, 8.dp).widthIn(max = 560.dp).shadow(8.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(K.vlak)) {
            Veld(q, { q = it }, "A1 86,5 of Apeldoorn", Modifier.fillMaxWidth(), Icons.Filled.Search) { l.firstOrNull()?.let(::kies) }
            if (q.isNotBlank() && l.isEmpty()) Klein("Niets gevonden. Typ een weg en paal, zoals A1 86,5, of een plaats.", Modifier.padding(14.dp))
            LazyColumn(Modifier.heightIn(max = 330.dp)) { items(l) { t -> Row(Modifier.fillMaxWidth().clickable { kies(t) }.padding(14.dp, 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { val (w, a, b) = when (t) { is Treffer.OpPaal -> Triple(t.p.bord.weg, t.p.bord.los, t.p.plaats); is Treffer.OpWeg -> Triple(t.w.naam, t.w.uitleg, "${getal(t.w.aantal)} palen"); is Treffer.OpPlaats -> Triple(t.p.bord.weg, t.naam, "Bij paal ${t.p.bord.km}") }
                Box(Modifier.width(56.dp)) { Schild(w, 15.dp) }; Column { Text(a, fontWeight = FontWeight.Bold); Klein(b) } }; HorizontalDivider(color = K.lijn) } } }
        FloatingActionButton({ if (h.mag()) h.plek?.let { s.naar = Triple(it.first, it.second, 16.0) } else vraag() }, Modifier.align(Alignment.BottomEnd).padding(16.dp), containerColor = K.vlak, contentColor = K.accent) { Icon(Icons.Filled.MyLocation, "Mijn plek") } } }
