package com.ufeel.heartrate

import android.app.NotificationManager
import android.content.Context
import android.net.ConnectivityManager
import android.os.Looper
import androidx.health.services.client.data.BatchingMode
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DataTypeAvailability
import androidx.health.services.client.data.ExerciseCapabilities
import androidx.health.services.client.data.ExerciseState
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.SettableFuture
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.SocketTimeoutException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowPowerManager

private val receiver = DatagramSocket(0, InetAddress.getLoopbackAddress())
private const val COMPUTER = "127.0.0.1"
private var targetAddress = COMPUTER
private var fake = FakeExercise()

class TestService : HeartRateService() {
    override val exercise get() = fake.client
    override val target get() = targetAddress
    override val port = receiver.localPort
}

@RunWith(RobolectricTestRunner::class)
class HeartRateServiceTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val controllers = mutableListOf<ServiceController<TestService>>()
    private val wifi get() = shadowOf(context.getSystemService(ConnectivityManager::class.java)).networkCallbacks

    @After
    fun stopServices() {
        controllers.forEach { it.destroy() }
        HeartRateService.onChange = null
        fake = FakeExercise()
        targetAddress = COMPUTER
        receiver.soTimeout = 1
        runCatching { while (true) receive() }
    }

    private fun start(code: String = "4821"): ServiceController<TestService> {
        context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE).edit().putString(PAIRING_CODE, code).commit()
        val controller = Robolectric.buildService(TestService::class.java).create().startCommand(0, 1)
        controllers += controller
        shadowOf(Looper.getMainLooper()).idle()
        return controller
    }

    private fun connect() = wifi.forEach { it.onAvailable(ShadowNetwork.newInstance(1)) }

    private fun receive(): String {
        val packet = DatagramPacket(ByteArray(64), 64)
        receiver.receive(packet)
        return String(packet.data, 0, packet.length)
    }

    private fun assertReceived(expected: String) {
        receiver.soTimeout = 5000
        assertEquals(expected, receive())
    }

    private fun assertNothingReceived() {
        receiver.soTimeout = 300
        assertThrows(SocketTimeoutException::class.java) { receive() }
    }

    @Test
    fun `the newest heart rate of an update is sent with the code`() {
        start()
        connect()

        fake.update(70.0, 71.0, 72.9)

        assertReceived("4821:72")
        assertNothingReceived()
    }

    @Test
    fun `an update without a heart rate sends nothing`() {
        start()
        connect()

        fake.update()

        assertNothingReceived()
    }

    @Test
    fun `sending resumes when the Wi-Fi comes back`() {
        start()
        fake.update(60.0)
        connect()
        fake.update(61.0)
        assertReceived("4821:61")

        wifi.forEach { it.onLost(ShadowNetwork.newInstance(1)) }
        fake.update(62.0)
        assertNothingReceived()

        connect()
        fake.update(63.0)
        assertReceived("4821:63")
    }

    @Test
    fun `updates every 5 seconds are asked only from watches that support them`() {
        fake = FakeExercise(setOf(BatchingMode.HEART_RATE_5_SECONDS))
        start()
        assertEquals(setOf(BatchingMode.HEART_RATE_5_SECONDS), fake.config!!.batchingModeOverrides)
        controllers.last().destroy()

        fake = FakeExercise()
        start()
        assertEquals(emptySet<BatchingMode>(), fake.config!!.batchingModeOverrides)
    }

    @Test
    fun `the exercise starts when the capabilities cannot be read`() {
        fake.capabilities = Futures.immediateFailedFuture(IllegalStateException())

        start()

        assertNotNull(fake.config)
        assertTrue(HeartRateService.running)
    }

    @Test
    fun `starting twice keeps one exercise`() {
        val controller = start()
        fake.config = null

        controller.startCommand(0, 2)
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(fake.config)
        assertEquals(1, wifi.size)
    }

    @Test
    fun `stopping releases the watch`() {
        val controller = start()
        val wakeLock = ShadowPowerManager.getLatestWakeLock()
        assertTrue(wakeLock.isHeld)
        assertEquals(1, shadowOf(context.getSystemService(NotificationManager::class.java)).notificationChannels.size)

        controller.destroy()

        assertFalse(wakeLock.isHeld)
        assertTrue(fake.ended)
        assertNull(fake.callback)
        assertTrue(wifi.isEmpty())
        assertFalse(HeartRateService.running)
        assertNull(HeartRateService.problem)
    }

    @Test
    fun `stopping before the capabilities arrive starts no exercise`() {
        val capabilities = SettableFuture.create<ExerciseCapabilities>()
        fake.capabilities = capabilities
        start().destroy()

        capabilities.setException(IllegalStateException())
        shadowOf(Looper.getMainLooper()).idle()

        assertNull(fake.config)
    }

    @Test
    fun `an exercise that cannot start stops the service and says why`() {
        fake.startResult = Futures.immediateFailedFuture(IllegalStateException())

        val controller = start()

        assertStoppedBecause(R.string.sensor_unavailable, controller)
    }

    @Test
    fun `a refused registration stops the service and says why`() {
        val controller = start()

        fake.callback!!.onRegistrationFailed(IllegalStateException())

        assertStoppedBecause(R.string.sensor_unavailable, controller)
    }

    @Test
    fun `a workout started by another app stops the service and says why`() {
        val controller = start()

        fake.update(state = ExerciseState.ENDED)

        assertStoppedBecause(R.string.interrupted, controller)
    }

    @Test
    fun `the end of an earlier exercise does not stop a service that is starting`() {
        fake.startResult = SettableFuture.create()
        start()

        fake.update(state = ExerciseState.ENDED)

        assertTrue(HeartRateService.running)
    }

    @Test
    fun `a new start clears the last problem`() {
        fake.startResult = Futures.immediateFailedFuture(IllegalStateException())
        start()
        fake = FakeExercise()

        start()

        assertTrue(HeartRateService.running)
        assertNull(HeartRateService.problem)
    }

    @Test
    fun `the state goes from the Wi-Fi to the measure to the heart rate sent`() {
        start()
        assertEquals(R.string.waiting_for_wifi, HeartRateService.waiting)

        connect()
        assertStateBecomes(R.string.measuring, null)

        fake.update(72.0)
        assertStateBecomes(null, 72)

        wifi.forEach { it.onLost(ShadowNetwork.newInstance(1)) }
        assertStateBecomes(R.string.waiting_for_wifi, null)
    }

    @Test
    fun `a watch that is not worn says so and sends no heart rate`() {
        start()
        connect()

        fake.callback!!.onAvailabilityChanged(DataType.HEART_RATE_BPM, DataTypeAvailability.UNAVAILABLE_DEVICE_OFF_BODY)
        fake.update(0.0)

        assertStateBecomes(R.string.wear_the_watch, null)
        assertNothingReceived()

        fake.callback!!.onAvailabilityChanged(DataType.HEART_RATE_BPM, DataTypeAvailability.ACQUIRING)
        assertStateBecomes(R.string.measuring, null)
    }

    @Test
    fun `a heart rate that cannot be sent is reported`() {
        targetAddress = "not an address"
        start()
        connect()

        fake.update(72.0)

        assertStateBecomes(R.string.send_failed, null)
    }

    private fun assertStateBecomes(waiting: Int?, sent: Int?) {
        val end = System.nanoTime() + 5_000_000_000
        while (System.nanoTime() < end && (HeartRateService.waiting != waiting || HeartRateService.sent != sent)) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertEquals(waiting, HeartRateService.waiting)
        assertEquals(sent, HeartRateService.sent)
        assertTrue(HeartRateService.running)
    }

    private fun assertStoppedBecause(problem: Int, controller: ServiceController<TestService>) {
        assertFalse(HeartRateService.running)
        assertEquals(problem, HeartRateService.problem)
        assertTrue(shadowOf(controller.get()).isStoppedBySelf)
        assertFalse(ShadowPowerManager.getLatestWakeLock().isHeld)
    }
}
