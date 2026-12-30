package com.himinima.aetherbrowser

import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himinima.aetherbrowser.data.*
import com.himinima.aetherbrowser.net.AdBlocker
import com.himinima.aetherbrowser.ui.*
import com.himinima.aetherbrowser.ui.hapticClickable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val SheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)

@Composable
internal fun SheetFrame(
    title: String,
    onDismiss: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    val solid = LocalSolidSheets.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .liquidGlass(
                    shape = SheetShape,
                    blurRadius = 32.dp,
                    fill = claudePanelBg(alpha = if (solid) 1f else 0.88f),
                    shadow = com.kyant.backdrop.shadow.Shadow(
                        radius = 28.dp,
                        color = Color.Black.copy(alpha = 0.20f)
                    )
                )
        ) {
            Box(
                Modifier
                    .padding(top = 10.dp)
                    .align(Alignment.CenterHorizontally)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    title,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                actions()
                Spacer(Modifier.width(4.dp))
                CircleIconButton(
                    icon = Icons.Filled.Close,
                    contentDescription = "Закрыть",
                    size = 34.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = onDismiss
                )
            }
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxSize(), content = content)
            }
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

private fun Modifier.graphicsLayerCompat(progress: Float): Modifier =
    this
        .then(Modifier.offset(y = (48 * (1f - progress)).dp))
        .then(Modifier.scale(0.96f + 0.04f * progress))

@Composable
private fun cardFill(): Color =
    if (com.himinima.aetherbrowser.ui.LocalIsDark.current) Color.White.copy(alpha = 0.08f)
    else Color.White.copy(alpha = 0.66f)

@Composable
fun MenuSheet(
    downloadsActive: Int,
    onDismiss: () -> Unit,
    onAction: (MenuAction) -> Unit,
    onZoomChange: (Int) -> Unit = {}
) {
    var zoom by remember { mutableStateOf(Settings.textZoom) }
    SheetFrame(title = "Меню", onDismiss = onDismiss) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(4.dp))

            // Масштаб страниц: тот же шаг, что и в настройках «Сайты»
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.TextFields, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Масштаб страниц", color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("Как сайты отображаются в браузере", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                }
                Row(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(horizontal = 2.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(enabled = zoom > 70) {
                                val next = (zoom - 5).coerceAtLeast(70)
                                zoom = next
                                Settings.textZoom = next
                                onZoomChange(next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.ChevronLeft, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (zoom > 70) 0.8f else 0.25f), modifier = Modifier.size(18.dp))
                    }
                    Text("$zoom%", color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 6.dp))
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(enabled = zoom < 130) {
                                val next = (zoom + 5).coerceAtMost(130)
                                zoom = next
                                Settings.textZoom = next
                                onZoomChange(next)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = if (zoom < 130) 0.8f else 0.25f), modifier = Modifier.size(18.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))

            MenuRow(Icons.Outlined.Download, "Загрузки", if (downloadsActive > 0) "$downloadsActive активных" else null) {
                onAction(MenuAction.DOWNLOADS)
            }
            MenuRow(Icons.Outlined.History, "История", "очищается каждый час") {
                onAction(MenuAction.HISTORY)
            }
            MenuRow(Icons.Outlined.Translate, "Перевод", null) {
                onAction(MenuAction.TRANSLATE)
            }
            MenuRow(Icons.Outlined.Bookmarks, "Закладки", null) {
                onAction(MenuAction.BOOKMARKS)
            }
            MenuRow(Icons.Outlined.Tab, "Вкладки", "сбрасываются раз в сутки") {
                onAction(MenuAction.TABS)
            }
            MenuRow(Icons.Outlined.Settings, "Настройки", null) {
                onAction(MenuAction.SETTINGS)
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, subtitle: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .hapticClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            if (subtitle != null) {
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
            }
        }
        Icon(
            Icons.Filled.ChevronRight,
            null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
fun TabsSheet(
    controller: TabsController,
    onDismiss: () -> Unit,
    onOpened: (String) -> Unit
) {
    val tabs = controller.tabs.toList()
    SheetFrame(
        title = "Вкладки (${tabs.size})",
        onDismiss = onDismiss,
        actions = {
            CircleIconButton(
                icon = Icons.Filled.Add,
                contentDescription = "Новая вкладка",
                size = 34.dp,
                tint = MaterialTheme.colorScheme.onSurface,
                onClick = {
                    controller.newTab()
                    onOpened("")
                }
            )
        }
    ) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
        ) {
            items(tabs.size) { index ->
                val t = tabs[index]
                val isActive = index == controller.activeIndex
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(
                            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                        .border(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
                            RoundedCornerShape(20.dp)
                        )
                        .clickable {
                            controller.select(index)
                            onOpened(t.url)
                        }
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FaviconBadge(
                        icon = t.icon,
                        title = if (t.pageTitle.isNotBlank()) t.pageTitle else t.title,
                        url = t.url,
                        size = 34.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = when {
                                t.pageTitle.isNotBlank() -> t.pageTitle
                                t.url.isNotBlank() -> t.url
                                else -> "Новая вкладка"
                            },
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (t.url.isNotBlank()) {
                            Text(
                                t.url,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    CircleIconButton(
                        icon = Icons.Filled.Close,
                        contentDescription = "Закрыть вкладку",
                        size = 30.dp,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { controller.closeTab(index) }
                    )
                }
            }
            item {
                Spacer(Modifier.height(10.dp))
                Text(
                    "Вкладки закрываются автоматически раз в сутки",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
fun DownloadsSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var items by remember { mutableStateOf<List<DownloadItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var confirmDelete by remember { mutableStateOf<Pair<DownloadItem, Boolean>?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            val result = withContext(Dispatchers.IO) {
                runCatching { Downloads.list(context) }.getOrDefault(emptyList())
            }
            items = result
            loading = false
            if (items.none { Downloads.trulyRunning(it) }) break
            delay(800)
        }
    }

    confirmDelete?.let { (item, withFile) ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text(if (withFile) "Удалить файл?" else "Удалить загрузку?", fontWeight = FontWeight.Medium) },
            text = {
                Text(
                    if (withFile) "Файл «${item.fileName}» будет удалён с устройства безвозвратно."
                    else "Запись исчезнет из списка, файл останется на устройстве."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    Downloads.remove(context, item.id, withFile)
                    items = items.filterNot { it.id == item.id }
                    confirmDelete = null
                }) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Отмена") } }
        )
    }

    SheetFrame(title = "Загрузки", onDismiss = onDismiss) {
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
            }
        } else if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Download,
                title = "Пока ничего нет",
                subtitle = "Файлы отсюда не попадают в историю — они лежат в «Загрузках» телефона.",
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(items, key = { it.id }) { item ->
                    val running = Downloads.trulyRunning(item)
                    val pendingTooLong = !running && item.isRunning
                    val statusColor = when {
                        item.isFailed || pendingTooLong -> MaterialTheme.colorScheme.error
                        item.isDone -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    val statusText = when {
                        pendingTooLong -> "Не отвечает"
                        running && item.total <= 0 -> "Загрузка…"
                        else -> Downloads.statusLabel(item)
                    }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                            .clickable {
                                if (item.isDone) {
                                    val opened = runCatching { Downloads.openFile(context, item) }.getOrDefault(false)
                                    if (!opened) {
                                        Toast.makeText(
                                            context,
                                            "Не удалось открыть — файл не найден на устройстве",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(
                                        if (item.isFailed || pendingTooLong) MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
                                        else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    when {
                                        item.isFailed -> Icons.Filled.ErrorOutline
                                        item.isDone -> Icons.Filled.CheckCircle
                                        pendingTooLong -> Icons.Outlined.HourglassEmpty
                                        else -> Icons.Filled.Download
                                    },
                                    null,
                                    tint = if (item.isFailed || pendingTooLong) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.fileName.ifBlank { "Файл" },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        statusText,
                                        color = statusColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (item.total > 0 && !item.isDone) {
                                        Text(
                                            " · ${Downloads.formatSize(item.bytes, item.total)}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                            CircleIconButton(
                                icon = Icons.Outlined.DeleteSweep,
                                contentDescription = "Удалить загрузку",
                                size = 32.dp,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                onClick = { confirmDelete = item to false }
                            )
                            CircleIconButton(
                                icon = Icons.Outlined.DeleteForever,
                                contentDescription = "Удалить файл",
                                size = 32.dp,
                                tint = MaterialTheme.colorScheme.error,
                                onClick = { confirmDelete = item to true }
                            )
                        }
                        if (running) {
                            Spacer(Modifier.height(12.dp))
                            if (item.total > 0) {
                                Row(
                                    Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "Скачивается",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        "${(item.progress * 100).toInt().coerceIn(0, 100)}%",
                                        color = MaterialTheme.colorScheme.onSurface,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { item.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            } else {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                                )
                            }
                        } else if (item.isDone) {
                            Spacer(Modifier.height(10.dp))
                            LinearProgressIndicator(
                                progress = { 1f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(4.dp),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                                strokeCap = androidx.compose.ui.graphics.StrokeCap.Round
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
fun HistorySheet(onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    var items by remember { mutableStateOf(HistoryStore.all()) }
    val fmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    SheetFrame(
        title = "История",
        onDismiss = onDismiss,
        actions = {
            if (items.isNotEmpty()) {
                CircleIconButton(
                    icon = Icons.Outlined.DeleteOutline,
                    contentDescription = "Очистить",
                    size = 34.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        HistoryStore.clear()
                        items = emptyList()
                    }
                )
            }
        }
    ) {
        Text(
            "Записи удаляются автоматически через ${Settings.historyTtlMinutes} мин.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 2.dp)
        )
        Spacer(Modifier.height(6.dp))
        if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.History,
                title = "История пуста",
                subtitle = "Всё, что было раньше, уже удалено по таймеру.",
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(items, key = { it.url + it.timestamp }) { entry ->
                    RowItem(onClick = { onOpen(entry.url) }) {
                        FaviconBadge(icon = null, title = entry.title, url = entry.url, size = 32.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                entry.title.ifBlank { entry.url },
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                android.net.Uri.decode(entry.url),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            fmt.format(Date(entry.timestamp)),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            fontSize = 10.sp
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
fun BookmarksSheet(
    version: Int,
    onDismiss: () -> Unit,
    onOpen: (String) -> Unit,
    onChanged: () -> Unit
) {
    var items by remember(version) { mutableStateOf(BookmarkStore.all()) }

    SheetFrame(title = "Закладки", onDismiss = onDismiss) {
        if (items.isEmpty()) {
            EmptyState(
                icon = Icons.Outlined.Bookmarks,
                title = "Нет закладок",
                subtitle = "Нажмите на значок закладки рядом с адресной строкой, чтобы сохранить страницу.",
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp)
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)
            ) {
                items(items, key = { it.url }) { bm ->
                    RowItem(onClick = { onOpen(bm.url) }) {
                        FaviconBadge(icon = null, title = bm.title, url = bm.url, size = 32.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                bm.title.ifBlank { bm.url },
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                android.net.Uri.decode(bm.url),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        CircleIconButton(
                            icon = Icons.Filled.Bookmark,
                            contentDescription = "Удалить",
                            size = 30.dp,
                            tint = MaterialTheme.colorScheme.primary,
                            onClick = {
                                BookmarkStore.remove(bm.url)
                                items = BookmarkStore.all()
                                onChanged()
                            }
                        )
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}
