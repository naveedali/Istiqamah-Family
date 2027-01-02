package com.istiqamah.family.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.istiqamah.family.data.FamilyRepository
import com.istiqamah.family.data.ReminderScheduler
import com.istiqamah.family.data.SupportRepository
import com.istiqamah.family.domain.ParentUnlock
import com.istiqamah.family.domain.StarRules
import com.istiqamah.family.ui.coaching.CoachingLessonScreen
import com.istiqamah.family.ui.coaching.CoachingScreen
import com.istiqamah.family.ui.components.LocalStarRules
import com.istiqamah.family.ui.dashboard.DashboardScreen
import com.istiqamah.family.ui.deeds.GoodDeedsScreen
import com.istiqamah.family.ui.duas.DuasScreen
import com.istiqamah.family.ui.garden.GardenScreen
import com.istiqamah.family.ui.kid.KidShopScreen
import com.istiqamah.family.ui.kid.KidTodayScreen
import com.istiqamah.family.ui.pin.LocalParentUnlock
import com.istiqamah.family.ui.quiz.QuizListScreen
import com.istiqamah.family.ui.quiz.QuizScreen
import com.istiqamah.family.ui.quran.QuranPathScreen
import com.istiqamah.family.ui.quran.QuranScreen
import com.istiqamah.family.ui.reminders.ReminderSettingsScreen
import com.istiqamah.family.ui.report.ReportScreen
import com.istiqamah.family.ui.rewards.RewardsScreen
import com.istiqamah.family.ui.salah.SalahLearningScreen
import com.istiqamah.family.ui.seerah.SeerahLessonScreen
import com.istiqamah.family.ui.seerah.SeerahLibraryScreen
import com.istiqamah.family.ui.settings.ChangePinScreen
import com.istiqamah.family.ui.settings.ChildSettingsScreen
import com.istiqamah.family.ui.settings.CitySettingsScreen
import com.istiqamah.family.ui.settings.SettingsScreen
import com.istiqamah.family.ui.settings.StarValuesScreen
import com.istiqamah.family.ui.setup.SetupScreen
import com.istiqamah.family.ui.support.SupportScreen
import com.istiqamah.family.ui.theme.IfColors
import com.istiqamah.family.ui.theme.IstiqamahFamilyTheme
import kotlin.time.Clock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.Serializable
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

@Serializable data object DashboardRoute
@Serializable data class GoodDeedsRoute(val childId: Long)
@Serializable data class DuasRoute(val childId: Long, val kidMode: Boolean)
@Serializable data class SalahLearningRoute(val childId: Long, val kidMode: Boolean)
@Serializable data object ApprovalsRoute
@Serializable data class ReportRoute(val weeksBack: Int)
@Serializable data object RemindersRoute
@Serializable data object SupportRoute
@Serializable data object CoachingRoute
@Serializable data class CoachingLessonRoute(val lessonId: Int)
@Serializable data object SettingsRoute
/** A null child adds a new one. */
@Serializable data class ChildSettingsRoute(val childId: Long?)
@Serializable data object StarValuesRoute
@Serializable data object CityRoute
@Serializable data object ChangePinRoute
@Serializable data class KidModeRoute(val childId: Long)
@Serializable data class KidShopRoute(val childId: Long)
@Serializable data class GardenRoute(val childId: Long, val kidMode: Boolean)
@Serializable data class QuranRoute(val childId: Long)
@Serializable data class QuranPathRoute(val childId: Long)
@Serializable data class SeerahRoute(val childId: Long)
@Serializable data class QuizzesRoute(val childId: Long, val kidMode: Boolean)
@Serializable data class QuizRoute(val childId: Long, val quizId: String, val kidMode: Boolean)
@Serializable data class SeerahLessonRoute(val childId: Long, val lessonId: Int, val kidMode: Boolean)

@Composable
fun App() {
    IstiqamahFamilyTheme {
        val root: RootViewModel = koinViewModel()
        val state by root.state.collectAsStateWithLifecycle()
        val parentUnlock: ParentUnlock = koinInject()
        // Backgrounding the app ends the parent unlock at once.
        LifecycleEventEffect(Lifecycle.Event.ON_STOP) { parentUnlock.lock() }
        // Plans reminders on open and again whenever the city, children, targets, settings or language change.
        val reminders: ReminderScheduler = koinInject()
        LaunchedEffect(Unit) { reminders.keepScheduled() }
        LifecycleEventEffect(Lifecycle.Event.ON_START) { reminders.opened() }
        val support: SupportRepository = koinInject()
        LaunchedEffect(Unit) { support.keepSettled() }
        val family: FamilyRepository = koinInject()
        val starRules by family.starRules.collectAsStateWithLifecycle(StarRules())
        CompositionLocalProvider(LocalParentUnlock provides parentUnlock, LocalStarRules provides starRules) {
            Box(Modifier.fillMaxSize().background(IfColors.Cream)) {
                when (state.state) {
                    RootState.LOADING -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = IfColors.Emerald)
                    RootState.NEEDS_SETUP -> SetupScreen()
                    RootState.READY -> MainNav(
                        verifyPin = root::verifyPin,
                        startInKidMode = state.kidModeChildId,
                        onEnterKidMode = root::enterKidMode,
                        onLeaveKidMode = root::leaveKidMode,
                        childName = root::childName,
                    )
                }
            }
        }
    }
}

@Composable
private fun MainNav(
    verifyPin: suspend (String) -> Boolean,
    startInKidMode: Long?,
    onEnterKidMode: (Long) -> Unit,
    onLeaveKidMode: () -> Unit,
    childName: (Long) -> Flow<String?>,
) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val mode = AppMode.forRoute(entry?.let(::typedRoute))
    val unlock = LocalParentUnlock.current
    val unlockedUntil by (unlock?.until ?: MutableStateFlow(null)).collectAsStateWithLifecycle()
    LaunchedEffect(unlockedUntil) {
        // Clears the "unlocked" label when the 5 minutes run out.
        val until = unlockedUntil ?: return@LaunchedEffect
        delay(until - Clock.System.now())
        unlock?.isUnlocked()
    }
    val childName by remember(mode) { (mode as? AppMode.Kid)?.let { childName(it.childId) } ?: flowOf(null) }
        .collectAsStateWithLifecycle(null)
    // Kid mode left open (the app was closed from recents) reopens straight in kid mode.
    val start: Any = remember { startInKidMode?.let { KidModeRoute(it) } ?: DashboardRoute }
    val leaveKidMode = {
        onLeaveKidMode()
        // Kid mode may be the first screen after a restart, so go to the dashboard rather than back.
        nav.navigate(DashboardRoute) { popUpTo(nav.graph.id) { inclusive = true } }
    }
    Column(Modifier.fillMaxSize()) {
        ModeBanner(mode, childName, unlocked = unlockedUntil != null && mode is AppMode.Parent, onLockNow = { unlock?.lock() })
        // The banner already covers the status bar, so screens below don't pad for it again.
        NavHost(nav, startDestination = start, modifier = Modifier.weight(1f).consumeWindowInsets(WindowInsets.statusBars)) {
            composable<DashboardRoute> {
                DashboardScreen(
                    verifyPin = verifyPin,
                    onOpenKidMode = {
                        unlock?.lock()
                    onEnterKidMode(it)
                        nav.navigate(KidModeRoute(it))
                    },
                    onOpenQuran = { nav.navigate(QuranRoute(it)) },
                    onOpenGarden = { nav.navigate(GardenRoute(it, kidMode = false)) },
                    onOpenSeerah = { nav.navigate(SeerahRoute(it)) },
                    onOpenGoodDeeds = { nav.navigate(GoodDeedsRoute(it)) },
                    onOpenDuas = { nav.navigate(DuasRoute(it, kidMode = false)) },
                    onOpenSalahLearning = { nav.navigate(SalahLearningRoute(it, kidMode = false)) },
                    onOpenApprovals = { nav.navigate(ApprovalsRoute) },
                    onOpenReport = { nav.navigate(ReportRoute(it)) },
                    onOpenReminders = { nav.navigate(RemindersRoute) },
                    onOpenSupport = { nav.navigate(SupportRoute) },
                    onOpenCoaching = { nav.navigate(CoachingRoute) },
                    onOpenCoachingLesson = { nav.navigate(CoachingLessonRoute(it)) },
                    onOpenSettings = { nav.navigate(SettingsRoute) },
                )
            }
            composable<KidModeRoute> { entry ->
                val route = entry.toRoute<KidModeRoute>()
                KidTodayScreen(
                    childId = route.childId,
                    verifyPin = verifyPin,
                    onExit = leaveKidMode,
                    onOpenDuas = { nav.navigate(DuasRoute(route.childId, kidMode = true)) },
                    onOpenSalahLearning = { nav.navigate(SalahLearningRoute(route.childId, kidMode = true)) },
                    onOpenStory = { lessonId -> nav.navigate(SeerahLessonRoute(route.childId, lessonId, kidMode = true)) },
                    onOpenQuizzes = { nav.navigate(QuizzesRoute(route.childId, kidMode = true)) },
                    onOpenShop = { nav.navigate(KidShopRoute(route.childId)) },
                    onOpenGarden = { nav.navigate(GardenRoute(route.childId, kidMode = true)) },
                )
            }
            composable<QuranRoute> { entry ->
                val route = entry.toRoute<QuranRoute>()
                QuranScreen(
                    childId = route.childId,
                    verifyPin = verifyPin,
                    onBack = { nav.popBackStack() },
                    onOpenPath = { nav.navigate(QuranPathRoute(route.childId)) },
                    onOpenGarden = { nav.navigate(GardenRoute(route.childId, kidMode = false)) },
                )
            }
            composable<GoodDeedsRoute> { entry ->
                GoodDeedsScreen(childId = entry.toRoute<GoodDeedsRoute>().childId, verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<DuasRoute> { entry ->
                val route = entry.toRoute<DuasRoute>()
                DuasScreen(childId = route.childId, kidMode = route.kidMode, verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<SalahLearningRoute> { entry ->
                val route = entry.toRoute<SalahLearningRoute>()
                SalahLearningScreen(childId = route.childId, kidMode = route.kidMode, verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<QuranPathRoute> { entry ->
                QuranPathScreen(childId = entry.toRoute<QuranPathRoute>().childId, onBack = { nav.popBackStack() })
            }
            composable<SeerahRoute> { entry ->
                val route = entry.toRoute<SeerahRoute>()
                SeerahLibraryScreen(
                    childId = route.childId,
                    onBack = { nav.popBackStack() },
                    onOpenLesson = { nav.navigate(SeerahLessonRoute(route.childId, it, kidMode = false)) },
                    onOpenQuizzes = { nav.navigate(QuizzesRoute(route.childId, kidMode = false)) },
                    onOpenGarden = { nav.navigate(GardenRoute(route.childId, kidMode = false)) },
                )
            }
            composable<SeerahLessonRoute> { entry ->
                val route = entry.toRoute<SeerahLessonRoute>()
                SeerahLessonScreen(
                    childId = route.childId,
                    lessonId = route.lessonId,
                    kidMode = route.kidMode,
                    verifyPin = verifyPin,
                    onBack = { nav.popBackStack() },
                )
            }
            composable<QuizzesRoute> { entry ->
                val route = entry.toRoute<QuizzesRoute>()
                QuizListScreen(
                    childId = route.childId,
                    kidMode = route.kidMode,
                    onOpenQuiz = { nav.navigate(QuizRoute(route.childId, it, route.kidMode)) },
                    onBack = { nav.popBackStack() },
                )
            }
            composable<QuizRoute> { entry ->
                val route = entry.toRoute<QuizRoute>()
                QuizScreen(childId = route.childId, quizId = route.quizId, kidMode = route.kidMode, onBack = { nav.popBackStack() })
            }
            composable<ReportRoute> { entry ->
                ReportScreen(weeksBack = entry.toRoute<ReportRoute>().weeksBack, verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<RemindersRoute> {
                ReminderSettingsScreen(verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<CoachingRoute> {
                CoachingScreen(onOpenLesson = { nav.navigate(CoachingLessonRoute(it)) }, onBack = { nav.popBackStack() })
            }
            composable<CoachingLessonRoute> { entry ->
                CoachingLessonScreen(entry.toRoute<CoachingLessonRoute>().lessonId, onBack = { nav.popBackStack() })
            }
            composable<SupportRoute> {
                SupportScreen(verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<SettingsRoute> {
                SettingsScreen(
                    verifyPin = verifyPin,
                    onBack = { nav.popBackStack() },
                    onOpenChild = { nav.navigate(ChildSettingsRoute(it)) },
                    onOpenStars = { nav.navigate(StarValuesRoute) },
                    onOpenCity = { nav.navigate(CityRoute) },
                    onOpenPin = { nav.navigate(ChangePinRoute) },
                    onOpenReminders = { nav.navigate(RemindersRoute) },
                    onOpenCoaching = { nav.navigate(CoachingRoute) },
                )
            }
            composable<ChildSettingsRoute> { entry ->
                ChildSettingsScreen(entry.toRoute<ChildSettingsRoute>().childId, verifyPin = verifyPin, onBack = { nav.popBackStack() })
            }
            composable<StarValuesRoute> { StarValuesScreen(verifyPin = verifyPin, onBack = { nav.popBackStack() }) }
            composable<CityRoute> { CitySettingsScreen(verifyPin = verifyPin, onBack = { nav.popBackStack() }) }
            composable<ChangePinRoute> { ChangePinScreen(verifyPin = verifyPin, onBack = { nav.popBackStack() }) }
            composable<ApprovalsRoute> {
                RewardsScreen(onBack = { nav.popBackStack() })
            }
            composable<GardenRoute> { entry ->
                val route = entry.toRoute<GardenRoute>()
                GardenScreen(childId = route.childId, kidMode = route.kidMode, onBack = { nav.popBackStack() })
            }
            composable<KidShopRoute> { entry ->
                KidShopScreen(entry.toRoute<KidShopRoute>().childId, onBack = { nav.popBackStack() })
            }
        }
    }
}

/** The typed route of the screens whose mode depends on it; null for the rest (all parent screens). */
private fun typedRoute(entry: NavBackStackEntry): Any? {
    val d = entry.destination
    return when {
        d.hasRoute<SalahLearningRoute>() -> entry.toRoute<SalahLearningRoute>()
        d.hasRoute<DuasRoute>() -> entry.toRoute<DuasRoute>()
        d.hasRoute<KidModeRoute>() -> entry.toRoute<KidModeRoute>()
        d.hasRoute<KidShopRoute>() -> entry.toRoute<KidShopRoute>()
        d.hasRoute<GardenRoute>() -> entry.toRoute<GardenRoute>()
        d.hasRoute<QuizzesRoute>() -> entry.toRoute<QuizzesRoute>()
        d.hasRoute<QuizRoute>() -> entry.toRoute<QuizRoute>()
        d.hasRoute<SeerahLessonRoute>() -> entry.toRoute<SeerahLessonRoute>()
        else -> null
    }
}
