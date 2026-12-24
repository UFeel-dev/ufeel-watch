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
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.health.services.client.ExerciseClient
import androidx.health.services.client.ExerciseUpdateCallback
import androidx.health.services.client.HealthServices
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.BatchingMode
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DataTypeAvailability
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

open class HeartRateService : Service() {

    companion object {
        var running = false
            private set
        var problem: Int? = null
            private set
        var waiting: Int? = null
            private set
        var sent: Int? = null
            private set
        var onChange: (() -> Unit)? = null

        private fun report(running: Boolean, problem: Int? = null, waiting: Int? = null, sent: Int? = null) {
            this.running = running
            this.problem = problem
            this.waiting = waiting
            this.sent = sent
            onChange?.invoke()
        }
    }

    protected open val exercise: ExerciseClient by lazy { HealthServices.getClient(this).exerciseClient }
    protected open val target = TARGET
    protected open val port = PORT

    // Drops the updates that still arrive after onDestroy instead of throwing.
    private val io = ThreadPoolExecutor(
        1, 1, 0L, TimeUnit.MILLISECONDS, LinkedBlockingQueue(), ThreadPoolExecutor.DiscardPolicy()
    )
    private var socket: DatagramSocket? = null
    private var code = ""
    private lateinit var cm: ConnectivityManager
    private lateinit var wakeLock: PowerManager.WakeLock
    private var streaming = false
    private var exerciseStarted = false
    private var connected = false
    private var worn = true
    private var lastSent: Int? = null
    private var sendFailed = false

    private val wifi = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            io.execute {
                socket?.close()
                socket = runCatching { openSocket(network) }.getOrNull()
                val opened = socket != null
                update { connected = opened }
            }
        }

        override fun onLost(network: Network) {
            io.execute {
                socket?.close()
                socket = null
                update { connected = false }
            }
        }
    }

    private val heartRate = object : ExerciseUpdateCallback {
        override fun onExerciseUpdateReceived(update: ExerciseUpdate) {
            if (exerciseStarted && update.exerciseStateInfo.state.isEnded) {
                stop(R.string.interrupted)
                return
            }
            val bpm = update.latestMetrics.getData(DataType.HEART_RATE_BPM)
                .lastOrNull()?.value?.toInt() ?: return
            if (bpm > 0) send(bpm)
        }

        override fun onLapSummaryReceived(lapSummary: ExerciseLapSummary) {}
        override fun onRegistered() {}
        override fun onRegistrationFailed(throwable: Throwable) = stop(R.string.sensor_unavailable)
        override fun onAvailabilityChanged(dataType: DataType<*, *>, availability: Availability) = update {
            worn = availability != DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY
            if (availability != DataTypeAvailability.AVAILABLE) lastSent = null
        }
    }

    private fun update(change: () -> Unit) = mainExecutor.execute {
        if (!streaming) return@execute
        change()
        val waiting = when {
            !connected -> R.string.waiting_for_wifi
            !worn -> R.string.wear_the_watch
            sendFailed -> R.string.send_failed
            lastSent == null -> R.string.measuring
            else -> null
        }
        report(running = true, waiting = waiting, sent = lastSent.takeIf { waiting == null })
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
        val bytes = heartRatePacket(code, bpm)
        val result = runCatching {
            s.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(target), port))
        }
        update {
            sendFailed = result.isFailure
            lastSent = bpm
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (streaming) return START_NOT_STICKY
        streaming = true
        code = getSharedPreferences(PREFERENCES, MODE_PRIVATE).getString(PAIRING_CODE, "").orEmpty()

        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(
                NotificationChannel("hr", getString(R.string.channel), NotificationManager.IMPORTANCE_LOW)
            )
        startForeground(
            1,
            Notification.Builder(this, "hr")
                .setSmallIcon(android.R.drawable.ic_menu_info_details)
                .setContentTitle(getString(R.string.streaming))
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
            wifi,
            Handler(Looper.getMainLooper())
        )

        exercise.setUpdateCallback(heartRate)
        val capabilities = exercise.getCapabilitiesAsync()
        capabilities.addListener({
            val supported = runCatching { capabilities.get().supportedBatchingModeOverrides }
                .getOrDefault(emptySet())
            startExercise(supported intersect setOf(BatchingMode.HEART_RATE_5_SECONDS))
        }, mainExecutor)
        report(running = true, waiting = R.string.waiting_for_wifi)
        return START_NOT_STICKY
    }

    private fun startExercise(batching: Set<BatchingMode>) {
        if (!streaming) return
        val start = exercise.startExerciseAsync(
            ExerciseConfig.builder(ExerciseType.WORKOUT)
                .setDataTypes(setOf(DataType.HEART_RATE_BPM))
                .setIsAutoPauseAndResumeEnabled(false)
                .setIsGpsEnabled(false)
                .setBatchingModeOverrides(batching)
                .build()
        )
        start.addListener({
            runCatching { start.get() }
                .onSuccess { exerciseStarted = true }
                .onFailure { stop(R.string.sensor_unavailable) }
        }, mainExecutor)
    }

    private fun stop(reason: Int) {
        if (!streaming) return
        tearDown(reason)
        stopSelf()
    }

    override fun onDestroy() {
        tearDown()
        super.onDestroy()
    }

    private fun tearDown(reason: Int? = null) {
        if (!streaming) return
        streaming = false
        exercise.endExerciseAsync()
        exercise.clearUpdateCallbackAsync(heartRate)
        cm.unregisterNetworkCallback(wifi)
        io.execute { socket?.close(); socket = null }
        io.shutdown()
        wakeLock.release()
        report(running = false, reason)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
