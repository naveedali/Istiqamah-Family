package com.istiqamah.family.ui.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.coaching.FriendMoment
import com.istiqamah.family.ui.coaching.FriendScene
import com.istiqamah.family.ui.coaching.FriendSky
import com.istiqamah.family.ui.coaching.RoundBack
import com.istiqamah.family.ui.coaching.SheetOverlap
import com.istiqamah.family.ui.coaching.WordSwap
import com.istiqamah.family.ui.components.Lantern
import com.istiqamah.family.ui.theme.IfColors

/** Three short pages before setup: the app is for helping children along, not for checking up on them. */
@Composable
internal fun FriendStep(page: Int, onNext: () -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(IfColors.Cream)) {
        AnimatedContent(page, Modifier.weight(1f), transitionSpec = { fadeIn(tween(350)) togetherWith fadeOut(tween(350)) }) { shown ->
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(if (shown == 1) 0.8f else 1.3f).fillMaxWidth()) {
                    when (shown) {
                        0 -> FriendScene(FriendMoment.WALK, FriendSky.SUNSET, Modifier.fillMaxSize(), covered = SheetOverlap)
                        1 -> FriendScene(FriendMoment.TALK, FriendSky.MORNING, Modifier.fillMaxSize(), covered = SheetOverlap)
                        else -> FriendScene(FriendMoment.GROW, FriendSky.SPRING, Modifier.fillMaxSize(), covered = SheetOverlap)
                    }
                }
                Column(
                    Modifier.weight(1f).offset(y = -SheetOverlap).fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(IfColors.Cream).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(top = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    when (shown) {
                        0 -> Words(
                            t("Walk beside them"),
                            t("This app isn't for checking up on your children. It helps you be the friend who prays, reads and learns with them, so that they want to keep going."),
                        )
                        1 -> {
                            Words(t("Invite, don't force"), t("The same request can push a child away or bring them close. Small changes in our words make the difference."))
                            WordSwap(t("Go and pray. Now!"), t("I'm going to make wudu. Come with me?"))
                        }
                        else -> Words(
                            t("Small, steady and kind"),
                            t("A missed day never costs stars, and you can always begin again. One-minute lessons and a few gentle tips each week will help you. You choose how often in Reminders."),
                        )
                    }
                }
            }
        }
        Column(Modifier.navigationBarsPadding().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(FRIEND_PAGES) { Lantern(lit = it <= page) }
            }
            PrimaryButton(if (page < FRIEND_PAGES - 1) t("Next") else t("Let's begin"), onClick = onNext)
            Spacer(Modifier.height(16.dp))
        }
    }
    RoundBack(onBack, Modifier.statusBarsPadding().padding(12.dp))
}

@Composable
private fun Words(title: String, text: String) {
    Text(title, style = MaterialTheme.typography.headlineMedium, color = IfColors.Emerald, textAlign = TextAlign.Center)
    Text(text, style = MaterialTheme.typography.bodyLarge, color = IfColors.Muted, textAlign = TextAlign.Center)
}
