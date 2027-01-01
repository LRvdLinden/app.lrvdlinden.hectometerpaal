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
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

object Seintje {
    fun kanalen(c: Context) = c.getSystemService(NotificationManager::class.java).createNotificationChannels(listOf(NotificationChannel("weg", "Mijn wegen", NotificationManager.IMPORTANCE_HIGH), NotificationChannel("nieuws", "Nieuws en nieuwe versies", NotificationManager.IMPORTANCE_DEFAULT)))
    fun mag(c: Context) = NotificationManagerCompat.from(c).areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    @Suppress("MissingPermission") fun toon(c: Context, kanaal: String, id: Int, titel: String, tekst: String, uri: Uri) {
        if (!mag(c)) return
        val i = if (uri.scheme == "paalvinder") Intent(Intent.ACTION_VIEW, uri, c, MainActivity::class.java) else if (uri.scheme == "https") Intent(Intent.ACTION_VIEW, uri) else Intent(c, MainActivity::class.java)
        NotificationManagerCompat.from(c).notify(id, NotificationCompat.Builder(c, kanaal).setSmallIcon(R.drawable.ic_melding).setColor(0xFF00703C.toInt()).setContentTitle(titel).setContentText(tekst).setStyle(NotificationCompat.BigTextStyle().bigText(tekst))
            .setPriority(if (kanaal == "weg") NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT).setContentIntent(PendingIntent.getActivity(c, uri.toString().hashCode(), i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)).setAutoCancel(true).build())
    }
}

/** Android staat hooguit elk kwartier toe. Daardoor komt een melding hier later dan op de iPhone, maar wel zonder Google-diensten. */
class Werk(c: Context, p: WorkerParameters) : CoroutineWorker(c, p) {
    override suspend fun doWork(): Result { app(applicationContext).staat.run { haalBerichten(); onderhoud() }; return Result.success() }
    companion object { fun plan(c: Context) { runCatching { WorkManager.getInstance(c).enqueueUniquePeriodicWork("meldingen", ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<Werk>(15, TimeUnit.MINUTES).setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()) } } }
}
