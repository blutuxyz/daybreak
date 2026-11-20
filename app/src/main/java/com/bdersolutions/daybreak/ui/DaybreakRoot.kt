package com.bdersolutions.daybreak.ui

import androidx.compose.runtime.MutableState
import com.bdersolutions.daybreak.ui.components.DaybreakBottomBar
import com.bdersolutions.daybreak.ui.components.MainTab
import com.bdersolutions.daybreak.ui.assistant.DawnIntroOverlay
import com.bdersolutions.daybreak.ui.components.Surface
import androidx.compose.runtime.saveable.Saver
import com.bdersolutions.daybreak.ui.components.PushHost
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bdersolutions.daybreak.AppContainer
import com.bdersolutions.daybreak.BuildConfig
import com.bdersolutions.daybreak.R
import com.bdersolutions.daybreak.data.legal.TermsAcceptance
import com.bdersolutions.daybreak.data.notices.InstallSource
import com.bdersolutions.daybreak.data.notices.RemoteFeatures
import com.bdersolutions.daybreak.data.notices.RemoteSwitches
import com.bdersolutions.daybreak.data.notices.UpdateGate
import com.bdersolutions.daybreak.data.assistant.DawnNotice
import com.bdersolutions.daybreak.data.permissions.PermissionIntro
import com.bdersolutions.daybreak.ui.notices.ServerMessageSheet
import com.bdersolutions.daybreak.ui.notices.installSourceOf
import com.bdersolutions.daybreak.ui.permissions.PermissionsIntroScreen
import com.bdersolutions.daybreak.ui.update.UpdateRequiredRoute
import com.bdersolutions.daybreak.data.session.DaybreakSession
import com.bdersolutions.daybreak.data.branding.AppNaming
import com.bdersolutions.daybreak.data.account.Entitlement
import com.bdersolutions.daybreak.data.account.TrialOfferPolicy
import com.bdersolutions.daybreak.ui.account.LinkAccountScreen
import com.bdersolutions.daybreak.ui.account.DaybreakAccountScreen
import com.bdersolutions.daybreak.ui.account.DaybreakAccountViewModel
import com.bdersolutions.daybreak.ui.account.LocalAccess
import com.bdersolutions.daybreak.ui.account.LocalPlanPrices
import com.bdersolutions.daybreak.ui.account.LocalPlans
import com.bdersolutions.daybreak.ui.account.PlansLauncher
import com.bdersolutions.daybreak.ui.account.PlansSheet
import com.bdersolutions.daybreak.ui.account.TrialOfferSheet
import com.bdersolutions.daybreak.ui.update.UpdateAvailableHost
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.CompositionLocalProvider
import com.bdersolutions.daybreak.data.haptics.HapticEvent
import com.bdersolutions.daybreak.ui.haptics.LocalHaptics
import com.bdersolutions.daybreak.data.settings.AppLanguage
import com.bdersolutions.daybreak.data.settings.StartView
import com.bdersolutions.daybreak.ui.absences.AbsencesScreen
import com.bdersolutions.daybreak.ui.absences.AbsencesViewModel
import com.bdersolutions.daybreak.ui.debug.DebugScreen
import com.bdersolutions.daybreak.ui.debug.DebugViewModel
import com.bdersolutions.daybreak.ui.login.LoginScreen
import com.bdersolutions.daybreak.ui.legal.LocalLegalText
import com.bdersolutions.daybreak.ui.legal.TermsGateScreen
import com.bdersolutions.daybreak.ui.login.LoginViewModel
import com.bdersolutions.daybreak.data.update.ReleaseInfo
import com.bdersolutions.daybreak.ui.account.AccountScreen
import com.bdersolutions.daybreak.ui.account.AccountViewModel
import com.bdersolutions.daybreak.ui.messages.MessagesScreen
import com.bdersolutions.daybreak.ui.messages.MessagesViewModel
import com.bdersolutions.daybreak.ui.settings.SettingsPage
import com.bdersolutions.daybreak.ui.settings.currentAppLanguage
import com.bdersolutions.daybreak.ui.upcoming.UpcomingScreen
import com.bdersolutions.daybreak.ui.upcoming.UpcomingViewModel
import com.bdersolutions.daybreak.ui.settings.SettingsPageHost
import com.bdersolutions.daybreak.ui.settings.SettingsScreen
import com.bdersolutions.daybreak.ui.settings.SettingsViewModel
import com.bdersolutions.daybreak.ui.timetable.LessonFocus
import com.bdersolutions.daybreak.ui.timetable.TimetableScreen
import com.bdersolutions.daybreak.ui.components.LocalAppTitle
import com.bdersolutions.daybreak.ui.theme.DaybreakTheme
import com.bdersolutions.daybreak.ui.timetable.TimetableViewModel
import com.bdersolutions.daybreak.data.tutorial.TutorialProgress
import com.bdersolutions.daybreak.ui.tutorial.TutorialScreen
import com.bdersolutions.daybreak.ui.assistant.AssistantScreen
import com.bdersolutions.daybreak.ui.assistant.AssistantViewModel
import java.time.LocalDate
import java.util.Locale

/**
 * What the app shows, in order: the terms first, then the update gate, then the introduction (once, for
 * everyone, also for users who were already signed in), then the required Daybreak account (after the WebUntis
 * login, for everyone who has none or whose login is not linked yet), then the app itself. The full-screen
 * "new version" page and the "Daybreak AI is now Dawn" page come on top of the app.
 */
private enum class AppStage { TERMS, UPDATE_REQUIRED, TUTORIAL, PERMISSIONS, LINK_ACCOUNT, APP }

/**
 * Entry point of the Compose tree. Settings are observed here so that theme, accent,
 * dark mode and motion update live when the user changes them.
 */
@Composable
fun DaybreakApp(
    container: AppContainer,
    initialDate: LocalDate? = null,
    openPage: SettingsPage? = null,
    startMode: Int? = null,
    openSearch: Boolean = false,
) {
    val storedSettings by container.settingsRepository.settings.collectAsStateWithLifecycle()
    // What the plan allows. Locked looks (accent palettes, AMOLED black) fall back to the free ones.
    val access by container.access.collectAsStateWithLifecycle()
    val settings = remember(storedSettings, access) { access.apply(storedSettings) }
    val acceptedVersion by container.termsStore.acceptedVersion.collectAsStateWithLifecycle()
    // The text shown and accepted: the server's copy when it is at least as new as the shipped one, else the shipped copy.
    val appLanguageCode = if (currentAppLanguage() == AppLanguage.GERMAN) "de" else "en"
    // Done while composing, so the first frame already reads the text in the right language; remember must return
    // a value (lint), hence the language.
    remember(appLanguageCode) {
        container.legalTexts.setLanguage(appLanguageCode)
        appLanguageCode
    }
    val legal by container.legalTexts.current.collectAsStateWithLifecycle()
    val planPrices by container.planPrices.current.collectAsStateWithLifecycle()
    val termsAccepted = TermsAcceptance.covers(acceptedVersion, legal.version)
    val appTitle = AppNaming.resolve(access.allows(Entitlement.APP_NAME), settings.appNamePreset, settings.customAppName)
    // The minimum version comes from the last answer of the update server, so it also holds offline.
    val serverStatus by container.serverNotices.status.collectAsStateWithLifecycle()
    // The developer's switches (see RemoteSwitches): each one can turn a part of the app off remotely.
    val remote = serverStatus?.switches ?: RemoteSwitches()
    val updateRequired = container.updateManager.isConfigured && UpdateGate.isRequired(
        installedVersionCode = container.updateManager.currentVersionCode,
        requiredVersionCode = serverStatus?.minVersionCode,
        switches = remote,
    )
    val tutorialVersion by container.tutorialStore.completedVersion.collectAsStateWithLifecycle()
    // Every phone needs a Daybreak account, and the WebUntis login that is signed in is linked to it. The page
    // waits for the WebUntis login (so it can connect it) and cannot be put off.
    val session by container.sessionStore.session.collectAsStateWithLifecycle()
    val account by container.accountManager.snapshot.collectAsStateWithLifecycle()
    val sessionKey = session?.let { "${it.server}|${it.school}|${it.studentId}" }
    // After the page says it is done, this run does not ask again; the stored marker covers the next starts.
    var linkPassed by remember(sessionKey) { mutableStateOf(false) }
    // Signing out of the Daybreak account makes it required again straight away, not only at the next start.
    LaunchedEffect(account.signedIn) {
        if (!account.signedIn) linkPassed = false
    }
    val linkKnown = account.signedIn && sessionKey != null && container.accountPrefs.isLinked(sessionKey)
    val needsAccountLink = container.accountAvailable && session != null && !linkKnown && !linkPassed
    // The permissions are asked once, at the first launch, before anything else (see PermissionsIntroScreen).
    val permissionContext = LocalContext.current
    var permissionSteps by remember {
        mutableStateOf(
            if (container.permissionIntroStore.isDone()) {
                emptyList()
            } else {
                PermissionIntro.neededSteps(
                    notificationsAllowed = Build.VERSION.SDK_INT < 33 ||
                        ContextCompat.checkSelfPermission(permissionContext, Manifest.permission.POST_NOTIFICATIONS) ==
                        PackageManager.PERMISSION_GRANTED,
                    needsNotificationPermission = Build.VERSION.SDK_INT >= 33,
                    sideloaded = installSourceOf(permissionContext) == InstallSource.SIDELOADED,
                    updatesConfigured = container.updateManager.isConfigured,
                    canInstallUnknownApps = container.updateManager.installer.canInstall(),
                ).also { if (it.isEmpty()) container.permissionIntroStore.markDone() }
            },
        )
    }
    val stage = when {
        !termsAccepted -> AppStage.TERMS
        updateRequired -> AppStage.UPDATE_REQUIRED
        !TutorialProgress.isDone(tutorialVersion) -> AppStage.TUTORIAL
        permissionSteps.isNotEmpty() -> AppStage.PERMISSIONS
        needsAccountLink -> AppStage.LINK_ACCOUNT
        else -> AppStage.APP
    }

    // Like every other network call, the server is asked only after the terms are accepted, and again
    // each time the app comes back to the front, so a new minimum version reaches a phone that is open.
    val scope = rememberCoroutineScope()
    // Asked again whenever the phone comes online, so a start without a connection heals itself.
    val online by container.networkMonitor.online.collectAsStateWithLifecycle()
    LaunchedEffect(termsAccepted, online) {
        if (termsAccepted && online) container.serverNotices.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        if (termsAccepted) scope.launch { container.serverNotices.refresh() }
    }

    CompositionLocalProvider(
        LocalHaptics provides container.haptics,
        LocalAppTitle provides appTitle,
        LocalAccess provides access,
        LocalLegalText provides legal,
        LocalPlanPrices provides planPrices,
    ) {
        DaybreakTheme(settings = settings) {
            // Nothing of the app runs behind the gates: no login screen, no sync prompts, no update check.
            Crossfade(targetState = stage, label = "appStage") { current ->
                when (current) {
                    AppStage.TERMS -> TermsGateScreen(
                        isUpdate = TermsAcceptance.isUpdate(acceptedVersion, legal.version),
                        onAccept = { container.termsStore.accept(legal.version) },
                        onLanguageChange = { language ->
                            container.settingsRepository.setLanguage(language)
                            container.lessonNotificationManager.ensureChannel()
                            AppCompatDelegate.setApplicationLocales(
                                LocaleListCompat.forLanguageTags(Locale.forLanguageTag(language.tag).toLanguageTag()),
                            )
                        },
                    )

                    AppStage.UPDATE_REQUIRED -> UpdateRequiredRoute(
                        manager = container.updateManager,
                        requiredVersionName = serverStatus?.minVersionName ?: "",
                    )

                    AppStage.TUTORIAL -> TutorialScreen(
                        settingsRepository = container.settingsRepository,
                        onFinish = {
                            container.tutorialStore.complete()
                            // New installs meet the new name in the introduction, so they do not need the notice.
                            // Everyone who had the app before (an updated install) still gets it.
                            val info = permissionContext.packageManager.getPackageInfo(permissionContext.packageName, 0)
                            val fresh = DawnNotice.isFreshInstall(info.firstInstallTime, info.lastUpdateTime) && !container.sessionStore.isLoggedIn()
                            if (fresh) container.dawnIntroStore.markShown()
                        },
                    )

                    AppStage.PERMISSIONS -> PermissionsIntroScreen(
                        steps = permissionSteps,
                        canInstallUnknownApps = { container.updateManager.installer.canInstall() },
                        onNotificationAnswered = { granted ->
                            if (!granted) container.settingsRepository.setNotificationsEnabled(false)
                        },
                        onDone = {
                            container.permissionIntroStore.markDone()
                            permissionSteps = emptyList()
                        },
                    )

                    AppStage.LINK_ACCOUNT -> LinkAccountScreen(
                        session = session!!,
                        viewModel = viewModel(factory = DaybreakAccountViewModel.Factory(container)),
                        onDone = { linkPassed = true },
                    )

                    AppStage.APP -> DaybreakRoot(
                        container = container,
                        initialDate = initialDate,
                        openPage = openPage,
                        startMode = startMode,
                        openSearch = openSearch,
                    )
                }
            }
            // A message waits while the "new version" page is up, so the two never cover each other.
            val updateShowing by container.updatePageVisible.collectAsStateWithLifecycle()
            if (stage == AppStage.APP && remote.messages && !updateShowing) ServerMessageSheet(notices = container.serverNotices, onVisibleChange = { container.noticeSheetVisible.value = it })
            // "A new version is available. Download it?" over the whole app, on every launch and every check.
            val updatePageEnabled = stage == AppStage.APP && remote.updates
            UpdateAvailableHost(
                manager = container.updateManager,
                enabled = updatePageEnabled,
                checkAtLaunch = settings.autoCheckUpdates,
                onVisibleChange = { container.updatePageVisible.value = it },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DaybreakRoot(
    container: AppContainer,
    initialDate: LocalDate? = null,
    openPage: SettingsPage? = null,
    startMode: Int? = null,
    openSearch: Boolean = false,
) {
    val session by container.sessionStore.session.collectAsStateWithLifecycle()
    val motion = MaterialTheme.motionScheme
    // A swell when signing in succeeds. Opening the app while already signed in stays silent.
    val haptics = LocalHaptics.current
    var wasLoggedOut by remember { mutableStateOf(session == null) }
    LaunchedEffect(session == null) {
        if (session != null && wasLoggedOut) haptics.perform(HapticEvent.LOGIN_SUCCESS)
        wasLoggedOut = session == null
    }
    AnimatedContent(
        targetState = session,
        contentKey = { it?.studentId ?: 0L },
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            (
                fadeIn(motion.slowEffectsSpec<Float>()) +
                    scaleIn(
                        animationSpec = motion.defaultSpatialSpec(),
                        initialScale = 0.94f,
                    )
                )
                .togetherWith(
                    fadeOut(motion.fastEffectsSpec<Float>()) +
                        scaleOut(
                            animationSpec = motion.fastSpatialSpec(),
                            targetScale = 1.02f,
                        ),
                )
                .using(SizeTransform(clip = false))
        },
        label = "session",
    ) { currentSession ->
        if (currentSession == null) {
            val loginViewModel: LoginViewModel = viewModel(
                factory = LoginViewModel.Factory(container),
            )
            LoginScreen(viewModel = loginViewModel)
        } else {
            LoggedInContent(
                container = container,
                session = currentSession,
                initialDate = initialDate,
                openPage = openPage,
                startMode = startMode,
                openSearch = openSearch,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LoggedInContent(
    container: AppContainer,
    session: DaybreakSession,
    initialDate: LocalDate?,
    openPage: SettingsPage?,
    startMode: Int?,
    openSearch: Boolean,
) {
    // Tapping the "update available" notification lands on the Updates screen.
    var selectedTab by rememberSaveable { mutableIntStateOf(if (openPage != null) MainTab.MORE else MainTab.TIMETABLE) }
    // The full-screen page pushed over the tabs (a settings page, Upcoming, Account, Messages or
    // the debug log), if any. All of them slide in alike through one PushHost.
    var destination by rememberSaveable(stateSaver = DestinationSaver) {
        mutableStateOf<Destination?>(openPage?.let { Destination.Settings(it) })
    }
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle()

    // The full-screen "new version" page is on top while it shows; the pop-ups below wait for it.
    val updatePageVisible by container.updatePageVisible.collectAsStateWithLifecycle()
    val noticeShowing by container.noticeSheetVisible.collectAsStateWithLifecycle()

    // The Daybreak account: the plan (what is locked), the plans sheet, and the thank-you offer for people
    // who paid through Ko-fi before 2.0 (three months of Pro).
    val accountViewModel: DaybreakAccountViewModel = viewModel(factory = DaybreakAccountViewModel.Factory(container))
    val account by accountViewModel.snapshot.collectAsStateWithLifecycle()
    val accountFlow by accountViewModel.state.collectAsStateWithLifecycle()
    var plansFor by rememberPlansRequest()
    val plansLauncher = remember { PlansLauncher { feature -> plansFor = PlansRequest(feature) } }
    var trialDismissedAt by remember { mutableStateOf(container.accountPrefs.trialDismissedAt) }
    val trialPrompt = TrialOfferPolicy.prompt(
        offered = account.state?.proTrial?.offered == true,
        dismissedAtMillis = trialDismissedAt,
        nowMillis = System.currentTimeMillis(),
    )
    var trialSheetOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { accountViewModel.refresh() }
    LaunchedEffect(accountFlow.trialStarted) {
        if (accountFlow.trialStarted) haptics.perform(HapticEvent.UPDATE_READY)
    }
    val dismissTrial = {
        trialSheetOpen = false
        if (container.accountPrefs.trialDismissedAt == null) {
            val now = System.currentTimeMillis()
            container.accountPrefs.trialDismissedAt = now
            trialDismissedAt = now
        }
    }

    // The assistant shows when the server offers it and the developer's switch ("assistant") is on.
    var assistantOffered by remember { mutableStateOf(false) }
    val online by container.networkMonitor.online.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    // Asked when the app starts, whenever the phone comes online, and when the app comes back to the front.
    LaunchedEffect(online) { assistantOffered = container.assistantApi?.models() != null }
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        scope.launch { assistantOffered = container.assistantApi?.models() != null }
    }
    val assistantShown = assistantOffered && container.serverNotices.featureOn(RemoteFeatures.ASSISTANT)
    // The one-time full-screen page "Daybreak AI is now Dawn" for people who already used the app.
    var showDawnIntro by remember { mutableStateOf(container.dawnIntroStore.needsNotice()) }
    val openAssistant: (() -> Unit)? = if (assistantShown) {
        { destination = Destination.Main(MainPage.ASSISTANT) }
    } else {
        null
    }

    // The thank-you popup comes up once, when nothing else is covering the app (and not under the Dawn page).
    val dawnPageUp = showDawnIntro && assistantShown
    LaunchedEffect(trialPrompt, dawnPageUp, updatePageVisible, noticeShowing) {
        if (trialPrompt == TrialOfferPolicy.Prompt.POPUP && !dawnPageUp && !updatePageVisible && !noticeShowing && !trialSheetOpen) {
            delay(1_500)
            trialSheetOpen = true
        }
    }

    val timetableViewModel: TimetableViewModel = viewModel(
        key = "timetable_${session.studentId}",
        factory = TimetableViewModel.Factory(container),
    )
    val settingsViewModel: SettingsViewModel = viewModel(
        key = "settings_${session.studentId}",
        factory = SettingsViewModel.Factory(container),
    )

    val motion = MaterialTheme.motionScheme
    val closePage = {
        haptics.perform(HapticEvent.BACK)
        destination = null
    }
    // A lesson to show in the timetable, asked for from a card in the assistant: the page slides away,
    // the Timetable tab comes up at that day and opens the lesson.
    var lessonFocus by remember { mutableStateOf<LessonFocus?>(null) }
    val openLesson = { focus: LessonFocus ->
        haptics.perform(HapticEvent.TAP)
        lessonFocus = focus
        if (selectedTab != MainTab.TIMETABLE) selectedTab = MainTab.TIMETABLE
        destination = null
    }
    CompositionLocalProvider(LocalPlans provides plansLauncher) {
    Box(modifier = Modifier.fillMaxSize()) {
      PushHost(
        page = destination,
        onBack = closePage,
        base = {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                // The content fades out just above the bar instead of ending in a straight edge.
                val fadeColor = MaterialTheme.colorScheme.surface
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val fade = 32.dp.toPx()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(fadeColor.copy(alpha = 0f), fadeColor),
                                    startY = -fade,
                                    endY = 0f,
                                ),
                                topLeft = Offset(0f, -fade),
                                size = Size(size.width, fade),
                            )
                        }
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    DaybreakBottomBar(
                        selectedTab = selectedTab,
                        onSelect = {
                            if (it != selectedTab) haptics.perform(HapticEvent.TAB_SWITCH)
                            selectedTab = it
                        },
                    )
                }
            },
        ) { innerPadding ->
            AnimatedContent(
                targetState = selectedTab,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                transitionSpec = {
                    val direction = if (targetState > initialState) 1 else -1
                    val slide = motion.defaultSpatialSpec<IntOffset>()
                    val scale = motion.fastSpatialSpec<Float>()
                    val fade = motion.fastEffectsSpec<Float>()
                    (
                        slideInHorizontally(slide) { width -> direction * width / 8 } +
                            fadeIn(fade) +
                            scaleIn(scale, initialScale = 0.98f)
                        )
                        .togetherWith(
                            slideOutHorizontally(slide) { width -> -direction * width / 8 } +
                                fadeOut(fade),
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "tabContent",
            ) { tab ->
                when (tab) {
                    MainTab.TIMETABLE -> TimetableScreen(
                        viewModel = timetableViewModel,
                        initialDate = initialDate,
                        initialMode = startMode
                            ?: if (initialDate == null && settings.startView == StartView.WEEK) 1 else 0,
                        openSearchOnStart = openSearch,
                        onOpenUpcoming = { destination = Destination.Main(MainPage.UPCOMING) },
                        onOpenAssistant = openAssistant,
                        focus = lessonFocus,
                        onFocusHandled = { lessonFocus = null },
                    )

                    MainTab.ABSENCES -> {
                        val absencesViewModel: AbsencesViewModel = viewModel(
                            key = "absences_${session.studentId}",
                            factory = AbsencesViewModel.Factory(container),
                        )
                        AbsencesScreen(viewModel = absencesViewModel)
                    }

                    else -> SettingsScreen(
                        viewModel = settingsViewModel,
                        onOpenDebug = { destination = Destination.Debug },
                        onOpenPage = { destination = Destination.Settings(it) },
                        onOpenAccount = { destination = Destination.Main(MainPage.ACCOUNT) },
                        onOpenDaybreakAccount = { destination = Destination.Main(MainPage.DAYBREAK_ACCOUNT) },
                        showTrialBanner = trialPrompt == TrialOfferPolicy.Prompt.BANNER,
                        trialBusy = accountFlow.busy,
                        trialError = accountFlow.error,
                        onAcceptTrial = accountViewModel::acceptTrial,
                        onOpenMessages = { destination = Destination.Main(MainPage.MESSAGES) },
                        onOpenAssistant = openAssistant,
                        onOpenTutorial = { destination = Destination.Tutorial },
                    )
                }
            }
        }

        },
      ) { page ->
        when (page) {
            is Destination.Settings -> SettingsPageHost(
                page = page.page,
                viewModel = settingsViewModel,
                onBack = closePage,
            )

            Destination.Tutorial -> TutorialScreen(
                settingsRepository = container.settingsRepository,
                onFinish = closePage,
                onClose = closePage,
            )

            Destination.Debug -> DebugScreen(
                viewModel = viewModel(factory = DebugViewModel.Factory(container)),
                onBack = closePage,
            )

            is Destination.Main -> when (page.page) {
                MainPage.UPCOMING -> {
                    val upcomingViewModel: UpcomingViewModel = viewModel(
                        key = "upcoming_${session.studentId}",
                        factory = UpcomingViewModel.Factory(container),
                    )
                    // The view model outlives the page: opening it again after a while reads the lists again.
                    LaunchedEffect(upcomingViewModel) { upcomingViewModel.refreshIfStale() }
                    UpcomingScreen(viewModel = upcomingViewModel, onBack = closePage)
                }

                MainPage.ACCOUNT -> {
                    val noticesViewModel: AccountViewModel = viewModel(
                        key = "account_${session.studentId}",
                        factory = AccountViewModel.Factory(container),
                    )
                    LaunchedEffect(noticesViewModel) { noticesViewModel.refreshIfStale() }
                    AccountScreen(session = session, viewModel = noticesViewModel, onBack = closePage)
                }

                MainPage.DAYBREAK_ACCOUNT -> DaybreakAccountScreen(
                    session = session,
                    viewModel = accountViewModel,
                    onBack = closePage,
                    onOpenPlans = { plansFor = PlansRequest(null) },
                    onManageSubscription = {
                        scope.launch {
                            when (val result = container.accountManager.portalUrl()) {
                                is com.bdersolutions.daybreak.data.account.ApiResult.Ok -> com.bdersolutions.daybreak.ui.account.openUrl(context, result.value)
                                is com.bdersolutions.daybreak.data.account.ApiResult.Fail -> plansFor = PlansRequest(null)
                            }
                        }
                    },
                )

                MainPage.ASSISTANT -> AssistantScreen(
                    viewModel = viewModel(
                        key = "assistant_${session.studentId}",
                        factory = AssistantViewModel.Factory(container),
                    ),
                    onBack = closePage,
                    onOpenLesson = openLesson,
                )

                MainPage.MESSAGES -> {
                    val messagesViewModel: MessagesViewModel = viewModel(
                        key = "messages_${session.studentId}",
                        factory = MessagesViewModel.Factory(container),
                    )
                    LaunchedEffect(messagesViewModel) { messagesViewModel.refreshIfStale() }
                    MessagesScreen(viewModel = messagesViewModel, onBack = closePage)
                }
            }
        }
      }

        plansFor?.let { request ->
            PlansSheet(
                feature = request.feature,
                access = account.access,
                signedIn = account.signedIn,
                plansPageUrl = BuildConfig.UPDATE_API_URL.takeIf { it.isNotBlank() }?.let { "$it/subscribe" },
                onCheckout = { plan -> container.accountManager.checkoutUrl(plan) },
                onPortal = { container.accountManager.portalUrl() },
                onOpenAccount = {
                    plansFor = null
                    destination = Destination.Main(MainPage.DAYBREAK_ACCOUNT)
                },
                onDismiss = { plansFor = null },
            )
        }

        if (trialSheetOpen && !updatePageVisible && !noticeShowing) {
            TrialOfferSheet(
                busy = accountFlow.busy,
                error = accountFlow.error,
                started = accountFlow.trialStarted,
                onAccept = accountViewModel::acceptTrial,
                onLater = dismissTrial,
            )
        }

        if (showDawnIntro && assistantShown && !updatePageVisible && !noticeShowing) {
            DawnIntroOverlay(
                onTry = {
                    container.dawnIntroStore.markShown()
                    showDawnIntro = false
                    openAssistant?.invoke()
                },
                onLater = {
                    container.dawnIntroStore.markShown()
                    showDawnIntro = false
                },
            )
        }
    }
    }
}

/** Pages that are not settings but open over the tabs the same way. */
private enum class MainPage { UPCOMING, ACCOUNT, DAYBREAK_ACCOUNT, MESSAGES, ASSISTANT }

/** A locked feature the person tapped (null: just the plans), for the plans sheet. */
private data class PlansRequest(val feature: Entitlement?)

/** A full-screen page pushed over the tabs. */
private sealed interface Destination {
    data class Settings(val page: SettingsPage) : Destination
    data class Main(val page: MainPage) : Destination
    data object Debug : Destination
    data object Tutorial : Destination
}

/** Keeps the open page across configuration changes and process death, as a short text. */
private val DestinationSaver = Saver<Destination?, String>(
    save = { destination ->
        when (destination) {
            is Destination.Settings -> "S:${destination.page.name}"
            is Destination.Main -> "M:${destination.page.name}"
            Destination.Debug -> "D"
            Destination.Tutorial -> "T"
            null -> ""
        }
    },
    restore = { saved ->
        when {
            saved == "D" -> Destination.Debug
            saved == "T" -> Destination.Tutorial
            saved.startsWith("S:") -> SettingsPage.entries.firstOrNull { it.name == saved.drop(2) }?.let { Destination.Settings(it) }
            saved.startsWith("M:") -> MainPage.entries.firstOrNull { it.name == saved.drop(2) }?.let { Destination.Main(it) }
            else -> null
        }
    },
)

/** Keeps the open plans sheet (and the feature that opened it) across a rotation or a recreated Activity. */
private val PlansRequestSaver: Saver<MutableState<PlansRequest?>, Any> = Saver(
    save = { state -> arrayListOf<String>().also { list -> state.value?.let { list += it.feature?.name.orEmpty() } } },
    restore = { saved ->
        val name = (saved as? List<*>)?.firstOrNull() as? String
        mutableStateOf(
            if (name == null) null else PlansRequest(name.takeIf { it.isNotEmpty() }?.let { runCatching { Entitlement.valueOf(it) }.getOrNull() }),
        )
    },
)

@Composable
private fun rememberPlansRequest(): MutableState<PlansRequest?> =
    rememberSaveable(saver = PlansRequestSaver) { mutableStateOf<PlansRequest?>(null) }
