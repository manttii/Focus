package com.example.focus

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.focus.data.FocusDataStore
import com.example.focus.data.NotificationDatabase
import com.example.focus.service.AodService
import com.example.focus.service.FocusNotificationListener
import com.example.focus.theme.FocusTheme

class MainActivity : ComponentActivity() {

    private lateinit var dataStore: FocusDataStore
    private lateinit var database: NotificationDatabase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Initialize Data Layers
        dataStore = FocusDataStore(applicationContext)
        database = NotificationDatabase.getDatabase(applicationContext)

        // Start Always-On Display Monitor Foreground Service
        startAodService()

        enableEdgeToEdge()
        setContent {
            FocusTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainNavigation(dataStore = dataStore, database = database)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Heartbeat verification: Attempt notification listener rebind if killed by system
        FocusNotificationListener.requestRebindIfNecessary(this)
    }

    private fun startAodService() {
        val serviceIntent = Intent(this, AodService::class.java)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } catch (e: Exception) {
            // Can be thrown under Android 12+ background start restrictions if activity context is not ready
        }
    }
}
