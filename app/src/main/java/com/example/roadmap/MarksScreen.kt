package com.example.roadmap

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

@Composable
fun MarksScreen(
    subjects: List<SubjectMark>,
    onAddSubject: (String, Double, List<Int>) -> Unit,
    onUpdateSubject: (SubjectMark) -> Unit,
    onDeleteSubject: (SubjectMark) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    var editingSubject by remember { mutableStateOf<SubjectMark?>(null) }
    var subjectToDelete by remember { mutableStateOf<SubjectMark?>(null) }
    var sortMode by remember { mutableStateOf(MarksSortMode.DEFAULT) }

    val displayedSubjects = remember(subjects, sortMode) {
        when (sortMode) {
            MarksSortMode.DEFAULT -> subjects
            MarksSortMode.LOWEST_FIRST -> subjects.sortedWith(
                compareBy<SubjectMark> { it.isTargetReached }
                    .thenBy { it.deltaToTarget }
            )
            MarksSortMode.NAME -> subjects.sortedBy { it.name.lowercase() }
        }
    }

    val subjectsWithGrades = subjects.filter { it.grades.isNotEmpty() }
    val overallCurrentAvg = if (subjectsWithGrades.isEmpty()) 0.0 else subjectsWithGrades.map { it.currentAverage }.average()
    val overallTargetAvg = if (subjects.isEmpty()) 0.0 else subjects.map { it.targetScore }.average()
    val reachedCount = subjects.count { it.isTargetReached }

    val animatedCurrentAvg by animateFloatAsState(
        targetValue = overallCurrentAvg.toFloat(),
        animationSpec = tween(400),
        label = "overall_avg"
    )
    val animatedTargetAvg by animateFloatAsState(
        targetValue = overallTargetAvg.toFloat(),
        animationSpec = tween(400),
        label = "overall_target"
    )

    val overallProgress = if (overallTargetAvg <= 0.0) 0f else (overallCurrentAvg / overallTargetAvg).toFloat().coerceIn(0f, 1f)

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
                            .background(TraderColors.SurfaceElevated)
                            .border(1.dp, TraderColors.BorderDefault, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "ЖЕЛАЕМЫЙ БАЛЛ",
                            color = TraderColors.GoldAccent,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (subjects.isEmpty()) "—" else String.format(Locale.US, "%.2f", animatedTargetAvg),
                            color = TraderColors.TextPrimary,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    val isOverallReached = subjectsWithGrades.isNotEmpty() && overallCurrentAvg + 1e-9 >= overallTargetAvg
                    val avgBorder by animateColorAsState(
                        targetValue = if (isOverallReached) TraderColors.GreenNeon else TraderColors.BorderDefault,
                        animationSpec = tween(300),
                        label = "avg_border"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isOverallReached) TraderColors.GreenBg else TraderColors.SurfaceElevated)
                            .border(1.dp, avgBorder, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = "СРЕДНИЙ БАЛЛ",
                            color = if (isOverallReached) TraderColors.GreenNeon else TraderColors.TextSecondary,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (subjectsWithGrades.isEmpty()) "—" else String.format(Locale.US, "%.2f", animatedCurrentAvg),
                            color = if (isOverallReached) TraderColors.GreenNeon else TraderColors.TextPrimary,
                            fontSize = 24.sp,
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "В цели: $reachedCount / ${subjects.size}",
                        color = TraderColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )

                    if (subjects.size > 1) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(TraderColors.SurfaceElevated)
                                .border(1.dp, TraderColors.BorderDefault, RoundedCornerShape(8.dp))
                                .clickable {
                                    val modes = MarksSortMode.entries
                                    sortMode = modes[(modes.indexOf(sortMode) + 1) % modes.size]
                                }
                                .padding(horizontal = 9.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Sort,
                                contentDescription = "Сортировка",
                                tint = TraderColors.GoldAccent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = sortMode.label,
                                color = TraderColors.TextSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = TraderColors.BorderDefault, thickness = 1.dp)

            if (subjects.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.School,
                            contentDescription = null,
                            tint = TraderColors.TextMuted,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "Предметы пока не добавлены",
                            color = TraderColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Нажми «+», чтобы добавить предмет и цель по баллу",
                            color = TraderColors.TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(displayedSubjects, key = { it.id }) { subject ->
                        SubjectMarkCard(
                            subject = subject,
                            onAddGrade = { grade ->
                                onUpdateSubject(subject.copy(grades = subject.grades + grade))
                            },
                            onRemoveGradeAt = { index ->
                                val mutable = subject.grades.toMutableList()
                                if (index in mutable.indices) {
                                    mutable.removeAt(index)
                                    onUpdateSubject(subject.copy(grades = mutable))
                                }
                            },
                            onEditClick = { editingSubject = subject },
                            onDeleteClick = { subjectToDelete = subject }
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
            Icon(Icons.Default.Add, contentDescription = "Новый предмет")
        }
    }

    if (showAddDialog) {
        SubjectDialog(
            dialogTitle = "Новый предмет",
            initialName = "",
            initialTarget = 4.56,
            initialGradesText = "",
            confirmText = "Добавить",
            onDismiss = { showAddDialog = false },
            onConfirm = { name, target, grades ->
                onAddSubject(name, target, grades)
                showAddDialog = false
            }
        )
    }

    editingSubject?.let { subj ->
        SubjectDialog(
            dialogTitle = "Редактировать предмет",
            initialName = subj.name,
            initialTarget = subj.targetScore,
            initialGradesText = subj.grades.joinToString(" "),
            confirmText = "Сохранить",
            onDismiss = { editingSubject = null },
            onConfirm = { name, target, grades ->
                onUpdateSubject(subj.copy(name = name, targetScore = target, grades = grades))
                editingSubject = null
            }
        )
    }

    subjectToDelete?.let { subj ->
        AlertDialog(
            onDismissRequest = { subjectToDelete = null },
            containerColor = TraderColors.CardDark,
            title = { Text("Удалить предмет?", color = TraderColors.TextPrimary) },
            text = {
                Text("Предмет «${subj.name}» и все его оценки будут удалены.", color = TraderColors.TextSecondary)
            },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteSubject(subj)
                    subjectToDelete = null
                }) {
                    Text("Удалить", color = TraderColors.RedDanger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { subjectToDelete = null }) {
                    Text("Отмена", color = TraderColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
fun SubjectMarkCard(
    subject: SubjectMark,
    onAddGrade: (Int) -> Unit,
    onRemoveGradeAt: (Int) -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (subject.isTargetReached) TraderColors.GreenNeon else TraderColors.BorderDefault,
        animationSpec = tween(300),
        label = "subj_border"
    )
    val cardBg by animateColorAsState(
        targetValue = if (subject.isTargetReached) TraderColors.GreenBg else TraderColors.CardDark,
        animationSpec = tween(300),
        label = "subj_bg"
    )
    val animatedAvg by animateFloatAsState(
        targetValue = subject.currentAverage.toFloat(),
        animationSpec = tween(350),
        label = "subj_avg"
    )

    val plan = remember(subject.grades, subject.targetScore) { subject.neededOptimalPlan() }
    val foursOnlyCount = remember(subject.grades, subject.targetScore) { subject.neededFoursOnlyCount() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardBg)
            .border(if (subject.isTargetReached) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = subject.name,
                    color = TraderColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (subject.grades.isEmpty()) "0.00" else String.format(Locale.US, "%.2f", animatedAvg),
                            color = if (subject.isTargetReached) TraderColors.GreenNeon else TraderColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            text = " / цель ${String.format(Locale.US, "%.2f", subject.targetScore)}",
                            color = TraderColors.GoldAccent,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }

                    if (subject.grades.isNotEmpty()) {
                        val delta = subject.deltaToTarget
                        val deltaSign = if (delta >= -1e-9) "+" else "−"
                        val deltaColor = if (delta >= -1e-9) TraderColors.GreenNeon else TraderColors.RedDanger
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(deltaColor.copy(alpha = 0.14f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "$deltaSign${String.format(Locale.US, "%.2f", kotlin.math.abs(delta))}",
                                color = deltaColor,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Row {
                IconButton(onClick = onEditClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Изменить", tint = TraderColors.TextSecondary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onDeleteClick, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Удалить", tint = TraderColors.TextMuted, modifier = Modifier.size(17.dp))
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Text(
            text = "ТЕКУЩИЕ ОЦЕНКИ (нажми, чтобы убрать)",
            color = TraderColors.TextMuted,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (subject.grades.isEmpty()) {
                Text(
                    text = "Нет оценок",
                    color = TraderColors.TextMuted,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            } else {
                subject.grades.forEachIndexed { idx, grade ->
                    val gradeColor = when (grade) {
                        5 -> TraderColors.GreenNeon
                        4 -> TraderColors.GoldAccent
                        3 -> Color(0xFFFF9800)
                        else -> TraderColors.RedDanger
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(gradeColor.copy(alpha = 0.16f))
                            .border(1.dp, gradeColor.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
                            .clickable { onRemoveGradeAt(idx) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$grade",
                            color = gradeColor,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ДОБАВИТЬ:",
                color = TraderColors.TextMuted,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            )
            listOf(5, 4, 3, 2).forEach { g ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(TraderColors.SurfaceElevated)
                        .border(1.dp, TraderColors.BorderDefault, RoundedCornerShape(8.dp))
                        .clickable { onAddGrade(g) }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "+$g",
                        color = TraderColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = TraderColors.BorderDefault, thickness = 1.dp)
        Spacer(Modifier.height(10.dp))

        if (subject.isTargetReached) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(TraderColors.GreenNeon),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(14.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "ЖЕЛАЕМЫЙ БАЛЛ ДОСТИГНУТ",
                    color = TraderColors.GreenNeon,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }
        } else if (plan.isImpossible) {
            Text(
                text = "Точный балл 5.00 недостижим (есть оценки ниже 5)",
                color = TraderColors.RedDanger,
                fontSize = 12.sp
            )
        } else {
            val summaryText = buildString {
                append("ОСТАЛОСЬ ПОЛУЧИТЬ: ")
                if (plan.fives > 0) append("${plan.fives}×5")
                if (plan.fives > 0 && plan.fours > 0) append(" и ")
                if (plan.fours > 0) append("${plan.fours}×4")
            }

            Text(
                text = summaryText,
                color = TraderColors.GoldAccent,
                fontSize = 10.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
            )
            Spacer(Modifier.height(8.dp))

            val maxVisible = 12
            val buttons = plan.toButtonList(maxVisible)
            val overflow = (plan.total - buttons.size).coerceAtLeast(0)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                buttons.forEachIndexed { idx, grade ->
                    NeededGradeButton(
                        grade = grade,
                        keyId = "${subject.id}_opt_${subject.grades.size}_$idx",
                        onClick = { onAddGrade(grade) }
                    )
                }
                if (overflow > 0) {
                    Text(
                        text = "+$overflow",
                        color = TraderColors.TextSecondary,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }

            val isSameAsOptimal = plan.fives == 0 && plan.fours == foursOnlyCount
            if (foursOnlyCount > 0 && !isSameAsOptimal) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "ИЛИ ТОЛЬКО ЧЕТВЁРКАМИ (${foursOnlyCount}×4):",
                    color = TraderColors.TextSecondary,
                    fontSize = 10.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(6.dp))
                val visibleFours = foursOnlyCount.coerceAtMost(maxVisible)
                val overflowFours = (foursOnlyCount - visibleFours).coerceAtLeast(0)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(visibleFours) { idx ->
                        NeededGradeButton(
                            grade = 4,
                            keyId = "${subject.id}_four_${subject.grades.size}_$idx",
                            onClick = { onAddGrade(4) }
                        )
                    }
                    if (overflowFours > 0) {
                        Text(
                            text = "+$overflowFours",
                            color = TraderColors.TextSecondary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun NeededGradeButton(
    grade: Int,
    keyId: String,
    onClick: () -> Unit
) {
    var justPressed by remember(keyId) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val bgColor by animateColorAsState(
        targetValue = if (justPressed) TraderColors.GreenNeon else TraderColors.SurfaceElevated,
        animationSpec = tween(160),
        label = "needed_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (justPressed) TraderColors.GreenNeon else TraderColors.GreenNeon.copy(alpha = 0.55f),
        animationSpec = tween(160),
        label = "needed_border"
    )
    val textColor by animateColorAsState(
        targetValue = if (justPressed) Color.Black else TraderColors.GreenNeon,
        animationSpec = tween(160),
        label = "needed_text"
    )

    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .border(1.5.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = !justPressed) {
                justPressed = true
                scope.launch {
                    delay(180)
                    onClick()
                }
            },
        contentAlignment = Alignment.Center
    ) {
        if (justPressed) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.Black,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Text(
                text = "$grade",
                color = textColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
fun SubjectDialog(
    dialogTitle: String,
    initialName: String,
    initialTarget: Double,
    initialGradesText: String,
    confirmText: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Double, List<Int>) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var targetText by remember { mutableStateOf(String.format(Locale.US, "%.2f", initialTarget)) }
    var gradesText by remember { mutableStateOf(initialGradesText) }

    val presets = listOf(
        3.56 to "3.56",
        4.00 to "4.0",
        4.56 to "4.56",
        4.80 to "4.8",
        5.00 to "5.0"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TraderColors.CardDark,
        title = { Text(dialogTitle, color = TraderColors.TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Предмет (например, Алгебра)") },
                    singleLine = true,
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = { Text("Желаемый балл (от 2.5 до 5.0)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presets.forEach { (presetValue, presetLabel) ->
                        val parsed = targetText.replace(',', '.').toDoubleOrNull()
                        val isSelected = parsed != null && kotlin.math.abs(parsed - presetValue) < 1e-4
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) TraderColors.GoldAccent else TraderColors.SurfaceElevated)
                                .clickable { targetText = String.format(Locale.US, "%.2f", presetValue) }
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = presetLabel,
                                color = if (isSelected) Color.Black else TraderColors.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = gradesText,
                    onValueChange = { gradesText = it },
                    label = { Text("Текущие оценки (например: 5 4 4 5)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = name.trim()
                    val parsedTarget = (targetText.replace(',', '.').toDoubleOrNull() ?: 4.56).coerceIn(2.1, 5.0)
                    val parsedGrades = gradesText
                        .filter { it in '2'..'5' }
                        .map { it.digitToInt() }
                    if (cleanName.isNotBlank()) {
                        onConfirm(cleanName, parsedTarget, parsedGrades)
                    }
                },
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