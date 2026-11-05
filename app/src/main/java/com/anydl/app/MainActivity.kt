package com.anydl.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.anydl.app.ui.navigation.AppNavigation
import com.anydl.app.ui.theme.AnyDlTheme

class MainActivity : ComponentActivity() {

    private var initialUrl by mutableStateOf<String?>(null)

    private val requestNotificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (handleIncomingShare(intent)) {
            return
        }

        checkNotificationPermission()

        setContent {
            AnyDlTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppNavigation(initialSharedUrl = initialUrl)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShare(intent)
    }

    private fun handleIncomingShare(incomingIntent: Intent?): Boolean {
        if (incomingIntent?.action == Intent.ACTION_SEND && incomingIntent.type?.startsWith("text/") == true) {
            // Forward directly to the lightweight floating ShareDialogActivity
            val shareIntent = Intent(this, ShareDialogActivity::class.java).apply {
                putExtras(incomingIntent)
                data = incomingIntent.data
                clipData = incomingIntent.clipData
                flags = Intent.FLAG_ACTIVITY_FORWARD_RESULT
            }
            startActivity(shareIntent)
            finish()
            return true
        }
        return false
    }

    private fun checkNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                requestNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
