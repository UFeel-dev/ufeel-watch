package com.ufeel.heartrate

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.IBinder
import android.os.PowerManager
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.BatchingMode
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.ExerciseConfig
import androidx.health.services.client.data.ExerciseLapSummary
import androidx.health.services.client.data.ExerciseType
import androidx.health.services.client.data.ExerciseUpdate
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

private const val TARGET = "255.255.255.255"
private const val PORT = 9999
const val PREFERENCES = "ufeel"
const val PAIRING_CODE = "pairing_code"

class HeartRateService : Service() {

    companion object {
        @Volatile
        var running = false
    }

    // Drops the updates that still arrive after onDestroy instead of throwing.
    private val io = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue(), ThreadPoolExecutor.DiscardPolicy()
    )
    private var socket: DatagramSocket? = null
    private var code = ""
    private lateinit var cm: ConnectivityManager
    private lateinit var wakeLock: PowerManager.WakeLock
    private val exercise by lazy { HealthServices.getClient(this).exerciseClient }

    private val wifi = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            io.execute {
                socket?.close()
                socket = runCatching { openSocket(network) }.getOrNull()
            }
        }

        override fun onLost(network: Network) {
            io.execute {
                socket?.close()
                socket = null
            }
        }
    }

    private val heartRate = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            val bpm = update.latestMetrics.getData(DataType.HEART_RATE_BPM)
                .lastOrNull()?.value?.toInt() ?: return
            send(bpm)
        }

        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) {}
        override fun onRegistered() {}
        override fun onRegistrationFailed(throwable: Throwable) {}
        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) {}
    }

    private fun openSocket(network: Network): DatagramSocket {
        val opened = DatagramSocket()
        try {
            network.bindSocket(opened)
        } catch (failure: IOException) {
            opened.close()
            throw failure
        }
        return opened
    }

    private fun send(bpm: Int) = io.execute {
        val s = socket ?: return@execute
        val bytes = (if (code.isEmpty()) "$bpm" else "$code:$bpm").toByteArray()
        runCatching {
            s.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(TARGET), PORT))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (running) return START_NOT_STICKY
        running = true
        code = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString(PAIRING_CODE, "").orEmpty()

        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(
                NotificationChannel("hr", "Heart rate", NotificationManager.IMPORTANCE_LOW)
            )
        startForeground(
            1,
            Notification.Builder(this, "hr")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle("Streaming heart rate")
                .build(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        )

        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ufeel:hr")
            .apply { acquire() }

        cm = getSystemService(ConnectivityManager::class.java)
        cm.requestNetwork(
            NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .removeCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build(),
            wifi
        )

        exercise.setUpdateCallback(heartRate)
        val capabilities = exercise.getCapabilitiesAsync()
        capabilities.addListener({
            val supported = runCatching { capabilities.get().supportedBatchingModeOverrides }
                .getOrDefault(emptySet())
            startExercise(supported intersect setOf(BatchingMode.HEART_RATE_5_SECONDS))
        }, mainExecutor)
        return START_NOT_STICKY
    }

    private fun startExercise(batching: Set<BatchingMode>) {
        if (!running) return
        exercise.startExerciseAsync(
            ExerciseConfig.builder(ExerciseType.WORKOUT)
                .setDataTypes(setOf(DataType.HEART_RATE_BPM))
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false)
                .setBatchingModeOverrides(batching)
                .build()
        )
    }

    override fun onDestroy() {
        if (running) {
            exercise.endExerciseAsync()
            exercise.clearUpdateCallbackAsync(heartRate)
            cm.unregisterNetworkCallback(wifi)
            io.execute { socket?.close(); socket = null }
            io.shutdown()
            wakeLock.release()
            running = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
