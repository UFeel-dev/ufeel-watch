package com.ufeel.heartrate.presentation
import com.ufeel.heartrate.HeartRateService

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.ufeel.heartrate.PAIRING_CODE
import com.ufeel.heartrate.PREFERENCES

class MainActivity : ComponentActivity() {

    private lateinit var button: Button
    private lateinit var code: EditText

    private val permissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted[Manifest.permission.BODY_SENSORS] == true) {
            startForegroundService(Intent(this, HeartRateService::class.java))
            button.text = "Stop"
            code.isEnabled = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val preferences = getSharedPreferences(PREFERENCES, MODE_PRIVATE)
        code = EditText(this).apply {
            hint = "Game code"
            inputType = InputType.TYPE_CLASS_NUMBER
            filters = arrayOf(InputFilter.LengthFilter(8))
            gravity = Gravity.CENTER
            setText(preferences.getString(PAIRING_CODE, ""))
            isEnabled = !HeartRateService.running
        }
        button = Button(this).apply {
            text = if (HeartRateService.running) "Stop" else "Start"
            setOnClickListener {
                if (HeartRateService.running) {
                    stopService(Intent(this@MainActivity, HeartRateService::class.java))
                    text = "Start"
                    code.isEnabled = true
                } else {
                    preferences.edit().putString(PAIRING_CODE, code.text.toString().trim()).apply()
                    permissions.launch(
                        arrayOf(
                            Manifest.permission.BODY_SENSORS,
                            Manifest.permission.POST_NOTIFICATIONS
                        )
                    )
                }
            }
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(code)
            addView(button)
        })
    }
}
