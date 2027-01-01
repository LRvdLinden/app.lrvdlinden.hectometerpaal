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

import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import org.json.JSONObject

/** Alles wat op een bord staat. */
data class BordTekst(val weg: String, val zijde: Int, val hm: Int, val letter: String = "") {
    val km get() = km(hm)
    val kant get() = arrayOf("", "Re", "Li")[zijde]
    val naam get() = listOf(weg, kant, km, letter).filter { it.isNotEmpty() }.joinToString(" ")
    /** Zonder wegnummer, voor achter een schild. */
    val los get() = listOf(kant, km, letter).filter { it.isNotEmpty() }.joinToString(" ")
    val pad get() = listOf(weg.lowercase(), km, kant.lowercase(), letter).filter { it.isNotEmpty() }.joinToString("/")
    val voluit get() = weg + arrayOf("", ", rechterrijbaan", ", linkerrijbaan")[zijde] + ", hectometerpaal $km" + if (letter.isEmpty()) "" else ", letter $letter"
    companion object { fun km(hm: Int) = "${hm / 10},${hm % 10}" }
}
data class Paal(val id: Int, val bord: BordTekst, val lat: Double, val lon: Double, val plaats: String, val gemeente: String, val beheerder: String, val dag: Int, val nacht: Int) {
    /** Overdag is van 6 tot 19 uur. */
    fun max(uur: Int = java.time.LocalTime.now().hour): Int? = (if (uur in 6..18 || nacht == 0) dag else nacht).takeIf { it > 0 }
}
class Weg(val naam: String, val gebied: String, val begin: Int, val aantal: Int, val richting: List<String>?, val lussen: Boolean) { val uitleg get() = richting?.let { "${it[0]} tot ${it[1]}" } ?: gebied }
sealed interface Treffer { data class OpPaal(val p: Paal) : Treffer; data class OpWeg(val w: Weg) : Treffer; data class OpPlaats(val naam: String, val p: Paal) : Treffer }

/** Alle hectometerpalen van Nederland, in de app zelf (assets/palen.bin). Zelfde regels als ios/Kern/Palen.swift: houd ze gelijk. */
class Palen(bron: InputStream) {
    val datum: String; val wegen: List<Weg>
    private val plaatsen: List<String>; private val gemeenten: List<String>; private val beheerders: List<String>
    private val lat: IntArray; private val lon: IntArray; private val hm: ShortArray; private val pl: ShortArray; private val gm: ShortArray
    private val kant: ByteArray; private val bh: ByteArray; private val dag: ByteArray; private val nacht: ByteArray
    private val opNaam: Map<String, Int>

    init {
        val b = ByteBuffer.wrap(bron.use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
        require(b.get() == 'H'.code.toByte() && b.get() == 'M'.code.toByte() && b.get() == 'P'.code.toByte() && b.get() == '1'.code.toByte()) { "palen.bin is niet leesbaar" }
        val k = JSONObject(String(ByteArray(b.getInt()).also { b.get(it) }, Charsets.UTF_8)); val n = k.getInt("n")
        fun lijst(s: String) = k.getJSONArray(s).let { a -> List(a.length()) { a.getString(it) } }
        datum = k.getString("datum"); plaatsen = lijst("plaatsen"); gemeenten = lijst("gemeenten"); beheerders = lijst("beheerders")
        wegen = k.getJSONArray("wegen").let { a -> List(a.length()) { i -> a.getJSONArray(i).let { w -> Weg(w.getString(0), w.getString(1), w.getInt(2), w.getInt(3), w.optJSONArray(4)?.let { listOf(it.getString(0), it.getString(1)) }, w.getInt(5) == 1) } } }
        fun ints() = IntArray(n).also { b.asIntBuffer().get(it); b.position(b.position() + n * 4) }
        fun shorts() = ShortArray(n).also { b.asShortBuffer().get(it); b.position(b.position() + n * 2) }
        fun bytes() = ByteArray(n).also { b.get(it) }
        lat = ints(); lon = ints(); hm = shorts(); pl = shorts(); gm = shorts(); kant = bytes(); bh = bytes(); dag = bytes(); nacht = bytes()
        opNaam = wegen.withIndex().associate { it.value.naam to it.index }
    }
    private fun u(s: Short) = s.toInt() and 0xFFFF
    private fun u(b: Byte) = b.toInt() and 0xFF

    val aantal get() = lat.size
    fun weg(naam: String) = opNaam[naam.uppercase()]?.let { wegen[it] }
    private fun wegVan(i: Int): Weg { var a = 0; var b = wegen.size - 1; while (a < b) { val m = (a + b + 1) / 2; if (wegen[m].begin <= i) a = m else b = m - 1 }; return wegen[a] }
    fun paal(i: Int): Paal { val k = u(kant[i]); val l = k / 3
        return Paal(i, BordTekst(wegVan(i).naam, k % 3, u(hm[i]), if (l == 0) "" else ('a' + l - 1).toString()), lat[i] / 1e5, lon[i] / 1e5, plaatsen[u(pl[i])], gemeenten[u(gm[i])], beheerders[u(bh[i])], u(dag[i]), u(nacht[i])) }
    /** Precies deze paal, of anders dezelfde hectometer op een andere baan. */
    fun zoek(weg: String, h: Int, zijde: Int = 0, letter: String = ""): Paal? {
        val w = weg(weg) ?: return null; val k = zijde + 3 * (letter.firstOrNull()?.let { it - 'a' + 1 } ?: 0); var los = -1
        for (i in w.begin until w.begin + w.aantal) if (u(hm[i]) == h) { if (u(kant[i]) == k) return paal(i); if (los < 0 || (u(kant[i]) < 3 && u(kant[los]) >= 3)) los = i }
        return if (los < 0) null else paal(los)
    }
    fun zoek(b: BordTekst) = zoek(b.weg, b.hm, b.zijde, b.letter)
    fun dichtst(weg: String, h: Int, zijde: Int): Paal? { val w = weg(weg) ?: return null
        return (w.begin until w.begin + w.aantal).minByOrNull { abs(u(hm[it]) - h) * 100 + (if (u(kant[it]) >= 3) 50 else 0) + (if (zijde > 0 && u(kant[it]) != zijde) 10 else 0) }?.let(::paal) }
    fun buur(p: Paal, stap: Int): Paal? { val i = p.id + stap; val w = wegVan(p.id); return if (i >= w.begin && i < w.begin + w.aantal && kant[i] == kant[p.id]) paal(i) else null }
    fun overkant(p: Paal): Paal? = if (p.bord.zijde == 0 || p.bord.letter.isNotEmpty()) null else dichtst(p.bord.weg, p.bord.hm, 3 - p.bord.zijde)?.takeIf { it.bord.zijde == 3 - p.bord.zijde }
    fun rond(p: Paal, n: Int) = (-n..n).mapNotNull { if (it == 0) p else buur(p, it) }

    /** Richting waarin je rijdt, uit de palen ervoor en erna. Op de linkerrijbaan lopen de kilometers terug. */
    fun koers(i: Int): Double? {
        val w = wegVan(i); var a = i; var b = i
        while (a - 1 >= w.begin && kant[a - 1] == kant[i] && u(hm[i]) - u(hm[a - 1]) <= 4) a--
        while (b + 1 < w.begin + w.aantal && kant[b + 1] == kant[i] && u(hm[b + 1]) - u(hm[i]) <= 4) b++
        if (a == b) return null
        return (Math.toDegrees(atan2((lon[b] - lon[a]) * .61, (lat[b] - lat[a]).toDouble())) + (if (u(kant[i]) % 3 == 2) 180 else 0) + 360) % 360
    }
    fun richting(p: Paal): String {
        if (p.bord.letter.isEmpty() && p.bord.zijde > 0) wegVan(p.id).richting?.let { return "Richting ${it[if (p.bord.zijde == 1) 1 else 0]}" }
        val k = (if (p.bord.zijde > 0) koers(p.id) else null) ?: return ""
        return "Rijrichting " + arrayOf("noord", "noordoost", "oost", "zuidoost", "zuid", "zuidwest", "west", "noordwest")[Math.round(k / 45).toInt() % 8]
    }
    /** Dichtstbijzijnde palen met hun afstand in meters. */
    fun dichtbij(la: Double, lo: Double, straal: Double): List<Pair<Int, Double>> {
        val dLat = (straal / 111_250 * 1e5).toInt() + 1; val dLon = (straal / (111_320 * cos(Math.toRadians(la))) * 1e5).toInt() + 1
        val a = Math.round(la * 1e5).toInt(); val b = Math.round(lo * 1e5).toInt(); val uit = ArrayList<Pair<Int, Double>>()
        for (i in lat.indices) if (abs(lat[i] - a) <= dLat && abs(lon[i] - b) <= dLon) { val m = meter(la, lo, lat[i] / 1e5, lon[i] / 1e5); if (m <= straal) uit.add(i to m) }
        uit.sortBy { it.second }; return uit
    }
    /** De paal waar je bij bent. Ook je rijrichting en de weg waar je al reed tellen, zodat het bord niet verspringt bij een viaduct of parallelbaan. */
    fun bij(la: Double, lo: Double, nauwkeurig: Double = 10.0, koers: Double? = null, vorige: BordTekst? = null): Pair<Paal, Double>? {
        var beste: Pair<Int, Double>? = null; var score = 0.0; val wv = vorige?.let { opNaam[it.weg] }?.let { wegen[it].begin }
        for ((i, m) in dichtbij(la, lo, min(maxOf(120.0, 60 + nauwkeurig * 1.5), 300.0))) {
            var s = m; val z = u(kant[i]) % 3; val l = u(kant[i]) / 3
            if (koers != null && (z > 0 || l > 0)) koers(i)?.let { q -> val d = abs((koers - q + 540) % 360 - 180); val schuin = if (z == 0) min(d, 180 - d) else d; if (schuin > 50) s += if (schuin > 120) 80.0 else 45.0 }
            if (l > 0) s += 12
            if (vorige != null) { if (wv != wegVan(i).begin) s += 30.0 else if (z != vorige.zijde || (l > 0) != vorige.letter.isNotEmpty()) s += 8.0 }
            if (beste == null || s < score) { beste = i to m; score = s }
        }
        return beste?.let { paal(it.first) to it.second }
    }
    /** Palen in een stuk kaart. Bij uitzoomen alleen de hele kilometers van de hoofdbanen. */
    fun inVak(zuid: Double, west: Double, noord: Double, oost: Double, max: Int = 90): List<Paal> {
        val a = (zuid * 1e5).toInt(); val b = (noord * 1e5).toInt(); val c = (west * 1e5).toInt(); val d = (oost * 1e5).toInt()
        val r = lat.indices.filter { lat[it] in a..b && lon[it] in c..d }
        for (stap in intArrayOf(1, 2, 5, 10, 50, 100)) { val s = r.filter { u(hm[it]) % stap == 0 && (stap == 1 || u(kant[it]) < 3) && (stap < 5 || u(kant[it]) != 2) }; if (s.size <= max) return s.map(::paal) }
        return emptyList()
    }

    /** "A1 86,5", "a50 re 203.1 b", "N345" of "Apeldoorn". */
    fun zoek(vraag: String): List<Treffer> {
        val q = vraag.trim().lowercase(); if (q.isEmpty()) return emptyList()
        PATROON.matchEntire(q)?.let { m -> val g = m.groupValues; val naam = (g[1] + g[2]).uppercase(); val w = weg(naam)
            if (w != null && g[4].isNotEmpty()) { val z = mapOf("re" to 1, "li" to 2)[g[3].ifEmpty { g[6] }] ?: 0; val h = g[4].toInt() * 10 + (g[5].toIntOrNull() ?: 0)
                val p = zoek(naam, h, if (z == 0) 1 else z, g[7]) ?: dichtst(naam, h, z)
                return listOfNotNull(p?.let { Treffer.OpPaal(it) }, if (z == 0) p?.let(::overkant)?.let { Treffer.OpPaal(it) } else null, Treffer.OpWeg(w)) }
            val begint = wegen.filter { it.naam.startsWith(naam) }.sortedWith(compareBy({ it.naam.length }, { it.naam })).take(8); if (begint.isNotEmpty()) return begint.map { Treffer.OpWeg(it) } }
        if (q.length < 2) return emptyList()
        val z = plat(q); val raak = plaatsen.indices.filter { plat(plaatsen[it]).startsWith(z) }.sortedBy { plaatsen[it].length }.take(5).toSet(); if (raak.isEmpty()) return emptyList()
        val per = HashMap<Pair<Int, Int>, MutableList<Int>>()      // per plaats en weg de middelste paal
        for ((n, w) in wegen.withIndex()) for (i in w.begin until w.begin + w.aantal) if (u(kant[i]) < 3 && u(pl[i]) in raak) per.getOrPut(u(pl[i]) to n) { ArrayList() }.add(i)
        return per.entries.sortedWith(compareBy({ plaatsen[it.key.first].length }, { it.key.second })).take(14).map { (k, v) -> Treffer.OpPlaats(plaatsen[k.first], paal(v[v.size / 2])) }
    }
    companion object {
        private val PATROON = Regex("""([a-z]{1,2})\s?(\d{1,4}[a-z]?)(?:[\s,]+(re|li)\b)?(?:[\s,]+(?:hmp?|paal)?\s*(\d{1,3})(?:[.,](\d))?)?(?:\s*(re|li)\b)?(?:\s*([a-z]))?""")
        private fun plat(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").replace("'s-", "").replace('-', ' ')
        fun meter(a: Double, b: Double, c: Double, d: Double) = hypot((a - c) * 111_250, (b - d) * 111_320 * cos(Math.toRadians(a)))
    }
}
