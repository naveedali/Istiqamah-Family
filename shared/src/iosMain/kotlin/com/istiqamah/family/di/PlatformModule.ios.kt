package com.istiqamah.family.di

import androidx.room.Room
import com.istiqamah.family.data.ReminderPlatform
import com.istiqamah.family.data.NoSupportStore
import com.istiqamah.family.data.SettingsStore
import com.istiqamah.family.data.SupportStore
import com.istiqamah.family.support.StoreKitBridge
import com.istiqamah.family.support.StoreKitSupportStore
import com.istiqamah.family.reminders.IosReminderPlatform
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import kotlin.experimental.ExperimentalNativeApi
import kotlinx.cinterop.ExperimentalForeignApi
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask

@OptIn(ExperimentalNativeApi::class)
actual val platformModule: Module = module {
    single { BuildKind(isDebug = Platform.isDebugBinary) }
    single<SettingsStore> { IosSettingsStore() }
    single<ReminderPlatform> { IosReminderPlatform() }
    // The app's Swift side supplies StoreKit; without it, tips are simply not available.
    single<SupportStore> { getOrNull<StoreKitBridge>()?.let(::StoreKitSupportStore) ?: NoSupportStore() }
    single<AppDatabase> {
        Room.databaseBuilder<AppDatabase>(name = documentDirectory() + "/" + AppDatabase.FILE_NAME).configured()
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun documentDirectory(): String {
    val url = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = true,
        error = null,
    )
    return requireNotNull(url?.path) { "No documents directory" }
}
