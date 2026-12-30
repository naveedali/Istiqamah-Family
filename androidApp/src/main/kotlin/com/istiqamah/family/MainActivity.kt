package com.istiqamah.family

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.istiqamah.family.reminders.AndroidReminderPlatform
import com.istiqamah.family.support.PlaySupportStore
import com.istiqamah.family.ui.App
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val reminders: AndroidReminderPlatform by inject()
    private val supportStore: PlaySupportStore by inject()
    private var onPermission: ((Boolean) -> Unit)? = null
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onPermission?.invoke(granted)
        onPermission = null
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // The prompt is only shown from the reminders card or settings, never cold at launch.
        reminders.permissionRequester = { onResult ->
            onPermission = onResult
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        supportStore.activity = this
    }

    override fun onDestroy() {
        if (reminders.permissionRequester != null) reminders.permissionRequester = null
        if (supportStore.activity === this) supportStore.activity = null
        super.onDestroy()
    }
}
