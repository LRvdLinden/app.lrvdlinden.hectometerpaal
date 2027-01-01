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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable fun MeerApps(klik: () -> Unit) {
    val d = K.donker; val accent = if (d) Color(0xFF8A9DFF) else Color(0xFF2747E8); val v = RoundedCornerShape(22.dp)
    Row(Modifier.fillMaxWidth().clip(v).background(if (d) Color(0xFF161B27) else Color.White).border(1.dp, if (d) Color(0xFF262D3D) else Color(0xFFDDE2EC), v).clickable(role = Role.Button, onClick = klik).padding(16.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        Canvas(Modifier.size(56.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF121726))) { scale(size.width / 512, androidx.compose.ui.geometry.Offset.Zero) {
            drawPath(Path().apply { moveTo(132f, 146f); lineTo(132f, 370f); lineTo(232f, 370f); moveTo(292f, 370f); lineTo(292f, 146f); lineTo(340f, 146f); arcTo(androidx.compose.ui.geometry.Rect(278f, 146f, 402f, 270f), -90f, 180f, false); lineTo(292f, 270f); moveTo(338f, 270f); lineTo(390f, 370f) }, Color.White, style = Stroke(46f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawCircle(Color(0xFF4C6BFF), 34f, androidx.compose.ui.geometry.Offset(404f, 126f)) } }
        Column(Modifier.weight(1f)) { Text("Meer apps van de ontwikkelaar", color = accent, fontWeight = FontWeight.Bold); Klein("Apps voor iPhone, iPad, Apple TV en Homey") }
        Text("Bekijk", Modifier.clip(CircleShape).background(accent).padding(14.dp, 7.dp), if (d) Color(0xFF0D1018) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}
