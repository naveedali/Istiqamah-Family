package com.istiqamah.family

import androidx.compose.ui.window.ComposeUIViewController
import com.istiqamah.family.di.initKoin
import com.istiqamah.family.support.StoreKitBridge
import com.istiqamah.family.ui.App
import org.koin.dsl.module

private var koinStarted = false

@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(storeKit: StoreKitBridge) = ComposeUIViewController(
    configure = {
        if (!koinStarted) {
            initKoin { modules(module { single<StoreKitBridge> { storeKit } }) }
            koinStarted = true
        }
    },
) { App() }
