package com.istiqamah.family.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.istiqamah.family.i18n.placeName
import com.istiqamah.family.i18n.t
import com.istiqamah.family.prayer.City
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.pin.PinPad
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.setup.CityStep
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun CitySettingsScreen(
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    var chosen by remember { mutableStateOf<City?>(null) }
    Column(Modifier.fillMaxSize().background(IfColors.Cream)) {
        TopBar(title = t("Settings"), subtitle = t("City"), onBack = onBack)
        CityStep(t("Where does your family live now?"), onChoose = { chosen = it })
    }
    chosen?.let { city ->
        PinDialog(
            action = t("change your city to {0}", placeName(city.name)),
            verify = verifyPin,
            onUnlocked = {
                chosen = null
                viewModel.changeCity(city, onBack)
            },
            onDismiss = { chosen = null },
        )
    }
}

/** The current PIN, always, then the new one twice. */
@Composable
fun ChangePinScreen(
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
) {
    var verified by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    // Left open and picked up by a child, it must ask for the current PIN again.
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        verified = false
        first = null
    }
    Column(Modifier.fillMaxSize().background(IfColors.Cream)) {
        TopBar(title = t("Settings"), subtitle = t("Parent PIN"), onBack = onBack)
        if (verified) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                PinPad(
                    title = if (first == null) t("Choose a new PIN") else t("Enter the new PIN again"),
                    subtitle = t("If you forget it, the only way back in is to reinstall the app and restore a backup."),
                    error = error,
                    onComplete = { pin ->
                        when (first) {
                            null -> {
                                first = pin
                                error = null
                            }
                            pin -> viewModel.changePin(pin, onBack)
                            else -> {
                                first = null
                                error = t("The PINs didn't match. Start again.")
                            }
                        }
                    },
                )
            }
        }
    }
    if (!verified) {
        PinDialog(
            action = t("change it"),
            alwaysAsk = true,
            verify = verifyPin,
            onUnlocked = { verified = true },
            onDismiss = onBack,
        )
    }
}
