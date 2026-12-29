package com.istiqamah.family.ui.reminders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.istiqamah.family.data.ReminderPlatform
import com.istiqamah.family.data.ReminderSettingsRepository
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Whether the phone lets the app show reminders, checked again each time the app comes back. */
class ReminderPermission(val permitted: Boolean?, val ask: () -> Unit)

@Composable
fun rememberReminderPermission(
    platform: ReminderPlatform = koinInject(),
    settings: ReminderSettingsRepository = koinInject(),
): ReminderPermission {
    var permitted by remember { mutableStateOf<Boolean?>(null) }
    val scope = rememberCoroutineScope()
    val refresh = { scope.launch { permitted = platform.isPermitted() } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { refresh() }
    return ReminderPermission(permitted) {
        // The system prompt shows once; after that, the phone's settings are the only way.
        if (!settings.askedPermission) {
            settings.askedPermission = true
            platform.requestPermission { refresh() }
        } else {
            platform.openSettings()
        }
    }
}
