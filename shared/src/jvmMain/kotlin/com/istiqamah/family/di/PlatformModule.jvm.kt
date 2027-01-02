package com.istiqamah.family.di

import androidx.room.Room
import com.istiqamah.family.data.NoReminderPlatform
import com.istiqamah.family.data.NoSupportStore
import com.istiqamah.family.data.ReminderPlatform
import com.istiqamah.family.data.SupportStore
import com.istiqamah.family.data.SettingsStore
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import org.koin.core.module.Module
import org.koin.dsl.module
import java.io.File

/** JVM target exists for fast tests and previews; it keeps the database in the user's home folder. */
actual val platformModule: Module = module {
    single { BuildKind(isDebug = true) }
    single<SettingsStore> { FileSettingsStore(File(System.getProperty("user.home"), ".istiqamah-family/settings.properties")) }
    single<ReminderPlatform> { NoReminderPlatform() }
    single<SupportStore> { NoSupportStore() }
    single<AppDatabase> {
        val file = File(System.getProperty("user.home"), ".istiqamah-family/${AppDatabase.FILE_NAME}")
        file.parentFile.mkdirs()
        Room.databaseBuilder<AppDatabase>(name = file.absolutePath).configured()
    }
}
