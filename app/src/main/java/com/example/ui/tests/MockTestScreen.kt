package com.example.ui.tests

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AssignmentTurnedIn
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.NeetSubject
import com.example.model.NeetTestType
import com.example.model.TestAttempt
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InlineNoticeBanner
import com.example.ui.components.MetricTile
import com.example.ui.components.NeetSectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.SubjectChipBadge
import com.example.ui.theme.JetBrainsMono
import com.example.viewmodel.ActiveMockTestState
import com.example.viewmodel.StudentViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MockTestScreen(
    viewModel: StudentViewModel,
    onNavigateBack: () -> Unit
) {
    val state by viewModel.mockTestState.collectAsStateWithLifecycle()
    val pastAttempts by viewModel.testAttempts.collectAsStateWithLifecycle()
    val syllabusInfo by viewModel.activeSyllabusInfo.collectAsStateWithLifecycle()

    var selectedType by remember { mutableStateOf(NeetTestType.CHAPTER) }
    var selectedSubject by remember { mutableStateOf<NeetSubject?>(NeetSubject.BIOLOGY) }
    var chapterInput by remember { mutableStateOf("") }
    var questionCount by remember { mutableIntStateOf(10) }
    var durationMinutes by remember { mutableIntStateOf(20) }
    var showSubmitConfirm by remember { mutableStateOf(false) }
    var showLeaveConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = state.inProgress) {
        showLeaveConfirm = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.inProgress) state.title else "NEET UG Tests & Mocks",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (state.inProgress) {
                                showLeaveConfirm = true
                            } else {
                                onNavigateBack()
                            }
                        },
                        modifier = Modifier.testTag("mock_test_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.inProgress) {
                        val mins = state.remainingSeconds / 60
                        val secs = state.remainingSeconds % 60
                        val urgent = state.remainingSeconds <= 120
                        StatusPill(
                            text = "%02d:%02d".format(mins, secs),
                            containerColor = if (urgent) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (urgent) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        when {
            state.isGenerating -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = state.statusText.ifBlank { "Generating NEET UG Test..." },
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Questions are aligned with NEET UG marking (+4 / -1).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            state.inProgress && state.questions.isNotEmpty() -> {
                ActiveTestRunnerContent(
                    state = state,
                    modifier = Modifier.padding(innerPadding),
                    onSelectOption = { idx, opt -> viewModel.selectMockTestAnswer(idx, opt) },
                    onClearAnswer = { idx -> viewModel.clearMockTestAnswer(idx) },
                    onToggleReview = { idx -> viewModel.toggleMarkForReview(idx) },
                    onJumpQuestion = { idx -> viewModel.jumpMockTestQuestion(idx) },
                    onRequestSubmit = { showSubmitConfirm = true }
                )
            }

            state.finished && state.lastResult != null -> {
                TestResultSummaryContent(
                    result = state.lastResult!!,
                    state = state,
                    modifier = Modifier.padding(innerPadding),
                    onNewTest = { viewModel.resetMockTest() }
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!state.error.isNullOrBlank()) {
                        item {
                            InlineNoticeBanner(
                                icon = Icons.Outlined.ErrorOutline,
                                message = state.error!!,
                                isError = true
                            )
                        }
                    }

                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Configure NEET UG Test",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Standard NEET marking: +4 correct, -1 incorrect, 0 unattempted. Auto-submits when timer expires.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                Text("Test Type", style = MaterialTheme.typography.labelMedium)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(NeetTestType.entries) { type ->
                                        FilterChip(
                                            selected = selectedType == type,
                                            onClick = {
                                                selectedType = type
                                                questionCount = type.defaultQuestions.coerceAtMost(15)
                                                durationMinutes = type.defaultMinutes
                                                if (type == NeetTestType.FULL_MOCK || type == NeetTestType.MIXED) {
                                                    selectedSubject = null
                                                } else if (selectedSubject == null) {
                                                    selectedSubject = NeetSubject.BIOLOGY
                                                }
                                            },
                                            label = { Text(type.label) },
                                            modifier = Modifier.testTag("test_type_${type.name.lowercase()}")
                                        )
                                    }
                                }

                                if (selectedType != NeetTestType.FULL_MOCK && selectedType != NeetTestType.MIXED) {
                                    Text("Subject", style = MaterialTheme.typography.labelMedium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        NeetSubject.entries.forEach { subj ->
                                            FilterChip(
                                                selected = selectedSubject == subj,
                                                onClick = { selectedSubject = subj },
                                                label = { Text(subj.displayName) }
                                            )
                                        }
                                    }
                                }

                                if (selectedType == NeetTestType.CHAPTER || selectedType == NeetTestType.TOPIC) {
                                    val matchingChapters = remember(syllabusInfo, selectedSubject) {
                                        syllabusInfo.third.filter {
                                            selectedSubject == null || it.subject.equals(selectedSubject?.displayName, ignoreCase = true)
                                        }.take(10)
                                    }
                                    OutlinedTextField(
                                        value = chapterInput,
                                        onValueChange = { chapterInput = it },
                                        label = { Text("Chapter or Topic Focus") },
                                        placeholder = { Text("e.g., Human Physiology, Electrostatics") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("test_chapter_input")
                                    )
                                    if (matchingChapters.isNotEmpty()) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(matchingChapters) { ch ->
                                                FilterChip(
                                                    selected = chapterInput.equals(ch.chapterName, ignoreCase = true),
                                                    onClick = { chapterInput = ch.chapterName },
                                                    label = { Text(ch.chapterName, maxLines = 1) }
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Questions", style = MaterialTheme.typography.labelMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(5, 10, 15).forEach { count ->
                                                FilterChip(
                                                    selected = questionCount == count,
                                                    onClick = { questionCount = count },
                                                    label = { Text("$count") }
                                                )
                                            }
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Duration (min)", style = MaterialTheme.typography.labelMedium)
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            listOf(10, 20, 30).forEach { mins ->
                                                FilterChip(
                                                    selected = durationMinutes == mins,
                                                    onClick = { durationMinutes = mins },
                                                    label = { Text("${mins}m") }
                                                )
                                            }
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        viewModel.startMockTest(
                                            testType = selectedType,
                                            subject = selectedSubject,
                                            chapter = chapterInput.trim(),
                                            questionCount = questionCount,
                                            durationMinutes = durationMinutes,
                                            positiveMarks = 4.0,
                                            negativeMarks = 1.0
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("start_mock_test_button")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Start ${selectedType.label}")
                                }
                            }
                        }
                    }

                    item {
                        NeetSectionHeader(title = "Past Test Attempts (${pastAttempts.size})")
                    }

                    if (pastAttempts.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Outlined.AssignmentTurnedIn,
                                title = "No test attempts yet",
                                message = "Take a timed chapter or full NEET mock test to track your marks (+4/-1), accuracy, and weak topics."
                            )
                        }
                    } else {
                        items(pastAttempts.take(15), key = { it.id.ifBlank { "${it.title}_${it.durationSeconds}" } }) { attempt ->
                            PastTestAttemptCard(attempt)
                        }
                    }
                }
            }
        }
    }

    if (showSubmitConfirm) {
        val answered = state.answers.size
        val total = state.questions.size
        val unanswered = (total - answered).coerceAtLeast(0)
        AlertDialog(
            onDismissRequest = { showSubmitConfirm = false },
            title = { Text("Submit NEET Test?") },
            text = {
                Text("Answered: $answered / $total\nUnattempted: $unanswered\nMarked for Review: ${state.markedForReview.size}\n\nSubmit now to calculate +4 / -1 score and review solutions?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSubmitConfirm = false
                        viewModel.submitMockTest()
                    },
                    modifier = Modifier.testTag("confirm_submit_test_button")
                ) {
                    Text("Submit Test")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSubmitConfirm = false }) {
                    Text("Continue Test")
                }
            }
        )
    }

    if (showLeaveConfirm) {
        AlertDialog(
            onDismissRequest = { showLeaveConfirm = false },
            title = { Text("Leave Active Test?") },
            text = {
                Text("Your timer is still running (${state.answers.size}/${state.questions.size} answered). Would you like to submit your progress or discard this attempt?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLeaveConfirm = false
                        viewModel.submitMockTest()
                    }
                ) {
                    Text("Submit Now")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            showLeaveConfirm = false
                            viewModel.resetMockTest()
                            onNavigateBack()
                        }
                    ) {
                        Text("Discard")
                    }
                    TextButton(onClick = { showLeaveConfirm = false }) {
                        Text("Stay")
                    }
                }
            }
        )
    }
}

@Composable
private fun ActiveTestRunnerContent(
    state: ActiveMockTestState,
    modifier: Modifier = Modifier,
    onSelectOption: (Int, Int) -> Unit,
    onClearAnswer: (Int) -> Unit,
    onToggleReview: (Int) -> Unit,
    onJumpQuestion: (Int) -> Unit,
    onRequestSubmit: () -> Unit
) {
    val idx = state.currentIndex.coerceIn(state.questions.indices)
    val q = state.questions[idx]
    val selectedOption = state.answers[idx]
    val isMarked = idx in state.markedForReview

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "Question Palette (${state.answers.size}/${state.questions.size} answered)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(state.questions) { qIdx, _ ->
                    val answered = qIdx in state.answers
                    val marked = qIdx in state.markedForReview
                    val isCurrent = qIdx == idx
                    val bg = when {
                        isCurrent -> MaterialTheme.colorScheme.primary
                        marked -> MaterialTheme.colorScheme.tertiaryContainer
                        answered -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    }
                    val fg = when {
                        isCurrent -> MaterialTheme.colorScheme.onPrimary
                        marked -> MaterialTheme.colorScheme.onTertiaryContainer
                        answered -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        shape = CircleShape,
                        color = bg,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onJumpQuestion(qIdx) }
                            .testTag("palette_q_$qIdx")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "${qIdx + 1}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                color = fg,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            SubjectChipBadge(q.subject)
                            Text(
                                text = "Q${idx + 1} / ${state.questions.size}",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = { onToggleReview(idx) },
                            modifier = Modifier.testTag("mark_review_button")
                        ) {
                            Icon(
                                imageVector = if (isMarked) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Mark for review",
                                tint = if (isMarked) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = q.questionText,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium
                    )

                    val labels = listOf("A", "B", "C", "D")
                    q.options.forEachIndexed { optIdx, optText ->
                        val chosen = selectedOption == optIdx
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (chosen) 1.5.dp else 1.dp,
                                color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectOption(idx, optIdx) }
                                .testTag("mock_option_$optIdx")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${labels.getOrElse(optIdx) { "?" }}.",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                                    color = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(text = optText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        TextButton(
                            onClick = { onClearAnswer(idx) },
                            enabled = selectedOption != null
                        ) {
                            Text("Clear Answer")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onJumpQuestion(idx - 1) },
                                enabled = idx > 0
                            ) {
                                Text("Prev")
                            }
                            if (idx < state.questions.lastIndex) {
                                Button(onClick = { onJumpQuestion(idx + 1) }) {
                                    Text("Next")
                                }
                            } else {
                                Button(
                                    onClick = onRequestSubmit,
                                    modifier = Modifier.testTag("submit_mock_test_button")
                                ) {
                                    Text("Submit")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onRequestSubmit,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.CheckCircle, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Finish & Submit Test Early")
            }
        }
    }
}

@Composable
private fun TestResultSummaryContent(
    result: TestAttempt,
    state: ActiveMockTestState,
    modifier: Modifier = Modifier,
    onNewTest: () -> Unit
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = result.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "${"%.0f".format(result.marksObtained)} / ${"%.0f".format(result.maxMarks)} Marks",
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Accuracy: ${"%.1f".format(result.accuracyPercent)}% • Time: ${result.durationSeconds / 60}m ${result.durationSeconds % 60}s",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricTile("Correct", "${result.correctCount}", "+${"%.0f".format(result.correctCount * result.positiveMarks)}", modifier = Modifier.weight(1f))
                MetricTile("Wrong", "${result.incorrectCount}", "-${"%.0f".format(result.incorrectCount * result.negativeMarks)}", modifier = Modifier.weight(1f))
                MetricTile("Skipped", "${result.unattemptedCount}", "0 marks", modifier = Modifier.weight(1f))
            }
        }

        if (result.weakTopics.isNotEmpty()) {
            item {
                InlineNoticeBanner(
                    icon = Icons.Outlined.Timer,
                    message = "Weak topics to revise: ${result.weakTopics.joinToString(", ")}"
                )
            }
        }

        item {
            NeetSectionHeader(title = "Answer Key & Solutions")
        }

        itemsIndexed(state.questions) { idx, q ->
            val chosen = state.answers[idx]
            val labels = listOf("A", "B", "C", "D")
            val isRight = chosen == q.correctOptionIndex
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Q${idx + 1} • ${q.chapter}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        StatusPill(
                            text = when {
                                chosen == null -> "Unattempted"
                                isRight -> "Correct (+4)"
                                else -> "Wrong (-1)"
                            },
                            containerColor = when {
                                chosen == null -> MaterialTheme.colorScheme.surfaceVariant
                                isRight -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.errorContainer
                            },
                            contentColor = when {
                                chosen == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                isRight -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onErrorContainer
                            }
                        )
                    }
                    Text(q.questionText, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = "Correct Answer: ${labels.getOrElse(q.correctOptionIndex) { "?" }}. ${q.options.getOrElse(q.correctOptionIndex) { "" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (q.explanation.isNotBlank()) {
                        Text(
                            text = q.explanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = onNewTest,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("take_another_test_button")
            ) {
                Icon(Icons.Outlined.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Take Another Test")
            }
        }
    }
}

@Composable
private fun PastTestAttemptCard(attempt: TestAttempt) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(attempt.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${attempt.subject} • ${attempt.correctCount}C / ${attempt.incorrectCount}W / ${attempt.unattemptedCount}S • ${"%.0f".format(attempt.accuracyPercent)}% acc",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${"%.0f".format(attempt.marksObtained)}/${"%.0f".format(attempt.maxMarks)}",
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
