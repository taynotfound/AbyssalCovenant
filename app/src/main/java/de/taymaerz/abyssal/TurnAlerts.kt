package de.taymaerz.abyssal

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import de.taymaerz.abyssal.core.tr

/**
 * „Du bist am Zug“: eine Android-Benachrichtigung, solange die App im Hintergrund läuft, und auf
 * Wunsch ein ntfy-Thema für echte Push-Nachrichten, auch wenn die App ganz zu ist.
 */
object TurnAlerts {
    private const val CHANNEL = "turns"
    private const val ID = 4711

    /** Wird von [MainActivity] gesetzt: Ist die App gerade sichtbar? */
    @Volatile var foreground = true

    fun requestPermission(a: Activity) {
        if (Build.VERSION.SDK_INT >= 33 && a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            a.requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
        }
    }

    /** Zeigt eine Benachrichtigung, aber nur, wenn die App gerade nicht vorne ist. */
    fun yourTurn(ctx: Context, room: String, text: String) {
        if (foreground) return
        if (Build.VERSION.SDK_INT >= 33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, tr("Krieg der Dörfer", "War of Villages"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(ctx, 0,
            Intent(Intent.ACTION_VIEW, Uri.parse("herzstein://room/$room"), ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = android.app.Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(tr("Du bist am Zug", "Your turn"))
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(ID, n)
    }

    fun clear(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(ID)
    }

    private val TOPIC = Regex("herzstein-[0-9a-f]{32}")

    /** Adresse und Thema kommen vom Raumserver: nur Web-Adressen mit Host und Themen in seinem Format öffnen. */
    internal fun validTopic(ntfyBase: String, topic: String): Boolean {
        val uri = Uri.parse(ntfyBase)
        return uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank() && TOPIC.matches(topic)
    }

    /** Öffnet das eigene ntfy-Thema in der ntfy-App (oder im Browser, wenn sie fehlt). */
    fun subscribe(ctx: Context, ntfyBase: String, topic: String) {
        if (!validTopic(ntfyBase, topic)) return
        val host = Uri.parse(ntfyBase).host ?: return
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("ntfy://$host/$topic"))
        try {
            ctx.startActivity(app)
        } catch (_: Exception) {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("${ntfyBase.trimEnd('/')}/$topic"))) }
        }
    }

    /** Teilt den Raumcode samt Link über das Android-Teilen-Menü. */
    fun share(ctx: Context, code: String, title: String) {
        val text = tr(
            "Komm in meinen Krieg der Dörfer in Herzstein! Raumcode: $code\nherzstein://room/$code",
            "Join my War of Villages in Herzstein! Room code: $code\nherzstein://room/$code",
        )
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, title)
        runCatching { ctx.startActivity(Intent.createChooser(send, tr("Raumcode teilen", "Share room code")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}
