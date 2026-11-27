package com.example.roadmap

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.sin

private data class BankSection(
    val goal: Goal,
    val startAmount: Long,
    val endAmount: Long,
    val fraction: Float,
    val fundedAmount: Long,
    val tintColor: Color
) {
    val isFunded: Boolean get() = fundedAmount >= goal.effectivePrice && goal.effectivePrice > 0L
    val progress: Float
        get() = if (goal.effectivePrice <= 0L) 0f else (fundedAmount.toDouble() / goal.effectivePrice.toDouble()).toFloat().coerceIn(0f, 1f)
}

@Composable
private fun sectionTintPalette(colors: AppPalette): List<Color> {
    return remember(colors) {
        listOf(
            colors.accent,
            colors.success,
            lerp(colors.accent, colors.success, 0.5f),
            colors.warning,
            lerp(colors.accent, colors.danger, 0.45f),
            lerp(colors.success, colors.warning, 0.5f)
        )
    }
}

@Composable
fun BankScreen(
    goals: List<Goal>,
    bankBalance: Long,
    onUpdateBalance: (Long) -> Unit,
    onOpenGoal: (Goal) -> Unit
) {
    val colors = LocalAppPalette.current
    val tints = sectionTintPalette(colors)

    var showDepositDialog by remember { mutableStateOf(false) }
    var isWithdrawMode by remember { mutableStateOf(false) }

    val pricedGoals = remember(goals) { goals.filter { it.effectivePrice > 0L } }
    val totalTarget = remember(pricedGoals) { pricedGoals.sumOf { it.effectivePrice } }

    val sections = remember(pricedGoals, totalTarget, bankBalance, tints) {
        if (totalTarget <= 0L) {
            emptyList()
        } else {
            var cursor = 0L
            pricedGoals.mapIndexed { idx, goal ->
                val price = goal.effectivePrice
                val start = cursor
                val end = cursor + price
                cursor = end
                val funded = (bankBalance - start).coerceIn(0L, price)
                val fraction = (price.toDouble() / totalTarget.toDouble()).toFloat().coerceAtLeast(0.001f)
                BankSection(
                    goal = goal,
                    startAmount = start,
                    endAmount = end,
                    fraction = fraction,
                    fundedAmount = funded,
                    tintColor = tints[idx % tints.size]
                )
            }
        }
    }

    val fillRatio = if (totalTarget > 0L) {
        (bankBalance.toDouble() / totalTarget.toDouble()).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    val animatedFill by animateFloatAsState(
        targetValue = fillRatio,
        animationSpec = tween(durationMillis = 760, easing = FastOutSlowInEasing),
        label = "bank_fill_ratio"
    )

    // Плавная анимация отображаемого баланса с сохранением точности Long
    var displayedBalance by remember { mutableStateOf(bankBalance) }
    val balanceAnim = remember { Animatable(0f) }
    LaunchedEffect(bankBalance) {
        val from = displayedBalance
        val to = bankBalance
        if (from != to) {
            balanceAnim.snapTo(0f)
            balanceAnim.animateTo(1f, animationSpec = tween(480, easing = FastOutSlowInEasing)) {
                displayedBalance = from + ((to - from) * value).toLong()
            }
            displayedBalance = to
        }
    }

    // Вспышка стекла при пополнении копилки
    val depositPulse = remember { Animatable(0f) }
    var lastBalance by remember { mutableStateOf(bankBalance) }
    LaunchedEffect(bankBalance) {
        if (bankBalance > lastBalance) {
            depositPulse.snapTo(1f)
            depositPulse.animateTo(0f, animationSpec = tween(650, easing = FastOutSlowInEasing))
        }
        lastBalance = bankBalance
    }

    val isFull = totalTarget > 0L && bankBalance >= totalTarget

    Column(modifier = Modifier.fillMaxSize()) {
        // Верхняя сводка в едином стиле с Planner и Marks
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val balanceBorder by animateColorAsState(
                    targetValue = if (isFull) colors.success else colors.borderDefault,
                    animationSpec = tween(300),
                    label = "bank_bal_border"
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isFull) colors.successBg else colors.surfaceElevated)
                        .border(1.dp, balanceBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = "В КОПИЛКЕ",
                        color = if (isFull) colors.success else colors.accent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = formatRubles(displayedBalance),
                        color = if (isFull) colors.success else colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderDefault, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Text(
                        text = "ВСЕГО ЦЕЛЕЙ",
                        color = colors.textSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (totalTarget > 0L) formatRubles(totalTarget) else "—",
                        color = colors.textPrimary,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
            TraderProgressBar(progress = fillRatio)
            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val remaining = (totalTarget - bankBalance).coerceAtLeast(0L)
                Text(
                    text = if (totalTarget == 0L) "Укажи цены у целей" else if (remaining == 0L) "Все цели закрыты!" else "Осталось: ${formatRubles(remaining)}",
                    color = if (isFull) colors.success else colors.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${(animatedFill * 100).toInt()}%",
                    color = if (animatedFill > 0f) colors.success else colors.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Главный блок: слева кнопки внесения, справа стеклянная копилка с секциями
            item(key = "glass_bank_hero") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Левая колонка: кнопки внесения в копилку
                    Column(
                        modifier = Modifier
                            .width(96.dp)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "ВНЕСТИ",
                            color = colors.textMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(start = 2.dp)
                        )

                        listOf(
                            "+100" to 100L,
                            "+500" to 500L,
                            "+1 000" to 1000L,
                            "+5 000" to 5000L
                        ).forEach { (label, delta) ->
                            QuickDepositButton(
                                label = label,
                                accentTint = colors.accent,
                                onClick = { onUpdateBalance(bankBalance + delta) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }

                        // Своя сумма (+) и Снять (−)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.accent)
                                    .clickable {
                                        isWithdrawMode = false
                                        showDepositDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Внести сумму",
                                    tint = colors.onAccent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(colors.surfaceElevated)
                                    .border(1.dp, colors.borderDefault, RoundedCornerShape(12.dp))
                                    .clickable(enabled = bankBalance > 0L) {
                                        isWithdrawMode = true
                                        showDepositDialog = true
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Remove,
                                    contentDescription = "Снять сумму",
                                    tint = if (bankBalance > 0L) colors.danger else colors.textMuted.copy(alpha = 0.4f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Правая часть: сама стеклянная копилка
                    GlassPiggyVessel(
                        sections = sections,
                        animatedFill = animatedFill,
                        pulseAlpha = depositPulse.value,
                        totalTarget = totalTarget,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }

            if (sections.isEmpty()) {
                item(key = "empty_bank_hint") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(colors.cardDark)
                            .border(1.dp, colors.borderDefault, RoundedCornerShape(16.dp))
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Savings,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Секции копилки пока пусты",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Создай цель во вкладке PLANNER и укажи цену (или задай цены у подцелей) — копилка сама разделится на пропорциональные секции.",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            } else {
                item(key = "sections_header") {
                    Text(
                        text = "СЕКЦИИ КОПИЛКИ (СНИЗУ ВВЕРХ)",
                        color = colors.textMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )
                }

                items(sections, key = { it.goal.id }) { section ->
                    BankSectionCard(
                        section = section,
                        onClick = { onOpenGoal(section.goal) }
                    )
                }
            }
        }
    }

    if (showDepositDialog) {
        BankAmountDialog(
            initialWithdraw = isWithdrawMode,
            currentBalance = bankBalance,
            onDismiss = { showDepositDialog = false },
            onConfirm = { newBalance ->
                onUpdateBalance(newBalance.coerceAtLeast(0L))
                showDepositDialog = false
            }
        )
    }
}

@Composable
private fun QuickDepositButton(
    label: String,
    accentTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        colors.surfaceElevated,
                        lerp(colors.surfaceElevated, accentTint, 0.10f)
                    )
                )
            )
            .border(1.dp, accentTint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = colors.textPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )
    }
}

@Composable
private fun GlassPiggyVessel(
    sections: List<BankSection>,
    animatedFill: Float,
    pulseAlpha: Float,
    totalTarget: Long,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppPalette.current
    val infiniteTransition = rememberInfiniteTransition(label = "liquid_wave")
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )
    val bubbleProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "bubble_phase"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Стеклянная крышка с прорезью для монет
        Box(
            modifier = Modifier
                .width(78.dp)
                .height(12.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            colors.surfaceElevated,
                            colors.accent.copy(alpha = 0.30f),
                            colors.surfaceElevated
                        )
                    )
                )
                .border(
                    width = 1.5.dp,
                    color = colors.accent.copy(alpha = 0.65f + 0.35f * pulseAlpha),
                    shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(34.dp)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(colors.bgDark.copy(alpha = 0.85f))
            )
        }

        // Основная стеклянная колба
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val corner = 24.dp.toPx()
                val vesselPath = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = w,
                            bottom = h,
                            cornerRadius = CornerRadius(corner, corner)
                        )
                    )
                }

                clipPath(vesselPath) {
                    // Базовый тёмно-стеклянный фон
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                colors.surfaceElevated.copy(alpha = 0.72f),
                                colors.cardDark.copy(alpha = 0.92f)
                            )
                        )
                    )

                    // Секции с разными фоновыми оттенками (снизу вверх)
                    if (sections.isNotEmpty()) {
                        var currentBottomY = h
                        sections.forEachIndexed { idx, sec ->
                            val secHeight = h * sec.fraction
                            val secTopY = (currentBottomY - secHeight).coerceAtLeast(0f)

                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(
                                        sec.tintColor.copy(alpha = 0.13f),
                                        sec.tintColor.copy(alpha = 0.05f),
                                        sec.tintColor.copy(alpha = 0.11f)
                                    )
                                ),
                                topLeft = Offset(0f, secTopY),
                                size = Size(w, currentBottomY - secTopY)
                            )

                            currentBottomY = secTopY
                        }
                    }

                    // Анимированная жидкость с волной и пузырьками
                    if (animatedFill > 0.003f) {
                        val liquidTopY = h * (1f - animatedFill)
                        val waveAmp = if (animatedFill >= 0.99f) 0f else 5.5.dp.toPx()
                        val liquidPath = Path().apply {
                            moveTo(0f, h)
                            lineTo(0f, liquidTopY)
                            val steps = 36
                            for (i in 0..steps) {
                                val x = w * (i.toFloat() / steps)
                                val angle = (i.toFloat() / steps) * (2.0 * Math.PI) * 1.4 + wavePhase
                                val y = liquidTopY + (sin(angle) * waveAmp).toFloat()
                                lineTo(x, y)
                            }
                            lineTo(w, h)
                            close()
                        }

                        val liquidBottomColor = lerp(colors.accent, colors.success, 0.25f)
                        val liquidTopColor = lerp(colors.accent, colors.success, 0.70f)

                        drawPath(
                            path = liquidPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    liquidTopColor.copy(alpha = 0.78f),
                                    liquidBottomColor.copy(alpha = 0.52f)
                                ),
                                startY = liquidTopY,
                                endY = h
                            )
                        )

                        // Яркая кромка волны (мениск)
                        if (animatedFill < 0.99f) {
                            val crestPath = Path().apply {
                                val steps = 36
                                for (i in 0..steps) {
                                    val x = w * (i.toFloat() / steps)
                                    val angle = (i.toFloat() / steps) * (2.0 * Math.PI) * 1.4 + wavePhase
                                    val y = liquidTopY + (sin(angle) * waveAmp).toFloat()
                                    if (i == 0) moveTo(x, y) else lineTo(x, y)
                                }
                            }
                            drawPath(
                                path = crestPath,
                                color = Color.White.copy(alpha = 0.42f + 0.3f * pulseAlpha),
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }

                        // Лёгкие поднимающиеся пузырьки внутри жидкости
                        val liquidHeight = (h - liquidTopY).coerceAtLeast(1f)
                        if (liquidHeight > 24.dp.toPx()) {
                            val bubbleSeeds = listOf(0.18f, 0.38f, 0.57f, 0.76f, 0.88f)
                            bubbleSeeds.forEachIndexed { idx, xFrac ->
                                val phase = (bubbleProgress + idx * 0.21f) % 1f
                                val by = h - phase * (liquidHeight - 8.dp.toPx())
                                val bx = w * xFrac + sin(phase * 6.28f + idx) * 4.dp.toPx()
                                val radius = (2.2f + (idx % 3) * 1.1f).dp.toPx()
                                val alpha = ((1f - phase) * 0.32f).coerceIn(0f, 0.35f)
                                drawCircle(
                                    color = Color.White.copy(alpha = alpha),
                                    radius = radius,
                                    center = Offset(bx, by)
                                )
                            }
                        }
                    }

                    // Пунктирные разделители секций поверх жидкости
                    if (sections.size > 1) {
                        val dash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                        var currentBottomY = h
                        for (i in 0 until sections.lastIndex) {
                            val secHeight = h * sections[i].fraction
                            val dividerY = (currentBottomY - secHeight).coerceIn(2f, h - 2f)
                            drawLine(
                                color = colors.textPrimary.copy(alpha = 0.42f),
                                start = Offset(10.dp.toPx(), dividerY),
                                end = Offset(w - 10.dp.toPx(), dividerY),
                                strokeWidth = 1.3.dp.toPx(),
                                pathEffect = dash
                            )
                            currentBottomY = dividerY
                        }
                    }

                    // Стеклянные блики (левая вертикальная полоса + мягкий верхний отсвет)
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.14f),
                                Color.White.copy(alpha = 0.03f),
                                Color.Transparent
                            ),
                            startX = 0f,
                            endX = w * 0.28f
                        )
                    )
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = 0.07f)
                            ),
                            startX = w * 0.84f,
                            endX = w
                        )
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = h * 0.18f
                        )
                    )

                    // Вспышка при пополнении
                    if (pulseAlpha > 0.01f) {
                        drawRect(color = colors.accent.copy(alpha = 0.14f * pulseAlpha))
                    }
                }

                // Внешняя стеклянная обводка в цвет активной темы
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = (0.82f + 0.18f * pulseAlpha).coerceAtMost(1f)),
                            lerp(colors.borderDefault, colors.accent, 0.45f + 0.4f * pulseAlpha),
                            colors.accent.copy(alpha = 0.72f)
                        )
                    ),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = (1.8f + 1.0f * pulseAlpha).dp.toPx())
                )
            }

            // Подписи секций поверх колбы (строго совпадают по пропорциям с Canvas)
            if (sections.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    sections.reversed().forEach { sec ->
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(sec.fraction),
                            contentAlignment = Alignment.Center
                        ) {
                            if (maxHeight >= 36.dp) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (sec.isFunded) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = colors.textPrimary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = sec.goal.title,
                                            color = colors.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = formatRubles(sec.goal.effectivePrice),
                                        color = colors.textPrimary.copy(alpha = 0.85f),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            } else if (maxHeight >= 18.dp) {
                                Text(
                                    text = "${sec.goal.title} • ${formatRubles(sec.goal.effectivePrice)}",
                                    color = colors.textPrimary,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.Savings,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (totalTarget == 0L) "Нет целей с ценой" else "0 ₽",
                            color = colors.textMuted,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BankSectionCard(
    section: BankSection,
    onClick: () -> Unit
) {
    val colors = LocalAppPalette.current
    val borderColor by animateColorAsState(
        targetValue = if (section.isFunded) colors.success else colors.borderDefault,
        animationSpec = tween(300),
        label = "sec_card_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (section.isFunded) colors.successBg else colors.cardDark,
        animationSpec = tween(300),
        label = "sec_card_bg"
    )
    val pricedSubs = remember(section.goal.subGoals) {
        section.goal.subGoals.filter { it.price > 0L }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(if (section.isFunded) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(section.tintColor)
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = section.goal.title,
                        color = colors.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (section.goal.isPriceFromSubGoals) {
                        Text(
                            text = "Сложено из ${pricedSubs.size} подцелей",
                            color = colors.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (section.isFunded) colors.success.copy(alpha = 0.2f) else colors.surfaceElevated)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (section.isFunded) "НАКОПЛЕНО" else "${(section.progress * 100).toInt()}%",
                    color = if (section.isFunded) colors.success else colors.accent,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        TraderProgressBar(progress = section.progress)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${formatRubles(section.fundedAmount)} / ${formatRubles(section.goal.effectivePrice)}",
                color = colors.textPrimary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold
            )
            val sharePct = (section.fraction * 100).toInt().coerceAtLeast(1)
            Text(
                text = "Доля: $sharePct%",
                color = colors.textSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        if (pricedSubs.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = colors.borderDefault.copy(alpha = 0.65f), thickness = 1.dp)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                pricedSubs.forEach { sub ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "• ${sub.title}",
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formatRubles(sub.price),
                            color = colors.textSecondary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BankAmountDialog(
    initialWithdraw: Boolean,
    currentBalance: Long,
    onDismiss: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val colors = LocalAppPalette.current
    var withdrawMode by remember { mutableStateOf(initialWithdraw) }
    var amountText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardDark,
        title = {
            Text(
                text = if (withdrawMode) "Снять из копилки" else "Внести в копилку",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Переключатель Внести / Снять
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderDefault, RoundedCornerShape(10.dp))
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(false to "ВНЕСТИ", true to "СНЯТЬ").forEach { (isW, title) ->
                        val selected = withdrawMode == isW
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (selected) {
                                        if (isW) colors.danger else colors.accent
                                    } else {
                                        Color.Transparent
                                    }
                                )
                                .clickable { withdrawMode = isW }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                color = if (selected) {
                                    if (isW) Color.White else colors.onAccent
                                } else {
                                    colors.textSecondary
                                },
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Text(
                    text = "Сейчас в копилке: ${formatRubles(currentBalance)}",
                    color = colors.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw -> amountText = raw.filter { it.isDigit() }.take(10) },
                    label = { Text("Сумма в рублях (₽)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                if (withdrawMode && currentBalance > 0L) {
                    OutlinedButton(
                        onClick = { onConfirm(0L) },
                        border = BorderStroke(1.dp, colors.danger.copy(alpha = 0.6f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Обнулить копилку", color = colors.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = {
            val delta = amountText.toLongOrNull() ?: 0L
            Button(
                onClick = {
                    val result = if (withdrawMode) {
                        (currentBalance - delta).coerceAtLeast(0L)
                    } else {
                        currentBalance + delta
                    }
                    onConfirm(result)
                },
                enabled = delta > 0L,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (withdrawMode) colors.danger else colors.accent,
                    contentColor = if (withdrawMode) Color.White else colors.onAccent
                ),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(if (withdrawMode) "Снять" else "Внести", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = colors.textSecondary)
            }
        }
    )
}