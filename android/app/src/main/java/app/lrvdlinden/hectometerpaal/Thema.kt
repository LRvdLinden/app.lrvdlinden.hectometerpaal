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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// De kleuren van de site: verkeersgroen, het rood en geel van de wegnummers en het grijs van asfalt.
val Groen = Color(0xFF00703C); val Rood = Color(0xFFC8102E); val Geel = Color(0xFFFFC400); val Blauw = Color(0xFF1B4F9C); val Asfalt = Color(0xFF2E3432); val Inkt = Color(0xFF17201C)
val Door = Color(0xFF3DBE76); val Druk = Color(0xFFFFB000); val File = Color(0xFFE0352B); val Grijs = Color(0xFF8B9492)
val Overpass = FontFamily(Font(R.font.overpass_regular), Font(R.font.overpass_semibold, FontWeight.SemiBold), Font(R.font.overpass_bold, FontWeight.Bold), Font(R.font.overpass_black, FontWeight.Black))

@Immutable class Kleuren(val donker: Boolean, val grond: Color, val vlak: Color, val tekst: Color, val zacht: Color, val lijn: Color, val accent: Color, val tint: Color)
private val Licht = Kleuren(false, Color(0xFFF1F3F0), Color.White, Inkt, Color(0xFF4F5B55), Color(0xFFD5DBD7), Groen, Color(0xFFD6E9DF))
private val Donker = Kleuren(true, Color(0xFF101512), Color(0xFF1C2420), Color(0xFFF2F5F3), Color(0xFFA9B5AE), Color(0xFF35403A), Color(0xFF4CC98A), Color(0xFF17382A))
val LocalKleuren = staticCompositionLocalOf { Licht }
val K: Kleuren @Composable get() = LocalKleuren.current

@Composable fun PaalvinderThema(weergave: String = "system", inhoud: @Composable () -> Unit) {
    val d = when (weergave) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }; val k = if (d) Donker else Licht
    val s = (if (d) darkColorScheme() else lightColorScheme()).copy(primary = k.accent, onPrimary = if (d) Inkt else Color.White, background = k.grond, onBackground = k.tekst, surface = k.vlak, onSurface = k.tekst, onSurfaceVariant = k.zacht, outline = k.lijn, surfaceVariant = k.lijn,
        surfaceTint = k.vlak, surfaceContainer = k.vlak, surfaceContainerLow = k.grond, surfaceContainerHigh = k.vlak, surfaceContainerHighest = k.lijn, secondaryContainer = k.tint, onSecondaryContainer = k.accent, primaryContainer = k.tint, onPrimaryContainer = k.accent)
    fun TextStyle.o() = copy(fontFamily = Overpass, letterSpacing = 0.sp)
    val t = Typography().run { Typography(displayLarge.o(), displayMedium.o(), displaySmall.o(), headlineLarge.o(), headlineMedium.o(), headlineSmall.o(), titleLarge.o(), titleMedium.o(), titleSmall.o(), bodyLarge.o(), bodyMedium.o(), bodySmall.o(), labelLarge.o(), labelMedium.o(), labelSmall.o()) }
    CompositionLocalProvider(LocalKleuren provides k) { MaterialTheme(s, typography = t) { CompositionLocalProvider(LocalTextStyle provides TextStyle(fontFamily = Overpass, fontSize = 17.sp, lineHeight = 23.sp, color = k.tekst), LocalContentColor provides k.tekst, content = inhoud) } }
}

@Composable fun Kop(t: String, m: Modifier = Modifier, maat: Int = 24, kleur: Color = K.tekst, midden: Boolean = false) = Text(t, m.semantics { heading() }, kleur, fontSize = maat.sp, lineHeight = (maat * 1.15f).sp, fontWeight = FontWeight.Black, textAlign = if (midden) TextAlign.Center else null)
@Composable fun Klein(t: String, m: Modifier = Modifier, kleur: Color = K.zacht, midden: Boolean = false) = Text(t, m, kleur, fontSize = 15.sp, lineHeight = 20.sp, textAlign = if (midden) TextAlign.Center else null)
@Composable fun Vlak(m: Modifier = Modifier, klik: (() -> Unit)? = null, inhoud: @Composable ColumnScope.() -> Unit) = Column(m.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(K.vlak).then(if (klik != null) Modifier.clickable(role = Role.Button, onClick = klik) else Modifier).padding(16.dp), Arrangement.spacedBy(10.dp), content = inhoud)
@Composable fun Knop(t: String, m: Modifier = Modifier, icoon: ImageVector? = null, vlak: Color = Groen, voor: Color = Color.White, aan: Boolean = true, klik: () -> Unit) =
    Row(m.heightIn(min = 54.dp).clip(RoundedCornerShape(14.dp)).background(if (aan) vlak else K.lijn).clickable(aan, role = Role.Button, onClick = klik).padding(12.dp, 10.dp), Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) {
        icoon?.let { Icon(it, null, Modifier.size(22.dp), if (aan) voor else K.zacht) }; Text(t, Modifier.padding(top = 3.dp), if (aan) voor else K.zacht, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center) }

/** Tekst die met het bord meeschaalt en niet met de lettergrootte van het toestel. */
@Composable private fun Vast(t: String, maat: Dp, kleur: Color, m: Modifier = Modifier, strak: Float = 0f) { val s = with(LocalDensity.current) { maat.toSp() }
    Text(t, m, kleur, fontSize = s, lineHeight = s, letterSpacing = s * strak, fontWeight = FontWeight.Black, maxLines = 1, softWrap = false, style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum")) }
@Composable fun Schild(weg: String, maat: Dp = 18.dp, m: Modifier = Modifier) { val (v, t) = if (weg.startsWith("A")) Rood to Color.White else if (weg.startsWith("N")) Geel to Inkt else Blauw to Color.White; val r = RoundedCornerShape(maat * .28f)
    Box(m.clip(r).background(v).border(maxOf(1.5.dp, maat * .08f), Color.White, r).padding(start = maat * .36f, end = maat * .36f, top = maat * .28f, bottom = maat * .06f)) { Vast(weg, maat, t) } }

/** Het hectometerbord, zoals het langs de weg staat. Schaalt met de breedte. */
@Composable fun Bord(b: BordTekst?, m: Modifier = Modifier, getal: String? = null) = BoxWithConstraints(m.aspectRatio(1.6f).clearAndSetSemantics { contentDescription = b?.voluit ?: "Nog geen paal" }) {
    val w = maxWidth; val t = getal ?: b?.km ?: "?"; val r = RoundedCornerShape(w * .075f)
    val meet = rememberTextMeasurer()
    Column(Modifier.fillMaxSize().clip(r).background(Groen).padding(w * .022f).border(w * .014f, Color.White, RoundedCornerShape(w * .054f)).padding(start = w * .045f, end = w * .045f, top = w * .035f)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(w * .04f), Alignment.CenterVertically) { if (b != null) Schild(b.weg, w * .115f); if (!b?.kant.isNullOrEmpty()) Vast(b!!.kant, w * .135f, Color.White, Modifier.padding(top = w * .03f)); Spacer(Modifier.weight(1f)); if (!b?.letter.isNullOrEmpty()) Vast(b!!.letter, w * .135f, Color.White, Modifier.padding(top = w * .03f)) }
    }
    Canvas(Modifier.fillMaxSize()) { val x = meet.measure(t, TextStyle(fontFamily = Overpass, fontWeight = FontWeight.Black, fontSize = (size.width * (if (t.length > 4) .3f else .35f)).toSp(), letterSpacing = (-size.width * .008f).toSp(), color = Color.White, fontFeatureSettings = "tnum"), softWrap = false, maxLines = 1)
        drawText(x, topLeft = Offset((size.width - x.size.width) / 2, size.height * (if (b == null) .72f else .855f) - x.firstBaseline)) }
}
@Composable fun SnelheidBord(v: Int, maat: Dp = 50.dp) = Box(Modifier.size(maat).clip(CircleShape).background(Color.White).border(maat * .12f, Rood, CircleShape).clearAndSetSemantics { contentDescription = "Maximaal $v kilometer per uur" }, Alignment.Center) { Vast("$v", maat * (if (v > 99) .36f else .44f), Inkt, Modifier.offset(y = maat * .05f)) }
/** Eén rijstrook van een matrixbord. */
@Composable fun Matrix(c: String, maat: Dp = 40.dp) { val n = c.dropWhile { !it.isDigit() }
    val uitleg = when (c.firstOrNull()) { 'r', 's' -> n; 'x' -> "rijstrook dicht"; 'p' -> if (c == "pl") "ga naar links" else "ga naar rechts"; 'o' -> "rijstrook open"; 'e' -> "einde beperkingen"; else -> "uit" }
    Box(Modifier.size(maat).clip(RoundedCornerShape(7.dp)).background(Color(0xFF0B0E0C)).clearAndSetSemantics { contentDescription = uitleg }, Alignment.Center) { when (c.firstOrNull()) {
        'r' -> { Box(Modifier.fillMaxSize().padding(maat * .07f).border(maat * .07f, File, CircleShape)); Vast(n, maat * .36f, Color.White, Modifier.offset(y = maat * .04f)) }
        's' -> Vast(n, maat * .42f, Color.White, Modifier.offset(y = maat * .04f))
        'x' -> Icon(Icons.Filled.Close, null, Modifier.size(maat * .8f), File); 'p' -> Icon(if (c == "pl") Icons.Filled.SouthWest else Icons.Filled.SouthEast, null, Modifier.size(maat * .65f), Color.White)
        'o' -> Icon(Icons.Filled.South, null, Modifier.size(maat * .65f), Door); 'e' -> Icon(Icons.Filled.Block, null, Modifier.size(maat * .65f), Color.White) } } }

/** De weg als lint: elke 100 meter een streepje met de drukte erboven. Jouw paal staat in het midden; de rijrichting loopt naar rechts. */
@Composable fun Lint(p: Paal, v: Verkeer?, palen: Palen, m: Modifier = Modifier) { val meet = rememberTextMeasurer()
    Canvas(m.fillMaxWidth().height(92.dp).clipToBounds().background(Asfalt).clearAndSetSemantics { }) { val stap = 62.dp.toPx(); val n = (size.width / stap / 2).toInt() + 2
        for (q in palen.rond(p, n)) { val x = size.width / 2 + (q.bord.hm - p.bord.hm) * stap * (if (p.bord.zijde == 2) -1 else 1); val heel = q.bord.hm % 10 == 0; val ik = q.id == p.id
            drawRect((v?.drukte(q) ?: Drukte.GEEN).kleur, Offset(x - stap / 2, 0f), Size(stap + 1, 9.dp.toPx())); val b = (if (heel) 4 else 3).dp.toPx(); drawRect(Color.White, Offset(x - b / 2, 15.dp.toPx()), Size(b, (if (heel) 20 else 12).dp.toPx()))
            val t = meet.measure(q.bord.km, TextStyle(fontFamily = Overpass, fontWeight = FontWeight.Black, fontSize = (if (ik) 19 else if (heel) 17 else 14).dp.toSp(), color = if (ik) Geel else Color.White)); drawText(t, topLeft = Offset(x - t.size.width / 2, 40.dp.toPx())) }
        var x = -14.dp.toPx(); while (x < size.width) { drawRect(Color.White, Offset(x, 78.dp.toPx()), Size(40.dp.toPx(), 5.dp.toPx())); x += 70.dp.toPx() } } }

fun icoon(soort: String) = when (soort) { "ongeval" -> Icons.Filled.Warning; "file" -> Icons.Filled.DirectionsCar; "dicht" -> Icons.Filled.DoNotDisturbOn; "brug" -> Icons.Filled.Waves; else -> Icons.Filled.Construction }
@Composable fun MeldingRij(m: Melding, afstand: Int? = null, metWeg: Boolean = true, mod: Modifier = Modifier) = Row(mod.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(12.dp)) {
    if (metWeg) Box(Modifier.width(58.dp)) { Schild(m.weg, 17.dp) } else Icon(icoon(m.soort), null, Modifier.size(26.dp), m.kleur)
    Column(Modifier.weight(1f), Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { Text(m.titel, Modifier.weight(1f, !metWeg), fontWeight = FontWeight.Bold); if (metWeg) Icon(icoon(m.soort), null, Modifier.size(18.dp), m.kleur); if (afstand != null) { Text(if (afstand == 0) "Hier" else "${BordTekst.km(afstand)} km", fontWeight = FontWeight.SemiBold, fontSize = 15.sp) } }
        Klein(listOf(m.plek, m.ri).filter { it.isNotEmpty() }.joinToString(". ") + "."); if (m.tekst.isNotEmpty()) Klein(m.tekst); m.tijd?.let { Klein(it) } }
}
@Composable fun InfoRij(n: String, w: String) = Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(16.dp)) { Text(n, Modifier.weight(.8f), K.zacht); Text(w, Modifier.weight(1f), textAlign = TextAlign.End) }
@Composable fun VerkeerKaart(p: Paal, v: Verkeer?, fout: Boolean) = Vlak { val d = v?.drukte(p) ?: Drukte.GEEN; val x = v?.meting(p.bord)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) { Box(Modifier.size(16.dp).clip(CircleShape).background(d.kleur))
        Column(Modifier.weight(1f)) { Text(if (v == null) (if (fout) "Geen verkeersinformatie" else "Verkeer laden") else d.tekst, fontWeight = FontWeight.Bold)
            Klein(if (x != null) "Gemiddeld ${x.snelheid} km/u" + if (x.aantal > 0) ", ${getal(x.aantal)} voertuigen per uur" else "" else if (v == null) (if (fout) "De paal werkt ook zonder internet." else "Even geduld") else "Hier liggen geen meetlussen.") }
        p.max()?.let { SnelheidBord(it) } }
    v?.matrix(p.bord)?.let { (km, s) -> HorizontalDivider(color = K.lijn); Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { s.take(6).forEach { Matrix(it) }; Klein("Boven de weg bij ${String.format(NL, "%.1f", km)}", Modifier.padding(start = 6.dp)) } } }
