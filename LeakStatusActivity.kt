package com.example.hydrotracex

import android.os.Bundle
import android.widget.TextView
import androidx.activity.ComponentActivity
import java.text.SimpleDateFormat
import java.util.*

class LeakStatusActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_leak_status)

        val statusText = findViewById<TextView>(R.id.statusText)
        val timeText = findViewById<TextView>(R.id.timeText)
        val locationText = findViewById<TextView>(R.id.locationText)

        // Example: Leak detected
        val leakDetected = true

        if (leakDetected) {
            statusText.text = "🚨 LEAK DETECTED"
            timeText.text = "Time: " + getCurrentTime()
            locationText.text = "Location: Street Pipeline – Zone 3"
        } else {
            statusText.text = "✅ NORMAL"
            timeText.text = ""
            locationText.text = ""
        }
    }

    private fun getCurrentTime(): String {
        val sdf = SimpleDateFormat("dd-MM-yyyy HH:mm:ss", Locale.getDefault())
        return sdf.format(Date())
    }
}
