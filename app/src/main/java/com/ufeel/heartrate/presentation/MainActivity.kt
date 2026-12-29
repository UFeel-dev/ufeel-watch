package com.ufeel.heartrate.presentation

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.ufeel.heartrate.HeartRateService
import com.ufeel.heartrate.PAIRING_CODE
import com.ufeel.heartrate.PREFERENCES
import com.ufeel.heartrate.R

private const val CODE_LENGTH = 4

class MainActivity : ComponentActivity() {

    private lateinit var button: Button
    private lateinit var code: EditText
    private lateinit var status: TextView

    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.BODY_SENSORS] == true)
            startForegroundService(Intent(this, HeartRateService::class.java))
        else
            show(getString(R.string.permission_needed))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        code = EditText(this).apply {
            id = R.id.code
            hint = getString(R.string.game_code)
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(CODE_LENGTH))
            gravity = Gravity.CENTER
            setText(preferences.getString(PAIRING_CODE, ""))
        }
        button = Button(this).apply {
            id = R.id.button
            setOnClickListener {
                if (HeartRateService.running) {
                    stopService(Intent(this@MainActivity, HeartRateService::class.java))
                } else if (code.text.length != CODE_LENGTH) {
                    show(getString(R.string.incomplete_code))
                } else {
                    preferences.edit().putString(PAIRING_CODE, code.text.toString()).apply()
                    permissions.launch(
                        arrayOf(
                            Manifest.permission.BODY_SENSORS,
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    )
                }
            }
        }
        status = TextView(this).apply {
            id = R.id.status
            gravity = Gravity.CENTER
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(code)
            addView(button)
            addView(status)
        })
        refresh()
    }

    override fun onStart() {
        super.onStart()
        HeartRateService.onChange = ::refresh
        refresh()
    }

    override fun onStop() {
        HeartRateService.onChange = null
        super.onStop()
    }

    private fun refresh() {
        button.setText(if (HeartRateService.running) R.string.stop else R.string.start)
        code.isEnabled = !HeartRateService.running
        show(
            HeartRateService.sent?.let { getString(R.string.sent, it) }
                ?: (HeartRateService.problem ?: HeartRateService.waiting)?.let(::getString)
        )
    }

    private fun show(message: String?) {
        status.text = message
        status.visibility = if (message == null) View.GONE else View.VISIBLE
    }
}
