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

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.min

class PaalvinderApp : Application() {
    val palen by lazy { Palen(assets.open("palen.bin")) }
    val hier by lazy { Hier(this) }
    val staat by lazy { Staat(this) }
    override fun onCreate() { super.onCreate(); Seintje.kanalen(this); Thread { palen }.start() }
}
fun app(c: Context) = c.applicationContext as PaalvinderApp

/** Je plek en de paal waar je bij bent. Het zoeken gebeurt op het toestel, zonder Google-diensten; je plek gaat nergens heen. */
class Hier(private val a: PaalvinderApp) : LocationListener {
    enum class Stand { UIT, GEWEIGERD, UITGEZET, ZOEKT, WEG, LOS }
    var stand by mutableStateOf(Stand.UIT); private set
    var paal by mutableStateOf<Paal?>(null); private set
    var plek by mutableStateOf<Pair<Double, Double>?>(null); private set
    var nauwkeurig by mutableStateOf(0.0); private set
    var verder by mutableStateOf<Pair<Paal, Double>?>(null); private set
    var verkeer by mutableStateOf<Verkeer?>(null); private set
    var verkeerFout by mutableStateOf(false); private set
    private val m = a.getSystemService(LocationManager::class.java)
    private val kijkers = HashSet<String>(); private var koers: Double? = null; private var luistert = false; private var demo = false
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main); private var taak: Job? = null

    fun mag() = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any { ContextCompat.checkSelfPermission(a, it) == PackageManager.PERMISSION_GRANTED }
    /** Telefoon en auto kunnen tegelijk kijken; pas als niemand meer kijkt, gaat de gps uit. */
    @SuppressLint("MissingPermission") fun start(wie: String) {
        if (demo) return; kijkers.add(wie)
        if (!mag()) { stand = if (a.staat.gevraagd) Stand.GEWEIGERD else Stand.UIT; return }
        val fijn = ContextCompat.checkSelfPermission(a, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val bronnen = m.getProviders(true).filter { it != LocationManager.PASSIVE_PROVIDER && (fijn || it != LocationManager.GPS_PROVIDER) }
        if (bronnen.isEmpty()) { stand = Stand.UITGEZET; return }
        if (stand !in listOf(Stand.WEG, Stand.LOS)) stand = Stand.ZOEKT
        if (!luistert) { luistert = true; bronnen.forEach { runCatching { m.requestLocationUpdates(it, 1000L, 5f, this, Looper.getMainLooper()) } }
            bronnen.mapNotNull { runCatching { m.getLastKnownLocation(it) }.getOrNull() }.filter { System.currentTimeMillis() - it.time < 20_000 }.minByOrNull { it.accuracy }?.let(::onLocationChanged) }
        if (taak?.isActive != true) volg()
    }
    fun stop(wie: String) { kijkers.remove(wie); if (kijkers.isEmpty() && !demo) { if (luistert) m.removeUpdates(this); luistert = false; taak?.cancel(); gps = 0 } }
    private var gps = 0L
    override fun onLocationChanged(l: Location) {
        // een grove plek via het netwerk mag een verse gps-plek niet verdringen
        if (l.provider == LocationManager.GPS_PROVIDER) gps = System.currentTimeMillis() else if (System.currentTimeMillis() - gps < 15_000) return
        if (l.accuracy > 400) return
        zet(l.latitude, l.longitude, l.accuracy.toDouble(), if (l.hasBearing() && l.speed > 3) l.bearing.toDouble() else null)
    }
    override fun onProviderEnabled(p: String) { if (kijkers.isNotEmpty()) { if (luistert) m.removeUpdates(this); luistert = false; start(kijkers.first()) } }
    override fun onProviderDisabled(p: String) { if (kijkers.isNotEmpty() && m.getProviders(true).none { it != LocationManager.PASSIVE_PROVIDER }) { stand = Stand.UITGEZET } }
    @Deprecated("oud") override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) {}

    fun zet(la: Double, lo: Double, n: Double, k: Double?) {
        plek = la to lo; nauwkeurig = n; if (k != null) koers = k; val was = paal?.bord?.weg
        val b = a.palen.bij(la, lo, n, koers, paal?.bord)
        if (b != null) { if (paal != b.first) paal = b.first; stand = Stand.WEG; verder = null }
        else { koers = null; paal = null; stand = Stand.LOS; verder = a.palen.dichtbij(la, lo, 20_000.0).firstOrNull()?.let { a.palen.paal(it.first) to it.second } }
        if (was != paal?.bord?.weg) { verkeer = null; volg() }
    }
    /** Verkeer van de weg waar je rijdt, elke minuut. Alleen het wegnummer gaat naar de server. */
    private fun volg() { taak?.cancel(); val w = paal?.bord?.weg ?: return; if (kijkers.isEmpty()) return
        taak = scope.launch { while (isActive) { runCatching { Net.verkeer(w) }.onSuccess { if (isActive) { verkeer = it; verkeerFout = false } }.onFailure { if (isActive) { verkeerFout = true; if ((verkeer?.op ?: 0) < System.currentTimeMillis() - 600_000) verkeer = null } }; delay(60_000) } } }
    fun voorbeeld(b: BordTekst?, v: Verkeer?) { demo = true; paal = b?.let(a.palen::zoek); plek = paal?.let { it.lat to it.lon }; stand = if (b == null) Stand.LOS else Stand.WEG; verkeer = v; nauwkeurig = 5.0; if (b == null) verder = a.palen.zoek("N345", 120)!! to 640.0 }
}

/** Een weg of vast traject waarvan je meldingen wilt. Bit 0 van dagen is maandag; tijden in minuten na middernacht. */
data class Regel(val id: String = UUID.randomUUID().toString(), val traject: Boolean = false, val weg: String = "A1", val zijde: Int = 0, val van: Int = 0, val tot: Int = 0, val dagen: Int = 31, val start: Int = 420, val eind: Int = 540) {
    val titel get() = if (traject) "$weg ${BordTekst.km(min(van, tot))} tot ${BordTekst.km(max(van, tot))}" else weg
    fun onder(p: Palen): String { val ri = if (zijde == 0) "Beide richtingen" else p.weg(weg)?.richting?.let { "Richting ${it[if (zijde == 1) 1 else 0]}" } ?: if (zijde == 1) "Rechterrijbaan" else "Linkerrijbaan"; return if (traject) "$ri. $dagTekst, ${klok(start)} tot ${klok(eind)}" else ri }
    val dagTekst get() = when (dagen) { 127 -> "Elke dag"; 31 -> "Werkdagen"; 96 -> "Weekend"; 0 -> "Geen dagen"; else -> DAGEN.filterIndexed { i, _ -> dagen shr i and 1 == 1 }.joinToString(", ") }
    fun json(server: Boolean = false): JSONObject = JSONObject().put("soort", if (traject) "traject" else "weg").put("weg", weg).put("z", zijde).apply { if (traject) put("van", van).put("tot", tot).put("dagen", dagen).put("start", start).put("eind", eind); if (!server) put("id", id) }
    fun raakt(m: Melding) = weg == m.weg && (zijde == 0 || m.z == 0 || zijde == m.z) && (!traject || (max(m.hm, m.tot ?: m.hm) >= min(van, tot) && min(m.hm, m.tot ?: m.hm) <= max(van, tot)))
    companion object { val DAGEN = listOf("ma", "di", "wo", "do", "vr", "za", "zo"); fun klok(m: Int) = "%d.%02d uur".format(m / 60, m % 60)
        fun lees(j: JSONObject) = Regel(j.optString("id"), j.optString("soort") == "traject", j.getString("weg"), j.optInt("z"), j.optInt("van"), j.optInt("tot"), j.optInt("dagen", 31), j.optInt("start", 420), j.optInt("eind", 540)) }
}

class Staat(private val a: PaalvinderApp) {
    private val p = a.getSharedPreferences("paalvinder", Context.MODE_PRIVATE); private val t = a.getSharedPreferences("toestel", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main); private var wacht: Job? = null
    var tab by mutableIntStateOf(0); var open by mutableStateOf<Paal?>(null); var hulp by mutableStateOf(false); var toonRegels by mutableStateOf(false); var naar by mutableStateOf<Triple<Double, Double, Double>?>(null)
    var welkomKlaar by mutableStateOf(p.getBoolean("welkom", false)); private set
    var gevraagd by mutableStateOf(p.getBoolean("gevraagd", false)); private set
    var weergave by mutableStateOf(p.getString("weergave", "system")!!); private set
    var regels by mutableStateOf(JSONArray(p.getString("regels", "[]")).let { l -> List(l.length()) { Regel.lees(l.getJSONObject(it)) } }); private set
    var bewaard by mutableStateOf(JSONArray(p.getString("bewaard", "[]")).let { l -> List(l.length()) { i -> l.getJSONArray(i).let { BordTekst(it.getString(0), it.getInt(1), it.getInt(2), it.getString(3)) } } }); private set
    var soorten by mutableStateOf(p.getStringSet("soorten", setOf("ongeval", "file", "dicht", "brug"))!!.toSet()); private set
    var push by mutableStateOf(p.getBoolean("push", false)); private set
    var nieuws by mutableStateOf(p.getBoolean("nieuws", true)); private set
    var pushFout by mutableStateOf<String?>(null); private set
    var nieuweVersie by mutableStateOf(p.getString("nieuweVersie", null)?.takeIf { p.getInt("nieuweCode", 0) > BuildConfig.VERSION_CODE }); private set
    var meldingen by mutableStateOf<List<Melding>?>(null); private set
    var meldingenFout by mutableStateOf<String?>(null); private set
    private var meldingenOp = 0L

    fun klaarMetWelkom(k: Boolean) { welkomKlaar = k; p.edit().putBoolean("welkom", k).apply() }
    fun isGevraagd() { gevraagd = true; p.edit().putBoolean("gevraagd", true).apply() }
    fun zetWeergave(w: String) { weergave = w; p.edit().putString("weergave", w).apply() }
    fun volgt(w: String) = regels.any { !it.traject && it.weg == w }
    val vol get() = regels.size >= 12
    fun zetRegels(l: List<Regel>) { regels = l; p.edit().putString("regels", JSONArray(l.map { it.json() }).toString()).apply(); gewijzigd() }
    fun wissel(b: BordTekst) { bewaard = if (b in bewaard) bewaard - b else listOf(b) + bewaard; p.edit().putString("bewaard", JSONArray(bewaard.map { JSONArray(listOf(it.weg, it.zijde, it.hm, it.letter)) }).toString()).apply() }
    fun zetSoort(s: String, aan: Boolean) { soorten = if (aan) soorten + s else soorten - s; p.edit().putStringSet("soorten", soorten).apply(); gewijzigd() }
    fun zetNieuws(aan: Boolean) { nieuws = aan; p.edit().putBoolean("nieuws", aan).apply(); gewijzigd() }

    suspend fun laadMeldingen(nu: Boolean = false) { if (!nu && System.currentTimeMillis() - meldingenOp < 55_000) return
        runCatching { Net.meldingen() }.onSuccess { meldingen = it; meldingenOp = System.currentTimeMillis(); meldingenFout = null }.onFailure { if (it !is kotlinx.coroutines.CancellationException) meldingenFout = (it as? Fout)?.message ?: "Geen verbinding met internet." else throw it } }

    // ---- meldingen: de server kent alleen de gekozen wegen, geen naam en geen plek
    private fun toestel(): JSONObject { if (t.getString("id", null) == null) t.edit().putString("id", UUID.randomUUID().toString()).putString("geheim", (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "")).apply(); return JSONObject().put("id", t.getString("id", "")).put("geheim", t.getString("geheim", "")) }
    fun zetPush(aan: Boolean) { push = aan; pushFout = null; p.edit().putBoolean("push", aan).apply(); if (aan) { t.edit().remove("weg").apply(); gewijzigd(); Werk.plan(a) } else { t.edit().putBoolean("weg", true).apply(); scope.launch { ruimOp() } } }
    /** Wist je wegen op de server. Lukt dat niet, dan blijft het nummer staan en probeert de app het later opnieuw. */
    suspend fun ruimOp() { if (push || !t.getBoolean("weg", false)) return; runCatching { Net.stuur("/api/app/weg", toestel()) }.onSuccess { if (!push) t.edit().clear().apply() } }
    private fun gewijzigd() { if (!push) return; wacht?.cancel(); wacht = scope.launch { delay(1000); meld() } }
    suspend fun meld() { if (!push) return
        runCatching { Net.stuur("/api/app/toestel", toestel().put("pf", "android").put("versie", BuildConfig.VERSION_NAME).put("build", BuildConfig.VERSION_CODE).put("os", "Android ${android.os.Build.VERSION.RELEASE}").put("regels", JSONArray(regels.map { it.json(true) })).put("soorten", JSONArray(soorten.toList())).put("nieuws", nieuws)) }
            .onSuccess { pushFout = null; t.edit().putBoolean("gemeld", true).apply() }.onFailure { pushFout = (it as? Fout)?.message ?: "Je wegen konden niet worden doorgegeven. We proberen het later opnieuw."; t.edit().putBoolean("gemeld", false).apply() } }
    suspend fun proef(): String { meld(); val r = runCatching { Net.stuur("/api/app/test", toestel()) }; if (r.isFailure) return (r.exceptionOrNull() as? Fout)?.message ?: "Geen verbinding met internet."; haalBerichten(); return "Verstuurd. Hij staat bij je meldingen." }
    suspend fun haalBerichten() { if (!push) return; if (!t.getBoolean("gemeld", false)) meld()
        val l = runCatching { Net.stuur("/api/app/berichten", toestel()).getJSONArray("lijst") }.getOrElse { if ((it as? Fout)?.message == "Toestel niet bekend") meld(); return }
        for (i in 0 until l.length()) l.getJSONObject(i).run { Seintje.toon(a, if (getString("titel").matches(Regex("^([A-Z]+\\d+:|\\d+ meldingen).*"))) "weg" else "nieuws", getInt("id"), getString("titel"), getString("tekst"), Uri.parse(getString("url"))) } }
    /** Eén keer per dag: actieve app tellen en kijken of er een nieuwe versie op de site staat. */
    suspend fun onderhoud() { ruimOp(); val nu = System.currentTimeMillis()
        if (nu - p.getLong("geteld", 0) > 86_400_000) { val w = p.getString("wie", null) ?: UUID.randomUUID().toString().also { p.edit().putString("wie", it).apply() }
            runCatching { Net.stuur("/api/app/actief", JSONObject().put("wie", w).put("pf", "android").put("versie", BuildConfig.VERSION_NAME).put("build", BuildConfig.VERSION_CODE).put("os", android.os.Build.VERSION.RELEASE)) }.onSuccess { p.edit().putLong("geteld", nu).apply() } }
        if (nu - p.getLong("gekeken", 0) > 6 * 3_600_000) runCatching { JSONObject(Net.haal("/download/android.json?t=${nu / 600_000}")) }.onSuccess { j -> val code = j.optInt("versionCode"); val naam = j.optString("versionName")
            p.edit().putLong("gekeken", nu).putInt("nieuweCode", code).putString("nieuweVersie", naam).apply(); nieuweVersie = naam.takeIf { code > BuildConfig.VERSION_CODE }
            if (code > BuildConfig.VERSION_CODE && p.getInt("gemeldeCode", 0) < code) { p.edit().putInt("gemeldeCode", code).apply(); Seintje.toon(a, "nieuws", -1, "Paalvinder $naam staat klaar", "Tik om de nieuwe versie te downloaden.", Uri.parse("$SITE/android/")) } } }

    /** paalvinder://paal/a1/86,5/re, paalvinder://meldingen of paalvinder://hulp. */
    fun link(u: Uri?) { if (u?.scheme != "paalvinder") return; val d = listOfNotNull(u.host?.takeIf { it != "paal" }) + u.pathSegments
        when (d.firstOrNull()?.lowercase()) { null, "open" -> {}; "nu" -> { tab = 0; open = null }; "meldingen" -> { tab = 2; open = null; hulp = false }; "hulp" -> { tab = 0; open = null; hulp = true }
            else -> { var h: Int? = null; var z = 0; var l = ""; d.drop(1).forEach { x -> when (val y = x.lowercase()) { "re" -> z = 1; "li" -> z = 2; else -> if (y.length == 1 && y[0].isLetter()) l = y else h = y.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 10).toInt() } } }
                h?.let { (a.palen.zoek(d[0], it, z, l) ?: a.palen.dichtst(d[0], it, z))?.let { q -> hulp = false; open = q } } } } }
    fun voorbeeld(l: List<Melding>?, r: List<Regel> = emptyList(), aan: Boolean = false) { meldingen = l; meldingenOp = Long.MAX_VALUE / 2; regels = r; push = aan; welkomKlaar = true }
}
