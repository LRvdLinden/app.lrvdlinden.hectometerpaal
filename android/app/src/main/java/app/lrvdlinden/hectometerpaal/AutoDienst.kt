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
import android.content.pm.ApplicationInfo
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.MessageInfo
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import kotlin.math.min

/** Android Auto. Een APK van de site is daar alleen te zien met "onbekende bronnen" aan bij de ontwikkelaarsinstellingen van Android Auto. */
class AutoDienst : CarAppService() {
    override fun createHostValidator(): HostValidator = if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) HostValidator.ALLOW_ALL_HOSTS_VALIDATOR else HostValidator.Builder(applicationContext).addAllowedHosts(androidx.car.app.R.array.hosts_allowlist_sample).build()
    override fun onCreateSession(): Session = AutoSessie()
}
class AutoSessie : Session() {
    private var vlak: AutoBord? = null
    override fun onCreateScreen(i: Intent): Screen { val a = app(carContext)
        lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onStart(o: LifecycleOwner) { a.hier.start("auto") }; override fun onStop(o: LifecycleOwner) { a.hier.stop("auto") } })
        vlak = AutoBord(carContext, a).also { lifecycle.addObserver(it) }; return AutoScherm(carContext, a) }
    override fun onCarConfigurationChanged(n: android.content.res.Configuration) { vlak?.teken() }
}

/** Tekent het grote bord en de weg op het autoscherm zelf. Geen kaart en geen routes: één blik is genoeg. */
internal class AutoBord(private val c: CarContext, private val a: PaalvinderApp) : SurfaceCallback, DefaultLifecycleObserver {
    private var s: SurfaceContainer? = null; private var vrij: Rect? = null
    override fun onCreate(owner: LifecycleOwner) { c.getCarService(AppManager::class.java).setSurfaceCallback(this); owner.lifecycleScope.launch { snapshotFlow { listOf(a.hier.paal, a.hier.verkeer, a.hier.stand) }.collect { teken() } } }
    override fun onSurfaceAvailable(x: SurfaceContainer) { s = x; teken() }
    override fun onStableAreaChanged(r: Rect) { vrij = Rect(r); teken() }
    override fun onVisibleAreaChanged(r: Rect) { if (vrij == null) { vrij = Rect(r); teken() } }
    override fun onSurfaceDestroyed(x: SurfaceContainer) { s = null }
    fun teken() { val x = s ?: return; val o = x.surface?.takeIf { it.isValid } ?: return; runCatching { val k = o.lockCanvas(null); try { BordTekenaar(c, a).teken(k, x.width, x.height, vrij ?: Rect(0, 0, x.width, x.height), c.isDarkMode) } finally { o.unlockCanvasAndPost(k) } } }
}
internal class BordTekenaar(c: android.content.Context, private val a: PaalvinderApp) {
    private val zwart: Typeface? = ResourcesCompat.getFont(c, R.font.overpass_black); private val v = Paint(Paint.ANTI_ALIAS_FLAG); private val t = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = zwart }
    fun teken(k: Canvas, w: Int, h: Int, r: Rect, donker: Boolean) { val p = a.hier.paal; val vk = a.hier.verkeer
        k.drawColor(if (donker) 0xFF101512.toInt() else 0xFFD6E9DF.toInt()); val lint = h * .2f
        // de weg onderaan
        v.color = Asfalt.toArgb(); k.drawRect(0f, h - lint, w.toFloat(), h.toFloat(), v)
        if (p != null) { val stap = w / 9f; for (q in a.palen.rond(p, 6)) { val x = r.exactCenterX() + (q.bord.hm - p.bord.hm) * stap * (if (p.bord.zijde == 2) -1 else 1); v.color = (vk?.drukte(q) ?: Drukte.GEEN).kleur.toArgb(); k.drawRect(x - stap / 2, h - lint, x + stap / 2 + 1, h - lint * .84f, v); v.color = -1; k.drawRect(x - 2, h - lint * .76f, x + 2, h - lint * .56f, v)
            t.textSize = lint * (if (q.id == p.id) .3f else .22f); t.color = if (q.id == p.id) Geel.toArgb() else -1; t.textAlign = Paint.Align.CENTER; k.drawText(q.bord.km, x, h - lint * .24f, t) } }
        // het bord op twee palen, in het deel dat niet door Android Auto wordt bedekt
        val hoog = min(r.bottom.toFloat(), h - lint) - r.top; val b = min(r.width() * .9f, hoog * .86f * 1.72f); val bh = b / 1.72f; val x = r.exactCenterX() - b / 2; val y = r.top + maxOf(0f, (hoog - bh) * .3f)
        v.color = if (donker) 0xFF6D7972.toInt() else 0xFFA7B1AB.toInt(); listOf(.22f, .78f).forEach { f -> k.drawRect(x + b * f - b * .02f, y + bh * .9f, x + b * f + b * .02f, h - lint, v) }
        v.color = Groen.toArgb(); k.drawRoundRect(RectF(x, y, x + b, y + bh), b * .075f, b * .075f, v); v.style = Paint.Style.STROKE; v.color = -1; v.strokeWidth = b * .014f; val i = b * .029f; k.drawRoundRect(RectF(x + i, y + i, x + b - i, y + bh - i), b * .054f, b * .054f, v); v.style = Paint.Style.FILL
        val weg = p?.bord?.weg ?: "A1"; t.textAlign = Paint.Align.LEFT; t.textSize = b * .115f; val sw = t.measureText(weg); val sx = x + b * .07f; val sy = y + b * .065f; val sr = RectF(sx, sy, sx + sw + b * .083f, sy + b * .155f)
        v.color = -1; k.drawRoundRect(sr, b * .032f, b * .032f, v); sr.inset(b * .009f, b * .009f); v.color = (if (weg[0] == 'A') Rood else if (weg[0] == 'N') Geel else Blauw).toArgb(); k.drawRoundRect(sr, b * .025f, b * .025f, v); t.color = if (weg[0] == 'N') Inkt.toArgb() else -1; k.drawText(weg, sx + b * .0415f, sy + b * .12f, t)
        t.color = -1; t.textSize = b * .135f; if (p != null) { k.drawText(p.bord.kant, sr.right + b * .05f, sy + b * .128f, t); if (p.bord.letter.isNotEmpty()) { t.textAlign = Paint.Align.RIGHT; k.drawText(p.bord.letter, x + b * .93f, sy + b * .128f, t) } }
        t.textAlign = Paint.Align.CENTER; val km = p?.bord?.km ?: "–"; t.textSize = b * (if (km.length > 4) .3f else .36f); k.drawText(km, r.exactCenterX(), y + bh * .87f, t) }
}

internal class AutoScherm(c: CarContext, private val a: PaalvinderApp) : Screen(c) {
    init { lifecycleScope.launch { snapshotFlow { val h = a.hier; listOf(h.stand, h.paal?.bord?.weg, h.paal?.plaats, h.paal?.let { h.verkeer?.drukte(it) }, h.paal?.let { h.verkeer?.straks(it.bord)?.firstOrNull() }) }.collect { invalidate() } } }
    override fun onGetTemplate(): Template { val h = a.hier; val p = h.paal
        val (t, o) = if (p == null) when (h.stand) { Hier.Stand.LOS -> "Niet bij een genummerde weg" to h.verder?.let { "Dichtstbijzijnde paal: ${it.first.bord.naam}" }; Hier.Stand.GEWEIGERD, Hier.Stand.UITGEZET -> "Locatie staat uit" to "Zet locatie aan als je stilstaat."; Hier.Stand.UIT -> "Nog niet ingesteld" to "Open Paalvinder op je telefoon als je stilstaat."; else -> "Je plek zoeken" to null }
            else h.verkeer?.straks(p.bord)?.firstOrNull()?.let { (m, d) -> m.titel to (if (d == 0) "Hier" else "Over ${BordTekst.km(d)} km") + ", bij paal ${m.bord.km}" } ?: (p.plaats to listOfNotNull(a.palen.richting(p).ifEmpty { null }, h.verkeer?.drukte(p)?.takeIf { it != Drukte.GEEN }?.tekst).joinToString(". "))
        return NavigationTemplate.Builder().setNavigationInfo(MessageInfo.Builder(t).apply { if (!o.isNullOrEmpty()) setText(o) }.build())
            .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("Op je weg").setOnClickListener { screenManager.push(AutoLijst(carContext, a)) }.build()).build()).build() }
}
/** Wat er verderop is. Tijdens het rijden passen er zes regels. */
internal class AutoLijst(c: CarContext, private val a: PaalvinderApp) : Screen(c) {
    override fun onGetTemplate(): Template { val p = a.hier.paal; val l = ItemList.Builder().setNoItemsMessage(if (p == null) "Je bent niet bij een genummerde weg." else if (a.hier.verkeer == null) "Nu geen verkeersinformatie." else "Geen hinder bekend op je weg.")
        p?.let { a.hier.verkeer?.straks(it.bord) }.orEmpty().take(6).forEach { (m, d) -> l.addItem(Row.Builder().setTitle(m.titel).addText((if (d == 0) "Hier" else "Over ${BordTekst.km(d)} km") + ", ${m.plek.replaceFirstChar(Char::lowercase)}").setImage(CarIcon.Builder(IconCompat.createWithBitmap(stip(m.kleur.toArgb()))).build()).build()) }
        return ListTemplate.Builder().setTitle(p?.let { "Verderop op de ${it.bord.weg}" } ?: "Op je weg").setHeaderAction(Action.BACK).setSingleList(l.build()).build() }
    private fun stip(k: Int) = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888).also { b -> Canvas(b).drawCircle(32f, 32f, 24f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = k }) }
}
