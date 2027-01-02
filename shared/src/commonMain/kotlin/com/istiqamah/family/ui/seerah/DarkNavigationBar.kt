package com.istiqamah.family.ui.seerah

import androidx.compose.runtime.Composable

/**
 * Darkens the phone's own buttons bar while a story is read at night, so the foot of the screen doesn't
 * stay bright. The status bar sits on the mode banner, which keeps its colour.
 */
@Composable
internal expect fun DarkNavigationBar(dark: Boolean)
