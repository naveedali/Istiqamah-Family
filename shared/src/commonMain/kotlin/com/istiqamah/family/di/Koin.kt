package com.istiqamah.family.di

import com.istiqamah.family.data.BackupRepository
import com.istiqamah.family.data.CoachingContent
import com.istiqamah.family.data.CoachingRepository
import com.istiqamah.family.data.DuaContent
import com.istiqamah.family.data.DuaRepository
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.GardenRepository
import com.istiqamah.family.data.GardenSeenStore
import com.istiqamah.family.data.GoodDeedRepository
import com.istiqamah.family.data.KidModeLock
import com.istiqamah.family.data.QuizContent
import com.istiqamah.family.data.QuizRepository
import com.istiqamah.family.data.QuranRepository
import com.istiqamah.family.data.ReminderScheduler
import com.istiqamah.family.data.ReminderSettingsRepository
import com.istiqamah.family.data.ReportRepository
import com.istiqamah.family.data.RewardsRepository
import com.istiqamah.family.data.SalahLearningContent
import com.istiqamah.family.data.SalahLearningRepository
import com.istiqamah.family.data.SeerahContent
import com.istiqamah.family.data.SeerahRepository
import com.istiqamah.family.data.SupportRepository
import com.istiqamah.family.domain.ParentUnlock
import com.istiqamah.family.domain.SeerahRelease
import com.istiqamah.family.i18n.LanguageRepository
import com.istiqamah.family.prayer.PrayerTimesCalculator
import com.istiqamah.family.ui.RootViewModel
import com.istiqamah.family.ui.dashboard.DashboardViewModel
import com.istiqamah.family.ui.deeds.GoodDeedsViewModel
import com.istiqamah.family.ui.duas.DuasViewModel
import com.istiqamah.family.ui.garden.GardenViewModel
import com.istiqamah.family.ui.kid.KidShopViewModel
import com.istiqamah.family.ui.kid.KidTodayViewModel
import com.istiqamah.family.ui.quran.QuranViewModel
import com.istiqamah.family.ui.reminders.ReminderSettingsViewModel
import com.istiqamah.family.ui.report.ReportViewModel
import com.istiqamah.family.ui.rewards.RewardsViewModel
import com.istiqamah.family.ui.salah.SalahLearningViewModel
import com.istiqamah.family.ui.quiz.QuizViewModel
import com.istiqamah.family.ui.seerah.SeerahViewModel
import com.istiqamah.family.ui.settings.SettingsViewModel
import com.istiqamah.family.ui.setup.SetupViewModel
import com.istiqamah.family.ui.support.SupportViewModel
import org.koin.core.KoinApplication
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Whether this is a build for trying things out, or one that families get. */
class BuildKind(val isDebug: Boolean)

/** Supplies the platform's Room database and [BuildKind]. */
expect val platformModule: Module

val sharedModule = module {
    // Created at start so reminders fired without the app open are in the right language.
    single(createdAtStart = true) { LanguageRepository(get()) }
    single { FamilyRepository(get()) }
    single { QuranRepository(get()) }
    single { GoodDeedRepository(get()) }
    single { DuaContent() }
    single { DuaRepository(get(), get()) }
    single { SalahLearningContent() }
    single { SalahLearningRepository(get(), get()) }
    single { SeerahContent(open = if (get<BuildKind>().isDebug) null else SeerahRelease.OPEN_STORIES) }
    single { SeerahRepository(get(), get()) }
    single { QuizContent() }
    single { QuizRepository(get(), get()) }
    single { RewardsRepository(get(), get()) }
    single { PrayerTimesCalculator() }
    single { KidModeLock(get()) }
    single { GardenSeenStore(get()) }
    single { GardenRepository(get(), get(), get()) }
    single { ParentUnlock() }
    single { ReportRepository(get(), stories = get()) }
    single { ReminderSettingsRepository(get()) }
    single { ReminderScheduler(get(), get(), get(), get()) }
    single { SupportRepository(get(), get()) }
    single { CoachingContent() }
    single { CoachingRepository(get(), get()) }
    single { BackupRepository(get(), get(), get(), get(), get(), languages = get(), coaching = get()) }
    viewModel { RootViewModel(get(), get()) }
    viewModel { SetupViewModel(get(), get(), get(), get()) }
    viewModel { DashboardViewModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    viewModel { params -> KidTodayViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { params -> SeerahViewModel(params.get(), get()) }
    viewModel { params -> QuizViewModel(params.get(), get()) }
    viewModel { params -> QuranViewModel(params.get(), get(), get()) }
    viewModel { params -> GoodDeedsViewModel(params.get(), get()) }
    viewModel { params -> DuasViewModel(params.get(), get()) }
    viewModel { params -> SalahLearningViewModel(params.get(), get()) }
    viewModel { RewardsViewModel(get(), get()) }
    viewModel { params -> GardenViewModel(params.get(), get()) }
    viewModel { params -> KidShopViewModel(params.get(), get()) }
    viewModel { params -> ReportViewModel(params.get(), get()) }
    viewModel { ReminderSettingsViewModel(get(), get(), get()) }
    viewModel { SupportViewModel(get()) }
    viewModel { SettingsViewModel(get(), get(), get(), get()) }
}

fun initKoin(config: KoinApplication.() -> Unit = {}) {
    startKoin {
        config()
        modules(platformModule, sharedModule)
    }
}
