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

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class PalenTest {
    private val p by lazy { Palen(java.io.File("src/main/assets/palen.bin").inputStream()) }
    @Test fun inhoud() { assertTrue(p.aantal > 150_000); val a = p.zoek("A1", 865, 1)!!; assertEquals("A1 Re 86,5", a.bord.naam); assertEquals("Lieren", a.plaats); assertEquals("Richting Duitsland", p.richting(a)); assertEquals("Richting Amsterdam", p.richting(p.overkant(a)!!)); assertEquals(866, p.buur(a, 1)!!.bord.hm); assertEquals("a1/86,5/re", a.bord.pad) }
    private fun eerste(q: String) = (p.zoek(q).first() as Treffer.OpPaal).p.bord.naam
    @Test fun zoeken() {
        assertEquals("A1 Re 86,5", eerste("a1 86,5")); assertEquals("A1 Li 86,5", eerste("A1 li 86.5")); assertEquals("A1 Li 86,5", eerste("a1 86,5 li")); assertTrue(eerste("A50 hmp 203").startsWith("A50 Re 203,0")); assertTrue(p.zoek("N34").all { it is Treffer.OpWeg }); assertTrue(p.zoek("apeldoorn").any { it is Treffer.OpPlaats }); assertTrue(p.zoek("zzzz").isEmpty()) }
    /** Rijdt over de echte palen van een rijbaan, met gps-fouten tot 12 meter: weg en zijde moeten kloppen, ook bij knooppunten. */
    @Test fun rijden() { val toeval = java.util.Random(4); var goed = 0; var n = 0; val mis = ArrayList<String>()
        for ((weg, van, tot, z) in listOf(listOf("A1", 700, 1000, 1), listOf("A1", 700, 1000, 2), listOf("A12", 500, 700, 1), listOf("A2", 900, 1100, 2), listOf("A50", 1950, 2200, 1), listOf("A4", 200, 450, 2), listOf("A27", 300, 800, 1), listOf("N344", 300, 500, 0)) .map { Rit(it[0] as String, it[1] as Int, it[2] as Int, it[3] as Int) }) {
            var vorige: BordTekst? = null; val w = p.weg(weg)!!; val baan = (w.begin until w.begin + w.aantal).map(p::paal).filter { it.bord.zijde == z && it.bord.letter.isEmpty() && it.bord.hm in van..tot }.let { if (z == 2) it.reversed() else it }
            baan.zipWithNext().filter { (a, b) -> Palen.meter(a.lat, a.lon, b.lat, b.lon) < 200 }.forEach { (a, b) -> val la = a.lat + (b.lat - a.lat) * .2 + toeval.nextGaussian() * 6 / 111_250; val lo = a.lon + (b.lon - a.lon) * .2 + toeval.nextGaussian() * 6 / 68_000; val k = (Math.toDegrees(Math.atan2((b.lon - a.lon) * .61, b.lat - a.lat)) + 360) % 360;
                val r = p.bij(la, lo, 8.0, k, vorige)?.first?.bord; vorige = r; n++; if (r?.weg == weg && r.zijde == z && Math.abs(r.hm - a.bord.hm) <= 1) goed++ else mis.add("${a.bord.naam} -> ${r?.naam}") } }
        println("rijden: $goed van $n goed; ${mis.take(25)}"); assertTrue("$goed van $n", goed > n * .97) }
    private data class Rit(val weg: String, val van: Int, val tot: Int, val z: Int)
    @Test fun nergens() { assertNull(p.bij(52.25, 5.75)?.takeIf { it.second > 300 }); assertNull(p.bij(53.9, 4.0)) }
    @Test fun verkeer() { val v = Net.leesVerkeer(javaClass.classLoader!!.getResource("verkeer.json")!!.readText(), "A1"); assertTrue(v.druk["1"]!!.size > 20); assertTrue(v.borden.isNotEmpty())
        fun m(h: Int, z: Int, t: Int? = null) = Melding("A1", z, "", h, t, .0, .0, "", "", "x", "file", "", null, null)
        val w = Verkeer("A1", emptyMap(), emptyMap(), listOf(m(900, 1), m(850, 1), m(900, 2), m(860, 1, 880), m(840, 2)))
        assertEquals(listOf(0, 35), w.straks(BordTekst("A1", 1, 865)).map { it.second }); assertEquals(listOf(25), w.straks(BordTekst("A1", 2, 865)).map { it.second }) }
    @Test fun regels() { val r = Regel(traject = true, weg = "A1", zijde = 1, van = 900, tot = 800); assertEquals(r, Regel.lees(r.json())); assertEquals("A1 80,0 tot 90,0", r.titel); assertEquals("Richting Duitsland. Werkdagen, 7.00 uur tot 9.00 uur", r.onder(p)) }
}
