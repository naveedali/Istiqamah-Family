package com.istiqamah.family.ui.support

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.domain.SupportTier
import com.istiqamah.family.domain.SupportTip
import com.istiqamah.family.domain.TipOutcome
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.pin.PinDialog
import com.istiqamah.family.ui.quran.TopBar
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

/** Optional tips, for parents only. Kid mode has no way here, and every tip goes through the parent unlock. */
@Composable
fun SupportScreen(
    verifyPin: suspend (String) -> Boolean,
    onBack: () -> Unit,
    viewModel: SupportViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hasTipped by viewModel.hasTipped.collectAsStateWithLifecycle()
    var chosen by remember { mutableStateOf<SupportTip?>(null) }

    SupportContent(state, hasTipped, onBack = onBack, onTip = { chosen = it }, onRetry = viewModel::load)

    chosen?.let { tip ->
        PinDialog(
            action = t("send a tip"),
            verify = verifyPin,
            onUnlocked = {
                chosen = null
                viewModel.buy(tip)
            },
            onDismiss = { chosen = null },
        )
    }
}

@Composable
internal fun SupportContent(
    state: SupportUi,
    hasTipped: Boolean,
    onBack: () -> Unit,
    onTip: (SupportTip) -> Unit,
    onRetry: () -> Unit,
) {
    Column(Modifier.fillMaxSize().background(IfColors.Cream).verticalScroll(rememberScrollState())) {
        TopBar(title = t("For parents"), subtitle = t("Support the app"), onBack = onBack)
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (hasTipped) ThankYou()
            Text(
                t("Istiqamah Family is free, with no ads. If it helps your family, a tip helps us keep building it."),
                style = MaterialTheme.typography.bodyMedium,
                color = IfColors.Ink,
            )
            when {
                state.loading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(24.dp), color = IfColors.Emerald)
                state.tips.isEmpty() -> NotAvailable(onRetry)
                else -> state.tips.forEach { tip -> TipRow(tip, enabled = !state.buying) { onTip(tip) } }
            }
            message(state.outcome)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = IfColors.Emerald) }
            Text(
                t("Tips are optional one-time payments to the app's developer. They aren't charity or zakat, and they don't unlock anything: every family gets the whole app either way."),
                style = MaterialTheme.typography.bodySmall,
                color = IfColors.Muted,
            )
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}

private fun message(outcome: TipOutcome?): String? = when (outcome) {
    TipOutcome.PENDING -> t("Your tip is waiting for the store to approve it. There's nothing more to do here.")
    TipOutcome.FAILED -> t("The store couldn't complete that. Please try again later.")
    TipOutcome.THANKS, TipOutcome.CANCELLED, null -> null
}

@Composable
private fun ThankYou() {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.Mint).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol("🤲", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t("JazakAllahu khairan"), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
            Text(t("Thank you for supporting the app. We won't remind you again."), style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
        }
    }
}

@Composable
private fun NotAvailable(onRetry: () -> Unit) {
    IfCard {
        Column {
            Text(t("Tips aren't available yet"), style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
            Text(
                t("The store has nothing to show right now. Check your connection, or come back another day."),
                style = MaterialTheme.typography.bodySmall,
                color = IfColors.Muted,
            )
            TextButton(onClick = onRetry, modifier = Modifier.align(Alignment.End)) { Text(t("Try again"), color = IfColors.Emerald) }
        }
    }
}

@Composable
private fun TipRow(tip: SupportTip, enabled: Boolean, onClick: () -> Unit) {
    val tier = SupportTier.of(tip.productId) ?: return
    Row(
        Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.5f).clip(RoundedCornerShape(18.dp)).background(IfColors.Card)
            .clickable(enabled = enabled, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tier.emoji, style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.width(12.dp))
        Text(tier.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = IfColors.Ink)
        Pill(tip.price, IfColors.Gold, IfColors.Emerald)
    }
}

/** The dashboard's gentle ask. See [com.istiqamah.family.domain.SupportTiming] for when it shows. */
@Composable
internal fun SupportCard(onOpen: () -> Unit, onLater: () -> Unit, onNever: () -> Unit) {
    Column(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IfColors.GoldSoft).padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Symbol("💛", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t("Is the app helping your family?"), style = MaterialTheme.typography.titleSmall, color = IfColors.Ink)
                Text(
                    t("It's free, with no ads. If you love using it with your children, you can support it with a small tip."),
                    style = MaterialTheme.typography.bodySmall,
                    color = IfColors.Muted,
                )
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onNever) { Text(t("Don't ask again"), color = IfColors.Muted) }
            TextButton(onClick = onLater) { Text(t("Maybe later"), color = IfColors.Muted) }
            TextButton(onClick = onOpen) { Text(t("Support"), color = IfColors.Emerald) }
        }
    }
}
