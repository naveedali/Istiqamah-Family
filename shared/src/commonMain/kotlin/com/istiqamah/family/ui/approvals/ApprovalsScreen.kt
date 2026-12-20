package com.istiqamah.family.ui.approvals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.istiqamah.family.data.PendingApproval
import com.istiqamah.family.domain.SalahStatus
import com.istiqamah.family.ui.components.IfCard
import com.istiqamah.family.ui.components.Pill
import com.istiqamah.family.ui.theme.IfColors
import org.koin.compose.viewmodel.koinViewModel

/** Reached only after the parent PIN. */
@Composable
fun ApprovalsScreen(onBack: () -> Unit, viewModel: ApprovalsViewModel = koinViewModel()) {
    val pending by viewModel.pending.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().background(IfColors.Cream).safeDrawingPadding().padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹", style = MaterialTheme.typography.headlineSmall, color = IfColors.Emerald) }
            Text("Approve requests", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall)
            Pill("Parent PIN on", IfColors.Chip, IfColors.Muted)
        }
        Spacer(Modifier.height(12.dp))
        if (pending.isEmpty()) {
            Text("Nothing waiting. Alhamdulillah!", style = MaterialTheme.typography.bodyLarge, color = IfColors.Muted)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(pending, key = { it.log.id }) { item ->
                ApprovalCard(item, onApprove = { viewModel.approve(item.log.id) }, onDecline = { viewModel.decline(item.log.id) })
            }
        }
    }
}

@Composable
private fun ApprovalCard(item: PendingApproval, onApprove: () -> Unit, onDecline: () -> Unit) {
    IfCard {
        Column {
            Text("${item.child.name} logged ${item.log.prayer.displayName}${statusSuffix(item.log.status)}", style = MaterialTheme.typography.titleMedium)
            Text("${item.log.date} · +${item.starsIfApproved} stars if approved", style = MaterialTheme.typography.bodySmall, color = IfColors.Muted)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(IfColors.Emerald).clickable(onClick = onApprove).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Approve", color = IfColors.Card, style = MaterialTheme.typography.labelLarge) }
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).border(1.dp, IfColors.Line, RoundedCornerShape(12.dp))
                        .clickable(onClick = onDecline).padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) { Text("Ask ${item.child.name}", color = IfColors.Ink, style = MaterialTheme.typography.labelLarge) }
            }
        }
    }
}

private fun statusSuffix(status: SalahStatus) = when (status) {
    SalahStatus.PRAYED_WITH_FAMILY -> " with family or at the masjid"
    SalahStatus.PRAYED_LATE -> " (a little late)"
    else -> ""
}
