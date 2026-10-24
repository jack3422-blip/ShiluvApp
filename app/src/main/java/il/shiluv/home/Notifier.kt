package il.shiluv.home

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Periodically asks the server what is due (maintenance, expiring warranties) and shows a notification once per item. */
object Notifier {
    private const val PREFS = "shiluv_notify"
    private const val CHANNEL = "shiluv_reminders"
    const val WORK = "shiluv-reminders"

    fun saveCookie(ctx: Context, cookie: String?) {
        if (cookie.isNullOrBlank()) return
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("cookie", cookie).apply()
    }

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<CheckWorker>(6, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** Immediate check (used by the "send test notification" button in settings). */
    fun checkNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<CheckWorker>()
            .setInputData(Data.Builder().putBoolean("force", true).build())
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(ctx).enqueue(req)
    }

    class CheckWorker(private val ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
        override fun doWork(): Result {
            val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val cookie = prefs.getString("cookie", null) ?: return Result.success()
            // no night-time buzzing: outside 08:00-21:00 we just wait for the next run
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            if (!inputData.getBoolean("force", false) && (hour < 8 || hour >= 21)) return Result.success()
            return try {
                val conn = URL(BuildConfig.START_URL + "api/v1/notifications/pending").openConnection() as HttpURLConnection
                conn.connectTimeout = 15000
                conn.readTimeout = 20000
                conn.setRequestProperty("Cookie", cookie)
                conn.setRequestProperty("Accept", "application/json")
                if (conn.responseCode != 200) return Result.success() // logged out / server asleep: try later
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val arr = JSONObject(body).getJSONArray("data")
                val seen = prefs.getStringSet("seen", emptySet())!!.toMutableSet()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val key = o.getString("key")
                    if (key in seen) continue
                    show(o.getString("title"), o.getString("body"), key.hashCode())
                    seen.add(key)
                }
                // keep the remembered list small
                val trimmed = if (seen.size > 300) seen.toList().takeLast(200).toSet() else seen
                prefs.edit().putStringSet("seen", trimmed).apply()
                Result.success()
            } catch (e: Exception) {
                Result.retry()
            }
        }

        private fun show(title: String, text: String, id: Int) {
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, "תזכורות לבית", NotificationManager.IMPORTANCE_DEFAULT))
            }
            val open = PendingIntent.getActivity(
                ctx, 0, Intent(ctx, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = NotificationCompat.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            NotificationManagerCompat.from(ctx).notify(id, n)
        }
    }
}
