package com.vknxworks.redctrl.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import com.vknxworks.redctrl.AppContainer
import com.vknxworks.redctrl.MainActivity
import com.vknxworks.redctrl.R
import com.vknxworks.redctrl.container
import com.vknxworks.redctrl.data.reddit.Html
import com.vknxworks.redctrl.data.reddit.Message
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Inbox notifications (new messages, comment and post replies, mentions) while the app is closed, like RedCtrl
 * for Linux's notifier: Reddit's API has no push for third-party apps, so Android's job scheduler wakes the app
 * every 15, 30, 60 or 180 minutes (only with a network, the battery not low), one request per check, nothing
 * stays running. Only while "Run in the background" and "Inbox notifications" are on and you're signed in.
 */
object InboxChecks {
    const val CHANNEL = "inbox"
    private const val JOB_ID = 6501
    const val ACTION_MARK_READ = "com.vknxworks.redctrl.MARK_READ"
    const val EXTRA_NAME = "name"
    const val EXTRA_OPEN = "open"

    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.channel_inbox), NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = context.getString(R.string.channel_inbox_sub)
        })
    }

    /** Notifications are on and there's an account to check. */
    fun wanted(c: AppContainer): Boolean {
        val s = c.settings.settings.value
        return s.runInBackground && s.notifyInbox && c.reddit.signedIn
    }

    /** Schedules or cancels the periodic check to match the settings. */
    fun apply(context: Context, c: AppContainer) {
        val js = context.getSystemService(JobScheduler::class.java) ?: return
        if (!wanted(c)) {
            js.cancel(JOB_ID)
            return
        }
        val minutes = c.settings.settings.value.checkMinutes.coerceAtLeast(15).toLong()
        val current = js.getPendingJob(JOB_ID)
        if (current != null && current.intervalMillis == minutes * 60_000) return
        val job = JobInfo.Builder(JOB_ID, ComponentName(context, InboxJob::class.java))
            .setPeriodic(minutes * 60_000, 5 * 60_000)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setRequiresBatteryNotLow(true)
            .setPersisted(true)
            .build()
        runCatching { js.schedule(job) }
    }

    /** Fetches unread inbox items and notifies the ones not notified before. */
    suspend fun check(context: Context, c: AppContainer, force: Boolean = false) {
        c.settings.loaded.first { it }
        if (!force && !wanted(c)) return
        if (!c.reddit.signedIn) return
        val items = runCatching { c.api.unread() }.getOrNull() ?: return
        c.unread.value = items.size
        notify(context, c, items)
    }

    private fun notify(context: Context, c: AppContainer, items: List<Message>) {
        val already = c.history.get().notified.toSet()
        val fresh = items.filter { it.name !in already }
        if (fresh.isEmpty()) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        val allowed = context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (allowed) {
            for (m in fresh.take(5)) {
                val who = "u/${m.author}"
                val title = when (m.kind) {
                    "username_mention" -> context.getString(R.string.notif_mentioned, who)
                    "post_reply" -> context.getString(R.string.notif_post_reply, who)
                    "comment_reply" -> context.getString(R.string.notif_comment_reply, who)
                    else -> context.getString(R.string.notif_message, who)
                }
                var body = (if (m.bodyHtml.isEmpty()) m.body else Html.plain(m.bodyHtml)).trim().take(240)
                if (!m.wasComment && m.subject.isNotEmpty()) body = "${m.subject}\n$body"
                val target = if (m.wasComment && m.context.isNotEmpty()) "https://www.reddit.com${m.context}" else "inbox"
                val open = PendingIntent.getActivity(
                    context, m.name.hashCode(),
                    Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).putExtra(EXTRA_OPEN, target).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val read = PendingIntent.getBroadcast(
                    context, m.name.hashCode(),
                    Intent(context, MarkReadReceiver::class.java).setAction(ACTION_MARK_READ).putExtra(EXTRA_NAME, m.name),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val n = Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_inbox)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(Notification.BigTextStyle().bigText(body))
                    .setCategory(Notification.CATEGORY_MESSAGE)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setWhen(m.created * 1000)
                    .setShowWhen(true)
                    .addAction(Notification.Action.Builder(null, context.getString(R.string.mark_read), read).build())
                    .build()
                nm.notify(tag(m.name), 0, n)
            }
            if (fresh.size > 5) {
                val more = fresh.size - 5
                val open = PendingIntent.getActivity(
                    context, 1,
                    Intent(context, MainActivity::class.java).setAction(Intent.ACTION_MAIN).putExtra(EXTRA_OPEN, "inbox").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                val n = Notification.Builder(context, CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_inbox)
                    .setContentTitle(context.getString(if (more == 1) R.string.notif_more_one else R.string.notif_more, more.toString()))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .build()
                nm.notify("inbox-more", 0, n)
            }
        }
        c.history.update { it.notifiedNow(fresh.map { m -> m.name }) }
    }

    private fun tag(name: String) = "inbox-$name"

    /** Takes back an item's notification (read in the app). */
    fun withdraw(context: Context, name: String) {
        context.getSystemService(NotificationManager::class.java)?.cancel(tag(name), 0)
    }
}

/** The periodic inbox check: one request, then done. */
class InboxJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val c = applicationContext.container
        c.appScope.launch {
            runCatching { InboxChecks.check(applicationContext, c) }
            jobFinished(params, false)
        }
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = true
}

/** "Mark as read" right on the notification. */
class MarkReadReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val name = intent.getStringExtra(InboxChecks.EXTRA_NAME) ?: return
        val c = context.container
        val done = goAsync()
        c.appScope.launch {
            runCatching { c.api.markRead(listOf(name), true) }
            withContext(Dispatchers.Main) { InboxChecks.withdraw(context, name) }
            c.refreshUnread(true)
            done.finish()
        }
    }
}
