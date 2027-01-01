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

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** Vier schermen uitleg, met de weg eronder. Zelfde opzet als op de iPhone. */
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable fun Welkom(s: Staat, h: Hier, palen: Palen, begin: Int = 0) { val p = rememberPagerState(begin) { 4 }; val scope = rememberCoroutineScope(); var wegen by remember { mutableStateOf(setOf<String>()) }
    fun naar(n: Int) { scope.launch { p.animateScrollToPage(n) } }
    val push = rememberPushVraag(s) { naar(3) }; val plek = rememberLocatieVraag(s, h) { s.klaarMetWelkom(true) }
    BackHandler(p.currentPage > 0) { naar(p.currentPage - 1) }
    Column(Modifier.fillMaxSize().background(K.grond).systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(p, Modifier.weight(1f)) { n -> BoxWithConstraints { Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(24.dp, 16.dp), Arrangement.spacedBy(26.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
            Box(Modifier.widthIn(max = 440.dp)) { when (n) { 0 -> Bord(BordTekst("A1", 1, 865), Modifier.widthIn(max = 310.dp)); 1 -> Verkeersbeeld(palen); 2 -> FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 4) { listOf("A1", "A2", "A4", "A6", "A7", "A12", "A15", "A16", "A27", "A28", "A50", "A58").forEach { w -> val aan = w in wegen
                Box(Modifier.weight(1f).height(62.dp).clip(RoundedCornerShape(14.dp)).background(if (aan) Groen else K.vlak).clickable(role = Role.Checkbox) { wegen = if (aan) wegen - w else wegen + w }.semantics { selected = aan; contentDescription = w }, Alignment.Center) { Schild(w, 19.dp) } } }
                else -> Column(Modifier.clearAndSetSemantics { }, Arrangement.spacedBy(12.dp)) { Vlak { Klein("Zeg dit aan de telefoon"); Text("Ik ben op de A1, rechterrijbaan, hectometerpaal 86,5, richting Duitsland.", fontSize = 21.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold) }; Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Knop("112", Modifier.weight(1f), Icons.Filled.Call, Rood) { }; Knop("Rijkswaterstaat", Modifier.weight(1.3f)) { } } } } }
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) { Kop(listOf("Weet altijd waar je staat", "Zie wat er verderop is", "Een seintje voor jouw wegen", "Hulp nodig? Lees het voor")[n], maat = 32, midden = true)
                Text(listOf("Langs elke A- en N-weg staat om de 100 meter een groen bordje. Paalvinder laat zien bij welk bordje je bent, ook zonder bereik.", "Files, ongevallen, matrixborden en dichte rijstroken op de weg waar je rijdt. Op je telefoon en in Android Auto.", "Kies de wegen die je vaak rijdt. Je kunt later ook een vast traject met dagen en tijden instellen.", "Bij pech of een ongeval staat klaar wat je tegen 112 of Rijkswaterstaat zegt. Je locatie blijft op je telefoon.")[n], color = K.zacht, textAlign = TextAlign.Center) }
        } } }
        Column(Modifier.fillMaxWidth().semantics { contentDescription = "Scherm ${p.currentPage + 1} van 4" }) { Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White)); Row(Modifier.fillMaxWidth().height(40.dp).background(Asfalt), Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally), Alignment.CenterVertically) { repeat(4) { i -> val ik = i == p.currentPage; Box(Modifier.size(if (ik) 54.dp else 34.dp, 6.dp).clip(RoundedCornerShape(2.dp)).background(if (ik) Geel else Color.White.copy(alpha = .75f))) } } }
        Column(Modifier.widthIn(max = 520.dp).padding(20.dp, 14.dp, 20.dp, 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { val n = p.currentPage; val kiest = n == 2 && wegen.isNotEmpty()
            Knop(if (kiest) "Zet meldingen aan" else if (n == 3) "Gebruik mijn locatie" else "Verder", Modifier.fillMaxWidth()) { if (kiest) { s.zetRegels(s.regels + wegen.filter { !s.volgt(it) }.take(12 - s.regels.size).map { Regel(weg = it) }); push() } else if (n == 3) plek() else naar(n + 1) }
            TextButton({ if (n == 3) s.klaarMetWelkom(true) else naar(3) }) { Text(if (n == 3) "Nu niet" else "Sla over", color = K.accent, fontWeight = FontWeight.Bold, fontSize = 16.sp) } }
    } }
@Composable private fun Verkeersbeeld(palen: Palen) { val p = remember { palen.zoek("A1", 865, 1)!! }; val v = remember { Verkeer("A1", mapOf("1" to (850..885).map { Verkeer.Meting(it, if (it < 867) 103 else if (it < 868) 68 else 30, 0) }), emptyMap(), emptyList()) }
    Column(Modifier.clearAndSetSemantics { }, Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) { Lint(p, v, palen, Modifier.clip(RoundedCornerShape(14.dp))); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Matrix("r70"); Matrix("r70"); Matrix("pl") }
        Vlak { MeldingRij(Melding("A1", 1, "", 883, null, .0, .0, "Apeldoorn", "Richting Duitsland", "Ongeval", "ongeval", "", null, null), 18, false) } } }
