package com.istiqamah.family.ui.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.istiqamah.family.domain.ParentUnlock
import com.istiqamah.family.domain.Pin
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.theme.IfColors
import kotlinx.coroutines.launch

/** Four dots and a number pad. Calls [onComplete] once four digits are entered. */
@Composable
fun PinPad(
    title: String,
    subtitle: String?,
    error: String?,
    onComplete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var digits by remember { mutableStateOf("") }
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = IfColors.Ink, textAlign = TextAlign.Center)
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = IfColors.Muted, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            repeat(Pin.LENGTH) { i ->
                Box(
                    Modifier.size(16.dp).clip(CircleShape)
                        .background(if (i < digits.length) IfColors.Emerald else IfColors.Card)
                        .border(1.5.dp, IfColors.Emerald, CircleShape),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(error ?: " ", color = Color_Error, style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(10.dp))
        val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("", "0", "⌫"))
        // Number pads stay 1 2 3 from the left in right-to-left languages too.
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                        row.forEach { key ->
                            val label = if (key == "⌫") t("Delete") else key
                            Box(
                                Modifier.size(64.dp).clip(CircleShape)
                                    .background(if (key.isEmpty()) IfColors.Cream.copy(alpha = 0f) else IfColors.Chip)
                                    .semantics { contentDescription = label }
                                    .then(
                                        if (key.isEmpty()) Modifier else Modifier.clickable {
                                            if (key == "⌫") {
                                                digits = digits.dropLast(1)
                                            } else if (digits.length < Pin.LENGTH) {
                                                digits += key
                                                if (digits.length == Pin.LENGTH) {
                                                    val entered = digits
                                                    digits = ""
                                                    onComplete(entered)
                                                }
                                            }
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Symbol(key, style = MaterialTheme.typography.titleLarge, color = IfColors.Ink)
                            }
                        }
                    }
                }
            }
        }
    }
}

private val Color_Error = androidx.compose.ui.graphics.Color(0xFFB3261E)

/** The parent unlock session for this app; null in previews, where every gate asks. */
val LocalParentUnlock = staticCompositionLocalOf<ParentUnlock?> { null }

/**
 * Parent gate. [action] says in plain words what the PIN is for, finishing
 * "Enter your PIN to …". While the parent is unlocked, [onUnlocked] runs straight away with
 * no dialog. [alwaysAsk] is for leaving kid mode, which never skips the PIN.
 */
@Composable
fun PinDialog(
    action: String,
    verify: suspend (String) -> Boolean,
    onUnlocked: () -> Unit,
    onDismiss: () -> Unit,
    alwaysAsk: Boolean = false,
) {
    val unlock = LocalParentUnlock.current
    val passed = remember { !alwaysAsk && unlock?.tryPass() == true }
    if (passed) {
        LaunchedEffect(Unit) { onUnlocked() }
        return
    }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(IfColors.Cream).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PinPad(
                title = t("Parent PIN"),
                subtitle = t("Enter your PIN to {0}", action),
                error = error,
                onComplete = { pin ->
                    scope.launch {
                        if (verify(pin)) {
                            unlock?.unlock()
                            onUnlocked()
                        } else {
                            error = t("That PIN didn't match. Try again.")
                        }
                    }
                },
            )
            Text(
                PIN_WHY,
                Modifier.padding(top = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = IfColors.Muted,
                textAlign = TextAlign.Center,
            )
            TextButton(onClick = onDismiss) { Text(t("Cancel"), color = IfColors.Emerald) }
        }
    }
}

/** The same line under every PIN prompt. */
val PIN_WHY: String get() = t("Your PIN keeps settings and stars safe if a child picks up the phone. It stays unlocked for 5 minutes.")
