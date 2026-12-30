package com.himinima.aetherbrowser

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himinima.aetherbrowser.data.BookmarkStore
import com.himinima.aetherbrowser.data.HeaderButton
import com.himinima.aetherbrowser.data.HeaderHoldAction
import com.himinima.aetherbrowser.data.HistoryStore
import com.himinima.aetherbrowser.data.SearchEngine
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.data.UpdateFrequency
import com.himinima.aetherbrowser.net.AdBlocker
import com.himinima.aetherbrowser.ui.*
import kotlinx.coroutines.launch

@Composable
fun SettingsSheet(
    onDismiss: () -> Unit,
    onBurn: () -> Unit,
    onOpenUrl: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var engine by remember { mutableStateOf(Settings.engine) }
    var headerBtn by remember { mutableStateOf(Settings.headerButton) }
    var holdEnabled by remember { mutableStateOf(Settings.headerHoldEnabled) }
    var holdAction by remember { mutableStateOf(Settings.headerHoldAction) }
    var adBlock by remember { mutableStateOf(Settings.adBlockEnabled) }
    var js by remember { mutableStateOf(Settings.jsEnabled) }
    var images by remember { mutableStateOf(Settings.imagesEnabled) }
    var saveHistory by remember { mutableStateOf(Settings.saveHistory) }
    var historyTtl by remember { mutableStateOf(Settings.historyTtlMinutes) }
    var tabTtl by remember { mutableStateOf(Settings.tabTtlHours) }
    var desktop by remember { mutableStateOf(Settings.desktopMode) }
    var followSystem by remember { mutableStateOf(Settings.followSystemTheme) }
    var haptics by remember { mutableStateOf(Settings.hapticsEnabled) }
    var sitesDark by remember { mutableStateOf(Settings.sitesDarkMode) }
    var dark by remember { mutableStateOf(Settings.isDark(context)) }
    var homeBookmarks by remember { mutableStateOf(Settings.homepageShowsBookmarks) }
    var translateTarget by remember { mutableStateOf(Settings.translateTarget) }
    var appLanguage by remember { mutableStateOf(Settings.appLanguage) }
    var updateFrequency by remember { mutableStateOf(Settings.updateFrequency) }
    var checkingUpdates by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<ReleaseInfo?>(null) }
    var confirmWipe by remember { mutableStateOf(false) }
    val currentVersion = remember { UpdateChecker.currentVersion(context) }

    availableUpdate?.let { release ->
        UpdateDialog(
            release = release,
            currentVersion = currentVersion,
            onDismiss = { availableUpdate = null },
            onOpen = {
                availableUpdate = null
                onOpenUrl(release.pageUrl)
            }
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Удалить данные?") },
            text = { Text("История, закладки и вкладки будут стёрты без возможности восстановления.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmWipe = false
                    onBurn()
                    HistoryStore.clear()
                    BookmarkStore.clear()
                    com.himinima.aetherbrowser.data.SessionStore.clearTabs()
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) { Text("Отмена") }
            }
        )
    }

    SheetFrame(title = "Настройки", onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            // Поиск
            SettingLabel("Поиск")
            SettingCard {
                SearchEngine.entries.forEachIndexed { i, e ->
                    if (i > 0) DividerLine(Modifier.padding(start = 14.dp))
                    ChoiceRow(title = e.title, selected = engine == e) {
                        engine = e
                        Settings.engine = e
                    }
                }
            }

            // Шапка
            SettingLabel("Шапка")
            SettingCard {
                HeaderButton.entries.forEachIndexed { i, b ->
                    if (i > 0) DividerLine(Modifier.padding(start = 14.dp))
                    ChoiceRow(title = b.title, selected = headerBtn == b, icon = headerIcon(b)) {
                        headerBtn = b
                        Settings.headerButton = b
                    }
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow(
                    "Действие при удержании",
                    "Долгое нажатие на левую кнопку шапки и подсказка",
                    holdEnabled
                ) {
                    holdEnabled = it
                    Settings.headerHoldEnabled = it
                }
                if (holdEnabled) {
                    HeaderHoldAction.entries.forEach { a ->
                        DividerLine(Modifier.padding(start = 14.dp))
                        ChoiceRow(title = a.title, selected = holdAction == a, icon = holdIcon(a)) {
                            holdAction = a
                            Settings.headerHoldAction = a
                        }
                    }
                }
            }

            // Оформление
            SettingLabel("Оформление")
            SettingCard {
                ToggleRow("Тема как в системе", "Автоматически за системным оформлением", followSystem) {
                    followSystem = it
                    Settings.followSystemTheme = it
                    if (!it) {
                        Settings.darkModePref = Settings.isDark(context)
                        dark = Settings.isDark(context)
                    }
                }
                if (!followSystem) {
                    DividerLine(Modifier.padding(start = 14.dp))
                    ToggleRow("Тёмная тема", "Ручной выбор оформления", dark) {
                        dark = it
                        Settings.darkModePref = it
                    }
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow("Тёмная тема сайтов", "Затемнять светлые страницы, включая Google", sitesDark) {
                    sitesDark = it
                    Settings.sitesDarkMode = it
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow("Закладки на главной", "Показывать закладки под приветствием", homeBookmarks) {
                    homeBookmarks = it
                    Settings.homepageShowsBookmarks = it
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow("Тактильная отдача", "Вибрация при нажатии кнопок", haptics) {
                    haptics = it
                    Settings.hapticsEnabled = it
                }
            }

            // Сайты
            SettingLabel("Сайты")
            SettingCard {
                ToggleRow("Режим как на ПК", "Полная версия сайтов", desktop) {
                    desktop = it
                    Settings.desktopMode = it
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow("JavaScript", "Выключение ломает часть сайтов", js) {
                    js = it
                    Settings.jsEnabled = it
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow("Загружать картинки", "Выключение ускоряет загрузку", images) {
                    images = it
                    Settings.imagesEnabled = it
                }
            }

            // Приватность
            SettingLabel("Приватность")
            SettingCard {
                ToggleRow("Блокировка рекламы", "Встроенный фильтр uBlock (${AdBlocker.ruleCount} правил)", adBlock) {
                    adBlock = it
                    Settings.adBlockEnabled = it
                }
                DividerLine(Modifier.padding(start = 14.dp))
                ToggleRow("Сохранять историю", "Выключено — история не пишется вовсе", saveHistory) {
                    saveHistory = it
                    Settings.saveHistory = it
                }
                DividerLine(Modifier.padding(start = 14.dp))
                StepperRow(
                    title = "Жизнь истории",
                    subtitle = "Автоудаление записей",
                    values = listOf(15, 30, 60, 120, 360, 720, 1440, 10080, 43200, 0),
                    index = listOf(15, 30, 60, 120, 360, 720, 1440, 10080, 43200, 0).indexOf(historyTtl).coerceAtLeast(0),
                    format = {
                        when {
                            it <= 0 -> "Никогда"
                            it < 60 -> "$it мин"
                            it < 1440 -> "${it / 60} ч"
                            else -> "${it / 1440} дн"
                        }
                    },
                    onChange = {
                        historyTtl = it
                        Settings.historyTtlMinutes = it
                        HistoryStore.autoPurge()
                    }
                )
                DividerLine(Modifier.padding(start = 14.dp))
                StepperRow(
                    title = "Жизнь вкладок",
                    subtitle = "Вкладки закрываются автоматически",
                    values = listOf(6, 12, 24, 48, 72, 168, 720, 0),
                    index = listOf(6, 12, 24, 48, 72, 168, 720, 0).indexOf(tabTtl).coerceAtLeast(0),
                    format = {
                        when {
                            it <= 0 -> "Никогда"
                            it < 24 -> "$it ч"
                            else -> "${it / 24} дн"
                        }
                    },
                    onChange = {
                        tabTtl = it
                        Settings.tabTtlHours = it
                    }
                )
            }

            // Перевод
            SettingLabel("Перевод")
            SettingCard {
                StepperRow(
                    title = "Язык перевода",
                    subtitle = "По умолчанию для страниц",
                    values = listOf(0, 1, 2, 3),
                    index = listOf("ru", "en", "de", "uk").indexOf(translateTarget).coerceAtLeast(0),
                    format = { listOf("ru", "en", "de", "uk")[it] },
                    onChange = {
                        translateTarget = listOf("ru", "en", "de", "uk")[it]
                        Settings.translateTarget = translateTarget
                    }
                )
            }

            // Язык интерфейса
            SettingLabel("Язык")
            SettingCard {
                AppLanguage.entries.forEachIndexed { i, language ->
                    if (i > 0) DividerLine(Modifier.padding(start = 14.dp))
                    ChoiceRow(
                        title = when (language) {
                            AppLanguage.RUSSIAN -> "Русский"
                            AppLanguage.ENGLISH -> "English"
                            AppLanguage.SPANISH -> "Español"
                            else -> "Системный"
                        },
                        selected = appLanguage == language.id
                    ) {
                        appLanguage = language.id
                        Settings.appLanguage = language.id
                        Loc.apply(context, language.id)
                        (context as? android.app.Activity)?.recreate()
                    }
                }
            }

            // Обновления
            SettingLabel("Обновления")
            SettingCard {
                UpdateFrequency.entries.forEachIndexed { i, frequency ->
                    if (i > 0) DividerLine(Modifier.padding(start = 14.dp))
                    ChoiceRow(
                        title = when (frequency) {
                            UpdateFrequency.OFF -> "Выключено"
                            UpdateFrequency.DAILY -> "Раз в день"
                            UpdateFrequency.WEEKLY -> "Раз в неделю"
                        },
                        selected = updateFrequency == frequency
                    ) {
                        updateFrequency = frequency
                        Settings.updateFrequency = frequency
                    }
                }
                DividerLine(Modifier.padding(start = 14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !checkingUpdates) {
                            if (!checkingUpdates) {
                                checkingUpdates = true
                                scope.launch {
                                    val result = UpdateChecker.check(context)
                                    Settings.lastUpdateCheckAt = System.currentTimeMillis()
                                    checkingUpdates = false
                                    result.onSuccess { release ->
                                        if (UpdateChecker.isNewer(release.version, currentVersion)) {
                                            Settings.dismissedUpdateTag = ""
                                            availableUpdate = release
                                        } else {
                                            android.widget.Toast.makeText(
                                                context,
                                                Loc.translate("У вас последняя версия"),
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }.onFailure {
                                        android.widget.Toast.makeText(
                                            context,
                                            Loc.translate("Не удалось проверить обновления"),
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.SystemUpdate,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (checkingUpdates) "Проверяю…" else "Проверить обновления",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "Установлена версия $currentVersion",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Данные
            SettingLabel("Данные")
            SettingCard {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    val roleManager = remember { context.getSystemService(android.app.role.RoleManager::class.java) }
                    val isDefault = remember { roleManager?.isRoleHeld(android.app.role.RoleManager.ROLE_BROWSER) == true }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                val requested = runCatching {
                                    val intent = roleManager?.createRequestRoleIntent(android.app.role.RoleManager.ROLE_BROWSER)
                                    if (intent != null) {
                                        context.startActivity(intent)
                                        true
                                    } else false
                                }.getOrDefault(false)
                                if (!requested) {
                                    runCatching {
                                        context.startActivity(
                                            Intent(android.provider.Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
                                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }
                                android.widget.Toast.makeText(
                                    context,
                                    "Выберите Aether Browser в списке браузеров по умолчанию",
                                    android.widget.Toast.LENGTH_LONG
                                ).show()
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Public,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (isDefault) "Браузер по умолчанию" else "Сделать браузером по умолчанию",
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                if (isDefault) "Ссылки из других приложений открываются здесь"
                                else "Ссылки из мессенджеров и почты будут открываться в Aether",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp
                            )
                        }
                        if (isDefault) {
                            Icon(
                                Icons.Filled.Check,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    DividerLine(Modifier.padding(start = 14.dp))
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { confirmWipe = true }
                        .padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Outlined.DeleteOutline,
                        null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        "Очистить историю, закладки и вкладки",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            val versionName = currentVersion
            Text(
                "Aether Browser $versionName · com.himinima.aetherbrowser",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                fontSize = 11.sp
            )
            Spacer(Modifier.height(32.dp))
        }
    }
}

private fun headerIcon(button: HeaderButton): ImageVector = when (button) {
    HeaderButton.DOWNLOADS -> Icons.Rounded.Download
    HeaderButton.TABS -> Icons.Rounded.Tab
    HeaderButton.HISTORY -> Icons.Rounded.History
    HeaderButton.NEW_TAB -> Icons.Rounded.Add
}

private fun holdIcon(action: HeaderHoldAction): ImageVector = when (action) {
    HeaderHoldAction.RELOAD -> Icons.Rounded.Refresh
    HeaderHoldAction.HOME -> Icons.Rounded.Home
    HeaderHoldAction.BACK -> Icons.Rounded.ChevronLeft
    HeaderHoldAction.BOOKMARKS -> Icons.Rounded.Bookmark
    HeaderHoldAction.TRANSLATE -> Icons.Rounded.Translate
    HeaderHoldAction.SETTINGS -> Icons.Rounded.Settings
}

@Composable
private fun SettingLabel(text: String) {
    Spacer(Modifier.height(16.dp))
    Text(
        text.uppercase(),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
        fontSize = 10.sp,
        letterSpacing = 1.5.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SettingCard(content: @Composable ColumnScope.() -> Unit) {
    val dark = LocalIsDark.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (dark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.92f)),
        content = content
    )
}

@Composable
private fun ChoiceRow(
    title: String,
    selected: Boolean,
    icon: ImageVector? = null,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                icon,
                null,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
        }
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 14.sp,
            modifier = Modifier.weight(1f)
        )
        RadioButton(
            selected = selected,
            onClick = onClick,
            colors = RadioButtonDefaults.colors(selectedColor = MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun StepperRow(
    title: String,
    subtitle: String,
    values: List<Int>,
    index: Int,
    format: (Int) -> String,
    onChange: (Int) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
        }
        Spacer(Modifier.width(8.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(horizontal = 2.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = index > 0) { onChange(values[(index - 1).coerceAtLeast(0)]) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.ChevronLeft,
                    null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (index > 0) 0.8f else 0.25f),
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                format(if (index in values.indices) values[index] else values.first()),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
            Box(
                Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(enabled = index < values.lastIndex) {
                        onChange(values[(index + 1).coerceAtMost(values.lastIndex)])
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.ChevronRight,
                    null,
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (index < values.lastIndex) 0.8f else 0.25f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun TranslateSheet(
    currentUrl: String,
    onDismiss: () -> Unit,
    onTranslate: (String) -> Unit
) {
    var target by remember { mutableStateOf(Settings.translateTarget) }
    val langs = listOf(
        "ru" to "Русский",
        "en" to "Английский",
        "de" to "Немецкий",
        "uk" to "Украинский",
        "fr" to "Французский",
        "es" to "Испанский"
    )

    SheetFrame(title = "Перевод страницы", onDismiss = onDismiss) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text(
                if (currentUrl.isBlank()) "Откройте страницу, чтобы перевести её." else "Текущая страница:",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
            if (currentUrl.isNotBlank()) {
                Text(
                    currentUrl,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
            Spacer(Modifier.height(16.dp))

            Text("На какой язык?", color = MaterialTheme.colorScheme.onSurface, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(8.dp))
            SettingCard {
                langs.forEachIndexed { i, (code, name) ->
                    if (i > 0) DividerLine(Modifier.padding(start = 14.dp))
                    ChoiceRow(title = name, selected = target == code) { target = code }
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = {
                    Settings.translateTarget = target
                    if (currentUrl.isNotBlank()) onTranslate(translateUrl(currentUrl, target)) else onDismiss()
                },
                enabled = currentUrl.isNotBlank(),
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(Icons.Outlined.Translate, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Перевести", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Откроется официальный прокси Google (translate.goog): адрес сайта остаётся в адресной строке, поэтому капчи и формы работают корректно.",
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                fontSize = 11.sp
            )
            Spacer(Modifier.height(28.dp))
        }
    }
}

private fun translateUrl(url: String, target: String): String {
    val uri = runCatching { Uri.parse(url) }.getOrNull()
    if (uri == null || uri.host.isNullOrBlank()) {
        return "https://translate.google.com/translate?sl=auto&tl=$target&u=${Uri.encode(url)}"
    }
    val hostSlug = uri.host!!.lowercase().replace(".", "-")
    val path = uri.path.orEmpty()
    val query = uri.query?.let { "&$it" }.orEmpty()
    return "https://$hostSlug.translate.goog$path?_x_tr_sl=auto&_x_tr_tl=$target&_x_tr_hl=$target$query"
}
