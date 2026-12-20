package com.istiqamah.family

import androidx.compose.ui.window.ComposeUIViewController
import com.istiqamah.family.di.initKoin
import com.istiqamah.family.ui.App

private var koinStarted = false

@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController() = ComposeUIViewController(
    configure = {
        if (!koinStarted) {
            initKoin()
            koinStarted = true
        }
    },
) { App() }
