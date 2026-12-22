package com.d4viddf.hyperbridge.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import androidx.annotation.RequiresPermission
import androidx.core.app.NotificationCompat
import com.d4viddf.hyperbridge.MainActivity
import com.d4viddf.hyperbridge.R
import com.d4viddf.hyperbridge.data.AppPreferences
import com.d4viddf.hyperbridge.data.widget.WidgetManager
import com.d4viddf.hyperbridge.models.HyperIslandData
import com.d4viddf.hyperbridge.models.WidgetConfig
import com.d4viddf.hyperbridge.models.WidgetRenderMode
import com.d4viddf.hyperbridge.service.translators.WidgetTranslator
import com.d4viddf.hyperbridge.service.widget.WidgetFrameDiffTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class WidgetOverlayService : Service() {

    companion object {
        const val TAG = "HyperWidgetService"
        const val WIDGET_CHANNEL_ID = "hyper_bridge_widget_channel"
        const val ACTION_TEST_WIDGET = "ACTION_TEST_WIDGET"
        const val ACTION_START_MONITORING = "ACTION_START_MONITORING"
        const val ACTION_KILL_ALL_WIDGETS = "ACTION_KILL_ALL_WIDGETS"
        const val ACTION_KILL_WIDGET = "ACTION_KILL_WIDGET"
    }

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private val widgetUpdateDebouncer = ConcurrentHashMap<Int, Long>()
    private val frameDiffTracker = WidgetFrameDiffTracker()

    private lateinit var preferences: AppPreferences
    private lateinit var widgetTranslator: WidgetTranslator
    private lateinit var notificationManager: NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Widget Overlay Service Created")

        preferences = AppPreferences(applicationContext)
        widgetTranslator = WidgetTranslator(applicationContext)
        notificationManager = getSystemService(NotificationManager::class.java)

        createWidgetChannel()
        WidgetManager.init(applicationContext)

        startMonitoringWidgets()
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TEST_WIDGET -> {
                val widgetId = intent.getIntExtra("WIDGET_ID", -1)
                if (widgetId != -1) {
                    // Manual test: Bypass throttler
                    serviceScope.launch(Dispatchers.Main) {
                        val config = preferences.getWidgetConfigFlow(widgetId).first()
                        processSingleWidget(widgetId, config, forceUpdate = true)
                    }
                }
            }
            ACTION_KILL_ALL_WIDGETS -> {
                // Instantly kill all active widgets
                frameDiffTracker.clear()
                serviceScope.launch(Dispatchers.IO) {
                    val savedIds = preferences.savedWidgetIdsFlow.first()
                    savedIds.forEach { id ->
                        notificationManager.cancel(9000 + id)
                        widgetUpdateDebouncer.remove(id)
                    }
                }
            }
            ACTION_KILL_WIDGET -> {
                // NEW: Instantly kill a specific widget
                val widgetId = intent.getIntExtra("WIDGET_ID", -1)
                if (widgetId != -1) {
                    notificationManager.cancel(9000 + widgetId)
                    widgetUpdateDebouncer.remove(widgetId) // Clean up memory
                    frameDiffTracker.remove(widgetId)
                }
            }
            ACTION_START_MONITORING -> {
                // Ensure service is sticky
            }
        }
        return START_STICKY
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun startMonitoringWidgets() {
        serviceScope.launch {
            WidgetManager.widgetUpdates.collect { updatedId ->
                // Check if we are tracking this widget
                val savedIds = preferences.savedWidgetIdsFlow.first()
                if (savedIds.contains(updatedId)) {
                    val config = preferences.getWidgetConfigFlow(updatedId).first()

                    // Check Throttling
                    if (shouldProcessWidgetUpdate(updatedId, config)) {
                        launch(Dispatchers.Main) {
                            processSingleWidget(updatedId, config, forceUpdate = false)
                        }
                    }
                }
            }
        }
    }

    /**
     * Prevents Snapshot widgets from flickering (updates every 1.5s max).
     * Interactive widgets are smoother (200ms).
     */
    private fun shouldProcessWidgetUpdate(widgetId: Int, config: WidgetConfig): Boolean {
        val now = System.currentTimeMillis()
        val lastTime = widgetUpdateDebouncer[widgetId] ?: 0L

        // Snapshot logic often triggers every second (e.g. music seekbar updates),
        // causing full bitmap redraws which flicker. We slow this down.
        val throttleTime = if (config.renderMode == WidgetRenderMode.SNAPSHOT) 1500L else 200L

        if (now - lastTime < throttleTime) {
            return false
        }
        widgetUpdateDebouncer[widgetId] = now
        return true
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private suspend fun processSingleWidget(widgetId: Int, config: WidgetConfig, forceUpdate: Boolean) {
        try {
            // Translate view to Island Data
            val data = widgetTranslator.translate(widgetId)
            val resourceSummary = buildBundleSummary(data.resources)
            val fingerprint = frameDiffTracker.computeFingerprint(data.jsonParam, resourceSummary)
            if (!frameDiffTracker.shouldDispatch(widgetId, fingerprint, forceUpdate)) {
                return
            }

            // Post to specific Widget Channel
            postWidgetNotification(9000 + widgetId, data)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to render widget $widgetId", e)
        }
    }

    private fun buildBundleSummary(bundle: Bundle?): String {
        if (bundle == null || bundle.isEmpty) return ""
        val keys = bundle.keySet().sorted()
        val sb = StringBuilder(keys.size * 24)
        for (key in keys) {
            sb.append(key).append('=')
            @Suppress("DEPRECATION")
            when (val value = bundle.get(key)) {
                null -> sb.append("null")
                is Bitmap -> {
                    sb.append("Bitmap(")
                        .append(value.width).append('x').append(value.height)
                        .append('@').append(value.generationId)
                        .append(',').append(value.config?.name ?: "null")
                        .append(',').append(value.byteCount)
                        .append(')')
                }
                is Icon -> {
                    sb.append("Icon(t:").append(value.type).append(',').append(value).append(')')
                }
                is Bundle -> sb.append('{').append(buildBundleSummary(value)).append('}')
                is String -> sb.append("Str(").append(value.length).append(':').append(value).append(')')
                is CharSequence -> sb.append("CS(").append(value.length).append(':').append(value).append(')')
                is Number, is Boolean -> sb.append(value.javaClass.simpleName).append('(').append(value).append(')')
                is ByteArray -> sb.append("ByteArray(").append(value.size).append(')')
                is IntArray -> sb.append("IntArray(").append(value.size).append(')')
                is Array<*> -> sb.append("Array(").append(value.size).append(')')
                is Collection<*> -> sb.append("Col(").append(value.size).append(')')
                else -> sb.append(value.javaClass.simpleName).append('(').append(value).append(')')
            }
            sb.append(';')
        }
        return sb.toString()
    }

    @RequiresPermission(Manifest.permission.POST_NOTIFICATIONS)
    private fun postWidgetNotification(notificationId: Int, data: HyperIslandData) {
        val builder = NotificationCompat.Builder(this, WIDGET_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Widget Overlay")
            .setPriority(NotificationCompat.PRIORITY_LOW) // Low priority = no sound/peek
            .addExtras(data.resources)

        // Click Intent -> Open App
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        builder.setContentIntent(pendingIntent)

        val notification = builder.build()
        // Pass JSON param for the Island UI
        notification.extras.putString("miui.focus.param", data.jsonParam)

        com.d4viddf.hyperbridge.util.ShizukuManager.notify(this, notificationId, notification)
    }

    private fun createWidgetChannel() {
        val channel = NotificationChannel(
            WIDGET_CHANNEL_ID,
            "Hyper Bridge Widgets", // Separate Name in System Settings
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Overlay notifications for Widgets"
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        super.onDestroy()
        frameDiffTracker.clear()
        serviceScope.cancel()
        Log.d(TAG, "Widget Overlay Service Destroyed")
    }
}