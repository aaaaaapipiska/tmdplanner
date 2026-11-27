package com.example.roadmap

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

enum class AppTab { PLANNER, MARKS, BANK }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        val storage = RoadmapStorage(applicationContext)
        setContent {
            RoadmapApp(storage)
        }
    }
}

@Composable
fun RoadmapApp(storage: RoadmapStorage) {
    var settings by remember { mutableStateOf(storage.loadSettings()) }
    var showSplash by remember { mutableStateOf(settings.splashEnabled) }
    var activeTab by remember { mutableStateOf(AppTab.PLANNER) }
    var goals by remember { mutableStateOf(storage.loadGoals()) }
    var subjects by remember { mutableStateOf(storage.loadSubjects()) }
    var bankBalance by remember { mutableStateOf(storage.loadBankBalance()) }
    var selectedGoalId by remember { mutableStateOf<String?>(null) }

    var showBackupDialog by remember { mutableStateOf(false) }
    var showCurrencyDialog by remember { mutableStateOf(false) }
    var currencyRates by remember { mutableStateOf(storage.loadCurrencyRates()) }
    var isRefreshingRates by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val palette = resolvePalette(settings.theme)

    val totalBankTarget = remember(goals) { goals.sumOf { it.effectivePrice } }
    val bankFillFraction = if (totalBankTarget > 0L) {
        (bankBalance.toDouble() / totalBankTarget.toDouble()).toFloat().coerceIn(0f, 1f)
    } else {
        0f
    }

    fun refreshRatesSilently() {
        if (isRefreshingRates) return
        scope.launch {
            isRefreshingRates = true
            val fresh = CurrencyFetcher.fetchLiveRates()
            if (fresh != null) {
                currencyRates = fresh
                storage.saveCurrencyRates(fresh)
            }
            isRefreshingRates = false
        }
    }

    LaunchedEffect(Unit) {
        launch { refreshRatesSilently() }
        if (showSplash) {
            delay(760)
            showSplash = false
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        settings = newSettings
        storage.saveSettings(newSettings)
    }

    fun updateGoals(newList: List<Goal>) {
        goals = newList
        storage.saveGoals(newList)
    }

    fun updateSubjects(newList: List<SubjectMark>) {
        subjects = newList
        storage.saveSubjects(newList)
    }

    fun updateBankBalance(newBalance: Long) {
        val clean = newBalance.coerceAtLeast(0L)
        bankBalance = clean
        storage.saveBankBalance(clean)
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = !showSplash && !drawerState.isOpen && selectedGoalId != null) {
        selectedGoalId = null
    }

    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                background = palette.bgDark,
                surface = palette.cardDark,
                primary = palette.accent,
                onPrimary = palette.onAccent,
                onBackground = palette.textPrimary,
                onSurface = palette.textPrimary
            )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.bgDark)
            ) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = !showSplash && selectedGoalId == null,
                    drawerContent = {
                        AppDrawerContent(
                            activeTab = activeTab,
                            settings = settings,
                            goalsCount = goals.size,
                            subjectsCount = subjects.size,
                            bankBalance = bankBalance,
                            bankTarget = totalBankTarget,
                            rates = currencyRates,
                            onSelectTab = { tab ->
                                activeTab = tab
                                selectedGoalId = null
                                scope.launch { drawerState.close() }
                            },
                            onSelectTheme = { theme ->
                                updateSettings(settings.copy(theme = theme))
                            },
                            onToggleSplash = { enabled ->
                                updateSettings(settings.copy(splashEnabled = enabled))
                            },
                            onOpenCurrency = {
                                scope.launch { drawerState.close() }
                                showCurrencyDialog = true
                            },
                            onOpenBackup = {
                                scope.launch { drawerState.close() }
                                showBackupDialog = true
                            }
                        )
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.bgDark)
                            .statusBarsPadding()
                            .navigationBarsPadding()
                    ) {
                        if (selectedGoalId == null) {
                            TopModeSwitcher(
                                activeTab = activeTab,
                                bankFillFraction = bankFillFraction,
                                onSelectTab = { activeTab = it },
                                onOpenDrawer = { scope.launch { drawerState.open() } }
                            )
                        }

                        Box(modifier = Modifier.weight(1f)) {
                            AnimatedContent(
                                targetState = Pair(activeTab, selectedGoalId),
                                transitionSpec = {
                                    fadeIn(tween(220)) togetherWith fadeOut(tween(180))
                                },
                                label = "main_content_transition"
                            ) { (tab, currentGoalId) ->
                                val selectedGoal = goals.find { it.id == currentGoalId }

                                if (selectedGoal != null) {
                                    ChainScreen(
                                        goal = selectedGoal,
                                        onBack = { selectedGoalId = null },
                                        onUpdateGoal = { updated ->
                                            updateGoals(goals.map { if (it.id == updated.id) updated else it })
                                        }
                                    )
                                } else when (tab) {
                                    AppTab.PLANNER -> {
                                        DashboardScreen(
                                            goals = goals,
                                            onOpenGoal = { selectedGoalId = it.id },
                                            onAddGoal = { title, subtitle, deadline, price ->
                                                updateGoals(
                                                    goals + Goal(
                                                        title = title,
                                                        subtitle = subtitle,
                                                        deadline = deadline,
                                                        price = price
                                                    )
                                                )
                                            },
                                            onDeleteGoal = { goal ->
                                                updateGoals(goals.filterNot { it.id == goal.id })
                                            }
                                        )
                                    }

                                    AppTab.MARKS -> {
                                        MarksScreen(
                                            subjects = subjects,
                                            onAddSubject = { name, target, grades ->
                                                updateSubjects(subjects + SubjectMark(name = name, targetScore = target, grades = grades))
                                            },
                                            onUpdateSubject = { updated ->
                                                updateSubjects(subjects.map { if (it.id == updated.id) updated else it })
                                            },
                                            onDeleteSubject = { subj ->
                                                updateSubjects(subjects.filterNot { it.id == subj.id })
                                            }
                                        )
                                    }

                                    AppTab.BANK -> {
                                        BankScreen(
                                            goals = goals,
                                            bankBalance = bankBalance,
                                            onUpdateBalance = { updateBankBalance(it) },
                                            onOpenGoal = { selectedGoalId = it.id }
                                        )
                                    }
                                }
                            }

                            if (selectedGoalId == null) {
                                CurrencyMiniWidget(
                                    rates = currencyRates,
                                    isRefreshing = isRefreshingRates,
                                    onClick = { showCurrencyDialog = true },
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(20.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = showSplash,
                    exit = fadeOut(tween(260))
                ) {
                    CandlesSplashScreen()
                }
            }

            if (showCurrencyDialog) {
                CurrencyConverterDialog(
                    rates = currencyRates,
                    isRefreshing = isRefreshingRates,
                    onRefresh = { refreshRatesSilently() },
                    onDismiss = { showCurrencyDialog = false }
                )
            }

            if (showBackupDialog) {
                BackupDialog(
                    backupJson = storage.exportAllToJson(goals, subjects, settings, bankBalance),
                    onDismiss = { showBackupDialog = false },
                    onRestore = { rawJson ->
                        val parsed = storage.importAllFromJson(rawJson)
                        if (parsed != null) {
                            updateGoals(parsed.goals)
                            updateSubjects(parsed.subjects)
                            parsed.bankBalance?.let { updateBankBalance(it) }
                            val updatedSettings = settings.copy(
                                theme = parsed.theme ?: settings.theme,
                                splashEnabled = parsed.splashEnabled ?: settings.splashEnabled
                            )
                            updateSettings(updatedSettings)
                            selectedGoalId = null
                            showBackupDialog = false
                            true
                        } else {
                            false
                        }
                    }
                )
            }
        }
    }
}

private data class SplashCandle(
    val low: Float,
    val high: Float,
    val open: Float,
    val close: Float,
    val isAccent: Boolean = false
)

@Composable
fun CandlesSplashScreen() {
    val colors = LocalAppPalette.current
    val progress = remember { Animatable(0f) }

    val candles = remember {
        listOf(
            SplashCandle(low = 0.14f, open = 0.22f, close = 0.39f, high = 0.46f),
            SplashCandle(low = 0.26f, open = 0.41f, close = 0.31f, high = 0.47f),
            SplashCandle(low = 0.29f, open = 0.35f, close = 0.58f, high = 0.65f),
            SplashCandle(low = 0.46f, open = 0.53f, close = 0.72f, high = 0.79f),
            SplashCandle(low = 0.58f, open = 0.66f, close = 0.90f, high = 0.97f, isAccent = true)
        )
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
        )
    }

    val p = progress.value
    val textAlpha = ((p - 0.18f) / 0.45f).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.bgDark)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Canvas(modifier = Modifier.size(width = 168.dp, height = 112.dp)) {
                val w = size.width
                val h = size.height

                val gridColor = colors.borderDefault.copy(alpha = 0.28f * textAlpha)
                for (row in 1..3) {
                    val gy = h * (row / 4f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, gy),
                        end = Offset(w, gy),
                        strokeWidth = 1.dp.toPx()
                    )
                }

                val slotWidth = w / candles.size
                val bodyWidth = slotWidth * 0.46f
                val wickWidth = 2.4.dp.toPx()
                val corner = CornerRadius(4.dp.toPx(), 4.dp.toPx())

                fun yAt(v: Float): Float = h * (1f - v)

                candles.forEachIndexed { index, c ->
                    val local = ((p - index * 0.11f) / 0.46f).coerceIn(0f, 1f)
                    if (local <= 0f) return@forEachIndexed

                    val centerX = slotWidth * index + slotWidth / 2f
                    val isBull = c.close >= c.open
                    val baseColor = when {
                        c.isAccent -> colors.accent
                        isBull -> colors.success
                        else -> colors.textMuted
                    }
                    val drawColor = baseColor.copy(alpha = local)

                    if (c.isAccent && local > 0.15f) {
                        val glowCenter = Offset(centerX, yAt((c.open + c.close) / 2f))
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    colors.accent.copy(alpha = 0.28f * local),
                                    Color.Transparent
                                ),
                                center = glowCenter,
                                radius = slotWidth * 1.45f
                            ),
                            radius = slotWidth * 1.45f,
                            center = glowCenter
                        )
                    }

                    val wickBottomY = yAt(c.low)
                    val wickTargetTopY = yAt(c.high)
                    val wickCurrentTopY = wickBottomY + (wickTargetTopY - wickBottomY) * local
                    drawLine(
                        color = drawColor,
                        start = Offset(centerX, wickBottomY),
                        end = Offset(centerX, wickCurrentTopY),
                        strokeWidth = wickWidth,
                        cap = StrokeCap.Round
                    )

                    val bodyMin = minOf(c.open, c.close)
                    val bodyMax = maxOf(c.open, c.close)
                    val bodyBottomY = yAt(bodyMin)
                    val bodyTargetTopY = yAt(bodyMax)
                    val bodyCurrentTopY = bodyBottomY + (bodyTargetTopY - bodyBottomY) * local
                    val bodyHeight = (bodyBottomY - bodyCurrentTopY).coerceAtLeast(3.dp.toPx())

                    drawRoundRect(
                        color = drawColor,
                        topLeft = Offset(centerX - bodyWidth / 2f, bodyBottomY - bodyHeight),
                        size = Size(bodyWidth, bodyHeight),
                        cornerRadius = corner
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            Text(
                text = "PLANNER",
                color = colors.textPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 5.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = textAlpha
                    translationY = (1f - textAlpha) * 14f
                }
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .width(72.dp)
                    .height(2.dp)
                    .clip(RoundedCornerShape(1.dp))
                    .background(colors.surfaceElevated)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(p)
                        .fillMaxHeight()
                        .background(colors.accent)
                )
            }
        }
    }
}

@Composable
fun AppDrawerContent(
    activeTab: AppTab,
    settings: AppSettings,
    goalsCount: Int,
    subjectsCount: Int,
    bankBalance: Long,
    bankTarget: Long,
    rates: CurrencyRates,
    onSelectTab: (AppTab) -> Unit,
    onSelectTheme: (AppThemePreset) -> Unit,
    onToggleSplash: (Boolean) -> Unit,
    onOpenCurrency: () -> Unit,
    onOpenBackup: () -> Unit
) {
    val colors = LocalAppPalette.current
    val systemResolvedPreview = resolvePalette(AppThemePreset.SYSTEM_DYNAMIC)

    ModalDrawerSheet(
        drawerContainerColor = colors.cardDark,
        drawerContentColor = colors.textPrimary,
        modifier = Modifier.width(304.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.accentBg)
                        .border(1.5.dp, colors.accent, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "P",
                        color = colors.accent,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "PLANNER",
                        color = colors.textPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.5.sp
                    )
                    Text(
                        text = "Целей: $goalsCount • Предметов: $subjectsCount",
                        color = colors.textSecondary,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)
            Spacer(Modifier.height(16.dp))

            Text(
                text = "НАВИГАЦИЯ",
                color = colors.textMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(8.dp))

            DrawerMenuItem(
                icon = Icons.Default.AccountTree,
                title = "Planner",
                subtitle = "Цели и цепочки",
                selected = activeTab == AppTab.PLANNER,
                onClick = { onSelectTab(AppTab.PLANNER) }
            )
            Spacer(Modifier.height(6.dp))
            DrawerMenuItem(
                icon = Icons.Default.School,
                title = "Marks",
                subtitle = "Калькулятор оценок",
                selected = activeTab == AppTab.MARKS,
                onClick = { onSelectTab(AppTab.MARKS) }
            )
            Spacer(Modifier.height(6.dp))
            DrawerMenuItem(
                icon = Icons.Default.Savings,
                title = "Копилка",
                subtitle = if (bankTarget > 0L) "${formatRubles(bankBalance)} / ${formatRubles(bankTarget)}" else formatRubles(bankBalance),
                selected = activeTab == AppTab.BANK,
                onClick = { onSelectTab(AppTab.BANK) }
            )

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)
            Spacer(Modifier.height(16.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Palette,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "ТЕМА ОФОРМЛЕНИЯ",
                    color = colors.textMuted,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
            }
            Spacer(Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AppThemePreset.entries.forEach { preset ->
                    val isSelected = preset == settings.theme
                    val previewPalette = if (preset == AppThemePreset.SYSTEM_DYNAMIC) {
                        systemResolvedPreview
                    } else {
                        preset.staticPalette
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) colors.accentBg else colors.surfaceElevated)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) colors.accent else colors.borderDefault,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { onSelectTheme(preset) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.bgDark)
                                    .border(1.dp, previewPalette.borderDefault, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.accent)
                            )
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(previewPalette.success)
                            )
                        }

                        Spacer(Modifier.width(12.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.title,
                                color = if (isSelected) colors.accent else colors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = preset.subtitle,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)
            Spacer(Modifier.height(16.dp))

            Text(
                text = "ИНСТРУМЕНТЫ И НАСТРОЙКИ",
                color = colors.textMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
            Spacer(Modifier.height(8.dp))

            DrawerMenuItem(
                icon = Icons.Default.CurrencyExchange,
                title = "Конвертер валют",
                subtitle = "$1 = ${String.format(Locale.US, "%.2f", rates.usdToRub)} ₽ • €1 = ${String.format(Locale.US, "%.2f", rates.eurToRub)} ₽",
                selected = false,
                onClick = onOpenCurrency
            )
            Spacer(Modifier.height(6.dp))
            DrawerMenuItem(
                icon = Icons.Default.ImportExport,
                title = "Бэкап данных (JSON)",
                subtitle = "Экспорт и восстановление",
                selected = false,
                onClick = onOpenBackup
            )
            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.surfaceElevated)
                    .border(1.dp, colors.borderDefault, RoundedCornerShape(12.dp))
                    .clickable { onToggleSplash(!settings.splashEnabled) }
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Заставка при входе",
                        color = colors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (settings.splashEnabled) "Анимация свечей (0.7с)" else "Мгновенный запуск",
                        color = colors.textSecondary,
                        fontSize = 11.sp
                    )
                }
                Switch(
                    checked = settings.splashEnabled,
                    onCheckedChange = onToggleSplash,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = colors.onAccent,
                        checkedTrackColor = colors.accent,
                        uncheckedThumbColor = colors.textSecondary,
                        uncheckedTrackColor = colors.bgDark,
                        uncheckedBorderColor = colors.borderDefault
                    )
                )
            }
        }
    }
}

@Composable
fun DrawerMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accentBg else colors.surfaceElevated)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) colors.accent else colors.borderDefault,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.accent else colors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = if (selected) colors.accent else colors.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = colors.textSecondary,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun TopModeSwitcher(
    activeTab: AppTab,
    bankFillFraction: Float,
    onSelectTab: (AppTab) -> Unit,
    onOpenDrawer: () -> Unit
) {
    val colors = LocalAppPalette.current
    val isBankSelected = activeTab == AppTab.BANK
    val animatedMiniFill by animateFloatAsState(
        targetValue = bankFillFraction.coerceIn(0f, 1f),
        animationSpec = tween(450),
        label = "mini_bank_fill"
    )
    val bankBorderColor by animateColorAsState(
        targetValue = if (isBankSelected) colors.accent else colors.accent.copy(alpha = 0.55f),
        animationSpec = tween(220),
        label = "bank_btn_border"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Кнопка выдвижного меню слева
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderDefault, RoundedCornerShape(12.dp))
                .clickable(onClick = onOpenDrawer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = "Меню",
                tint = colors.accent,
                modifier = Modifier.size(22.dp)
            )
        }

        // Центральный переключатель PLANNER | MARKS
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderDefault, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(
                AppTab.PLANNER to "PLANNER",
                AppTab.MARKS to "MARKS"
            ).forEach { (tab, label) ->
                val selected = activeTab == tab
                val bg by animateColorAsState(
                    targetValue = if (selected) colors.accent else Color.Transparent,
                    animationSpec = tween(220),
                    label = "tab_bg"
                )
                val textColor by animateColorAsState(
                    targetValue = if (selected) colors.onAccent else colors.textSecondary,
                    animationSpec = tween(220),
                    label = "tab_text"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(bg)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = textColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.2.sp
                    )
                }
            }
        }

        // Отдельная стеклянная кнопка копилки справа с обводкой под тему
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colors.accent.copy(alpha = if (isBankSelected) 0.34f else 0.14f),
                            colors.surfaceElevated.copy(alpha = 0.78f),
                            Color.White.copy(alpha = if (isBankSelected) 0.14f else 0.06f)
                        )
                    )
                )
                .border(
                    width = if (isBankSelected) 1.8.dp else 1.2.dp,
                    color = bankBorderColor,
                    shape = RoundedCornerShape(12.dp)
                )
                .clickable { onSelectTab(AppTab.BANK) }
        ) {
            // Мини-уровень заполнения копилки прямо внутри стеклянной кнопки
            if (animatedMiniFill > 0.01f) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(animatedMiniFill)
                        .background(colors.accent.copy(alpha = if (isBankSelected) 0.30f else 0.18f))
                )
            }

            // Верхний стеклянный блик
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(14.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.Transparent
                            )
                        )
                    )
            )

            Icon(
                imageVector = Icons.Default.Savings,
                contentDescription = "Копилка",
                tint = if (isBankSelected) colors.textPrimary else colors.accent,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(22.dp)
            )
        }
    }
}

@Composable
fun DashboardScreen(
    goals: List<Goal>,
    onOpenGoal: (Goal) -> Unit,
    onAddGoal: (String, String, String, Long) -> Unit,
    onDeleteGoal: (Goal) -> Unit
) {
    val colors = LocalAppPalette.current
    var showAddDialog by remember { mutableStateOf(false) }
    var goalToDelete by remember { mutableStateOf<Goal?>(null) }

    val totalSubs = goals.sumOf { it.subGoals.size }
    val doneSubs = goals.sumOf { it.completedCount }
    val overallProgress = if (totalSubs == 0) 0f else doneSubs.toFloat() / totalSubs
    val isAllDone = totalSubs > 0 && doneSubs == totalSubs

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(colors.surfaceElevated)
                            .border(1.dp, colors.borderDefault, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = "ЭТАПЫ",
                            color = colors.accent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "$doneSubs / $totalSubs",
                            color = colors.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    val pctBorder by animateColorAsState(
                        targetValue = if (isAllDone) colors.success else colors.borderDefault,
                        animationSpec = tween(300),
                        label = "pct_border"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isAllDone) colors.successBg else colors.surfaceElevated)
                            .border(1.dp, pctBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 11.dp)
                    ) {
                        Text(
                            text = "ПРОГРЕСС",
                            color = if (isAllDone) colors.success else colors.textSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${(overallProgress * 100).toInt()}%",
                            color = if (overallProgress > 0f) colors.success else colors.textPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                TraderProgressBar(progress = overallProgress)
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Целей: ${goals.size}",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    val totalGoalsCost = goals.sumOf { it.effectivePrice }
                    Text(
                        text = if (totalGoalsCost > 0L) "Бюджет: ${formatRubles(totalGoalsCost)}" else "Закрыто целей: ${goals.count { it.isAllCompleted }}",
                        color = colors.textSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)

            if (goals.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AccountTree,
                            contentDescription = null,
                            tint = colors.textMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Пока нет активных целей",
                            color = colors.textPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Нажми «+», чтобы создать первую цепочку",
                            color = colors.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(goals, key = { it.id }) { goal ->
                        GoalCard(
                            goal = goal,
                            onClick = { onOpenGoal(goal) },
                            onDeleteClick = { goalToDelete = goal }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = colors.accent,
            contentColor = colors.onAccent,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Новая цель")
        }
    }

    if (showAddDialog) {
        GoalDialog(
            dialogTitle = "Новая главная цель",
            initialTitle = "",
            initialSubtitle = "",
            initialDeadline = "",
            initialPrice = 0L,
            isAutoPricedFromSubGoals = false,
            subGoalsPriceSum = 0L,
            confirmText = "Создать",
            onDismiss = { showAddDialog = false },
            onConfirm = { title, subtitle, deadline, price ->
                onAddGoal(title, subtitle, deadline, price)
                showAddDialog = false
            }
        )
    }

    goalToDelete?.let { goal ->
        AlertDialog(
            onDismissRequest = { goalToDelete = null },
            containerColor = colors.cardDark,
            title = { Text("Удалить цель?", color = colors.textPrimary) },
            text = {
                Text(
                    "Цепочка «${goal.title}» и все её этапы будут удалены безвозвратно.",
                    color = colors.textSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteGoal(goal)
                    goalToDelete = null
                }) {
                    Text("Удалить", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { goalToDelete = null }) {
                    Text("Отмена", color = colors.textSecondary)
                }
            }
        )
    }
}

@Composable
fun GoalCard(
    goal: Goal,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val colors = LocalAppPalette.current
    val borderColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) colors.success else colors.borderDefault,
        animationSpec = tween(300),
        label = "goal_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) colors.successBg else colors.cardDark,
        animationSpec = tween(300),
        label = "goal_bg"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(bgColor)
            .border(if (goal.isAllCompleted) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (goal.isAllCompleted) colors.success else colors.accent)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            text = if (goal.isAllCompleted) "ВЫПОЛНЕНО" else "В РАБОТЕ",
                            color = if (goal.isAllCompleted) colors.success else colors.accent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                    }

                    if (goal.effectivePrice > 0L) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.accentBg)
                                .border(1.dp, colors.accent.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = formatRubles(goal.effectivePrice),
                                color = colors.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }

                    if (goal.deadline.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderDefault, RoundedCornerShape(6.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = goal.deadline,
                                color = colors.textSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = goal.title,
                    color = colors.textPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (goal.isAllCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                if (goal.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = goal.subtitle,
                        color = colors.textSecondary,
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Удалить",
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        TraderProgressBar(progress = goal.progress)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Этапы: ${goal.completedCount} / ${goal.subGoals.size}",
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "${(goal.progress * 100).toInt()}%",
                color = if (goal.progress > 0f) colors.success else colors.textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun ChainScreen(
    goal: Goal,
    onBack: () -> Unit,
    onUpdateGoal: (Goal) -> Unit
) {
    val colors = LocalAppPalette.current
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var showAddSubDialog by remember { mutableStateOf(false) }
    var editingSubGoal by remember { mutableStateOf<SubGoal?>(null) }
    var expandedSubId by remember { mutableStateOf<String?>(null) }

    fun moveSubGoal(index: Int, delta: Int) {
        val targetIndex = index + delta
        if (targetIndex !in goal.subGoals.indices) return
        val mutable = goal.subGoals.toMutableList()
        val item = mutable.removeAt(index)
        mutable.add(targetIndex, item)
        onUpdateGoal(goal.copy(subGoals = mutable))
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад",
                    tint = colors.textPrimary
                )
            }
            Text(
                text = "ЦЕПОЧКА ИСПОЛНЕНИЯ",
                color = colors.textSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showEditGoalDialog = true }) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Изменить цель",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 40.dp)
        ) {
            item(key = "head_node") {
                HeadGoalNode(goal = goal)
            }

            itemsIndexed(goal.subGoals, key = { _, sub -> sub.id }) { index, subGoal ->
                val prevCompleted = if (index == 0) true else goal.subGoals[index - 1].isCompleted
                val isExpanded = expandedSubId == subGoal.id

                ChainSubGoalNode(
                    index = index,
                    subGoal = subGoal,
                    isPrevCompleted = prevCompleted,
                    isExpanded = isExpanded,
                    canMoveUp = index > 0,
                    canMoveDown = index < goal.subGoals.lastIndex,
                    onToggleComplete = {
                        val updatedSubs = goal.subGoals.map {
                            if (it.id == subGoal.id) it.copy(isCompleted = !it.isCompleted) else it
                        }
                        onUpdateGoal(goal.copy(subGoals = updatedSubs))
                    },
                    onToggleExpand = {
                        expandedSubId = if (isExpanded) null else subGoal.id
                    },
                    onMoveUp = { moveSubGoal(index, -1) },
                    onMoveDown = { moveSubGoal(index, 1) },
                    onEdit = { editingSubGoal = subGoal },
                    onDelete = {
                        val updatedSubs = goal.subGoals.filterNot { it.id == subGoal.id }
                        onUpdateGoal(goal.copy(subGoals = updatedSubs))
                    }
                )
            }

            item(key = "add_node") {
                val lastCompleted = goal.subGoals.lastOrNull()?.isCompleted ?: false
                AddChainNodeButton(
                    isLineGreen = lastCompleted,
                    onClick = { showAddSubDialog = true }
                )
            }
        }
    }

    if (showEditGoalDialog) {
        GoalDialog(
            dialogTitle = "Редактировать цель",
            initialTitle = goal.title,
            initialSubtitle = goal.subtitle,
            initialDeadline = goal.deadline,
            initialPrice = goal.price,
            isAutoPricedFromSubGoals = goal.isPriceFromSubGoals,
            subGoalsPriceSum = goal.subGoalsPriceSum,
            confirmText = "Сохранить",
            onDismiss = { showEditGoalDialog = false },
            onConfirm = { title, subtitle, deadline, price ->
                onUpdateGoal(goal.copy(title = title, subtitle = subtitle, deadline = deadline, price = price))
                showEditGoalDialog = false
            }
        )
    }

    if (showAddSubDialog) {
        SubGoalDialog(
            dialogTitle = "Новая подцель в цепочке",
            initialTitle = "",
            initialGuide = "",
            initialPrice = 0L,
            confirmText = "Добавить",
            onDismiss = { showAddSubDialog = false },
            onConfirm = { title, guide, price ->
                val newSub = SubGoal(title = title, guide = guide, price = price)
                onUpdateGoal(goal.copy(subGoals = goal.subGoals + newSub))
                showAddSubDialog = false
            }
        )
    }

    editingSubGoal?.let { sub ->
        SubGoalDialog(
            dialogTitle = "Редактировать этап",
            initialTitle = sub.title,
            initialGuide = sub.guide,
            initialPrice = sub.price,
            confirmText = "Сохранить",
            onDismiss = { editingSubGoal = null },
            onConfirm = { title, guide, price ->
                val updatedSubs = goal.subGoals.map {
                    if (it.id == sub.id) it.copy(title = title, guide = guide, price = price) else it
                }
                onUpdateGoal(goal.copy(subGoals = updatedSubs))
                editingSubGoal = null
            }
        )
    }
}

@Composable
fun HeadGoalNode(goal: Goal) {
    val colors = LocalAppPalette.current
    val borderColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) colors.success else colors.accent,
        animationSpec = tween(350),
        label = "head_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) colors.successBg else colors.surfaceElevated,
        animationSpec = tween(350),
        label = "head_bg"
    )
    val stemColor by animateColorAsState(
        targetValue = if (goal.subGoals.firstOrNull()?.isCompleted == true) colors.success else colors.borderDefault,
        animationSpec = tween(350),
        label = "head_stem"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(bgColor)
                .border(1.5.dp, borderColor, RoundedCornerShape(16.dp))
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (goal.isAllCompleted) colors.success else colors.accent)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (goal.isAllCompleted) "ЦЕЛЬ ДОСТИГНУТА" else "ГЛАВНАЯ ЦЕЛЬ",
                            color = if (goal.isAllCompleted) Color.Black else colors.onAccent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (goal.deadline.isNotBlank()) {
                        Text(
                            text = goal.deadline,
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }

                Text(
                    text = "${(goal.progress * 100).toInt()}%",
                    color = if (goal.progress > 0f) colors.success else colors.accent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = goal.title,
                color = colors.textPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                textDecoration = if (goal.isAllCompleted) TextDecoration.LineThrough else TextDecoration.None
            )

            if (goal.subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = goal.subtitle,
                    color = colors.textSecondary,
                    fontSize = 13.sp
                )
            }

            if (goal.effectivePrice > 0L) {
                Spacer(Modifier.height(10.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(colors.accentBg)
                            .border(1.dp, colors.accent.copy(alpha = 0.55f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "ИТОГО: ${formatRubles(goal.effectivePrice)}",
                            color = colors.accent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (goal.isPriceFromSubGoals) {
                        Text(
                            text = "из подцелей",
                            color = colors.textSecondary,
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            TraderProgressBar(progress = goal.progress)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .drawBehind {
                    val x = 14.dp.toPx()
                    drawLine(
                        color = stemColor,
                        start = Offset(x, 0f),
                        end = Offset(x, size.height),
                        strokeWidth = 2.dp.toPx()
                    )
                }
        )
    }
}

@Composable
fun ChainSubGoalNode(
    index: Int,
    subGoal: SubGoal,
    isPrevCompleted: Boolean,
    isExpanded: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onToggleComplete: () -> Unit,
    onToggleExpand: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = LocalAppPalette.current
    val accentColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted) colors.success else colors.borderDefault,
        animationSpec = tween(280),
        label = "node_accent"
    )
    val topLineColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted && isPrevCompleted) colors.success else colors.borderDefault,
        animationSpec = tween(280),
        label = "top_line"
    )
    val cardBgColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted) colors.successBg else colors.cardDark,
        animationSpec = tween(280),
        label = "card_bg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted) colors.success else colors.textPrimary,
        animationSpec = tween(280),
        label = "title_color"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val lineX = 14.dp.toPx()
                val circleCenterY = 28.dp.toPx()
                val branchEndX = 40.dp.toPx()

                drawLine(
                    color = topLineColor,
                    start = Offset(lineX, 0f),
                    end = Offset(lineX, circleCenterY),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = accentColor,
                    start = Offset(lineX, circleCenterY),
                    end = Offset(lineX, size.height),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = accentColor,
                    start = Offset(lineX, circleCenterY),
                    end = Offset(branchEndX, circleCenterY),
                    strokeWidth = 2.dp.toPx()
                )
            }
    ) {
        Box(
            modifier = Modifier
                .padding(top = 14.dp)
                .size(28.dp)
                .clip(CircleShape)
                .background(if (subGoal.isCompleted) colors.success else colors.bgDark)
                .border(2.dp, accentColor, CircleShape)
                .clickable(onClick = onToggleComplete),
            contentAlignment = Alignment.Center
        ) {
            if (subGoal.isCompleted) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Выполнено",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp)
                )
            } else {
                Text(
                    text = "${index + 1}",
                    color = colors.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(bottom = 14.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(cardBgColor)
                .border(
                    width = if (subGoal.isCompleted) 2.dp else 1.dp,
                    color = accentColor,
                    shape = RoundedCornerShape(14.dp)
                )
                .clickable(onClick = onToggleExpand)
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "STEP #${(index + 1).toString().padStart(2, '0')}",
                            color = if (subGoal.isCompleted) colors.success else colors.textMuted,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                        if (subGoal.price > 0L) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(colors.accentBg)
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = formatRubles(subGoal.price),
                                    color = colors.accent,
                                    fontSize = 10.sp,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = subGoal.title,
                        color = titleColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textDecoration = if (subGoal.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                    )
                }

                Icon(
                    imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = "Подробнее",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "ПЛАН ИСПОЛНЕНИЯ",
                        color = colors.accent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subGoal.guide.ifBlank { "Заметки пока не добавлены. Нажми на карандаш, чтобы расписать план." },
                        color = if (subGoal.guide.isBlank()) colors.textMuted else colors.textSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onToggleComplete,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (subGoal.isCompleted) colors.borderDefault else colors.success
                            ),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text(
                                text = if (subGoal.isCompleted) "Снять" else "Готово",
                                color = if (subGoal.isCompleted) colors.textSecondary else colors.success,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = onMoveUp,
                            enabled = canMoveUp,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = "Выше",
                                tint = if (canMoveUp) colors.textPrimary else colors.textMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onMoveDown,
                            enabled = canMoveDown,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = "Ниже",
                                tint = if (canMoveDown) colors.textPrimary else colors.textMuted.copy(alpha = 0.4f),
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Изменить",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.surfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Удалить",
                                tint = colors.danger,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddChainNodeButton(
    isLineGreen: Boolean,
    onClick: () -> Unit
) {
    val colors = LocalAppPalette.current
    val lineColor by animateColorAsState(
        targetValue = if (isLineGreen) colors.success else colors.borderDefault,
        animationSpec = tween(280),
        label = "add_line"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                val lineX = 14.dp.toPx()
                val centerY = 24.dp.toPx()
                drawLine(
                    color = lineColor,
                    start = Offset(lineX, 0f),
                    end = Offset(lineX, centerY),
                    strokeWidth = 2.dp.toPx()
                )
                drawLine(
                    color = colors.borderDefault,
                    start = Offset(lineX, centerY),
                    end = Offset(40.dp.toPx(), centerY),
                    strokeWidth = 2.dp.toPx()
                )
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(colors.accentBg)
                .border(1.5.dp, colors.accent, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Добавить",
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.surfaceElevated)
                .border(1.dp, colors.borderDefault, RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "+ Добавить подцель в цепочку",
                color = colors.accent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun BackupDialog(
    backupJson: String,
    onDismiss: () -> Unit,
    onRestore: (String) -> Boolean
) {
    val colors = LocalAppPalette.current
    val context = LocalContext.current
    var importText by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardDark,
        title = {
            Text(
                text = "Бэкап данных (JSON)",
                color = colors.textPrimary,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Сохрани бэкап перед обновлением или переустановкой — сюда входят цели, цены, копилка, оценки и настройки.",
                    color = colors.textSecondary,
                    fontSize = 12.sp
                )

                Button(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Planner Backup", backupJson))
                        Toast.makeText(context, "Бэкап скопирован в буфер", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Скопировать бэкап", fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = colors.borderDefault, thickness = 1.dp)

                OutlinedTextField(
                    value = importText,
                    onValueChange = {
                        importText = it
                        errorMessage = null
                    },
                    label = { Text("Вставь JSON для восстановления") },
                    minLines = 3,
                    maxLines = 5,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = clipboard.primaryClip
                            if (clip != null && clip.itemCount > 0) {
                                importText = clip.getItemAt(0).coerceToText(context).toString()
                                errorMessage = null
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, colors.borderDefault),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Из буфера", color = colors.textSecondary, fontSize = 12.sp)
                    }

                    Button(
                        onClick = {
                            val ok = onRestore(importText)
                            if (ok) {
                                Toast.makeText(context, "Данные восстановлены", Toast.LENGTH_SHORT).show()
                            } else {
                                errorMessage = "Неверный формат JSON"
                            }
                        },
                        enabled = importText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.success,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Загрузить", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        color = colors.danger,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun TraderProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val colors = LocalAppPalette.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 450),
        label = "progress_bar"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(3.dp))
            .background(colors.surfaceElevated)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(colors.success)
        )
    }
}

@Composable
fun GoalDialog(
    dialogTitle: String,
    initialTitle: String,
    initialSubtitle: String,
    initialDeadline: String,
    initialPrice: Long,
    isAutoPricedFromSubGoals: Boolean,
    subGoalsPriceSum: Long,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Long) -> Unit
) {
    val colors = LocalAppPalette.current
    var title by remember { mutableStateOf(initialTitle) }
    var subtitle by remember { mutableStateOf(initialSubtitle) }
    var deadline by remember { mutableStateOf(initialDeadline) }
    var priceText by remember { mutableStateOf(if (initialPrice > 0L) initialPrice.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardDark,
        title = { Text(dialogTitle, color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название цели") },
                    singleLine = true,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Описание (необязательно)") },
                    maxLines = 3,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("Срок (например: до 01.06)") },
                    singleLine = true,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw -> priceText = raw.filter { it.isDigit() }.take(10) },
                    label = { Text("Цена цели в ₽ (необязательно)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isAutoPricedFromSubGoals) {
                    Text(
                        text = "Сейчас итоговая цена (${formatRubles(subGoalsPriceSum)}) считается автоматически из подцелей.",
                        color = colors.accent,
                        fontSize = 11.sp
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val parsedPrice = priceText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                        onConfirm(title.trim(), subtitle.trim(), deadline.trim(), parsedPrice)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun SubGoalDialog(
    dialogTitle: String,
    initialTitle: String,
    initialGuide: String,
    initialPrice: Long,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Long) -> Unit
) {
    val colors = LocalAppPalette.current
    var title by remember { mutableStateOf(initialTitle) }
    var guide by remember { mutableStateOf(initialGuide) }
    var priceText by remember { mutableStateOf(if (initialPrice > 0L) initialPrice.toString() else "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardDark,
        title = { Text(dialogTitle, color = colors.textPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название этапа (например: Видеокарта)") },
                    singleLine = true,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { raw -> priceText = raw.filter { it.isDigit() }.take(10) },
                    label = { Text("Цена в ₽ (суммируется в цель)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = guide,
                    onValueChange = { guide = it },
                    label = { Text("Как исполнять (шаги, ссылки, заметки)") },
                    minLines = 3,
                    maxLines = 6,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        val parsedPrice = priceText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                        onConfirm(title.trim(), guide.trim(), parsedPrice)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = colors.textSecondary)
            }
        }
    )
}

@Composable
fun traderTextFieldColors(): TextFieldColors {
    val colors = LocalAppPalette.current
    return OutlinedTextFieldDefaults.colors(
        focusedBorderColor = colors.accent,
        unfocusedBorderColor = colors.borderDefault,
        focusedLabelColor = colors.accent,
        unfocusedLabelColor = colors.textSecondary,
        cursorColor = colors.accent,
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedContainerColor = colors.bgDark,
        unfocusedContainerColor = colors.bgDark
    )
}