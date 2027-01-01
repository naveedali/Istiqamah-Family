package com.istiqamah.family.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.coaching.WordSwap
import com.istiqamah.family.ui.components.Lantern
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.theme.IfColors

/** Three short pages before setup: the app is for helping children along, not for checking up on them. */
@Composable
internal fun FriendStep(page: Int, onNext: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            when (page) {
                0 -> Page(
                    "🤝",
                    t("Walk beside them"),
                    t("This app isn't for checking up on your children. It helps you be the friend who prays, reads and learns with them, so that they want to keep going."),
                )
                1 -> {
                    Page("💬", t("Invite, don't force"), t("The same request can push a child away or bring them close. Small changes in our words make the difference."))
                    Spacer(Modifier.height(20.dp))
                    WordSwap(t("Go and pray. Now!"), t("I'm going to make wudu. Come with me?"))
                }
                else -> Page(
                    "🌱",
                    t("Small, steady and kind"),
                    t("A missed day never costs stars, and you can always begin again. One-minute lessons and a few gentle tips each week will help you. You choose how often in Reminders."),
                )
            }
        }
        Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(FRIEND_PAGES) { Lantern(lit = it <= page) }
        }
        PrimaryButton(if (page < FRIEND_PAGES - 1) t("Next") else t("Let's begin"), onClick = onNext)
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun Page(emoji: String, title: String, text: String) {
    Symbol(emoji, fontSize = 56.sp)
    Spacer(Modifier.height(20.dp))
    Text(title, style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    Text(text, style = MaterialTheme.typography.bodyLarge, color = IfColors.Muted, textAlign = TextAlign.Center)
}
