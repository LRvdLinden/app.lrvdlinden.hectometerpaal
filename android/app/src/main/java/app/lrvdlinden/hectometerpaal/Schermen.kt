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
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.Year
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

private fun android.content.Context.ga(i: Intent) { runCatching { startActivity(i) } }
private fun android.content.Context.web(u: String) = ga(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
private fun android.content.Context.bel(n: String) = ga(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n")))
private fun android.content.Context.deel(p: Paal) = ga(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "Ik ben op de ${p.bord.voluit}, bij ${p.plaats}. $SITE/${p.bord.pad}"), null))

/** Vraagt locatie; na weigeren blijft de rest van de app gewoon werken. */
@Composable fun rememberLocatieVraag(s: Staat, h: Hier, klaar: () -> Unit = {}): () -> Unit { val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { s.isGevraagd(); h.start("app"); klaar() }; return { l.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)) } }
@Composable fun rememberPushVraag(s: Staat, klaar: () -> Unit = {}): () -> Unit { val c = LocalContext.current; val l = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { s.zetPush(Seintje.mag(c)); klaar() }
    return { if (Build.VERSION.SDK_INT >= 33 && !Seintje.mag(c)) l.launch(Manifest.permission.POST_NOTIFICATIONS) else { s.zetPush(true); klaar() } } }

@Composable fun Hoofd(s: Staat, h: Hier, palen: Palen, kaart: @Composable (Modifier) -> Unit = { KaartBeeld(s, h, palen, it) }) {
    val tabs = listOf(Triple("Nu", Icons.Filled.Signpost, 0), Triple("Kaart", Icons.Filled.Map, 1), Triple("Meldingen", Icons.Filled.Notifications, 2), Triple("Instellingen", Icons.Filled.Settings, 3))
    val tik = LocalHapticFeedback.current
    val schaal = androidx.compose.ui.platform.LocalDensity.current.fontScale; val label = (minOf(13f * minOf(schaal, 1.1f), androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp * .036f) / schaal).sp   // vier namen naast elkaar, ook op een smal scherm met grote letters
    Box(Modifier.fillMaxSize().background(K.grond)) {
        if (!s.welkomKlaar) { Welkom(s, h, palen); return@Box }
        BackHandler(s.tab != 0) { s.tab = 0 }
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f)) { when (s.tab) { 0 -> NuScherm(s, h, palen); 1 -> KaartScherm(s, h, palen, kaart); 2 -> MeldingenScherm(s, palen); else -> InstellingenScherm(s, palen) } }
            NavigationBar(containerColor = K.vlak) { tabs.forEach { (n, i, t) -> NavigationBarItem(s.tab == t, { s.tab = t; tik.performHapticFeedback(HapticFeedbackType.TextHandleMove) }, { Icon(i, null) }, label = { Text(n, fontSize = label, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold) }) } }
        }
        if (s.toonRegels) { BackHandler { s.toonRegels = false }; MijnWegen(s, h, palen) }
        s.open?.let { p -> BackHandler { s.open = null }; PaalScherm(s, h, palen, p) }
        if (s.hulp) { BackHandler { s.hulp = false }; HulpScherm(s, h, palen) }
    }
}
@Composable fun Pagina(titel: String, terug: () -> Unit, acties: @Composable RowScope.() -> Unit = {}, inhoud: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxSize().background(K.grond).clickable(enabled = false) { }.systemBarsPadding()) {
    Row(Modifier.fillMaxWidth().padding(4.dp, 4.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(terug) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") }; Kop(titel, Modifier.weight(1f).padding(top = 4.dp), 21); acties() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 24.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) { Column(Modifier.widthIn(max = 620.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally, inhoud) } }

@Composable fun NuScherm(s: Staat, h: Hier, palen: Palen) { val c = LocalContext.current; val vraag = rememberLocatieVraag(s, h); val p = h.paal
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.fillMaxWidth().background(K.tint).statusBarsPadding().padding(start = 28.dp, end = 28.dp, top = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Bord(p?.bord, Modifier.widthIn(max = minOf(400, androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 6 / 10).dp).fillMaxWidth().then(if (p != null) Modifier.clip(RoundedCornerShape(26.dp)).clickable(onClickLabel = "Meer over deze paal") { s.open = p } else Modifier))
            Row(horizontalArrangement = Arrangement.spacedBy(minOf(160, androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp / 4).dp)) { repeat(2) { Box(Modifier.size(12.dp, 42.dp).background(if (K.donker) Color(0xFF6D7972) else Color(0xFFA7B1AB))) } } }
        if (p != null) Lint(p, h.verkeer, palen) else Box(Modifier.fillMaxWidth().height(26.dp).background(Asfalt))
        Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            if (p != null) {
                Column(Modifier.padding(vertical = 4.dp).semantics(mergeDescendants = true) { }, horizontalAlignment = Alignment.CenterHorizontally) { Kop(p.plaats, maat = 27, midden = true); palen.richting(p).let { if (it.isNotEmpty()) Text(it, color = K.zacht) } }
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f) { Knop("Deel mijn plek", Modifier.fillMaxWidth(), Icons.Filled.Share) { c.deel(p) }; Knop("Hulp", Modifier.fillMaxWidth(), Icons.Filled.Call, Rood) { s.hulp = true } }
                else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { Knop("Deel mijn plek", Modifier.weight(1f), Icons.Filled.Share) { c.deel(p) }; Knop("Hulp", Modifier.width(126.dp), Icons.Filled.Call, Rood) { s.hulp = true } }
                VerkeerKaart(p, h.verkeer, h.verkeerFout)
                val l = h.verkeer?.straks(p.bord)
                if (!l.isNullOrEmpty()) Vlak { Kop("Verderop op de ${p.bord.weg}", maat = 20); l.take(5).forEach { (m, a) -> HorizontalDivider(color = K.lijn); MeldingRij(m, a, false, Modifier.clickable { s.open = palen.zoek(m.bord) }) } }
                else if (l != null) Vlak { Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Filled.CheckCircle, null, tint = K.accent); Text("Geen hinder bekend op de komende 50 kilometer", color = K.accent, fontWeight = FontWeight.SemiBold) } }
                if (h.nauwkeurig > 60) Klein("Je plek is nu op ongeveer ${h.nauwkeurig.toInt()} meter nauwkeurig. Het bord kan er een paar palen naast zitten.")
            } else {
                @Composable fun uitleg(t: String, o: String) { Kop(t, maat = 24, midden = true); Text(o, color = K.zacht, textAlign = TextAlign.Center) }
                when (h.stand) {
                    Hier.Stand.GEWEIGERD -> { uitleg("Je locatie staat uit", "Zonder locatie weet Paalvinder niet bij welke paal je bent. Je kunt wel zoeken op de kaart."); Knop("Open instellingen", Modifier.fillMaxWidth()) { c.ga(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", c.packageName, null))) } }
                    Hier.Stand.UITGEZET -> { uitleg("Locatie staat uit op je telefoon", "Zet locatie aan om te zien bij welke paal je bent."); Knop("Locatie aanzetten", Modifier.fillMaxWidth()) { c.ga(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }
                    Hier.Stand.LOS -> { uitleg("Je bent niet bij een genummerde weg", "Zodra je op een A- of N-weg rijdt, springt het bord vanzelf op de juiste paal.")
                        h.verder?.let { (q, m) -> val groot = androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.25f; Vlak(klik = { s.open = q }) { if (groot) Bord(q.bord, Modifier.width(150.dp)); Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { if (!groot) Bord(q.bord, Modifier.width(110.dp)); Column(Modifier.weight(1f)) { Text("Dichtstbijzijnde paal", fontWeight = FontWeight.Bold); Klein("Op ${afstand(m)}, ${q.plaats}") }; Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = K.zacht) } } } }
                    Hier.Stand.UIT -> { uitleg("Waar ben je?", "Geef toestemming voor je locatie. Die blijft op je telefoon: alle palen zitten in de app."); Knop("Gebruik mijn locatie", Modifier.fillMaxWidth(), klik = vraag) }
                    else -> { uitleg("Je plek zoeken", "Buiten of bij een raam gaat dit sneller."); CircularProgressIndicator() }
                }
                Knop("Hulp bellen", Modifier.fillMaxWidth(), Icons.Filled.Call, Rood) { s.hulp = true }
            }
            s.nieuweVersie?.let { v -> Vlak(klik = { c.web("$SITE/android/") }) { Text("Paalvinder $v staat klaar", fontWeight = FontWeight.Bold); Klein("Tik om de nieuwe versie te downloaden.") } }
        } } }

/** Voor wie stilstaat met pech of bij een ongeval: groot, rustig en voor te lezen. */
@Composable fun HulpScherm(s: Staat, h: Hier, palen: Palen) { val c = LocalContext.current; DisposableEffect(Unit) { h.start("hulp"); onDispose { h.stop("hulp") } }; val p = h.paal
    Pagina("Hulp", { s.hulp = false }) {
        Bord(p?.bord, Modifier.widthIn(max = 330.dp).fillMaxWidth())
        Vlak { Klein("Zeg dit aan de telefoon"); Text(if (p != null) "Ik ben op de ${p.bord.voluit}" + palen.richting(p).let { if (it.isEmpty()) "" else ", " + it.replaceFirstChar(Char::lowercase) } + ". Dat is bij ${p.plaats}, gemeente ${p.gemeente}." else h.verder?.let { (q, m) -> "Ik ben niet bij een genummerde weg. De dichtstbijzijnde paal is ${q.bord.voluit}, op ${afstand(m)}." }
            ?: if (h.stand == Hier.Stand.ZOEKT) "Je plek wordt gezocht. Kijk ondertussen op het groene bordje langs de weg." else "Je locatie staat uit. Kijk op het groene bordje langs de weg: daarop staan de weg, Re of Li en het getal.", fontSize = 23.sp, lineHeight = 29.sp, fontWeight = FontWeight.Bold)
            h.plek?.let { (a, b) -> Klein("%.5f, %.5f".format(java.util.Locale.US, a, b)) } }
        Knop("Bel 112", Modifier.fillMaxWidth().heightIn(min = 64.dp), Icons.Filled.Call, Rood) { c.bel("112") }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Groen).clickable(role = Role.Button) { c.bel("08008002") }.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text("Rijkswaterstaat", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold); Klein("0800-8002, bij een onveilige situatie op de weg", kleur = Color.White, midden = true) }
        Vlak { Kop("Sta je met pech?", maat = 20); listOf(Icons.Filled.Warning to "Zet je alarmlichten aan en draai de voorwielen naar de vangrail.", Icons.AutoMirrored.Filled.DirectionsWalk to "Stap met iedereen rechts uit.", Icons.Filled.Shield to "Ga achter de vangrail staan, of zo ver mogelijk in de berm.").forEach { (i, t) -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icon(i, null, tint = K.accent); Text(t) } }; Klein("Advies van Rijkswaterstaat voor de snelweg.") }
    } }

@Composable fun PaalScherm(s: Staat, h: Hier, palen: Palen, p: Paal) { val c = LocalContext.current; var v by remember { mutableStateOf<Verkeer?>(null) }; var fout by remember { mutableStateOf(false) }; val tik = LocalHapticFeedback.current; val push = rememberPushVraag(s)
    LaunchedEffect(p.bord.weg) { v = h.verkeer?.takeIf { it.weg == p.bord.weg }; while (true) { runCatching { Net.verkeer(p.bord.weg) }.onSuccess { v = it; fout = false }.onFailure { if (v == null) fout = true }; delay(60_000) } }
    fun ga(q: Paal?) { if (q != null) { s.open = q; tik.performHapticFeedback(HapticFeedbackType.TextHandleMove) } }
    Pagina(p.bord.naam, { s.open = null }, { IconButton({ s.wissel(p.bord) }) { Icon(if (p.bord in s.bewaard) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, if (p.bord in s.bewaard) "Niet meer bewaren" else "Bewaren", tint = K.accent) } }) {
        Row(verticalAlignment = Alignment.CenterVertically) { val a = palen.buur(p, -1); val b = palen.buur(p, 1); IconButton({ ga(a) }, enabled = a != null) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Vorige paal", Modifier.size(40.dp)) }; Bord(p.bord, Modifier.weight(1f)); IconButton({ ga(b) }, enabled = b != null) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Volgende paal", Modifier.size(40.dp)) } }
        palen.overkant(p)?.let { o -> Keuze(listOf("Li, linkerrijbaan", "Re, rechterrijbaan"), if (p.bord.zijde == 2) 0 else 1) { if (it != (if (p.bord.zijde == 2) 0 else 1)) ga(o) } }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp)) { Knop("Deel", Modifier.weight(1f), Icons.Filled.Share) { c.ga(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${p.bord.voluit}, bij ${p.plaats}. $SITE/${p.bord.pad}"), null)) }
            Knop("Route", Modifier.weight(1f), Icons.Filled.Directions, K.tint, K.accent) { c.ga(Intent(Intent.ACTION_VIEW, Uri.parse("geo:${p.lat},${p.lon}?q=${p.lat},${p.lon}(${Uri.encode(p.bord.naam)})"))) } }
        VerkeerKaart(p, v, fout)
        val l = v?.meldingen?.filter { m -> p.bord.hm in min(m.hm, m.tot ?: m.hm) - 5..max(m.hm, m.tot ?: m.hm) + 5 && (m.z == 0 || m.z == p.bord.zijde || p.bord.zijde == 0) }.orEmpty()
        if (l.isNotEmpty()) Vlak { Kop("Bij deze paal", maat = 20); l.forEach { HorizontalDivider(color = K.lijn); MeldingRij(it, metWeg = false) } }
        Vlak { InfoRij("Plaats", p.plaats); palen.richting(p).let { if (it.isNotEmpty()) InfoRij("Rijrichting", it.replace("Rijrichting ", "").replace("Richting ", "Naar ")) }; InfoRij("Gemeente", p.gemeente); InfoRij("Wegbeheerder", p.beheerder)
            if (p.dag > 0) InfoRij("Maximumsnelheid", if (p.nacht > 0 && p.nacht != p.dag) "${p.dag} km/u, van 19 tot 6 uur ${p.nacht}" else "${p.dag} km/u"); InfoRij("Coördinaten", "%.5f, %.5f".format(java.util.Locale.US, p.lat, p.lon)); h.plek?.let { InfoRij("Afstand", afstand(Palen.meter(it.first, it.second, p.lat, p.lon))) } }
        Knop("Toon op de kaart", Modifier.fillMaxWidth(), Icons.Filled.Map, K.vlak, K.accent) { s.open = null; s.tab = 1; s.naar = Triple(p.lat, p.lon, 16.0) }
        val volgt = s.volgt(p.bord.weg); Knop(if (volgt) "Je volgt de ${p.bord.weg}" else "Meldingen van de ${p.bord.weg}", Modifier.fillMaxWidth(), if (volgt) Icons.Filled.NotificationsActive else Icons.Outlined.Notifications, K.vlak, K.accent, volgt || !s.vol) { if (volgt) s.zetRegels(s.regels.filterNot { !it.traject && it.weg == p.bord.weg }) else { s.zetRegels(s.regels + Regel(weg = p.bord.weg)); if (!s.push) push() } }
    } }
@Composable fun Keuze(l: List<String>, nr: Int, kies: (Int) -> Unit) = Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(K.lijn.copy(alpha = .6f)).padding(3.dp)) { l.forEachIndexed { i, t -> Box(Modifier.weight(1f).heightIn(min = 42.dp).clip(RoundedCornerShape(10.dp)).background(if (i == nr) K.vlak else Color.Transparent).clickable(role = Role.Tab) { kies(i) }.semantics { selected = i == nr }.padding(6.dp), Alignment.Center) { Text(t, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = if (i == nr) FontWeight.Bold else FontWeight.SemiBold, textAlign = TextAlign.Center) } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun MeldingenScherm(s: Staat, palen: Palen) { var alles by remember { mutableStateOf(s.regels.isEmpty()) }; var q by remember { mutableStateOf("") }; var bezig by remember { mutableStateOf(false) }; val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { while (true) { s.laadMeldingen(); delay(60_000) } }
    val z = q.trim().lowercase(); val l = s.meldingen?.let { m -> if (z.isNotEmpty()) m.filter { it.weg.lowercase().startsWith(z) || it.plaats.lowercase().contains(z) } else if (alles) m else m.filter { x -> s.regels.any { it.raakt(x) } } }
    PullToRefreshBox(bezig, { scope.launch { bezig = true; s.laadMeldingen(true); bezig = false } }, Modifier.fillMaxSize()) {
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Kop("Meldingen", Modifier.padding(vertical = 6.dp), 32) }
            item { Vlak(klik = { s.toonRegels = true }) { Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (s.push) Icons.Filled.NotificationsActive else Icons.Filled.NotificationsOff, null, Modifier.size(28.dp), if (s.push) K.accent else K.zacht)
                Column(Modifier.weight(1f)) { Text("Mijn wegen", fontWeight = FontWeight.Bold); Klein(if (s.regels.isEmpty()) "Kies wegen en krijg een melding bij een ongeval, file of afsluiting." else s.regels.joinToString(", ") { it.titel }); if (s.regels.isNotEmpty() && !s.push) Klein("Pushmeldingen staan uit", kleur = if (K.donker) Color(0xFFFF8A80) else File) }; Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = K.zacht) } } }
            item { Veld(q, { q = it }, "Weg of plaats", Modifier.fillMaxWidth(), Icons.Filled.Search) }
            if (z.isEmpty()) item { Keuze(listOf("Mijn wegen", "Heel Nederland"), if (alles) 1 else 0) { alles = it == 1 } }
            s.meldingenFout?.let { f -> item { Vlak { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(Icons.Filled.WifiOff, null, tint = K.zacht); Text(f) } } } }
            if (l == null && s.meldingenFout == null) item { Row(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(24.dp)); Text("Meldingen laden") } }
            if (l != null && l.isEmpty()) item { Column(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) { Icon(Icons.Filled.CheckCircle, null, Modifier.size(44.dp), K.accent); Kop(if (z.isEmpty()) "Niets aan de hand" else "Niets gevonden", maat = 21); Klein(if (z.isNotEmpty()) "Voor $q zijn er nu geen meldingen." else if (s.regels.isEmpty() && !alles) "Je volgt nog geen wegen." else "Op jouw wegen is nu geen hinder bekend.", midden = true); if (z.isEmpty() && s.regels.isEmpty()) Knop("Kies wegen") { s.toonRegels = true } } }
            items(l.orEmpty()) { m -> Vlak(klik = { s.open = palen.zoek(m.bord) }) { MeldingRij(m) } }
            if (l != null) item { Klein("Bron: NDW. Ververst elke minuut.") }
        } } }
@Composable fun Veld(t: String, zet: (String) -> Unit, hint: String, m: Modifier = Modifier, icoon: androidx.compose.ui.graphics.vector.ImageVector? = null, soort: KeyboardType = KeyboardType.Text, klaar: () -> Unit = {}) = OutlinedTextField(t, zet, m, singleLine = true, placeholder = { Text(hint, color = K.zacht) }, leadingIcon = icoon?.let { { Icon(it, null) } }, trailingIcon = if (t.isEmpty()) null else ({ IconButton({ zet("") }) { Icon(Icons.Filled.Close, "Wis") } }),
    keyboardOptions = KeyboardOptions(KeyboardCapitalization.Characters, false, soort, ImeAction.Search), keyboardActions = KeyboardActions { klaar() }, shape = RoundedCornerShape(14.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = K.vlak, focusedContainerColor = K.vlak, unfocusedBorderColor = K.lijn))

@Composable private fun Schakel(t: String, aan: Boolean, icoon: androidx.compose.ui.graphics.vector.ImageVector? = null, zet: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth().clickable(role = Role.Switch) { zet(!aan) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { icoon?.let { Icon(it, null, tint = K.accent) }; Text(t, Modifier.weight(1f)); Switch(aan, null) }
@Composable fun MijnWegen(s: Staat, h: Hier, palen: Palen) { val push = rememberPushVraag(s); val c = LocalContext.current; val scope = rememberCoroutineScope(); var kiest by remember { mutableStateOf(false) }; var traject by remember { mutableStateOf<Regel?>(null) }; var proef by remember { mutableStateOf<String?>(null) }
    fun erbij(r: Regel) { s.zetRegels(if (s.regels.any { it.id == r.id }) s.regels.map { if (it.id == r.id) r else it } else s.regels + r); if (!s.push) push() }
    Pagina("Mijn wegen", { s.toonRegels = false }) {
        Vlak { Schakel("Pushmeldingen", s.push) { if (it) push() else s.zetPush(false) }; if (s.push && !Seintje.mag(c)) Text("Meldingen zijn geblokkeerd. Tik om ze toe te staan.", Modifier.clickable { c.ga(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, c.packageName)) }, K.accent, fontWeight = FontWeight.Bold); s.pushFout?.let { Text(it, color = if (K.donker) Color(0xFFFF8A80) else File) }
            Klein("Onze server bewaart alleen de wegen hieronder, zonder naam en zonder je locatie. Zet je dit uit, dan wissen we ze.") }
        Vlak { Kop("Wegen en trajecten", maat = 20); s.regels.forEach { r -> Row(Modifier.fillMaxWidth().then(if (r.traject) Modifier.clickable { traject = r } else Modifier), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.width(58.dp)) { Schild(r.weg, 16.dp) }; Column(Modifier.weight(1f)) { Text(if (r.traject) r.titel.removePrefix(r.weg + " ") else "Hele weg"); Klein(r.onder(palen)) }; IconButton({ s.zetRegels(s.regels - r) }) { Icon(Icons.Filled.Delete, "Verwijder ${r.titel}", tint = K.zacht) } }; HorizontalDivider(color = K.lijn) }
            if (s.vol) Klein("Je kunt 12 wegen en trajecten volgen.") else { Knop("Hele weg volgen", Modifier.fillMaxWidth(), Icons.Filled.Add, K.tint, K.accent) { kiest = true }; Knop("Vast traject toevoegen", Modifier.fillMaxWidth(), Icons.Filled.Route, K.tint, K.accent) { traject = Regel(traject = true, weg = h.paal?.bord?.weg ?: s.regels.firstOrNull()?.weg ?: "A1") } } }
        Vlak { Kop("Waarvoor", maat = 20); listOf("ongeval" to "Ongeval of pech", "file" to "File", "dicht" to "Weg of rijstrook dicht", "brug" to "Brug open", "werk" to "Werkzaamheden").forEach { (i, n) -> Schakel(n, i in s.soorten, icoon(i)) { s.zetSoort(i, it) } } }
        Vlak { Schakel("Nieuws over Paalvinder", s.nieuws) { s.zetNieuws(it) }; if (s.push) Knop("Stuur een testmelding", Modifier.fillMaxWidth(), vlak = K.tint, voor = K.accent) { scope.launch { proef = s.proef() } }; proef?.let { Klein(it) } }
        Klein("Op Android kijkt de app ongeveer elk kwartier, ook als hij dicht is. Vertrouw in het verkeer altijd op wat je ziet.")
    }
    if (kiest) WegKiezer(palen, { kiest = false }) { w -> kiest = false; if (!s.volgt(w)) erbij(Regel(weg = w)) }
    traject?.let { r -> TrajectBlad(r, palen, { traject = null }) { traject = null; erbij(it) } } }

@Composable fun WegKiezer(palen: Palen, dicht: () -> Unit, kies: (String) -> Unit) { var q by remember { mutableStateOf("") }; BackHandler(onBack = dicht)
    Column(Modifier.fillMaxSize().background(K.grond).systemBarsPadding().imePadding()) { Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) { IconButton(dicht) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Terug") }; Kop("Kies een weg", maat = 21) }; Veld(q, { q = it }, "A1 of N345", Modifier.fillMaxWidth().padding(horizontal = 16.dp), Icons.Filled.Search)
        LazyColumn(contentPadding = PaddingValues(16.dp)) { items(palen.wegen.filter { it.naam.startsWith(q.uppercase().replace(" ", "")) }) { w -> Row(Modifier.fillMaxWidth().clickable { kies(w.naam) }.padding(vertical = 12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.width(66.dp)) { Schild(w.naam, 16.dp) }; Text(w.uitleg) }; HorizontalDivider(color = K.lijn) } } } }

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TrajectBlad(begin: Regel, palen: Palen, dicht: () -> Unit, klaar: (Regel) -> Unit) { var r by remember { mutableStateOf(begin) }; var van by remember { mutableStateOf(if (begin.tot > 0) BordTekst.km(begin.van) else "") }; var tot by remember { mutableStateOf(if (begin.tot > 0) BordTekst.km(begin.tot) else "") }; var kiest by remember { mutableStateOf(false) }; var klok by remember { mutableStateOf(0) }; BackHandler(onBack = dicht)
    fun hm(t: String) = t.replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it < 1000 }?.let { Math.round(it * 10).toInt() }
    val a = hm(van); val b = hm(tot); val goed = a != null && b != null && a != b && r.dagen > 0 && r.start != r.eind; val ri = palen.weg(r.weg)?.richting
    Pagina("Vast traject", dicht) {
        Vlak { Row(Modifier.fillMaxWidth().clickable { kiest = true }, verticalAlignment = Alignment.CenterVertically) { Text("Weg", Modifier.weight(1f)); Schild(r.weg, 18.dp) }; Keuze(listOf("Beide", ri?.let { "Naar ${it[1]}" } ?: "Re, oplopend", ri?.let { "Naar ${it[0]}" } ?: "Li, aflopend"), r.zijde) { r = r.copy(zijde = it) } }
        Vlak { Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Column(Modifier.weight(1f)) { Klein("Van paal"); Veld(van, { van = it }, "78,0", soort = KeyboardType.Decimal) }; Column(Modifier.weight(1f)) { Klein("Tot paal"); Veld(tot, { tot = it }, "86,5", soort = KeyboardType.Decimal) } }
            Klein(if (a != null && b != null) "Van ${palen.dichtst(r.weg, a, max(r.zijde, 1))?.plaats} naar ${palen.dichtst(r.weg, b, max(r.zijde, 1))?.plaats}." else "Je vindt de nummers op de kaart of op de bordjes langs de weg.") }
        Vlak { Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Regel.DAGEN.forEachIndexed { i, d -> val aan = r.dagen shr i and 1 == 1; Box(Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(9.dp)).background(if (aan) Groen else K.lijn.copy(alpha = .6f)).clickable(role = Role.Checkbox) { r = r.copy(dagen = r.dagen xor (1 shl i)) }.semantics { selected = aan }, Alignment.Center) { Text(d, color = if (aan) Color.White else K.tekst, fontWeight = FontWeight.Bold, fontSize = 15.sp) } } }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Knop("Vanaf ${Regel.klok(r.start)}", Modifier.weight(1f), vlak = K.tint, voor = K.accent) { klok = 1 }; Knop("Tot ${Regel.klok(r.eind)}", Modifier.weight(1f), vlak = K.tint, voor = K.accent) { klok = 2 } } }
        Knop("Bewaar", Modifier.fillMaxWidth(), aan = goed) { klaar(r.copy(van = a!!, tot = b!!)) }
    }
    if (kiest) WegKiezer(palen, { kiest = false }) { r = r.copy(weg = it); kiest = false }
    if (klok > 0) { val m = if (klok == 1) r.start else r.eind; val t = rememberTimePickerState(m / 60 % 24, m % 60, true); AlertDialog({ klok = 0 }, { TextButton({ val n = t.hour * 60 + t.minute; r = if (klok == 1) r.copy(start = n) else r.copy(eind = n); klok = 0 }) { Text("Klaar") } }, dismissButton = { TextButton({ klok = 0 }) { Text("Annuleer") } }, text = { TimeInput(t) }) } }

@Composable fun InstellingenScherm(s: Staat, palen: Palen) { val c = LocalContext.current; var nieuw by remember { mutableStateOf(false) }
    @Composable fun rij(t: String, i: androidx.compose.ui.graphics.vector.ImageVector, k: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = 44.dp).clickable(role = Role.Button, onClick = k), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) { Icon(i, null, tint = K.accent); Text(t, Modifier.weight(1f)); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = K.zacht) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().padding(16.dp), Arrangement.spacedBy(14.dp)) { Kop("Instellingen", Modifier.padding(vertical = 6.dp), 32)
        Vlak { rij("Mijn wegen en meldingen", Icons.Outlined.Notifications) { s.toonRegels = true }; rij("Hulp bij pech", Icons.Outlined.Call) { s.hulp = true } }
        if (s.bewaard.isNotEmpty()) Vlak { Kop("Bewaarde palen", maat = 20); s.bewaard.forEach { b -> Row(Modifier.fillMaxWidth().clickable { s.open = palen.zoek(b) }, Arrangement.spacedBy(12.dp), Alignment.CenterVertically) { Box(Modifier.width(58.dp)) { Schild(b.weg, 15.dp) }; Text(b.los, Modifier.weight(1f)); IconButton({ s.wissel(b) }) { Icon(Icons.Filled.Delete, "Verwijder ${b.naam}", tint = K.zacht) } } } }
        Vlak { Kop("Weergave", maat = 20); val w = listOf("system", "light", "dark"); Keuze(listOf("Automatisch", "Licht", "Donker"), w.indexOf(s.weergave)) { s.zetWeergave(w[it]) } }
        Vlak { rij("Privacyverklaring", Icons.Outlined.Lock) { c.web("$SITE/privacy") }; rij("Support en contact", Icons.Outlined.ChatBubbleOutline) { c.web("https://lrvdlinden.app/contact") }; rij("Wat is nieuw", Icons.Outlined.NewReleases) { nieuw = true }; rij("Hectometerpaal op het web", Icons.Outlined.Language) { c.web(SITE) }; rij("Toon het welkomstscherm", Icons.Outlined.WavingHand) { s.klaarMetWelkom(false) } }
        Klein("Palen en snelheden: Rijkswaterstaat, stand van ${LocalDate.parse(palen.datum).format(DateTimeFormatter.ofPattern("d MMMM yyyy", NL))}. Verkeer: NDW. Kaart: PDOK, Kadaster. Aan de gegevens kun je geen rechten ontlenen.")
        Kop("Ontdekken", maat = 20); MeerApps { c.web("https://lrvdlinden.app") }
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) { Box(Modifier.size(64.dp).clip(RoundedCornerShape(15.dp)).background(Groen), Alignment.Center) { Image(painterResource(R.drawable.ic_voor), null, Modifier.requiredSize(104.dp)) }; Spacer(Modifier.height(6.dp)); Klein("Versie: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"); Klein("© ${Year.now().value} Paalvinder") }
    }
    if (nieuw) AlertDialog({ nieuw = false }, { TextButton({ nieuw = false }) { Text("Klaar") } }, title = { Kop("Wat is nieuw") }, text = { Text("Een duidelijker app-icoon en een welkomstscherm dat vraagt of je meldingen wilt.\n\nZie meteen bij welke hectometerpaal je bent, ook zonder bereik. Met verkeersdrukte, matrixborden en hinder op je weg, meldingen voor je wegen en je vaste traject, en Android Auto.") }) }
