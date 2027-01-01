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

import androidx.compose.ui.graphics.Color
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

const val SITE = "https://hectometerpaal.lrvdlinden.app"
val NL: Locale = Locale("nl", "NL")

data class Melding(val weg: String, val z: Int, val l: String, val hm: Int, val tot: Int?, val la: Double, val lo: Double, val plaats: String, val ri: String, val titel: String, val soort: String, val tekst: String, val van: Long?, val eind: Long?) {
    val bord get() = BordTekst(weg, z, hm, l)
    val plek get() = "Bij paal ${bord.los}" + (tot?.let { " tot ${BordTekst.km(it)}" } ?: "") + if (plaats.isEmpty()) "" else ", $plaats"
    val tijd: String? get() { if (eind == null || (soort == "brug" && (van ?: 0) > System.currentTimeMillis() / 1000)) return null
        val t = Instant.ofEpochSecond(eind).atZone(ZoneId.of("Europe/Amsterdam")); return "Tot " + t.format(DateTimeFormatter.ofPattern(if (t.toLocalDate() == LocalDate.now()) "H.mm 'uur'" else "d MMMM", NL)) }
    val kleur get() = when (soort) { "ongeval", "file", "dicht" -> File; "brug" -> Blauw; else -> Druk }
}
enum class Drukte(val tekst: String, val kleur: Color) { GEEN("Geen meting", Grijs), DOOR("Rijdt door", Door), DRUK("Druk", Druk), FILE("File", File) }

/** Wat er op één weg gebeurt: meetlussen, matrixborden en meldingen. */
class Verkeer(val weg: String, val druk: Map<String, List<Meting>>, val borden: Map<String, List<Pair<Double, List<String>>>>, val meldingen: List<Melding>, val op: Long = System.currentTimeMillis()) {
    class Meting(val hm: Int, val snelheid: Int, val aantal: Int)
    private fun baan(b: BordTekst) = b.letter.ifEmpty { b.zijde.toString() }
    fun meting(b: BordTekst) = druk[baan(b)]?.minByOrNull { abs(it.hm - b.hm) }?.takeIf { abs(it.hm - b.hm) <= 8 }
    fun drukte(p: Paal): Drukte { val m = meting(p.bord) ?: return Drukte.GEEN; val x = min(if (p.dag == 0) 100 else p.dag, 100) * (if (p.bord.letter.isEmpty()) 1.0 else .6); return if (m.snelheid < x * .5) Drukte.FILE else if (m.snelheid < x * .78) Drukte.DRUK else Drukte.DOOR }
    /** Het eerstvolgende portaal met een beeld, hooguit een kilometer verder in de rijrichting. */
    fun matrix(b: BordTekst): Pair<Double, List<String>>? { val km = b.hm / 10.0; val voor = if (b.zijde == 2) -1 else 1
        return borden[baan(b)]?.filter { (k, s) -> val d = (k - km) * voor; d > -.1 && d <= 1 && s.any { it.isNotEmpty() && it != "?" } }?.minByOrNull { abs(it.first - km) } }
    /** Meldingen die je nog tegenkomt, dichtstbijzijnde eerst, met de afstand in hectometers. */
    fun straks(b: BordTekst, binnen: Int = 500): List<Pair<Melding, Int>> = meldingen.mapNotNull { m ->
        if (m.l.isNotEmpty() || (m.z != 0 && b.zijde != 0 && m.z != b.zijde)) return@mapNotNull null
        if (b.zijde == 0) return@mapNotNull abs(m.hm - b.hm).takeIf { it <= binnen }?.let { m to it }
        val t = if (b.zijde == 2) -1 else 1; val a = (m.hm - b.hm) * t; val e = ((m.tot ?: m.hm) - b.hm) * t
        if (max(a, e) >= 0 && min(a, e) <= binnen) m to max(0, min(a, e)) else null
    }.sortedBy { it.second }
}

class Fout(t: String) : IOException(t)
object Net {
    private fun open(pad: String, body: JSONObject?): String {
        val c = URL(SITE + pad).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 12_000; c.readTimeout = 15_000; c.setRequestProperty("User-Agent", "Paalvinder/${BuildConfig.VERSION_NAME} (Android)"); c.setRequestProperty("Accept", "application/json")
            if (body != null) { c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.outputStream.use { it.write(body.toString().toByteArray()) } }
            if (c.responseCode != 200) throw Fout(runCatching { JSONObject(c.errorStream.bufferedReader().readText()).getString("fout") }.getOrDefault("De server geeft nu geen antwoord."))
            return c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
    }
    suspend fun haal(pad: String) = withContext(Dispatchers.IO) { open(pad, null) }
    suspend fun stuur(pad: String, body: JSONObject) = withContext(Dispatchers.IO) { JSONObject(open(pad, body)) }
    suspend fun meldingen() = leesMeldingen(JSONObject(haal("/api/meldingen")).getJSONArray("lijst"))
    suspend fun verkeer(weg: String) = leesVerkeer(haal("/api/verkeer?weg=$weg"), weg)

    fun leesMeldingen(a: JSONArray) = (0 until a.length()).mapNotNull { i -> runCatching { a.getJSONObject(i).run { Melding(getString("weg"), optInt("z"), optString("l"), getInt("hm"), if (isNull("tot")) null else getInt("tot"), optDouble("la"), optDouble("lo"), optString("plaats"), optString("ri"), getString("titel"), optString("soort"), optString("tekst"), if (isNull("van")) null else getLong("van"), if (isNull("eind")) null else getLong("eind")) } }.getOrNull() }
    fun leesVerkeer(t: String, weg: String): Verkeer {
        val j = JSONObject(t); val druk = HashMap<String, List<Verkeer.Meting>>(); val borden = HashMap<String, List<Pair<Double, List<String>>>>()
        j.optJSONObject("druk")?.let { d -> d.keys().forEach { k -> d.optJSONArray(k)?.let { a -> druk[k] = List(a.length()) { i -> a.getJSONArray(i).let { Verkeer.Meting(it.getInt(0), it.getInt(1), it.getInt(2)) } } } } }
        j.optJSONObject("borden")?.let { d -> d.keys().forEach { k -> d.optJSONObject(k)?.let { p -> borden[k] = p.keys().asSequence().mapNotNull { km -> val s = p.get(km); val x = km.toDoubleOrNull() ?: return@mapNotNull null
            x to if (s is JSONObject) s.keys().asSequence().sortedBy { it.toIntOrNull() ?: 0 }.map { s.getString(it) }.toList() else (s as JSONArray).let { a -> List(a.length()) { a.getString(it) } } }.toList() } } }
        return Verkeer(weg, druk, borden, j.optJSONArray("meldingen")?.let(::leesMeldingen) ?: emptyList())
    }
}
fun afstand(m: Double) = if (m < 950) "${Math.round(m / 10) * 10} meter" else "${String.format(NL, if (m < 9950) "%.1f" else "%.0f", m / 1000)} kilometer"
fun getal(n: Int): String = String.format(NL, "%,d", n)
