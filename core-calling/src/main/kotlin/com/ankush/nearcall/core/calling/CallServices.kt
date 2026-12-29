package com.ankush.nearcall.core.calling

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

object CallNotificationHelper {
    const val CHANNEL_ACTIVE_CALL = "nearcall_active_call"
    const val CHANNEL_INCOMING_CALL = "nearcall_incoming_call"
    const val NOTIF_ACTIVE_ID = 4101
    const val NOTIF_INCOMING_ID = 4102

    const val ACTION_INCOMING_CALL = "com.ankush.nearcall.ACTION_INCOMING_CALL"
    const val EXTRA_CALL_ID = "extra_call_id"
    const val EXTRA_CALLER_UID = "extra_caller_uid"
    const val EXTRA_CALLER_NAME = "extra_caller_name"

    fun ensureChannels(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (mgr.getNotificationChannel(CHANNEL_ACTIVE_CALL) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ACTIVE_CALL,
                    "Active Voice Calls",
                    NotificationManager.IMPORTANCE_LOW
                )
            )
        }
        if (mgr.getNotificationChannel(CHANNEL_INCOMING_CALL) == null) {
            mgr.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_INCOMING_CALL,
                    "Incoming Voice Calls",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Alerts for incoming NearCall internet voice calls"
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
            )
        }
    }

    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerUid: String,
        callerName: String
    ) {
        ensureChannels(context)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            action = ACTION_INCOMING_CALL
            putExtra(EXTRA_CALL_ID, callId)
            putExtra(EXTRA_CALLER_UID, callerUid)
            putExtra(EXTRA_CALLER_NAME, callerName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        val pending = launchIntent?.let {
            PendingIntent.getActivity(
                context,
                callId.hashCode(),
                it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val notif = NotificationCompat.Builder(context, CHANNEL_INCOMING_CALL)
            .setSmallIcon(android.R.drawable.sym_call_incoming)
            .setContentTitle("Incoming NearCall Voice Call")
            .setContentText("$callerName is calling over internet")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .apply {
                if (pending != null) {
                    setContentIntent(pending)
                    setFullScreenIntent(pending, true)
                }
            }
            .build()

        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.notify(NOTIF_INCOMING_ID, notif)
    }

    fun dismissIncomingCallNotification(context: Context) {
        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        mgr.cancel(NOTIF_INCOMING_ID)
    }
}

class CallForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        CallNotificationHelper.ensureChannels(this)
        val peerName = intent?.getStringExtra(CallNotificationHelper.EXTRA_CALLER_NAME) ?: "NearCall Voice Call"
        val notification = NotificationCompat.Builder(this, CallNotificationHelper.CHANNEL_ACTIVE_CALL)
            .setSmallIcon(android.R.drawable.stat_sys_phone_call)
            .setContentTitle("NearCall Active Voice Call")
            .setContentText("Connected with $peerName")
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                CallNotificationHelper.NOTIF_ACTIVE_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(CallNotificationHelper.NOTIF_ACTIVE_ID, notification)
        }
        return START_NOT_STICKY
    }

    companion object {
        fun start(context: Context, peerName: String) {
            val intent = Intent(context, CallForegroundService::class.java).apply {
                putExtra(CallNotificationHelper.EXTRA_CALLER_NAME, peerName)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CallForegroundService::class.java))
        }
    }
}

class NearCallMessagingService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data["type"] ?: return
        when (type) {
            "INCOMING_CALL" -> {
                val callId = message.data["callId"].orEmpty()
                val callerUid = message.data["callerUid"].orEmpty()
                val callerName = message.data["callerName"] ?: "NearCall Member"
                if (callId.isNotBlank() && callerUid.isNotBlank()) {
                    CallNotificationHelper.showIncomingCallNotification(
                        context = this,
                        callId = callId,
                        callerUid = callerUid,
                        callerName = callerName
                    )
                }
            }
            "CALL_CANCELLED" -> {
                CallNotificationHelper.dismissIncomingCallNotification(this)
            }
        }
    }
}
