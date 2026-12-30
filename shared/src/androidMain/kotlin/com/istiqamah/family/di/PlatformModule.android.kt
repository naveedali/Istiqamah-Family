package com.istiqamah.family.di

import android.content.Context
import androidx.room.Room
import com.istiqamah.family.data.ReminderPlatform
import com.istiqamah.family.data.SettingsStore
import com.istiqamah.family.data.SupportStore
import com.istiqamah.family.support.PlaySupportStore
import com.istiqamah.family.reminders.AndroidReminderPlatform
import com.istiqamah.family.data.db.AppDatabase
import com.istiqamah.family.data.db.configured
import org.koin.core.module.Module
import org.koin.dsl.module

actual val platformModule: Module = module {
    single<SettingsStore> { AndroidSettingsStore(get()) }
    single { AndroidReminderPlatform(get()) }
    single<ReminderPlatform> { get<AndroidReminderPlatform>() }
    single { PlaySupportStore(get()) }
    single<SupportStore> { get<PlaySupportStore>() }
    single<AppDatabase> {
        val context: Context = get()
        val file = context.getDatabasePath(AppDatabase.FILE_NAME)
        Room.databaseBuilder<AppDatabase>(context = context, name = file.absolutePath).configured()
    }
}
