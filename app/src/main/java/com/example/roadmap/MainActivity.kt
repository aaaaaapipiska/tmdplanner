package com.example.roadmap

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

enum class AppTab { PLANNER, MARKS }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        val storage = RoadmapStorage(applicationContext)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = TraderColors.BgDark,
                    surface = TraderColors.CardDark,
                    primary = TraderColors.GoldAccent,
                    onPrimary = Color.Black,
                    onBackground = TraderColors.TextPrimary,
                    onSurface = TraderColors.TextPrimary
                )
            ) {
                RoadmapApp(storage)
            }
        }
    }
}

@Composable
fun RoadmapApp(storage: RoadmapStorage) {
    var showSplash by remember { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(AppTab.PLANNER) }
    var goals by remember { mutableStateOf(storage.loadGoals()) }
    var subjects by remember { mutableStateOf(storage.loadSubjects()) }
    var selectedGoalId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        delay(1300)
        showSplash = false
    }

    fun updateGoals(newList: List<Goal>) {
        goals = newList
        storage.saveGoals(newList)
    }

    fun updateSubjects(newList: List<SubjectMark>) {
        subjects = newList
        storage.saveSubjects(newList)
    }

    BackHandler(enabled = !showSplash && selectedGoalId != null) {
        selectedGoalId = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(TraderColors.BgDark)
    ) {
        AnimatedContent(
            targetState = showSplash,
            transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(400)) },
            label = "splash_transition"
        ) { isSplash ->
            if (isSplash) {
                SplashScreen()
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    if (selectedGoalId == null) {
                        TopModeSwitcher(
                            activeTab = activeTab,
                            onSelectTab = { activeTab = it }
                        )
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = Pair(activeTab, selectedGoalId),
                            transitionSpec = {
                                fadeIn(tween(240)) togetherWith fadeOut(tween(200))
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
                            } else if (tab == AppTab.PLANNER) {
                                DashboardScreen(
                                    goals = goals,
                                    onOpenGoal = { selectedGoalId = it.id },
                                    onAddGoal = { title, subtitle ->
                                        updateGoals(goals + Goal(title = title, subtitle = subtitle))
                                    },
                                    onDeleteGoal = { goal ->
                                        updateGoals(goals.filterNot { it.id == goal.id })
                                    }
                                )
                            } else {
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
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TopModeSwitcher(
    activeTab: AppTab,
    onSelectTab: (AppTab) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TraderColors.SurfaceElevated)
            .border(1.dp, TraderColors.BorderDefault, RoundedCornerShape(12.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        listOf(
            AppTab.PLANNER to "PLANNER",
            AppTab.MARKS to "MARKS"
        ).forEach { (tab, label) ->
            val selected = activeTab == tab
            val bg by animateColorAsState(
                targetValue = if (selected) TraderColors.GoldAccent else Color.Transparent,
                animationSpec = tween(220),
                label = "tab_bg"
            )
            val textColor by animateColorAsState(
                targetValue = if (selected) Color.Black else TraderColors.TextSecondary,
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
}

@Composable
fun SplashScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF2B2F36)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.app_logo),
            contentDescription = "Planner Logo",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(260.dp)
        )
    }
}

@Composable
fun DashboardScreen(
    goals: List<Goal>,
    onOpenGoal: (Goal) -> Unit,
    onAddGoal: (String, String) -> Unit,
    onDeleteGoal: (Goal) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var goalToDelete by remember { mutableStateOf<Goal?>(null) }

    val totalSubs = goals.sumOf { it.subGoals.size }
    val doneSubs = goals.sumOf { it.completedCount }
    val overallProgress = if (totalSubs == 0) 0f else doneSubs.toFloat() / totalSubs

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "PLANNER TERMINAL",
                            color = TraderColors.GoldAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 1.5.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Мои направления",
                            color = TraderColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (overallProgress >= 1f && totalSubs > 0) TraderColors.GreenBg else TraderColors.SurfaceElevated)
                            .border(
                                1.dp,
                                if (overallProgress >= 1f && totalSubs > 0) TraderColors.GreenNeon else TraderColors.BorderDefault,
                                RoundedCornerShape(10.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "${(overallProgress * 100).toInt()}%",
                            color = if (overallProgress > 0f) TraderColors.GreenNeon else TraderColors.TextSecondary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                TraderProgressBar(progress = overallProgress)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Целей: ${goals.size}",
                        color = TraderColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "Закрыто этапов: $doneSubs / $totalSubs",
                        color = TraderColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            HorizontalDivider(color = TraderColors.BorderDefault, thickness = 1.dp)

            if (goals.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.AccountTree,
                            contentDescription = null,
                            tint = TraderColors.TextMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Пока нет активных целей",
                            color = TraderColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Нажми «+», чтобы создать первую цепочку",
                            color = TraderColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 92.dp),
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
            containerColor = TraderColors.GoldAccent,
            contentColor = Color.Black,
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
            confirmText = "Создать",
            onDismiss = { showAddDialog = false },
            onConfirm = { title, subtitle ->
                onAddGoal(title, subtitle)
                showAddDialog = false
            }
        )
    }

    goalToDelete?.let { goal ->
        AlertDialog(
            onDismissRequest = { goalToDelete = null },
            containerColor = TraderColors.CardDark,
            title = { Text("Удалить цель?", color = TraderColors.TextPrimary) },
            text = {
                Text(
                    "Цепочка «${goal.title}» и все её этапы будут удалены безвозвратно.",
                    color = TraderColors.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteGoal(goal)
                    goalToDelete = null
                }) {
                    Text("Удалить", color = TraderColors.RedDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { goalToDelete = null }) {
                    Text("Отмена", color = TraderColors.TextSecondary)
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
    val borderColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) TraderColors.GreenNeon else TraderColors.BorderDefault,
        animationSpec = tween(300),
        label = "goal_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) TraderColors.GreenBg else TraderColors.CardDark,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (goal.isAllCompleted) TraderColors.GreenNeon else TraderColors.GoldAccent)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (goal.isAllCompleted) "ВЫПОЛНЕНО" else "В РАБОТЕ",
                        color = if (goal.isAllCompleted) TraderColors.GreenNeon else TraderColors.GoldAccent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = goal.title,
                    color = TraderColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (goal.isAllCompleted) TextDecoration.LineThrough else TextDecoration.None
                )
                if (goal.subtitle.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = goal.subtitle,
                        color = TraderColors.TextSecondary,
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
                    tint = TraderColors.TextMuted,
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
                color = TraderColors.TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = "${(goal.progress * 100).toInt()}%",
                color = if (goal.progress > 0f) TraderColors.GreenNeon else TraderColors.TextSecondary,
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
    var showEditGoalDialog by remember { mutableStateOf(false) }
    var showAddSubDialog by remember { mutableStateOf(false) }
    var editingSubGoal by remember { mutableStateOf<SubGoal?>(null) }
    var expandedSubId by remember { mutableStateOf<String?>(null) }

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
                    tint = TraderColors.TextPrimary
                )
            }
            Text(
                text = "ЦЕПОЧКА ИСПОЛНЕНИЯ",
                color = TraderColors.TextSecondary,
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
                    tint = TraderColors.TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        HorizontalDivider(color = TraderColors.BorderDefault, thickness = 1.dp)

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
                    onToggleComplete = {
                        val updatedSubs = goal.subGoals.map {
                            if (it.id == subGoal.id) it.copy(isCompleted = !it.isCompleted) else it
                        }
                        onUpdateGoal(goal.copy(subGoals = updatedSubs))
                    },
                    onToggleExpand = {
                        expandedSubId = if (isExpanded) null else subGoal.id
                    },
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
            confirmText = "Сохранить",
            onDismiss = { showEditGoalDialog = false },
            onConfirm = { title, subtitle ->
                onUpdateGoal(goal.copy(title = title, subtitle = subtitle))
                showEditGoalDialog = false
            }
        )
    }

    if (showAddSubDialog) {
        SubGoalDialog(
            dialogTitle = "Новая подцель в цепочке",
            initialTitle = "",
            initialGuide = "",
            confirmText = "Добавить",
            onDismiss = { showAddSubDialog = false },
            onConfirm = { title, guide ->
                val newSub = SubGoal(title = title, guide = guide)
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
            confirmText = "Сохранить",
            onDismiss = { editingSubGoal = null },
            onConfirm = { title, guide ->
                val updatedSubs = goal.subGoals.map {
                    if (it.id == sub.id) it.copy(title = title, guide = guide) else it
                }
                onUpdateGoal(goal.copy(subGoals = updatedSubs))
                editingSubGoal = null
            }
        )
    }
}

@Composable
fun HeadGoalNode(goal: Goal) {
    val borderColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) TraderColors.GreenNeon else TraderColors.GoldAccent,
        animationSpec = tween(350),
        label = "head_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (goal.isAllCompleted) TraderColors.GreenBg else TraderColors.SurfaceElevated,
        animationSpec = tween(350),
        label = "head_bg"
    )
    val stemColor by animateColorAsState(
        targetValue = if (goal.subGoals.firstOrNull()?.isCompleted == true) TraderColors.GreenNeon else TraderColors.BorderDefault,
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
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (goal.isAllCompleted) TraderColors.GreenNeon else TraderColors.GoldAccent)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = if (goal.isAllCompleted) "ЦЕЛЬ ДОСТИГНУТА" else "ГЛАВНАЯ ЦЕЛЬ",
                        color = Color.Black,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Text(
                    text = "${(goal.progress * 100).toInt()}%",
                    color = if (goal.progress > 0f) TraderColors.GreenNeon else TraderColors.GoldAccent,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = goal.title,
                color = TraderColors.TextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                textDecoration = if (goal.isAllCompleted) TextDecoration.LineThrough else TextDecoration.None
            )

            if (goal.subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = goal.subtitle,
                    color = TraderColors.TextSecondary,
                    fontSize = 13.sp
                )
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
    onToggleComplete: () -> Unit,
    onToggleExpand: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accentColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted) TraderColors.GreenNeon else TraderColors.BorderDefault,
        animationSpec = tween(280),
        label = "node_accent"
    )
    val topLineColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted && isPrevCompleted) TraderColors.GreenNeon else TraderColors.BorderDefault,
        animationSpec = tween(280),
        label = "top_line"
    )
    val cardBgColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted) TraderColors.GreenBg else TraderColors.CardDark,
        animationSpec = tween(280),
        label = "card_bg"
    )
    val titleColor by animateColorAsState(
        targetValue = if (subGoal.isCompleted) TraderColors.GreenNeon else TraderColors.TextPrimary,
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
                .background(if (subGoal.isCompleted) TraderColors.GreenNeon else TraderColors.BgDark)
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
                    color = TraderColors.TextSecondary,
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
                    Text(
                        text = "STEP #${(index + 1).toString().padStart(2, '0')}",
                        color = if (subGoal.isCompleted) TraderColors.GreenNeon else TraderColors.TextMuted,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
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
                    tint = TraderColors.TextSecondary,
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
                    HorizontalDivider(color = TraderColors.BorderDefault, thickness = 1.dp)
                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = "ПЛАН ИСПОЛНЕНИЯ",
                        color = TraderColors.GoldAccent,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = subGoal.guide.ifBlank { "Заметки пока не добавлены. Нажми «Изменить», чтобы расписать пошаговый план." },
                        color = if (subGoal.guide.isBlank()) TraderColors.TextMuted else TraderColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )

                    Spacer(Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onToggleComplete,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (subGoal.isCompleted) TraderColors.BorderDefault else TraderColors.GreenNeon
                            ),
                            contentPadding = PaddingValues(vertical = 6.dp)
                        ) {
                            Text(
                                text = if (subGoal.isCompleted) "Снять" else "Выполнено",
                                color = if (subGoal.isCompleted) TraderColors.TextSecondary else TraderColors.GreenNeon,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TraderColors.SurfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Изменить",
                                tint = TraderColors.TextPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(TraderColors.SurfaceElevated)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Удалить",
                                tint = TraderColors.RedDanger,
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
    val lineColor by animateColorAsState(
        targetValue = if (isLineGreen) TraderColors.GreenNeon else TraderColors.BorderDefault,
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
                    color = TraderColors.BorderDefault,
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
                .background(TraderColors.GoldBg)
                .border(1.5.dp, TraderColors.GoldAccent, CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Добавить",
                tint = TraderColors.GoldAccent,
                modifier = Modifier.size(16.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Row(
            modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(TraderColors.SurfaceElevated)
                .border(1.dp, TraderColors.BorderDefault, RoundedCornerShape(14.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "+ Добавить подцель в цепочку",
                color = TraderColors.GoldAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TraderProgressBar(progress: Float, modifier: Modifier = Modifier) {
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
            .background(TraderColors.SurfaceElevated)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .fillMaxHeight()
                .clip(RoundedCornerShape(3.dp))
                .background(TraderColors.GreenNeon)
        )
    }
}

@Composable
fun GoalDialog(
    dialogTitle: String,
    initialTitle: String,
    initialSubtitle: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var subtitle by remember { mutableStateOf(initialSubtitle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TraderColors.CardDark,
        title = { Text(dialogTitle, color = TraderColors.TextPrimary, fontWeight = FontWeight.Bold) },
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
                    label = { Text("Краткое описание (необязательно)") },
                    maxLines = 3,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onConfirm(title.trim(), subtitle.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = TraderColors.GoldAccent, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = TraderColors.TextSecondary)
            }
        }
    )
}

@Composable
fun SubGoalDialog(
    dialogTitle: String,
    initialTitle: String,
    initialGuide: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(initialTitle) }
    var guide by remember { mutableStateOf(initialGuide) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TraderColors.CardDark,
        title = { Text(dialogTitle, color = TraderColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Название этапа / подцели") },
                    singleLine = true,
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
                onClick = { if (title.isNotBlank()) onConfirm(title.trim(), guide.trim()) },
                colors = ButtonDefaults.buttonColors(containerColor = TraderColors.GoldAccent, contentColor = Color.Black),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text(confirmText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = TraderColors.TextSecondary)
            }
        }
    )
}

@Composable
fun traderTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = TraderColors.GoldAccent,
    unfocusedBorderColor = TraderColors.BorderDefault,
    focusedLabelColor = TraderColors.GoldAccent,
    unfocusedLabelColor = TraderColors.TextSecondary,
    cursorColor = TraderColors.GoldAccent,
    focusedTextColor = TraderColors.TextPrimary,
    unfocusedTextColor = TraderColors.TextPrimary,
    focusedContainerColor = TraderColors.BgDark,
    unfocusedContainerColor = TraderColors.BgDark
)