package com.himinima.aetherbrowser

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.himinima.aetherbrowser.data.BookmarkStore
import com.himinima.aetherbrowser.data.HeaderButton
import com.himinima.aetherbrowser.data.HeaderHoldAction
import com.himinima.aetherbrowser.data.SearchEngine
import com.himinima.aetherbrowser.data.Downloads
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.download.DownloadWatchService
import com.himinima.aetherbrowser.net.AdBlocker
import com.himinima.aetherbrowser.ui.*
import com.himinima.aetherbrowser.ui.hapticClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun BrowserRoot(
    incomingUrl: String?,
    onConsumeIncoming: () -> Unit,
    focusSearch: Boolean = false,
    onFocusConsumed: () -> Unit = {},
    voiceSearch: Boolean = false,
    onVoiceConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    val host = remember { android.widget.FrameLayout(context) }

    val controller: TabsController = remember {
        val ctrl = TabsController(context, host)
        ctrl.dropDuplicateEmptyTabs()
        runCatching {
            val saved = com.himinima.aetherbrowser.data.SessionStore.tabs().filter { it.url.isNotBlank() }
            saved.forEachIndexed { i, entry ->
                if (i == 0) {
                    ctrl.activeTab?.let { first ->
                        first.url = entry.url
                        first.title = entry.title
                    }
                } else {
                    ctrl.newTab(entry.url, activate = false).title = entry.title
                }
            }
        }
        ctrl
    }

    var showHome by remember { mutableStateOf(true) }
    var addressText by remember { mutableStateOf("") }
    var editingAddress by remember { mutableStateOf(false) }

    var sheet by remember { mutableStateOf(Sheet.NONE) }
    var bookmarkVersion by remember { mutableIntStateOf(0) }
    var downloadsActive by remember { mutableIntStateOf(0) }
    var engine by remember { mutableStateOf(Settings.engine) }
    var headerButton by remember { mutableStateOf(Settings.headerButton) }
    var holdEnabled by remember { mutableStateOf(Settings.headerHoldEnabled) }
    var holdAction by remember { mutableStateOf(Settings.headerHoldAction) }
    var leftAnchor by remember { mutableStateOf(IntOffset.Zero) }
    var holdTip by remember { mutableStateOf(false) }
    var darkMode by remember { mutableStateOf(Settings.isDark(context)) }

    val snapshotImage = remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var toolsOpen by remember { mutableStateOf(false) }
    var toolsHover by remember { mutableStateOf<Int?>(null) }
    var pendingDownload by remember { mutableStateOf<PendingDownload?>(null) }
    var downloadToast by remember { mutableStateOf<String?>(null) }
    var linkTap by remember { mutableStateOf<LinkTap?>(null) }
    var findState by remember { mutableStateOf(FindState()) }
    var credsHost by remember { mutableStateOf<String?>(null) }
    var credsFilled by remember { mutableStateOf(false) }
    var searchFocusTick by remember { mutableIntStateOf(0) }
    var incognitoMode by remember { mutableStateOf(false) }
    var savedNotice by remember { mutableStateOf<String?>(null) }
    var burning by remember { mutableStateOf(false) }
    var magicLamp by remember { mutableIntStateOf(0) }
    var lampOrigin by remember { mutableStateOf(IntOffset.Zero) }
    var mediaDismissed by remember { mutableStateOf(false) }
    var updateAvailable by remember { mutableStateOf<ReleaseInfo?>(null) }

    val tab = controller.activeTab
    val nowPlaying = controller.nowPlaying
    // свайп убрал плеер: показываем его снова, когда сменился трек или возобновилось воспроизведение
    LaunchedEffect(nowPlaying?.title, nowPlaying?.playing) {
        if (nowPlaying == null || nowPlaying.playing) mediaDismissed = false
    }

    LaunchedEffect(darkMode, Settings.sitesDarkMode, tab?.id, tab?.url) {
        controller.sitesDark = darkMode && Settings.sitesDarkMode
        tab?.let { controller.applySiteTheme(it) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            downloadsActive = withContext(Dispatchers.IO) {
                runCatching { Downloads.activeCount(context) }.getOrDefault(0)
            }
            delay(2000)
        }
    }

    LaunchedEffect(Unit) {
        updateAvailable = UpdateChecker.checkOnLaunch(context)
    }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val statusTopPx = WindowInsets.statusBars.getTop(density)

    LaunchedEffect(controller, controller.tabs.size, tab?.url, tab?.title) {
        controller.onPageSnapshot = { bmp ->
            if (!showHome && bmp != null) {
                snapshotImage.value = bmp.asImageBitmap()
            }
        }
        controller.onScrollDelta = { dy ->
            if (!showHome && toolsOpen && kotlin.math.abs(dy) > 4) toolsOpen = false
        }
        controller.onDownloadRequest = { req -> pendingDownload = req }
        controller.onLinkLongPress = { tap -> linkTap = tap }
        controller.onNewWindowUrl = { url ->
            controller.newTab(url, activate = true)
            showHome = false
            addressText = url
        }
        controller.onPasswordPrompt = { host ->
            credsHost = host
            credsFilled = false
        }
        controller.onPasswordSaved = { host, user ->
            savedNotice = if (user.isBlank()) "Пароль сохранён для $host" else "Пароль сохранён: $user"
            credsHost = null
        }
    }

    LaunchedEffect(savedNotice) {
        if (savedNotice != null) {
            delay(4000)
            savedNotice = null
        }
    }

    LaunchedEffect(downloadToast) {
        if (downloadToast != null) {
            delay(2000)
            downloadToast = null
        }
    }

    LaunchedEffect(controller.tabs.size, tab?.url, tab?.title) {
        runCatching {
            com.himinima.aetherbrowser.data.SessionStore.saveTabs(
                controller.tabs.map {
                    com.himinima.aetherbrowser.data.TabEntry(
                        id = it.id,
                        url = it.url,
                        title = if (it.pageTitle.isNotBlank()) it.pageTitle else it.title,
                        updatedAt = System.currentTimeMillis()
                    )
                }
            )
        }
    }

    LaunchedEffect(showHome) {
        host.visibility = if (showHome) android.view.View.GONE else android.view.View.VISIBLE
    }

    LaunchedEffect(incognitoMode) {
        controller.incognitoSession = incognitoMode
    }

    LaunchedEffect(focusSearch) {
        if (focusSearch) {
            showHome = true
            editingAddress = true
            toolsOpen = false
            sheet = Sheet.NONE
            searchFocusTick++
            onFocusConsumed()
        }
    }

    LaunchedEffect(editingAddress, searchFocusTick) {
        if (editingAddress) {
            delay(140)
            keyboard?.show()
        }
    }

    LaunchedEffect(incomingUrl) {
        val raw = incomingUrl ?: return@LaunchedEffect
        onConsumeIncoming()
        val target = raw.removePrefix("search:")
        val active = controller.activeTab ?: return@LaunchedEffect
        showHome = false
        controller.navigate(active, target)
        addressText = target
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        FileChooserHolder.deliver(result.data)
    }

    DisposableEffect(Unit) {
        FileChooserHolder.launcher = { intent -> runCatching { filePicker.launch(intent) } }
        onDispose {
            FileChooserHolder.launcher = null
            runCatching { controller.destroyAll() }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    LaunchedEffect(Unit) {
        if (activity == null) return@LaunchedEffect
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(activity, android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
            ) {
                permissionLauncher.launch(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS))
            }
        }
    }

    androidx.activity.compose.BackHandler(enabled = true) {
        when {
            // полноэкранный слой сайта: «Назад» выходит из полного экрана
            controller.fullscreenView != null -> controller.stopFullscreen()
            burning -> Unit
            // режим ввода адреса: сначала выходим из него и возвращаем название сайта
            editingAddress -> {
                editingAddress = false
                runCatching { focusManager.clearFocus() }
                keyboard?.hide()
            }
            sheet != Sheet.NONE -> sheet = Sheet.NONE
            !showHome && tab != null -> {
                if (!controller.goBack(tab)) {
                    controller.goHome(tab)
                    showHome = true
                    addressText = ""
                }
            }
            else -> activity?.finish()
        }
    }

    // Полноэкранный режим страницы: скрываем системные панели, при выходе возвращаем.
    val inPageFullscreen = controller.fullscreenView != null
    LaunchedEffect(inPageFullscreen) {
        runCatching {
            val w = activity?.window ?: return@LaunchedEffect
            val insets = androidx.core.view.WindowCompat.getInsetsController(w, w.decorView)
            if (inPageFullscreen) {
                insets.systemBarsBehavior =
                    androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                insets.hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            } else {
                insets.show(androidx.core.view.WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val text = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!text.isNullOrBlank()) {
            keyboard?.hide()
            addressText = text
            showHome = false
            controller.activeTab?.let { controller.navigate(it, TabsController.normalizeInput(text)) }
        }
    }

    fun startVoice() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Что найти?")
        }
        runCatching { voiceLauncher.launch(intent) }
    }

    LaunchedEffect(voiceSearch) {
        if (voiceSearch) {
            showHome = true
            onVoiceConsumed()
            // На холодном старте окно ещё может быть не в RESUMED — дожидаемся,
            // иначе запуск распознавания речи молча игнорируется.
            val lifecycle = (activity as? androidx.activity.ComponentActivity)?.lifecycle
            withTimeoutOrNull(1800) {
                while (lifecycle?.currentState?.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) != true) {
                    delay(50)
                }
            }
            delay(280)
            startVoice()
        }
    }

    fun submit(input: String) {
        if (input.isBlank()) return
        keyboard?.hide()
        editingAddress = false
        val url = TabsController.normalizeInput(input)
        showHome = false
        val target = controller.activeTab ?: return
        controller.navigate(target, url)
        addressText = url
    }

    fun openUrl(url: String) {
        keyboard?.hide()
        editingAddress = false
        showHome = false
        val target = controller.activeTab ?: return
        controller.navigate(target, url)
        addressText = url
    }

    androidx.compose.runtime.SideEffect {
        runCatching {
            val w = activity?.window ?: return@SideEffect
            val controller = androidx.core.view.WindowCompat.getInsetsController(w, w.decorView)
            controller.isAppearanceLightStatusBars = !darkMode
            controller.isAppearanceLightNavigationBars = !darkMode
        }
    }

    LaunchedEffect(tab?.id, showHome) {
        if (!showHome && tab != null) controller.setContentInsets(tab, 0, 0)
    }

    val claudeDark = LocalIsDark.current
    val topBarBg = claudeChromeBg()
    val contentBg = claudeContentBg()

    LaunchedEffect(claudeDark) {
        host.setPadding(0, 0, 0, 0)
        host.setBackgroundColor(contentBg.toArgb())
    }
    androidx.compose.runtime.SideEffect {
        val r = with(density) { 28.dp.toPx() }
        host.outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(view: android.view.View, outline: android.graphics.Outline) {
                val path = android.graphics.Path()
                val rect = android.graphics.RectF(0f, 0f, view.width.toFloat(), view.height.toFloat())
                val radii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
                path.addRoundRect(rect, radii, android.graphics.Path.Direction.CW)
                outline.setPath(path)
            }
        }
        host.clipToOutline = true
    }

    val glassBackdrop = rememberLayerBackdrop()

    // снимок сайта для размытия под нижней панелью и шторками (читается только в draw)
    val pageBackdropOnDraw: androidx.compose.ui.graphics.drawscope.ContentDrawScope.() -> Unit = remember {
        {
            val img = snapshotImage.value
            if (img != null) {
                drawImage(
                    image = img,
                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                )
            } else {
                drawRect(Color.White)
            }
        }
    }
    val pageBackdrop = rememberLayerBackdrop(onDraw = pageBackdropOnDraw)

    LaunchedEffect(showHome, tab?.id, tab?.url) {
        toolsOpen = false
        if (showHome) {
            snapshotImage.value = null
        }
    }
    LaunchedEffect(tab?.id, tab?.url) {
        if (!showHome) snapshotImage.value = null
    }
    LaunchedEffect(editingAddress) { if (editingAddress) toolsOpen = false }
    LaunchedEffect(sheet) { if (sheet != Sheet.NONE) toolsOpen = false }

    val activeBackdrop: com.kyant.backdrop.Backdrop =
        if (showHome) glassBackdrop else pageBackdrop

    fun hideKeyboard() {
        runCatching { focusManager.clearFocus() }
        keyboard?.hide()
        runCatching {
            val imm = context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
            val w = activity?.window ?: return@runCatching
            imm?.hideSoftInputFromWindow(w.decorView.windowToken, 0)
        }
    }

    fun openSheet(s: Sheet) {
        toolsOpen = false
        editingAddress = false
        hideKeyboard()
        sheet = s
    }

    // пункт мини-меню: 0 назад, 1 вперёд, 2 обновить, 3 на главную, 4 загрузки, 5 меню
    fun runTool(index: Int) {
        toolsOpen = false
        toolsHover = null
        when (index) {
            0 -> if (tab == null || !controller.goBack(tab)) showHome = true
            1 -> tab?.let { controller.goForward(it) }
            2 -> if (tab != null) {
                if (tab.state == PageState.LOADING) controller.stop(tab) else controller.reload(tab)
            }
            3 -> {
                tab?.let { controller.goHome(it) }
                showHome = true
                addressText = ""
                editingAddress = false
            }
            4 -> openSheet(Sheet.DOWNLOADS)
            5 -> openSheet(Sheet.MENU)
        }
    }

    fun runHoldAction(action: HeaderHoldAction) {
        when (action) {
            HeaderHoldAction.RELOAD -> tab?.let {
                if (it.state == PageState.LOADING) controller.stop(it) else controller.reload(it)
            }
            HeaderHoldAction.HOME -> {
                toolsOpen = false
                tab?.let { controller.goHome(it) }
                showHome = true
                addressText = ""
                editingAddress = false
                keyboard?.hide()
            }
            HeaderHoldAction.BACK -> if (tab != null && controller.goBack(tab)) {
                toolsOpen = false
                editingAddress = false
            }
            HeaderHoldAction.BOOKMARKS -> openSheet(Sheet.BOOKMARKS)
            HeaderHoldAction.TRANSLATE -> openSheet(Sheet.TRANSLATE)
            HeaderHoldAction.SETTINGS -> openSheet(Sheet.SETTINGS)
        }
    }

    Box(Modifier.fillMaxSize().background(topBarBg)) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalGlassBackdrop provides activeBackdrop,
            LocalSolidSheets provides showHome
        ) {

            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
                TopChrome(
                    tab = tab,
                    showHome = showHome,
                    engine = engine,
                    addressText = addressText,
                    editing = editingAddress,
                    searchFocusTick = searchFocusTick,
                    onEditingChange = { editingAddress = it },
                    onAddressText = { addressText = it },
                    onSubmit = { submit(addressText) },
                    bookmarkVersion = bookmarkVersion,
                    onBookmark = {
                        val url = tab?.url.orEmpty()
                        if (url.isNotBlank()) {
                            BookmarkStore.toggle(url, tab?.pageTitle?.ifBlank { url } ?: url)
                            bookmarkVersion++
                        }
                    },
                    toolsOpen = toolsOpen,
                    toolsHover = toolsHover,
                    leftAnchor = leftAnchor,
                    onToolsToggle = {
                        val next = !toolsOpen
                        if (next) {
                            editingAddress = false
                            hideKeyboard()
                        }
                        toolsHover = null
                        toolsOpen = next
                    },
                    onToolsHoldOpen = {
                        editingAddress = false
                        hideKeyboard()
                        toolsHover = null
                        toolsOpen = true
                    },
                    onToolsHover = { toolsHover = it },
                    onToolsPick = { idx ->
                        if (idx == null) toolsHover = null else runTool(idx)
                    },
                    headerButton = headerButton,
                    onHeaderButton = { btn ->
                        when (btn) {
                            HeaderButton.DOWNLOADS -> openSheet(Sheet.DOWNLOADS)
                            HeaderButton.TABS -> openSheet(Sheet.TABS)
                            HeaderButton.HISTORY -> openSheet(Sheet.HISTORY)
                            HeaderButton.NEW_TAB -> {
                                keyboard?.hide()
                                editingAddress = false
                                toolsOpen = false
                                controller.newTab()
                                showHome = true
                                addressText = ""
                            }
                        }
                    },
                    downloadsActive = downloadsActive,
                    onDownloads = { openSheet(Sheet.DOWNLOADS) },
                    onTabs = { openSheet(Sheet.TABS) },
                    onHistory = { openSheet(Sheet.HISTORY) },
                    onVoiceSearch = { hideKeyboard(); startVoice() },
                    holdEnabled = holdEnabled,
                    onHold = { runHoldAction(holdAction) },
                    onHoldTip = { holdTip = it },
                    onLeftAnchor = { leftAnchor = it },
                    downloadToast = downloadToast,
                    onDownloadToastClick = { openSheet(Sheet.DOWNLOADS); downloadToast = null },
                    media = if (mediaDismissed) null else nowPlaying,
                    onMediaPrev = { controller.mediaPrev() },
                    onMediaToggle = { controller.mediaToggle() },
                    onMediaNext = { controller.mediaNext() },
                    onMediaDismiss = { mediaDismissed = true },
                    onNewTabLamp = { lampOrigin = it; magicLamp++ }
                )
                Spacer(Modifier.height(8.dp))

                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                        .background(contentBg)
                        .layerBackdrop(glassBackdrop)
                ) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .layerBackdrop(pageBackdrop)
                    )

                    AndroidView(
                        factory = { host },
                        modifier = Modifier.fillMaxSize()
                    )

                    Crossfade(targetState = showHome, label = "content") { home ->
                        if (home) {
                            HomeScreen(
                                bookmarkVersion = bookmarkVersion,
                                onOpenUrl = { openUrl(it) },
                                incognito = incognitoMode
                            )
                        }
                    }

                    if (!showHome && tab != null && tab.state == PageState.ERROR) {
                        NetworkErrorScreen(
                            message = tab.errorText ?: "Нет интернета",
                            url = tab.url,
                            onRetry = {
                                tab.state = PageState.LOADING
                                controller.reload(tab)
                            },
                            onProceedAnyway = if (tab.errorCode == -1) {
                                { controller.proceedSsl(tab) }
                            } else null,
                            onHome = {
                                controller.goHome(tab)
                                showHome = true
                                addressText = ""
                            }
                        )
                    }

                    Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) {
                        FindBarHost(
                            state = findState,
                            query = controller.findQuery,
                            total = controller.findTotal,
                            current = controller.findCurrent,
                            onQuery = { q ->
                                findState = findState.copy(query = q)
                                tab?.let { controller.findInPage(it, q) }
                            },
                            onNext = { controller.findNext(true) },
                            onPrev = { controller.findNext(false) },
                            onClose = {
                                findState = FindState()
                                controller.clearFind()
                                hideKeyboard()
                            }
                        )
                        PasswordBarHost(
                            visible = !showHome && (savedNotice != null || credsHost != null),
                            host = credsHost,
                            notice = savedNotice,
                            onFill = { cred, fillUser ->
                                tab?.let { controller.fillCredentials(it, fillUser, cred) }
                                credsFilled = true
                            },
                            onDismiss = { credsHost = null; savedNotice = null }
                        )
                    }

                    // тап по странице закрывает панель инструментов (шапка остаётся кликабельной)
                    if (toolsOpen) {
                        Box(
                            Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null
                                ) { toolsOpen = false }
                        )
                    }
                }
            }

            // лёгкое затемнение всего экрана, пока показана подсказка удержания
            val holdScrim by androidx.compose.animation.core.animateFloatAsState(
                targetValue = if (holdTip && holdEnabled) 1f else 0f,
                animationSpec = tween(180),
                label = "holdScrim"
            )
            if (holdScrim > 0.001f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.18f * holdScrim))
                )
            }

            HoldActionTooltip(
                visible = holdTip && holdEnabled,
                anchor = leftAnchor,
                action = holdAction
            )

        AnimatedVisibility(
            visible = sheet != Sheet.NONE,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(160))
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable { sheet = Sheet.NONE }
            )
        }

        AnimatedContent(
            targetState = sheet,
            transitionSpec = {
                if (targetState == Sheet.NONE) {
                    fadeIn(tween(1)) togetherWith (
                        fadeOut(tween(220)) +
                            slideOutVertically(tween(280, easing = FastOutSlowInEasing)) { it }
                        )
                } else {
                    (
                        fadeIn(tween(180)) +
                            slideInVertically(tween(300, easing = FastOutSlowInEasing)) { it }
                        ) togetherWith fadeOut(tween(140))
                }
            },
            label = "sheet"
        ) { current ->
            when (current) {
                Sheet.TABS -> TabsSheet(
                    controller = controller,
                    onDismiss = { sheet = Sheet.NONE },
                    onOpened = { url ->
                        sheet = Sheet.NONE
                        if (url.isBlank()) {
                            showHome = true
                            addressText = ""
                        } else openUrl(url)
                    }
                )
                Sheet.MENU -> MenuSheet(
                    downloadsActive = downloadsActive,
                    onDismiss = { sheet = Sheet.NONE },
                    onZoomChange = { controller.applyTextZoom() },
                    onAction = { action ->
                        when (action) {
                            MenuAction.DOWNLOADS -> sheet = Sheet.DOWNLOADS
                            MenuAction.HISTORY -> sheet = Sheet.HISTORY
                            MenuAction.TRANSLATE -> sheet = Sheet.TRANSLATE
                            MenuAction.SETTINGS -> sheet = Sheet.SETTINGS
                            MenuAction.BOOKMARKS -> sheet = Sheet.BOOKMARKS
                            MenuAction.TABS -> sheet = Sheet.TABS
                            MenuAction.NEW_TAB -> {
                                sheet = Sheet.NONE
                                controller.newTab()
                                showHome = true
                                addressText = ""
                            }
                        }
                    }
                )
                Sheet.DOWNLOADS -> DownloadsSheet(onDismiss = { sheet = Sheet.NONE })
                Sheet.HISTORY -> HistorySheet(
                    onDismiss = { sheet = Sheet.NONE },
                    onOpen = { openUrl(it) }
                )
                Sheet.BOOKMARKS -> BookmarksSheet(
                    version = bookmarkVersion,
                    onDismiss = { sheet = Sheet.NONE },
                    onOpen = { openUrl(it) },
                    onChanged = { bookmarkVersion++ }
                )
                Sheet.TRANSLATE -> TranslateSheet(
                    currentUrl = tab?.url.orEmpty(),
                    onDismiss = { sheet = Sheet.NONE },
                    onTranslate = { url ->
                        sheet = Sheet.NONE
                        controller.newTab()
                        openUrl(url)
                    }
                )
                Sheet.SETTINGS -> SettingsSheet(
                    onDismiss = {
                        sheet = Sheet.NONE
                        controller.updateSettings()
                        darkMode = Settings.isDark(context)
                        engine = Settings.engine
                        headerButton = Settings.headerButton
                        holdEnabled = Settings.headerHoldEnabled
                        holdAction = Settings.headerHoldAction
                    },
                    onBurn = {
                        burning = true
                    },
                    onOpenUrl = { url ->
                        sheet = Sheet.NONE
                        controller.newTab(url, activate = true)
                        showHome = false
                        addressText = url
                    }
                )
                Sheet.NONE -> Box(Modifier.fillMaxSize())
            }
        }

        updateAvailable?.let { release ->
            UpdateDialog(
                release = release,
                currentVersion = UpdateChecker.currentVersion(context),
                onDismiss = {
                    Settings.dismissedUpdateTag = release.tag
                    updateAvailable = null
                },
                onOpen = {
                    updateAvailable = null
                    controller.newTab(release.pageUrl, activate = true)
                    showHome = false
                    addressText = release.pageUrl
                }
            )
        }

        pendingDownload?.let { req ->
            DownloadConfirmDialog(
                request = req,
                onDismiss = { pendingDownload = null },
                onConfirm = { name ->
                    Downloads.enqueue(
                        context = context,
                        url = req.url,
                        userAgent = req.userAgent,
                        contentDisposition = req.contentDisposition,
                        mime = req.mimeType,
                        suggestedName = name,
                        folder = null
                    )
                    DownloadWatchService.start(context)
                    downloadToast = name
                    pendingDownload = null
                }
            )
        }

        linkTap?.let { tap ->
            LinkActionSheet(
                tap = tap,
                onDismiss = { linkTap = null },
                onCopy = {
                    linkTap = null
                    runCatching {
                        val cm = context.getSystemService(android.content.ClipboardManager::class.java)
                        cm?.setPrimaryClip(android.content.ClipData.newPlainText("Ссылка", tap.url))
                    }
                    savedNotice = "Ссылка скопирована"
                },
                onOpenNewTab = {
                    linkTap = null
                    controller.newTab(tap.url, activate = true)
                    showHome = false
                    addressText = tap.url
                },
                onOpenHere = {
                    linkTap = null
                    openUrl(tap.url)
                }
            )
        }

        val burnProgress = remember { Animatable(0f) }
        LaunchedEffect(burning) {
            if (burning) {
                burnProgress.snapTo(0f)
                burnProgress.animateTo(1f, tween(1250, easing = LinearEasing))
                burning = false
            }
        }
        if (burnProgress.value > 0f) BurnOverlay(burnProgress.value)
        MagicLampOverlay(
            origin = lampOrigin,
            playKey = magicLamp,
            onFinished = {}
        )
        }
    }
}

private fun enginelessRefresh() {}

enum class Sheet { NONE, MENU, TABS, DOWNLOADS, HISTORY, BOOKMARKS, SETTINGS, TRANSLATE }
enum class MenuAction { DOWNLOADS, HISTORY, TRANSLATE, SETTINGS, BOOKMARKS, TABS, NEW_TAB }

@Composable
fun BurnOverlay(progress: Float) {
    val fade = when {
        progress < 0.16f -> progress / 0.16f
        progress < 0.48f -> 1f
        else -> (1f - (progress - 0.48f) / 0.52f).coerceIn(0f, 1f)
    }
    Canvas(Modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val burn = kotlin.math.sin(progress * kotlin.math.PI.toFloat()).coerceIn(0f, 1f)
        val intensity = fade
        val t = progress * 12f

        // Дымная вуаль сверху и тёплое зарево снизу.
        drawRect(
            brush = Brush.verticalGradient(
                0f to Color(0xFF100403).copy(alpha = 0.34f * burn),
                0.42f to Color.Transparent,
                1f to Color(0xFF2A0902).copy(alpha = 0.20f * burn)
            )
        )
        drawRect(
            brush = Brush.radialGradient(
                0f to Color(0xFFFFD36A).copy(alpha = 0.58f * burn),
                0.28f to Color(0xFFFF7A1A).copy(alpha = 0.36f * burn),
                0.62f to Color(0xFFC71E08).copy(alpha = 0.16f * burn),
                1f to Color.Transparent,
                center = Offset(w * 0.5f, h * 0.99f),
                radius = w * 1.05f
            )
        )

        fun makeFlame(cx: Float, baseY: Float, width: Float, height: Float, sway: Float): androidx.compose.ui.graphics.Path {
            val half = width / 2f
            return androidx.compose.ui.graphics.Path().apply {
                moveTo(cx - half, baseY)
                cubicTo(
                    cx - half * 1.18f, baseY - height * 0.20f,
                    cx - half * 0.58f + sway * 0.15f, baseY - height * 0.43f,
                    cx - half * 0.30f + sway * 0.45f, baseY - height * 0.67f
                )
                cubicTo(
                    cx - half * 0.14f + sway * 0.66f, baseY - height * 0.83f,
                    cx + sway * 0.95f, baseY - height * 0.94f,
                    cx + sway * 1.08f, baseY - height
                )
                cubicTo(
                    cx + sway * 0.72f + half * 0.26f, baseY - height * 0.82f,
                    cx + half * 0.86f, baseY - height * 0.57f,
                    cx + half * 0.76f, baseY - height * 0.34f
                )
                cubicTo(
                    cx + half * 0.70f, baseY - height * 0.17f,
                    cx + half * 1.06f, baseY - height * 0.06f,
                    cx + half, baseY
                )
                close()
            }
        }

        val layerHeights = floatArrayOf(0.34f, 0.25f, 0.16f)
        val layerCounts = intArrayOf(9, 7, 5)
        for (layer in 0 until 3) {
            val count = layerCounts[layer]
            for (i in 0 until count) {
                val seed = (i + 1) * 12.9898f + layer * 78.233f
                val raw = kotlin.math.sin(seed) * 43758.5453f
                val frac = raw - kotlin.math.floor(raw)
                val x = w * ((i + 0.5f) / count + (frac - 0.5f) * 0.025f) +
                    kotlin.math.sin(t * 1.35f + i * 1.7f + layer) * w * 0.009f
                val baseY = h * 1.025f - layer * h * 0.008f
                val flicker = 0.66f + 0.34f * kotlin.math.abs(
                    kotlin.math.sin(t * 2.3f + i * 2.1f + layer * 1.1f)
                )
                val height = h * layerHeights[layer] *
                    (0.68f + 0.32f * frac) * flicker * (0.52f + 0.48f * burn)
                val width = w * (0.17f - layer * 0.028f) * (0.78f + 0.30f * frac)
                val sway = kotlin.math.sin(t * 2.7f + i * 1.4f + layer) * width * 0.42f
                val path = makeFlame(x, baseY, width, height, sway)
                val colors = when (layer) {
                    0 -> listOf(
                        Color(0xFF8E1604).copy(alpha = 0.42f * intensity),
                        Color(0xFFFF4A0A).copy(alpha = 0.64f * intensity),
                        Color(0xFFFF9A1E).copy(alpha = 0.78f * intensity)
                    )
                    1 -> listOf(
                        Color(0xFFFF6A0A).copy(alpha = 0.52f * intensity),
                        Color(0xFFFFB52A).copy(alpha = 0.76f * intensity),
                        Color(0xFFFFE07A).copy(alpha = 0.88f * intensity)
                    )
                    else -> listOf(
                        Color(0xFFFFD65A).copy(alpha = 0.62f * intensity),
                        Color(0xFFFFF2B0).copy(alpha = 0.88f * intensity),
                        Color(0xFFFFFFFF).copy(alpha = 0.94f * intensity)
                    )
                }
                drawPath(
                    path = path,
                    brush = Brush.verticalGradient(
                        colors = colors,
                        startY = baseY - height,
                        endY = baseY
                    )
                )
            }
        }

        // Самые высокие тонкие язычки пламени поверх.
        for (i in 0 until 7) {
            val seed = (i + 1) * 53.17f
            val raw = kotlin.math.sin(seed) * 28411.31f
            val frac = raw - kotlin.math.floor(raw)
            val x = w * ((i + 0.5f) / 7f + (frac - 0.5f) * 0.04f) +
                kotlin.math.sin(t * 2.1f + i * 2.4f) * w * 0.010f
            val flicker = 0.58f + 0.42f * kotlin.math.abs(kotlin.math.sin(t * 3.1f + i * 1.9f))
            val height = h * (0.12f + 0.09f * frac) * flicker * (0.55f + 0.45f * burn)
            val width = w * 0.055f
            val sway = kotlin.math.sin(t * 3.2f + i * 1.5f) * width * 0.55f
            drawPath(
                path = makeFlame(x, h * 1.01f, width, height, sway),
                color = Color(0xFFFFDF8A).copy(alpha = 0.55f * intensity)
            )
        }

        // Раскалённая линия у основания.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFF4C4).copy(alpha = 0.0f),
                    Color(0xFFFFF4C4).copy(alpha = 0.45f * burn),
                    Color(0xFFFFB022).copy(alpha = 0.55f * burn)
                ),
                startY = h * 0.86f,
                endY = h
            )
        )

        // Искры, улетающие вверх.
        for (i in 0 until 22) {
            val seed = (i + 1) * 37.719f
            val raw = kotlin.math.sin(seed) * 48271.13f
            val frac = raw - kotlin.math.floor(raw)
            val speed = 0.55f + frac * 0.75f
            val life = ((progress * speed + frac * 0.7f) % 1f)
            val ex = w * (frac + kotlin.math.sin(progress * 18f + i) * 0.025f)
            val ey = h * (0.94f - life * 0.82f)
            val radius = (1.1.dp.toPx() + 1.8.dp.toPx() * frac) * (1f - life * 0.35f)
            val a = ((1f - life) * intensity * 0.9f).coerceIn(0f, 0.9f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFFFFF0B0).copy(alpha = a),
                        Color(0xFFFF8A1A).copy(alpha = a * 0.55f),
                        Color.Transparent
                    ),
                    center = Offset(ex, ey),
                    radius = radius * 3.2f
                ),
                radius = radius * 3.2f,
                center = Offset(ex, ey)
            )
            drawCircle(
                color = Color(0xFFFFF6CE).copy(alpha = a),
                radius = radius * 0.55f,
                center = Offset(ex, ey)
            )
        }
    }
}

data class PendingDownload(
    val url: String,
    val fileName: String,
    val userAgent: String?,
    val contentDisposition: String?,
    val mimeType: String?
)

@Composable
fun DownloadConfirmDialog(
    request: PendingDownload,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var fileName by remember(request.fileName) {
        mutableStateOf(request.fileName.ifBlank { "file" })
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Download,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text("Скачать файл", fontWeight = FontWeight.Medium, fontSize = 20.sp)
            }
        },
        text = {
            Column {
                Text(
                    "Имя файла",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                BasicTextField(
                    value = fileName,
                    onValueChange = { fileName = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    request.url,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val name = fileName.trim().ifBlank { request.fileName.ifBlank { "file" } }
                onConfirm(name)
            }) {
                Text("Скачать", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

/** Состояние поиска по странице (кнопка «Найти» в меню выделения). */
data class FindState(
    val query: String = "",
    val active: Boolean = false
)

@Composable
fun LinkActionSheet(
    tap: LinkTap,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onOpenNewTab: () -> Unit,
    onOpenHere: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        if (tap.isImage) Icons.Outlined.Image else Icons.Rounded.Link,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    if (tap.isImage) "Действия с изображением" else "Действия со ссылкой",
                    fontWeight = FontWeight.Medium,
                    fontSize = 19.sp
                )
            }
        },
        text = {
            Column {
                Text(
                    tap.url,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 14.dp)
                )
                LinkActionRow(Icons.Outlined.ContentCopy, "Копировать ссылку", onCopy)
                LinkActionRow(Icons.Rounded.Tab, "Открыть в новой вкладке", onOpenNewTab)
                LinkActionRow(Icons.Outlined.OpenInNew, "Открыть здесь", onOpenHere)
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

@Composable
private fun LinkActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FindBarHost(
    state: FindState,
    query: String,
    total: Int,
    current: Int,
    onQuery: (String) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    AnimatedVisibility(
        visible = state.active,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
    ) {
        FindBar(
            query = query,
            total = total,
            current = current,
            onQuery = onQuery,
            onNext = onNext,
            onPrev = onPrev,
            onClose = onClose
        )
    }
}

@Composable
fun FindBar(
    query: String,
    total: Int,
    current: Int,
    onQuery: (String) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    val counter = when {
        query.isBlank() -> ""
        total <= 0 -> "0"
        else -> "${current.coerceAtLeast(0) + 1}/$total"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f))
            .padding(horizontal = 14.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Outlined.Search,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.weight(1f)
        )
        if (counter.isNotEmpty()) {
            Text(
                counter,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
        CircleIconButton(
            icon = Icons.Filled.KeyboardArrowUp,
            contentDescription = "Предыдущее",
            size = 32.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onPrev
        )
        CircleIconButton(
            icon = Icons.Filled.KeyboardArrowDown,
            contentDescription = "Следующее",
            size = 32.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onNext
        )
        CircleIconButton(
            icon = Icons.Filled.Close,
            contentDescription = "Закрыть поиск",
            size = 32.dp,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onClose
        )
    }
}

@Composable
private fun PasswordBarHost(
    visible: Boolean,
    host: String?,
    notice: String?,
    onFill: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(tween(220)),
        exit = fadeOut(tween(160)) + shrinkVertically(tween(180))
    ) {
        PasswordBar(host = host, notice = notice, onFill = onFill, onDismiss = onDismiss)
    }
}

@Composable
fun PasswordBar(
    host: String?,
    notice: String?,
    onFill: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val creds = remember(host, notice) {
        if (host == null) emptyList() else com.himinima.aetherbrowser.data.PasswordStore.find(host)
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .liquidGlass(shape = RoundedCornerShape(18.dp))
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.Key,
                null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = notice ?: "Менеджер паролей",
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                if (notice == null && host != null) {
                    Text(
                        text = if (creds.isEmpty()) "$host · пароль сохранится после входа"
                        else host,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (notice == null) {
                creds.take(2).forEach { c ->
                    TextButton(onClick = { onFill(c.password, c.username) }) {
                        Text(
                            text = c.username.ifBlank { "Заполнить" },
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            CircleIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Скрыть",
                size = 28.dp,
                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                onClick = onDismiss
            )
        }
    }
}

private fun headerButtonIcon(button: HeaderButton): androidx.compose.ui.graphics.vector.ImageVector = when (button) {
    HeaderButton.DOWNLOADS -> Icons.Rounded.Download
    HeaderButton.TABS -> Icons.Rounded.Tab
    HeaderButton.HISTORY -> Icons.Rounded.History
    HeaderButton.NEW_TAB -> Icons.Rounded.Add
}

private fun holdActionIcon(action: HeaderHoldAction): androidx.compose.ui.graphics.vector.ImageVector = when (action) {
    HeaderHoldAction.RELOAD -> Icons.Rounded.Refresh
    HeaderHoldAction.HOME -> Icons.Rounded.Home
    HeaderHoldAction.BACK -> Icons.Rounded.ChevronLeft
    HeaderHoldAction.BOOKMARKS -> Icons.Rounded.Bookmark
    HeaderHoldAction.TRANSLATE -> Icons.Rounded.Translate
    HeaderHoldAction.SETTINGS -> Icons.Rounded.Settings
}

/** Левая кнопка шапки: обычный тап — основное действие, удержание — альтернативное действие из настроек. */
@Composable
private fun LeftHeaderButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    badge: Int,
    holdEnabled: Boolean,
    onClick: () -> Unit,
    onHold: () -> Unit,
    onTip: (Boolean) -> Unit,
    onAnchor: (IntOffset) -> Unit
) {
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val curClick by rememberUpdatedState(onClick)
    val curHold by rememberUpdatedState(onHold)
    val curTip by rememberUpdatedState(onTip)
    val btnBg = claudeButtonBg()

    Box(
        Modifier
            .size(46.dp)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                onAnchor(IntOffset(pos.x.toInt(), pos.y.toInt()))
            }
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .pointerInput(holdEnabled) {
                detectTapGestures(
                    onPress = {
                        scope.launch {
                            press.animateTo(
                                0.88f,
                                spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                            )
                        }
                        tryAwaitRelease()
                        scope.launch {
                            press.animateTo(
                                1f,
                                spring(dampingRatio = 0.375f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                        curTip(false)
                    },
                    onTap = { curClick() },
                    onLongPress = if (holdEnabled) {
                        {
                            runCatching { feedback.performHapticFeedback(HapticFeedbackType.LongPress) }
                            curHold()
                            curTip(true)
                        }
                    } else null
                )
            }
            .clip(CircleShape)
            .background(btnBg),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        if (badge > 0) {
            CountBadge(badge, Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp))
        }
    }
}

/** Подсказка действия удержания: только иконка на подложке в цветах темы, выезжает вниз из-под левой кнопки. */
@Composable
private fun HoldActionTooltip(
    visible: Boolean,
    anchor: IntOffset,
    action: HeaderHoldAction
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val top = anchor.y + with(density) { 46.dp.roundToPx() } + with(density) { 6.dp.roundToPx() }

    Box(Modifier.offset { IntOffset(anchor.x, top) }) {
        AnimatedVisibility(
            visible = visible,
            enter = expandVertically(tween(220, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                fadeIn(tween(160)),
            exit = shrinkVertically(tween(180, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
                fadeOut(tween(120))
        ) {
            val bg = claudeButtonBg()
            val fg = MaterialTheme.colorScheme.onSurface
            val line = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            Box(
                Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(bg)
                    .border(1.dp, line, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    holdActionIcon(action),
                    contentDescription = action.title,
                    tint = fg,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

@Composable
private fun RowScope.HomeHeaderTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    badge: Int = 0,
    onClick: () -> Unit
) {
    val dark = LocalIsDark.current
    val btnBg = claudeButtonBg()
    Box(
        modifier = Modifier
            .weight(1f)
            .height(46.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(btnBg)
            .springPress(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(22.dp)
        )
        if (badge > 0) {
            CountBadge(badge, Modifier.align(Alignment.TopEnd).padding(top = 5.dp, end = 8.dp))
        }
    }
}

/**
 * ХРЕНЬ — верхняя подложка браузера (кнопка слева, строка поиска, кнопка меню и всё, что
 * из неё выезжает: мини-панель инструментов, мини-плеер, меню действий с текстом, тосты).
 * В коде исторически называется TopChrome; в разговорах — просто «хрень».
 */
@Composable
private fun TopChrome(
    tab: Tab?,
    showHome: Boolean,
    engine: SearchEngine,
    addressText: String,
    editing: Boolean,
    searchFocusTick: Int = 0,
    onEditingChange: (Boolean) -> Unit,
    onAddressText: (String) -> Unit,
    onSubmit: () -> Unit,
    bookmarkVersion: Int,
    onBookmark: () -> Unit,
    toolsOpen: Boolean,
    toolsHover: Int?,
    leftAnchor: IntOffset,
    onToolsToggle: () -> Unit,
    onToolsHoldOpen: () -> Unit,
    onToolsHover: (Int?) -> Unit,
    onToolsPick: (Int?) -> Unit,
    headerButton: HeaderButton,
    onHeaderButton: (HeaderButton) -> Unit,
    downloadsActive: Int,
    onDownloads: () -> Unit,
    onTabs: () -> Unit,
    onHistory: () -> Unit,
    onVoiceSearch: () -> Unit,
    holdEnabled: Boolean,
    onHold: () -> Unit,
    onHoldTip: (Boolean) -> Unit,
    onLeftAnchor: (IntOffset) -> Unit,
    downloadToast: String?,
    onDownloadToastClick: () -> Unit,
    media: MediaState?,
    onMediaPrev: () -> Unit,
    onMediaToggle: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaDismiss: () -> Unit,
    onNewTabLamp: (IntOffset) -> Unit
) {
    val btnBg = claudeButtonBg()
    val url = tab?.url.orEmpty()
    val bookmarked = remember(url, bookmarkVersion) {
        url.isNotBlank() && BookmarkStore.isBookmarked(url)
    }
    val toolsProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (toolsOpen) 1f else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "toolsProgress"
    )
    val density = androidx.compose.ui.platform.LocalDensity.current

    Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // левая кнопка — иконка из настроек (загрузки / вкладки / история / новая вкладка)
            // по удержанию — другое действие из настроек
            LeftHeaderButton(
                icon = headerButtonIcon(headerButton),
                description = headerButton.title,
                badge = if (headerButton == HeaderButton.DOWNLOADS) downloadsActive else 0,
                holdEnabled = holdEnabled,
                onClick = {
                    if (headerButton == HeaderButton.NEW_TAB) onNewTabLamp(leftAnchor)
                    onHeaderButton(headerButton)
                },
                onHold = onHold,
                onTip = onHoldTip,
                onAnchor = onLeftAnchor
            )
            Spacer(Modifier.width(8.dp))

            // средняя область: строка поиска или мини-панель инструментов на всю её площадь
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .height(46.dp)
            ) {
                val fullWidth = maxWidth
                val panelWidth = fullWidth * toolsProgress

                // поисковая пилюля: нажатие/подсветка — на всей пилюле, а не на тексте внутри;
                // после нажатия, пока строка в режиме ввода (editing), пилюля остаётся серой целиком
                val hrenPillInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                val hrenPillPress by hrenPillInteraction.collectIsPressedAsState()
                val hrenPillActive = hrenPillPress || editing
                val hrenPillTargetFill = if (hrenPillActive) {
                    if (LocalIsDark.current) Color.White.copy(alpha = 0.14f)
                    else Color.Black.copy(alpha = 0.08f)
                } else btnBg
                val hrenPillFill by androidx.compose.animation.animateColorAsState(
                    targetValue = hrenPillTargetFill,
                    animationSpec = tween(140),
                    label = "hrenPillFill"
                )
                // строка поиска сжимается вправо и растворяется, когда выезжает панель
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(end = panelWidth)
                        .alpha((1f - toolsProgress).coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(23.dp))
                        .background(hrenPillFill)
                        .clickable(
                            interactionSource = hrenPillInteraction,
                            indication = null,
                            enabled = !editing
                        ) {
                            onAddressText(
                                if (showHome) "" else displayAddress(url)
                                    .ifBlank { siteDisplayName(url, tab?.pageTitle.orEmpty()) }
                            )
                            onEditingChange(true)
                        }
                ) {
                    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        AddressField(
                            displayed = if (showHome) "" else siteDisplayName(url, tab?.pageTitle.orEmpty()),
                            editText = if (showHome) "" else displayAddress(url),
                            placeholder = if (showHome) "Поиск в ${engine.title}" else "Поиск или адрес",
                            addressText = addressText,
                            editing = editing,
                            focusTick = searchFocusTick,
                            onEditingChange = onEditingChange,
                            onAddressText = onAddressText,
                            onSubmit = onSubmit,
                            modifier = Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)
                        )
                        if (!showHome && !toolsOpen) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onBookmark),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (bookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                    contentDescription = "Закладка",
                                    tint = if (bookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                        }
                    }
                }

                // мини-панель инструментов: выезжает слева из-под кнопки меню на всю строку поиска
                if (toolsProgress > 0.001f) {
                    val shiftPx = with(density) { (fullWidth * (1f - toolsProgress)).roundToPx() }
                    Box(
                        Modifier
                            .align(Alignment.CenterEnd)
                            .width(panelWidth)
                            .height(46.dp)
                            .clip(RoundedCornerShape(23.dp))
                    ) {
                        Row(
                            Modifier
                                .offset { IntOffset(shiftPx, 0) }
                                .width(fullWidth)
                                .height(46.dp)
                                .background(btnBg, RoundedCornerShape(23.dp))
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconToolButton(
                                Icons.Rounded.ChevronLeft, "Назад", tab?.canGoBack == true,
                                onClick = { onToolsPick(0) },
                                highlighted = toolsHover == 0
                            )
                            IconToolButton(
                                Icons.Rounded.ChevronRight, "Вперёд", tab?.canGoForward == true,
                                onClick = { onToolsPick(1) },
                                highlighted = toolsHover == 1
                            )
                            IconToolButton(
                                if (tab?.state == PageState.LOADING) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                "Обновить",
                                tab != null,
                                onClick = { onToolsPick(2) },
                                highlighted = toolsHover == 2
                            )
                            IconToolButton(
                                Icons.Rounded.Home, "На главную", true,
                                onClick = { onToolsPick(3) },
                                highlighted = toolsHover == 3
                            )
                            IconToolButton(
                                Icons.Rounded.Download, "Загрузки", true,
                                onClick = { onToolsPick(4) },
                                highlighted = toolsHover == 4
                            )
                            Box(
                                Modifier
                                    .size(TOOL_ROW)
                                    .clip(CircleShape)
                                    .background(
                                        if (toolsHover == 5) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                                        else Color.Transparent
                                    )
                                    .hapticClickable { onToolsPick(5) },
                                contentAlignment = Alignment.Center
                            ) {
                                ChevronDown(tint = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
            ToolsButton(
                leftAnchor = leftAnchor,
                onOpen = onToolsToggle,
                onHoldOpen = onToolsHoldOpen,
                onHover = onToolsHover,
                onPick = onToolsPick
            )
        }
        // на главной шапка удлиняется: загрузки, вкладки, история, голосовой поиск
        AnimatedVisibility(
            visible = showHome,
            enter = expandVertically(tween(280, easing = FastOutSlowInEasing)) + fadeIn(tween(220)),
            exit = shrinkVertically(tween(240, easing = FastOutSlowInEasing)) + fadeOut(tween(150))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HomeHeaderTile(Icons.Rounded.Download, "Загрузки", downloadsActive, onDownloads)
                HomeHeaderTile(Icons.Rounded.Tab, "Вкладки", 0, onTabs)
                HomeHeaderTile(Icons.Rounded.History, "История", 0, onHistory)
                HomeHeaderTile(Icons.Rounded.Mic, "Голосовой поиск", 0, onVoiceSearch)
            }
        }
        // плашка «загрузка начата»: разворачивает шапку на 2 секунды, клик открывает список загрузок
        AnimatedVisibility(
            visible = downloadToast != null,
            enter = expandVertically(tween(220, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                fadeIn(tween(180)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
                fadeOut(tween(140))
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(claudeButtonBg())
                    .clickable(onClick = onDownloadToastClick)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Rounded.Download,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = downloadToast.orEmpty(),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "начата",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 10.sp
                    )
                }
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Rounded.Download,
                    null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        AnimatedVisibility(
            visible = !showHome && tab != null && tab.state == PageState.LOADING,
            enter = expandVertically(tween(220, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                fadeIn(tween(180)),
            exit = shrinkVertically(tween(200, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
                fadeOut(tween(140))
        ) {
            WavyProgress(
                Modifier.fillMaxWidth().padding(top = 4.dp),
                MaterialTheme.colorScheme.primary
            )
        }
        // мини-плеер: появляется, когда на странице играет музыка.
        // последний снимок держим для exit-анимации, чтобы шапка сворачивалась плавно
        val lastMedia = remember { mutableStateOf<MediaState?>(null) }
        if (media != null) lastMedia.value = media
        AnimatedVisibility(
            visible = media != null,
            enter = expandVertically(tween(260, easing = FastOutSlowInEasing), expandFrom = Alignment.Top) +
                fadeIn(tween(200)),
            exit = shrinkVertically(tween(260, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) +
                fadeOut(tween(180))
        ) {
            val shown = media ?: lastMedia.value ?: return@AnimatedVisibility
            MiniPlayerBar(
                state = shown,
                onPrev = onMediaPrev,
                onToggle = onMediaToggle,
                onNext = onMediaNext,
                onDismiss = onMediaDismiss,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun IconToolButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
    highlighted: Boolean = false
) {
    Box(
        Modifier
            .size(TOOL_ROW)
            .clip(CircleShape)
            .background(
                if (highlighted) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                else Color.Transparent
            )
            .hapticClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = if (enabled) MaterialTheme.colorScheme.onSurface
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
            modifier = Modifier.size(20.dp)
        )
    }
}

fun searchQueryOf(url: String): String? {
    if (url.isBlank()) return null
    val uri = runCatching { android.net.Uri.parse(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    val known = host.contains("google.") || host.contains("yandex.") ||
        host.contains("duckduckgo") || host.contains("startpage") || host.contains("bing.") ||
        host.contains("mail.ru") || host.contains("rambler.")
    if (!known) return null
    for (key in listOf("q", "text", "query", "words", "search")) {
        val v = uri.getQueryParameter(key)
        if (!v.isNullOrBlank()) return v
    }
    return null
}

fun displayAddress(url: String): String {
    if (url.isBlank()) return ""
    return searchQueryOf(url) ?: url
}

/** Название сайта для строки адреса: заголовок страницы, иначе хост, иначе поисковый запрос/адрес. */
fun siteDisplayName(url: String, title: String): String {
    if (title.isNotBlank()) return title
    if (url.isBlank()) return ""
    val host = runCatching { android.net.Uri.parse(url).host }.getOrNull()?.removePrefix("www.")
    if (!host.isNullOrBlank()) return host
    return displayAddress(url)
}

@Composable
private fun AddressField(
    displayed: String,
    placeholder: String,
    addressText: String,
    editing: Boolean,
    focusTick: Int = 0,
    onEditingChange: (Boolean) -> Unit,
    onAddressText: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    editText: String = ""
) {
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    var value by remember { mutableStateOf(androidx.compose.ui.text.input.TextFieldValue("")) }
    // был ли фокус реально получен: иначе первый вызов onFocusChanged(false) при появлении поля
    // сразу закрыл бы режим ввода
    var hadFocus by remember { mutableStateOf(false) }
    val currentOnEditingChange by rememberUpdatedState(onEditingChange)

    LaunchedEffect(editing, focusTick) {
        if (editing) {
            hadFocus = false
            // курсор в конце, без выделения всего текста: иначе при входе в поле
            // помимо самой пилюли серым подсвечивалась бы и ссылка
            value = androidx.compose.ui.text.input.TextFieldValue(
                addressText,
                selection = androidx.compose.ui.text.TextRange(addressText.length)
            )
            runCatching { focus.requestFocus() }
        } else {
            hadFocus = false
        }
    }

    Box(modifier.height(44.dp), contentAlignment = Alignment.CenterStart) {
        if (editing) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                if (value.text.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = {
                        value = it
                        onAddressText(it.text)
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Go,
                        keyboardType = KeyboardType.Uri,
                        autoCorrect = false
                    ),
                    keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { state ->
                            if (state.isFocused) {
                                hadFocus = true
                            } else if (hadFocus) {
                                // фокус ушёл с поля (тап по странице, скрытие клавиатуры, выбор вкладки):
                                // выходим из режима ссылки и снова показываем название сайта
                                hadFocus = false
                                currentOnEditingChange(false)
                            }
                        }
                        .focusRequester(focus)
                )
            }
        } else {
            // текст сам по себе не кликабелен: нажатие и подсветка — на всей пилюле (родителе)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = displayed.ifBlank { placeholder },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (displayed.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
                    else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

private val TOOL_HEADER = 46.dp
private val TOOL_ROW = 34.dp

/** Та же пружинная анимация нажатия, что и у кнопки меню: сжимается при удержании и упруго возвращается. */
@Composable
private fun Modifier.springPress(onClick: () -> Unit): Modifier {
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    return this
        .graphicsLayer {
            scaleX = press.value
            scaleY = press.value
            transformOrigin = TransformOrigin(0.5f, 0.5f)
        }
        .pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    scope.launch {
                        press.animateTo(
                            0.88f,
                            spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                        )
                    }
                    tryAwaitRelease()
                    scope.launch {
                        press.animateTo(
                            1f,
                            spring(dampingRatio = 0.34f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                },
                onTap = { onClick() }
            )
        }
}

@Composable
fun ToolsButton(
    leftAnchor: IntOffset,
    onOpen: () -> Unit,
    onHoldOpen: () -> Unit,
    onHover: (Int?) -> Unit,
    onPick: (Int?) -> Unit
) {
    val shape = RoundedCornerShape(25.dp)
    val btnBg = claudeButtonBg()
    val press = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val feedback = androidx.compose.ui.platform.LocalHapticFeedback.current
    val anchor = remember { mutableStateOf(IntOffset.Zero) }
    val curOpen by rememberUpdatedState(onOpen)
    val curHoldOpen by rememberUpdatedState(onHoldOpen)
    val curHover by rememberUpdatedState(onHover)
    val curPick by rememberUpdatedState(onPick)
    val curLeft by rememberUpdatedState(leftAnchor)

    Box(
        modifier = Modifier
            .size(TOOL_HEADER)
            .onGloballyPositioned { coords ->
                val pos = coords.positionInRoot()
                anchor.value = IntOffset(pos.x.toInt(), pos.y.toInt())
            }
            .graphicsLayer {
                scaleX = press.value
                scaleY = press.value
                transformOrigin = TransformOrigin(0.5f, 0.5f)
            }
            .pointerInput(Unit) {
                val longPressMs = viewConfiguration.longPressTimeoutMillis
                val gapPx = 8.dp.toPx()
                val leftBtnPx = 46.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    scope.launch {
                        press.animateTo(
                            0.88f,
                            spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium)
                        )
                    }
                    var released = false
                    withTimeoutOrNull(longPressMs) {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                released = true
                                break
                            }
                        }
                    }
                    if (released) {
                        scope.launch {
                            press.animateTo(
                                1f,
                                spring(dampingRatio = 0.34f, stiffness = Spring.StiffnessMediumLow)
                            )
                        }
                        curOpen()
                        return@awaitEachGesture
                    }
                    // удержание: открываем панель и ведём палец по пунктам
                    runCatching { feedback.performHapticFeedback(HapticFeedbackType.LongPress) }
                    curHoldOpen()
                    var hover: Int? = null
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            if (hover != null) {
                                runCatching { feedback.performHapticFeedback(HapticFeedbackType.LongPress) }
                            }
                            curPick(hover)
                            break
                        }
                        val rootX = anchor.value.x + change.position.x
                        val panelLeft = curLeft.x + leftBtnPx + gapPx
                        val panelRight = anchor.value.x - gapPx
                        val idx: Int? = if (panelRight > panelLeft && rootX in panelLeft..panelRight) {
                            (((rootX - panelLeft) / (panelRight - panelLeft)) * 6f).toInt().coerceIn(0, 5)
                        } else null
                        if (idx != hover) {
                            hover = idx
                            if (idx != null) {
                                runCatching { feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            }
                            curHover(idx)
                        }
                    }
                    scope.launch {
                        press.animateTo(
                            1f,
                            spring(dampingRatio = 0.34f, stiffness = Spring.StiffnessMediumLow)
                        )
                    }
                }
            }
            .background(btnBg, shape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Rounded.Menu,
            "Инструменты",
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(23.dp)
        )
    }
}

@Composable
private fun ChevronDown(tint: Color) {
    Canvas(Modifier.size(22.dp)) {
        val w = size.width
        val h = size.height
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.2f, h * 0.36f)
            lineTo(w * 0.5f, h * 0.66f)
            lineTo(w * 0.8f, h * 0.36f)
        }
        drawPath(
            path = path,
            color = tint,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = w * 0.11f,
                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                join = androidx.compose.ui.graphics.StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun BrowserBottomBar(
    tab: Tab?,
    tabCount: Int,
    downloadsActive: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onReload: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onDownloads: () -> Unit,
    onBurger: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .liquidGlass(shape = RoundedCornerShape(28.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavAction(Icons.Rounded.ChevronLeft, "Назад", tab?.canGoBack == true, 18.dp, onBack)
            NavAction(Icons.Rounded.ChevronRight, "Вперёд", tab?.canGoForward == true, 18.dp, onForward)
            NavAction(
                if (tab?.state == PageState.LOADING) Icons.Rounded.Close else Icons.Rounded.Refresh,
                "Обновить",
                tab != null,
                21.dp,
                onReload
            )
            NavAction(Icons.Rounded.Home, "Домой", true, 21.dp, onHome)
            Box(contentAlignment = Alignment.TopEnd) {
                NavAction(Icons.Rounded.Download, "Загрузки", true, 21.dp, onDownloads)
                if (downloadsActive > 0) CountBadge(downloadsActive, Modifier.padding(top = 2.dp, end = 6.dp))
            }
            NavAction(Icons.Rounded.Menu, "Меню", true, 22.dp, onBurger)
        }
    }
}

@Composable
private fun HomeBottomBar(
    tabCount: Int,
    downloadsActive: Int,
    onTabs: () -> Unit,
    onDownloads: () -> Unit,
    onIncognito: () -> Unit,
    incognitoOn: Boolean,
    onBookmarks: () -> Unit,
    onSettings: () -> Unit,
    onBurger: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .liquidGlass(shape = RoundedCornerShape(28.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                NavAction(Icons.Rounded.Download, "Загрузки", true, 21.dp, onDownloads)
                if (downloadsActive > 0) CountBadge(downloadsActive, Modifier.padding(top = 2.dp, end = 6.dp))
            }
            NavAction(
                icon = Icons.Rounded.VisibilityOff,
                label = "Инкогнито",
                enabled = true,
                iconSize = 21.dp,
                tintOverride = if (incognitoOn) MaterialTheme.colorScheme.primary else null,
                onClick = onIncognito
            )
            NavAction(Icons.Rounded.Bookmarks, "Закладки", true, 21.dp, onBookmarks)
            NavAction(Icons.Rounded.Settings, "Настройки", true, 21.dp, onSettings)
            NavAction(Icons.Rounded.Menu, "Меню", true, 22.dp, onBurger)
        }
    }
}

@Composable
private fun CountBadge(count: Int, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier = modifier
            .defaultMinSize(15.dp, 15.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (count > 9) "9+" else count.toString(),
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimary
        )
    }
}

@Composable
private fun NavAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    iconSize: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit,
    tintOverride: androidx.compose.ui.graphics.Color? = null
) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .hapticClickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tintOverride ?: if (enabled) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.90f)
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.26f),
            modifier = Modifier.size(iconSize)
        )
    }
}
