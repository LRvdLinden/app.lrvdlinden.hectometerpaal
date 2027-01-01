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

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Tekent elk scherm met voorbeeldgegevens: valt er iets om, dan faalt de test. Met PV_BEELD=<map> komen er ook beelden. */
@RunWith(RobolectricTestRunner::class) @GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = PaalvinderApp::class, qualifiers = "w400dp-h866dp-xhdpi")
class BeeldTest {
    @get:Rule val r = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val a get() = r.activity.application as PaalvinderApp
    private fun foto(naam: String) { r.waitForIdle(); r.runOnUiThread { val v = r.activity.window.decorView; val b = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888); v.draw(android.graphics.Canvas(b)); System.getenv("PV_BEELD")?.let { m -> File(m, "$naam.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } } }
    private fun beeld(naam: String, w: String = "light", doe: (Staat) -> Unit = {}) { val s = a.staat; a.hier.voorbeeld(BordTekst("A1", 1, 865), Demo.verkeer); s.voorbeeld(Demo.meldingen, listOf(Regel(weg = "A1"), Regel(weg = "A50"), Regel(traject = true, weg = "A1", zijde = 1, van = 780, tot = 865)), true); if (s.bewaard.isEmpty()) s.wissel(BordTekst("N345", 0, 120)); doe(s)
        r.setContent { PaalvinderThema(w) { Hoofd(s, a.hier, a.palen) { m -> Box(m.background(Color(0xFFDDE5DC))) } } }; foto(naam) }
    @Test fun nu() = beeld("nu")
    @Test fun nuDonker() = beeld("nu-donker", "dark")
    @Test @Config(sdk = [34], qualifiers = "w320dp-h600dp-xhdpi", fontScale = 1.5f) fun nuKlein() = beeld("nu-klein")
    @Test @Config(sdk = [34], qualifiers = "w900dp-h420dp-land-xhdpi") fun nuLiggend() = beeld("nu-liggend")
    @Test fun nietBij() = beeld("niet-bij") { a.hier.voorbeeld(null, null) }
    @Test fun kaart() = beeld("kaart") { it.tab = 1 }
    @Test fun meldingen() = beeld("meldingen") { it.tab = 2 }
    @Test fun instellingen() = beeld("instellingen", "dark") { it.tab = 3 }
    @Test @Config(sdk = [34], qualifiers = "w400dp-h1700dp-xhdpi") fun instellingenLang() = beeld("instellingen-lang") { it.tab = 3 }
    @Test @Config(sdk = [34], qualifiers = "w400dp-h1500dp-xhdpi") fun paal() = beeld("paal") { it.open = a.palen.zoek("A1", 865, 1) }
    @Test @Config(sdk = [34], qualifiers = "w400dp-h1400dp-xhdpi") fun regels() = beeld("regels") { it.toonRegels = true }
    @Test fun hulp() = beeld("hulp") { it.hulp = true }
    @Test @Config(sdk = [34], qualifiers = "w320dp-h600dp-xhdpi", fontScale = 1.5f) fun hulpKlein() = beeld("hulp-klein") { it.hulp = true }
    private fun welkom(n: Int, naam: String = "welkom$n", w: String = "light", wegen: Set<String> = emptySet()) { r.setContent { PaalvinderThema(w) { Welkom(a.staat, a.hier, a.palen, n, wegen) } }; foto(naam) }
    @Test fun welkom0() = welkom(0)
    @Test fun welkom1() = welkom(1)
    @Test fun welkom2() = welkom(2)
    @Test fun welkom3() = welkom(3)
    @Test fun welkom4() = welkom(4, w = "dark")
    @Test @Config(sdk = [34], qualifiers = "w320dp-h600dp-xhdpi", fontScale = 1.5f) fun welkomKlein() = welkom(1, "welkom-klein")
    @Test fun welkomWegen() = welkom(3, "welkom-wegen", "dark", setOf("A50", "A1"))
    @Test @Config(sdk = [34], qualifiers = "w320dp-h600dp-xhdpi", fontScale = 1.5f) fun welkomWegenKlein() = welkom(3, "welkom-wegen-klein", wegen = setOf("A50", "A1", "A12"))
    @Test @Config(sdk = [34], qualifiers = "w900dp-h420dp-land-xhdpi") fun welkomLiggend() = welkom(3, "welkom-liggend")
    @Test @Config(sdk = [34], qualifiers = "w320dp-h1000dp-xhdpi", fontScale = 1.5f) fun nietBijKlein() = beeld("niet-bij-klein", "dark") { a.hier.voorbeeld(null, null) }
    @Test @Config(sdk = [34], qualifiers = "w900dp-h420dp-land-xhdpi") fun nietBijLiggend() = beeld("niet-bij-liggend") { a.hier.voorbeeld(null, null) }
    @Test fun splash() { r.setContent { PaalvinderThema { Splash(1f) } }; foto("splash") }
    @Test fun traject() { r.setContent { PaalvinderThema { TrajectBlad(Regel(traject = true, weg = "A1", zijde = 1, van = 780, tot = 865), a.palen, {}) {} } }; foto("traject") }
    @Test fun auto() { a.hier.voorbeeld(BordTekst("A1", 1, 865), Demo.verkeer); for ((n, w, h) in listOf(Triple("auto", 1280, 720), Triple("auto-smal", 800, 480))) { val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); BordTekenaar(a, a).teken(android.graphics.Canvas(b), w, h, android.graphics.Rect(w * 2 / 5, 30, w - 30, h - 30), n == "auto"); System.getenv("PV_BEELD")?.let { m -> File(m, "$n.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } } } }
}
object Demo {
    private fun m(w: String, z: Int, h: Int, t: Int?, p: String, r: String, ti: String, s: String, x: String) = Melding(w, z, "", h, t, 52.2, 6.0, p, r, ti, s, x, 1, null)
    val meldingen = listOf(m("A1", 1, 883, null, "Apeldoorn", "Richting Duitsland", "Ongeval", "ongeval", "Rijstrook dicht."), m("A1", 1, 878, 892, "Apeldoorn", "Richting Duitsland", "File van 1,4 km", "file", "Ongeveer 9 minuten vertraging."), m("A50", 2, 2031, null, "Hoenderloo", "Richting Arnhem", "Voertuig met pech", "ongeval", ""), m("N344", 0, 364, null, "Apeldoorn", "", "Weg dicht", "dicht", "Door werkzaamheden."))
    val verkeer = Verkeer("A1", mapOf("1" to (840..905 step 4).map { Verkeer.Meting(it, if (it < 872) 104 else if (it < 880) 71 else if (it < 892) 32 else 96, 2460) }), mapOf("1" to listOf(86.9 to listOf("r70", "r70", "pl"))), meldingen.filter { it.weg == "A1" })
}
