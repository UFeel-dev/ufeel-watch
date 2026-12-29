package com.ufeel.heartrate.presentation

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import com.ufeel.heartrate.HeartRateService
import com.ufeel.heartrate.PAIRING_CODE
import com.ufeel.heartrate.PREFERENCES
import com.ufeel.heartrate.R
import com.ufeel.heartrate.TestService
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController

@RunWith(RobolectricTestRunner::class)
class MainActivityTest {

    private val application: Application = RuntimeEnvironment.getApplication()
    private val preferences = application.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)
    private var service: ServiceController<TestService>? = null

    private fun open() = Robolectric.buildActivity(MainActivity::class.java).setup()
    private val MainActivity.button get() = findViewById<Button>(R.id.button)
    private val MainActivity.code get() = findViewById<EditText>(R.id.code)
    private val MainActivity.status get() = findViewById<TextView>(R.id.status)

    private fun startService() {
        service = Robolectric.buildService(TestService::class.java).create().startCommand(0, 1)
    }

    @After
    fun stopService() {
        service?.destroy()
    }

    private fun MainActivity.answerPermissions(sensors: Int) {
        val request = shadowOf(this).lastRequestedPermission
        assertTrue(Manifest.permission.BODY_SENSORS in request.requestedPermissions)
        onRequestPermissionsResult(
            request.requestCode, request.requestedPermissions,
            request.requestedPermissions.map {
                if (it == Manifest.permission.BODY_SENSORS) sensors else PackageManager.PERMISSION_DENIED
            }.toIntArray()
        )
    }

    @Test
    fun `starting saves the code and starts the service without notifications`() {
        val activity = open().get()
        activity.code.setText("4821")

        activity.button.performClick()
        activity.answerPermissions(PackageManager.PERMISSION_GRANTED)

        assertEquals("4821", preferences.getString(PAIRING_CODE, null))
        assertEquals(HeartRateService::class.java.name, shadowOf(application).nextStartedService.component!!.className)
        assertEquals(View.GONE, activity.status.visibility)
    }

    @Test
    fun `refusing the sensor says what to do and starts nothing`() {
        val activity = open().get()
        activity.code.setText("4821")

        activity.button.performClick()
        activity.answerPermissions(PackageManager.PERMISSION_DENIED)

        assertNull(shadowOf(application).nextStartedService)
        assertEquals(View.VISIBLE, activity.status.visibility)
        assertEquals(activity.getString(R.string.permission_needed), activity.status.text)
        assertEquals("Start", activity.button.text)
    }

    @Test
    fun `an incomplete code starts nothing`() {
        for (code in listOf("", "48")) {
            val activity = open().get()
            activity.code.setText(code)

            activity.button.performClick()

            assertNull(shadowOf(activity).lastRequestedPermission)
            assertEquals(activity.getString(R.string.incomplete_code), activity.status.text)
        }
    }

    @Test
    fun `the saved code is shown`() {
        preferences.edit().putString(PAIRING_CODE, "0042").commit()

        assertEquals("0042", open().get().code.text.toString())
    }

    @Test
    fun `the screen follows a service that starts and stops`() {
        val activity = open().get()

        startService()
        assertEquals("Stop", activity.button.text)
        assertFalse(activity.code.isEnabled)
        assertEquals(activity.getString(R.string.waiting_for_wifi), activity.status.text)

        service!!.destroy()
        assertEquals("Start", activity.button.text)
        assertTrue(activity.code.isEnabled)
    }

    @Test
    fun `the screen is up to date after the service stopped in the background`() {
        startService()
        val controller = open()
        assertEquals("Stop", controller.get().button.text)
        controller.pause().stop()

        service!!.destroy()
        controller.restart().start().resume()

        assertEquals("Start", controller.get().button.text)
    }

    @Test
    fun `stop stops the service`() {
        startService()

        open().get().button.performClick()

        assertNotNull(shadowOf(application).nextStoppedService)
    }
}
