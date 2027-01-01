package com.himinima.aetherbrowser

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.himinima.aetherbrowser.data.Settings
import com.himinima.aetherbrowser.ui.AetherMascot
import com.himinima.aetherbrowser.ui.LocalGlassBackdrop
import com.himinima.aetherbrowser.ui.MascotMood
import com.himinima.aetherbrowser.ui.liquidGlass
import com.himinima.aetherbrowser.ui.liquidGlassSmall
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun OnboardingScreen(onFinish: (String, Set<Interest>) -> Unit) {
    var step by remember { mutableIntStateOf(0) }
    var nickname by remember { mutableStateOf(Settings.nickname) }
    var interests by remember { mutableStateOf(emptySet<Interest>()) }
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }

    val transition = rememberInfiniteTransition(label = "onboardingBg")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Reverse),
        label = "drift"
    )

    val surface = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer

    val onboardingBackdrop = rememberLayerBackdrop()
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxSize()
                .layerBackdrop(onboardingBackdrop)
                .background(surface)
                .drawBehind {
                    drawRect(
                        Brush.linearGradient(
                            colors = listOf(surface, primaryContainer.copy(alpha = 0.55f), surface),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height)
                        )
                    )
                    val angle = drift * (2f * PI.toFloat())
                    val cx = size.width * (0.5f + 0.30f * cos(angle))
                    val cy = size.height * (0.20f + 0.09f * sin(angle))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(primary.copy(alpha = 0.26f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = size.width * 0.85f
                        ),
                        radius = size.width * 0.85f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondary.copy(alpha = 0.20f), Color.Transparent),
                            center = Offset(size.width * (0.9f - 0.25f * drift), size.height * 0.84f),
                            radius = size.width * 0.72f
                        ),
                        radius = size.width * 0.72f,
                        center = Offset(size.width * (0.9f - 0.25f * drift), size.height * 0.84f)
                    )
                }
        )
        CompositionLocalProvider(LocalGlassBackdrop provides onboardingBackdrop) {
            Column(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 22.dp)
            ) {
                Row(
                    Modifier.fillMaxWidth().height(48.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (step < 3) {
                        TextButton(onClick = { onFinish(nickname, interests) }) {
                            Text(
                                "Пропустить",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.55f)
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        (slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { it / 3 } + fadeIn(tween(320))) togetherWith
                            (slideOutHorizontally(tween(320)) { -it / 4 } + fadeOut(tween(200)))
                    },
                    modifier = Modifier.weight(1f),
                    label = "onboardingStep"
                ) { current ->
                    when (current) {
                        0 -> WelcomeStep()
                        1 -> NicknameStep(
                            nickname = nickname,
                            onChange = { nickname = it },
                            focus = focus
                        )
                        2 -> InterestsStep(
                            selected = interests,
                            onToggle = { interest ->
                                interests = if (interest in interests) interests - interest else interests + interest
                            }
                        )
                        else -> FinishStep(nickname)
                    }
                }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(4) { i ->
                        val active = i == step
                        val width by animateFloatAsState(if (active) 24f else 7f, tween(260), label = "dot$i")
                        Box(
                            Modifier
                                .padding(horizontal = 3.dp)
                                .height(7.dp)
                                .width(width.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) primary
                                    else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.20f)
                                )
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = {
                        keyboard?.hide()
                        when (step) {
                            0 -> step = 1
                            1 -> step = 2
                            2 -> step = 3
                            else -> onFinish(nickname, interests)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(
                        text = when (step) {
                            0 -> "Дальше"
                            1 -> "Сохранить имя"
                            2 -> "Дальше"
                            else -> "Начать"
                        },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun WelcomeStep() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(8.dp))
        Box(contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .size(190.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                Color.Transparent
                            )
                        )
                    )
            )
            AetherMascot(
                size = 152.dp,
                mood = MascotMood.HAPPY,
                isActive = true,
                showMouth = false
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Добро пожаловать",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 31.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Быстрый браузер, который уважает твоё время и приватность",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Shield,
                title = "Без рекламы",
                subtitle = "Чистые страницы"
            )
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.VisibilityOff,
                title = "Инкогнито",
                subtitle = "Без истории и следов"
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.History,
                title = "Автоочистка",
                subtitle = "История исчезает сама"
            )
            FeatureCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Search,
                title = "Свой поиск",
                subtitle = "Google, Яндекс, DDG"
            )
        }
        Spacer(Modifier.height(16.dp))
        AnimatedVisibility(
            visible = shown,
            enter = fadeIn(tween(420))
        ) {
            Text(
                "Настроить всё можно в любой момент",
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f),
                fontSize = 11.sp
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun FeatureCard(
    modifier: Modifier,
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Column(
        modifier
            .liquidGlassSmall(RoundedCornerShape(20.dp))
            .padding(horizontal = 13.dp, vertical = 13.dp)
    ) {
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                icon,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.height(2.dp))
        Text(
            subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            maxLines = 2
        )
    }
}

@Composable
private fun NicknameStep(
    nickname: String,
    onChange: (String) -> Unit,
    focus: FocusRequester
) {
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(320)
        runCatching { focus.requestFocus() }
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AetherMascot(
            size = 132.dp,
            mood = MascotMood.WOW,
            isActive = false,
            showMouth = false
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Как тебя зовут?",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Имя появится на главной странице",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .height(54.dp)
                .liquidGlass(shape = RoundedCornerShape(27.dp))
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.weight(1f)) {
                if (nickname.isEmpty()) {
                    Text(
                        "Твоё имя",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp
                    )
                }
                BasicTextField(
                    value = nickname,
                    onValueChange = { onChange(it.take(24)) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { }),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            "Можно пропустить — имя всегда можно ввести позже",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.38f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun InterestsStep(
    selected: Set<Interest>,
    onToggle: (Interest) -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Что тебе интересно?",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Выбери темы — будем показывать заголовки статей каждый день",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(22.dp))
        InterestPicker(
            selected = selected,
            onToggle = onToggle,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun FinishStep(nickname: String) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        AetherMascot(
            size = 154.dp,
            mood = MascotMood.HAPPY,
            isActive = true,
            showMouth = false
        )
        Spacer(Modifier.height(20.dp))
        Text(
            if (nickname.isBlank()) "Всё готово!" else "Приятно познакомиться,\n$nickname!",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "Приватность и быстрый поиск уже настроены.\nОстальное можно изменить в настройках.",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.58f),
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            lineHeight = 19.sp
        )
        Spacer(Modifier.height(24.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Rounded.AutoAwesome,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                "Подсказка: маскота можно тянуть пальцем",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 11.sp
            )
        }
    }
}
