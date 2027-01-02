package com.istiqamah.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.istiqamah.family.i18n.AppLanguage
import com.istiqamah.family.i18n.t
import com.istiqamah.family.ui.components.Symbol
import com.istiqamah.family.ui.theme.IfColors

/** Who is using the app right now. Shown at the top of every screen after setup. */
sealed interface AppMode {
    data object Parent : AppMode
    data class Kid(val childId: Long) : AppMode

    companion object {
        /** Kid mode, the kid shop, and a story, the quizzes, the duas or the prayer steps opened from kid mode belong to the child; everything else is the parent's. */
        fun forRoute(route: Any?): AppMode = when (route) {
            is SalahLearningRoute -> if (route.kidMode) Kid(route.childId) else Parent
            is DuasRoute -> if (route.kidMode) Kid(route.childId) else Parent
            is KidModeRoute -> Kid(route.childId)
            is KidShopRoute -> Kid(route.childId)
            is GardenRoute -> if (route.kidMode) Kid(route.childId) else Parent
            is QuizzesRoute -> if (route.kidMode) Kid(route.childId) else Parent
            is QuizRoute -> if (route.kidMode) Kid(route.childId) else Parent
            is SeerahLessonRoute -> if (route.kidMode) Kid(route.childId) else Parent
            else -> Parent
        }
    }
}

/** A compact, unmistakable band: emerald for parents, gold for kid mode. It also covers the status bar. */
@Composable
fun ModeBanner(mode: AppMode, childName: String?, unlocked: Boolean = false, onLockNow: () -> Unit = {}) {
    val kid = mode is AppMode.Kid
    val background = if (kid) IfColors.Gold else IfColors.Emerald
    val ink = if (kid) IfColors.Emerald else IfColors.Gold
    val label = when {
        kid -> listOfNotNull(t("KID MODE"), t("LITTLE LANTERNS"), childName?.uppercase()).joinToString(" · ")
        unlocked -> t("PARENT MODE · UNLOCKED")
        else -> t("PARENT MODE")
    }
    val description = when {
        kid -> childName?.let { t("Kid mode for {0}", it) } ?: t("Kid mode")
        unlocked -> t("Parent mode, unlocked")
        else -> t("Parent mode")
    }
    Box(Modifier.fillMaxWidth().background(background).statusBarsPadding().height(if (AppLanguage.current.nastaliq) 40.dp else 30.dp)) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp)
                .clearAndSetSemantics {
                    heading()
                    contentDescription = description
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Symbol(if (kid) "🔒" else "🛡️", fontSize = 13.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                label,
                color = ink,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.ExtraBold,
                // Spacing would pull joined Urdu letters apart.
                letterSpacing = if (AppLanguage.current.nastaliq) 0.sp else 1.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (unlocked) {
            Text(
                t("Lock now"),
                Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).clip(RoundedCornerShape(50)).clickable(onClick = onLockNow)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                color = IfColors.Card,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}
