package com.snaptext.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PersistableBundle
import android.os.SystemClock
import android.provider.Telephony
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat

/** Settings and helpers for "Auto-copy codes". */
object CodeCopier {
    private const val PREFS = "settings"
    private const val KEY = "auto_code"
    private const val CHANNEL = "codes"
    private const val NOTIF_ID = 6001
    const val CLEAR_AFTER_MS = 60_000L

    // The text must mention one of these, so phone numbers, prices, etc. are skipped
    private val keywords = Regex(
        "\\b(code|codes|verification|verify|otp|pin|passcode|one[- ]time|security|login|log in|sign[- ]in|2fa|authenticat\\w*)\\b",
        RegexOption.IGNORE_CASE
    )
    // Exactly 6 digits in a row, not part of a longer number like 555-123-4567
    private val sixDigits = Regex("(?<!\\d)(?<!\\d-)\\d{6}(?!\\d)(?!-\\d)")

    fun isEnabled(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun setEnabled(ctx: Context, on: Boolean) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply()

    fun hasSmsPermission(ctx: Context) =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECEIVE_SMS) ==
            PackageManager.PERMISSION_GRANTED

    fun findCode(message: String): String? {
        if (!keywords.containsMatchIn(message)) return null
        return sixDigits.find(message)?.value
    }

    fun copyCode(ctx: Context, code: String) {
        val clip = ClipData.newPlainText("Verification code", code)
        // Hide the code in Android's clipboard preview
        clip.description.extras = PersistableBundle().apply {
            if (Build.VERSION.SDK_INT >= 33) {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            } else {
                putBoolean("android.content.extra.IS_SENSITIVE", true)
            }
        }
        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
        scheduleClear(ctx)
        notifyCopied(ctx, code)
    }

    private fun scheduleClear(ctx: Context) {
        val pi = PendingIntent.getBroadcast(
            ctx, 0, Intent(ctx, ClearClipboardReceiver::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        ctx.getSystemService(AlarmManager::class.java).set(
            AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + CLEAR_AFTER_MS, pi
        )
    }

    private fun notifyCopied(ctx: Context, code: String) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL, ctx.getString(R.string.codes_channel),
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        // On the lock screen, only "Code copied" shows, not the code itself
        val publicVersion = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(ctx.getString(R.string.code_copied_public))
            .build()
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_tile)
            .setContentTitle(ctx.getString(R.string.code_copied_fmt, code))
            .setContentText(ctx.getString(R.string.code_copied_detail))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(CLEAR_AFTER_MS)
            .build()
        nm.notify(NOTIF_ID, n)
    }
}

/** Gets incoming texts (only does anything when Auto-copy codes is on). */
class SmsCodeReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        if (!CodeCopier.isEnabled(ctx)) return
        val body = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            ?.joinToString("") { it.messageBody ?: "" } ?: return
        CodeCopier.findCode(body)?.let { CodeCopier.copyCode(ctx, it) }
    }
}

/** Clears the clipboard 1 minute after a code was copied. */
class ClearClipboardReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val cm = ctx.getSystemService(ClipboardManager::class.java)
        if (Build.VERSION.SDK_INT >= 28) {
            cm.clearPrimaryClip()
        } else {
            cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }
    }
}

/** Personal version: Auto-copy codes is available. */
object AutoCode {
    const val available = true

    fun hasPermission(ctx: Context) = CodeCopier.hasSmsPermission(ctx)

    fun isOn(ctx: Context) = CodeCopier.isEnabled(ctx) && CodeCopier.hasSmsPermission(ctx)

    fun setEnabled(ctx: Context, on: Boolean) = CodeCopier.setEnabled(ctx, on)

    fun permissionsToRequest(): Array<String> {
        val perms = mutableListOf(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 33) perms.add(Manifest.permission.POST_NOTIFICATIONS)
        return perms.toTypedArray()
    }
}
