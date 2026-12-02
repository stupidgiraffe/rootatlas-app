package com.vythera.modex.work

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
import com.vythera.modex.MainActivity
import com.vythera.modex.R
import com.vythera.modex.data.model.UpdateRecord

/** Update notifications, and the channel they live on. */
object Notifier {

    private const val CHANNEL_UPDATES = "modex.updates"
    private const val NOTIFICATION_ID = 4201

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                context.getString(R.string.notif_channel_updates_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notif_channel_updates_desc)
                setShowBadge(true)
            },
        )
    }

    /**
     * Posts a single summary notification for everything found.
     *
     * One notification rather than one per module: a monthly check that turns up
     * fifteen updates should not produce fifteen notifications, and the list is
     * more useful expanded into one InboxStyle block anyway.
     */
    fun notifyUpdates(context: Context, records: List<UpdateRecord>) {
        if (records.isEmpty() || !canPost(context)) return
        ensureChannels(context)

        val title = if (records.size == 1) {
            "${records[0].name} has an update"
        } else {
            "${records.size} modules have updates"
        }

        val style = NotificationCompat.InboxStyle().also { inbox ->
            records.take(MAX_LINES).forEach { record ->
                inbox.addLine("${record.name} → ${record.availableVersion}")
            }
            if (records.size > MAX_LINES) {
                inbox.setSummaryText("and ${records.size - MAX_LINES} more")
            }
        }

        // Deep link straight to the module when there is only one; otherwise
        // land on the Updates tab.
        val deepLink = if (records.size == 1) {
            "rootatlas://module/${Uri.encode(records[0].uid)}"
        } else {
            "rootatlas://module/updates"
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse(deepLink)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val pending = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_UPDATES)
            .setSmallIcon(R.drawable.ic_stat_modex)
            .setContentTitle(title)
            .setContentText(records.joinToString(", ") { it.name }.take(120))
            .setStyle(style)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        // Permission is re-checked inside the try because a user can revoke it
        // between the check above and the post.
        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }
    }

    private fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private const val MAX_LINES = 6
}
