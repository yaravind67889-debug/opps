package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.GameScoreEntity
import com.example.data.model.TaskEntity
import com.example.data.model.TaskSubmissionEntity
import com.example.data.model.TournamentEntity
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.MathQuestion
import com.example.ui.viewmodel.ReactionGameState
import com.example.util.ProofImageUtils
import kotlinx.coroutines.launch

@Composable
fun SpeedArenaScreen(
    reactionState: ReactionGameState,
    isMathGameRunning: Boolean,
    mathTimeLeft: Int,
    mathScore: Int,
    mathStreak: Int,
    currentMathQuestion: MathQuestion?,
    reactionLeaderboard: List<GameScoreEntity>,
    mathLeaderboard: List<GameScoreEntity>,
    tasks: List<TaskEntity>,
    tournaments: List<TournamentEntity> = emptyList(),
    taskSubmissions: List<TaskSubmissionEntity> = emptyList(),
    currentUserId: String = "",
    requestedArenaTab: String? = null,
    onConsumeRequestedArenaTab: () -> Unit = {},
    isSpeedArenaPaused: Boolean = false,
    isReactionGamePaused: Boolean = false,
    isMathGamePaused: Boolean = false,
    onStartReaction: () -> Unit,
    onReactionTap: () -> Unit,
    onStartMath: () -> Unit,
    onAnswerMath: (Int) -> Unit,
    onCompleteTask: (String) -> Unit,
    onSubmitTaskProof: (taskId: String, taskTitle: String, proofContent: String, proofType: String, rewardType: String, rewardAmount: Int, extractorHint: String) -> Unit = { _, _, _, _, _, _, _ -> },
    onRegisterTournament: (tournamentId: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    var selectedArenaTab by remember { mutableStateOf("GAMES") } // "GAMES", "TASKS", "TOURNAMENTS"
    LaunchedEffect(requestedArenaTab) {
        if (!requestedArenaTab.isNullOrBlank()) {
            selectedArenaTab = requestedArenaTab
            onConsumeRequestedArenaTab()
        }
    }
    var registeredTournaments by remember { mutableStateOf(setOf<String>()) }
    var taskForProofSubmission by remember { mutableStateOf<TaskEntity?>(null) }
    var proofContentInput by remember { mutableStateOf("") }
    var selectedImageDataUri by remember { mutableStateOf<String?>(null) }
    var isEncodingProofImage by remember { mutableStateOf(false) }
    var imagePickError by remember { mutableStateOf<String?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isEncodingProofImage = true
            imagePickError = null
            scope.launch {
                val encoded = ProofImageUtils.encodeUriToDataUri(context, uri)
                isEncodingProofImage = false
                if (encoded != null) {
                    selectedImageDataUri = encoded
                    proofContentInput = ""
                } else {
                    imagePickError = "Could not compress selected image. Please try another photo or paste an image link."
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Speed Arena & Tasks",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Anti-cheat reflex tests, rapid math, and community challenges",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NeuTextSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE3F2FD)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.SportsEsports,
                        contentDescription = "Arena",
                        tint = NeuBluePrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        // Arena Navigation Tabs (Neumorphic Pills)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                listOf(
                    "GAMES" to "Mini-Games",
                    "TASKS" to "Daily Tasks",
                    "TOURNAMENTS" to "Tournaments"
                ).forEach { (tabKey, label) ->
                    val isSelected = selectedArenaTab == tabKey
                    NeuPillButton(
                        onClick = { selectedArenaTab = tabKey },
                        label = label,
                        isSelected = isSelected,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Peak Agility Index Card (computed from real leaderboard scores)
        item {
            val bestReactionMs = reactionLeaderboard.minOfOrNull { it.score }
            val bestMathScore = mathLeaderboard.maxOfOrNull { it.score } ?: 0
            val totalRuns = reactionLeaderboard.size + mathLeaderboard.size
            val agilityScore = if (totalRuns == 0) 0 else (bestMathScore * 50) + (bestReactionMs?.let { (600 - it).coerceAtLeast(50) } ?: 0)
            val tierBadge = when {
                totalRuns == 0 -> "UNRANKED"
                agilityScore >= 1500 -> "ELITE"
                agilityScore >= 700 -> "PRO TIER"
                else -> "ACTIVE"
            }
            val tierProgress = (agilityScore.toFloat() / 2000f).coerceIn(0f, 1f)
            val tierTooltip = if (totalRuns == 0) {
                "Play Reaction Speed or Math Rush to set your rating"
            } else {
                "Best Reflex: ${bestReactionMs?.let { "${it}ms" } ?: "—"} • Best Math: $bestMathScore"
            }

            NeuSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column {
                            Text(
                                text = "$agilityScore",
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = NeuTextPrimary
                            )
                            Text(
                                text = "Agility Rating & Accuracy Score",
                                fontSize = 11.sp,
                                color = NeuTextSecondary
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFFE3F2FD)
                        ) {
                            Text(
                                text = tierBadge,
                                color = NeuBluePrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Peak Mountains Canvas Chart
                    NeuPeakChart(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(80.dp)
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    NeuSlider(
                        progress = tierProgress,
                        tooltipText = tierTooltip
                    )
                }
            }
        }

        when (selectedArenaTab) {
            "GAMES" -> {
                // Game 1: Reaction Speed Test
                item {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Bolt,
                                        contentDescription = "Reaction",
                                        tint = Color(0xFFFFA000),
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Reaction Speed Test",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NeuTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = Color(0xFFE3F2FD)
                                ) {
                                    Text(
                                        text = "ANTI-CHEAT SIGNED",
                                        color = NeuBluePrimary,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            val isReactionPaused = isSpeedArenaPaused || isReactionGamePaused

                            if (isReactionPaused) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFFEBEE),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PauseCircleOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Paused by Admin: Reflex testing is temporarily closed for maintenance.",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = DangerRed
                                        )
                                    }
                                }
                            }

                            // Interactive reaction test surface
                            val (boxBg, boxText, boxSubtext, textColor) = if (isReactionPaused) {
                                Quadruple(Color(0xFFEEEEEE), "Reflex Test Paused", "Administrator has temporarily paused this mini-game", Color.Gray)
                            } else {
                                when (reactionState) {
                                    is ReactionGameState.Idle -> Quadruple(Color(0xFFDEE6F0), "Tap to Start Reflex Test", "When color turns GREEN, tap as fast as you can!", NeuTextPrimary)
                                    is ReactionGameState.Waiting -> Quadruple(Color(0xFFFFCDD2), "Wait for GREEN...", "Do not tap yet!", Color(0xFFC62828))
                                    is ReactionGameState.Ready -> Quadruple(Color(0xFF00E676), "TAP NOW!", "MEASURING REFLEX...", Color.Black)
                                    is ReactionGameState.TooEarly -> Quadruple(Color(0xFFFFCDD2), "Too Early! False Start", "Tap to retry.", Color(0xFFC62828))
                                    is ReactionGameState.Result -> {
                                        val r = reactionState as ReactionGameState.Result
                                        Quadruple(Color(0xFFE1BEE7), "${r.timeMs} ms", r.rating, Color(0xFF4A148C))
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(130.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(boxBg)
                                    .clickable(enabled = !isReactionPaused) { onReactionTap() }
                                    .padding(16.dp)
                                    .testTag("reaction_game_target"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = boxText,
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textColor
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = boxSubtext,
                                        fontSize = 12.sp,
                                        color = textColor.copy(alpha = 0.8f)
                                    )
                                }
                            }

                            if (reactionLeaderboard.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Top Reflex Record:", fontSize = 11.sp, color = NeuTextSecondary)
                                    Text(
                                        text = "${reactionLeaderboard.first().score}ms (${reactionLeaderboard.first().rating})",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldGreen
                                    )
                                }
                            }
                        }
                    }
                }

                // Game 2: Math Speed Challenge
                item {
                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        shape = RoundedCornerShape(22.dp)
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Calculate,
                                        contentDescription = "Math",
                                        tint = NeuBluePrimary,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Math Speed Rush (30s)",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = NeuTextPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                if (isMathGameRunning) {
                                    Text(
                                        text = "${mathTimeLeft}s left",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (mathTimeLeft <= 5) DangerRed else AmberGold
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            val isMathPaused = isSpeedArenaPaused || isMathGamePaused
                            if (isMathPaused) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color(0xFFFFEBEE),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Default.PauseCircleOutline, contentDescription = null, tint = DangerRed, modifier = Modifier.size(20.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Paused by Admin: Math Speed Rush is currently suspended for maintenance.",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = DangerRed
                                        )
                                    }
                                }
                            }

                            if (!isMathGameRunning) {
                                Text(
                                    text = "Solve rapid mental math equations in 30 seconds. Higher streaks boost your final score!",
                                    fontSize = 12.sp,
                                    color = NeuTextSecondary
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                NeuButton(
                                    onClick = { if (!isMathPaused) onStartMath() },
                                    isVibrantBlue = !isMathPaused,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("start_math_game_button")
                                ) {
                                    Icon(
                                        imageVector = if (isMathPaused) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "Play",
                                        tint = if (isMathPaused) NeuTextSecondary else Color.White
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isMathPaused) "Game Paused by Admin" else "Start 30s Math Challenge",
                                        fontWeight = FontWeight.Bold,
                                        color = if (isMathPaused) NeuTextSecondary else Color.White
                                    )
                                }
                            } else {
                                // Question display
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Score: $mathScore",
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldGreen
                                    )
                                    Text(
                                        text = "Streak: $mathStreak 🔥",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = AmberGold
                                    )
                                }

                                Spacer(modifier = Modifier.height(12.dp))

                                currentMathQuestion?.let { q ->
                                    NeuInsetSurface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(70.dp),
                                        cornerRadius = 14.dp,
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "${q.num1} ${q.op} ${q.num2} = ?",
                                                fontFamily = JetBrainsMonoFamily,
                                                fontSize = 26.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = NeuTextPrimary
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        q.options.forEach { opt ->
                                            NeuButton(
                                                onClick = { onAnswerMath(opt) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "$opt",
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = NeuTextPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "TASKS" -> {
                item {
                    Text(
                        text = "Daily Tasks & Bonus Sparks",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (tasks.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TaskAlt,
                                    contentDescription = "No Tasks",
                                    tint = NeuTextSecondary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No daily tasks right now",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Play Mini-Games in the Arena to earn Sparks.",
                                    fontSize = 12.sp,
                                    color = NeuTextSecondary
                                )
                            }
                        }
                    }
                }

                items(tasks) { task ->
                    val userSubs = remember(taskSubmissions, task.id, currentUserId) {
                        taskSubmissions
                            .filter { it.taskId == task.id && (currentUserId.isBlank() || it.userId == currentUserId) }
                    }
                    val isApprovedByAdmin = userSubs.any { it.status == "APPROVED" }
                    val isPendingReview = !isApprovedByAdmin && userSubs.any { it.status == "PENDING" }
                    val isRejected = !isApprovedByAdmin && !isPendingReview && userSubs.any { it.status == "REJECTED" }

                    NeuSurface(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = task.title,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = NeuTextPrimary
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (task.rewardType == "WALLET") Color(0xFFE8F5E9) else Color(0xFFFFF8E1)
                                    ) {
                                        Text(
                                            text = when {
                                                task.rewardAmount <= 0 -> "Unlock Task"
                                                task.rewardType == "WALLET" -> "+₹${task.rewardAmount} Wallet"
                                                else -> "+${task.rewardAmount} Sparks"
                                            },
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (task.rewardType == "WALLET") EmeraldGreen else Color(0xFFFFA000),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = task.description,
                                    fontSize = 11.sp,
                                    color = NeuTextSecondary
                                )
                                if (isRejected) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "Previous proof rejected by admin — please resubmit.",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DangerRed
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                if (task.extractorHint.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xFFE3F2FD),
                                        modifier = Modifier.padding(bottom = 4.dp)
                                    ) {
                                        Text(
                                            text = "Required Detail: ${task.extractorHint}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NeuBluePrimary,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = NeuBackground
                                    ) {
                                        Text(
                                            text = when (task.proofType) {
                                                "IMAGE" -> "Photo / Image Link"
                                                "TEXT" -> "Text Proof Required"
                                                else -> "Instant Claim"
                                            },
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = NeuBluePrimary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = NeuBackground
                                    ) {
                                        Text(
                                            text = task.category,
                                            fontSize = 9.sp,
                                            color = NeuTextSecondary,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            when {
                                isApprovedByAdmin || (task.proofType == "NONE" && task.isCompleted) -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = NeoGreenLight,
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "Approved",
                                                tint = EmeraldGreen,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = if (isApprovedByAdmin) "Approved ✓" else "Claimed ✓",
                                                fontSize = 11.sp,
                                                color = EmeraldGreen,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                                isPendingReview -> {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = NeoAmberLight,
                                        border = androidx.compose.foundation.BorderStroke(1.5.dp, NeoBorder)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Schedule,
                                                contentDescription = "Pending Admin Review",
                                                tint = NeoOrange,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Pending Review",
                                                fontSize = 10.sp,
                                                color = NeoOrange,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    }
                                }
                                task.proofType == "NONE" -> {
                                    NeuButton(
                                        onClick = { onCompleteTask(task.id) },
                                        isVibrantBlue = true,
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp
                                    ) {
                                        Text("Claim", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    }
                                }
                                else -> {
                                    NeuButton(
                                        onClick = {
                                            proofContentInput = ""
                                            selectedImageDataUri = null
                                            imagePickError = null
                                            taskForProofSubmission = task
                                        },
                                        isVibrantBlue = true,
                                        shape = RoundedCornerShape(10.dp),
                                        cornerRadius = 10.dp,
                                        modifier = Modifier.testTag("submit_proof_btn_${task.id}")
                                    ) {
                                        Text(
                                            text = if (isRejected) "Resubmit Proof" else "Submit Proof",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            "TOURNAMENTS" -> {
                item {
                    Text(
                        text = "Voucher Sprint Community Tournaments",
                        style = MaterialTheme.typography.titleMedium,
                        color = NeuTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (tournaments.isEmpty()) {
                    item {
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 18.dp,
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.EmojiEvents,
                                    contentDescription = "No Tournaments",
                                    tint = NeuTextSecondary,
                                    modifier = Modifier.size(38.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No active tournaments right now",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = NeuTextPrimary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Upcoming community sprint events will appear here when scheduled by administrator.",
                                    fontSize = 12.sp,
                                    color = NeuTextSecondary
                                )
                            }
                        }
                    }
                } else {
                    items(tournaments) { tourn ->
                        NeuSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = tourn.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (tourn.mode == "GROUP") Color(0xFFE3F2FD) else Color(0xFFF3E5F5)
                                            ) {
                                                Text(
                                                    text = if (tourn.mode == "GROUP") "GROUP (Room Code)" else "SOLO SPRINT",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (tourn.mode == "GROUP") NeuBluePrimary else Color(0xFF7B1FA2),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = Color(0xFFFFF8E1)
                                            ) {
                                                Text(
                                                    text = tourn.gameType.replace("_", " "),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFFF57F17),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (tourn.isActive) Color(0xFFE8F5E9) else Color(0xFFFFEBEE)
                                    ) {
                                        Text(
                                            text = if (tourn.isActive) "LIVE" else "PAUSED",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (tourn.isActive) EmeraldGreen else DangerRed,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = "Prize Pool: 🏆 ${tourn.prizePoolSparks} Sparks", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AmberGold)
                                    Text(text = "Enrolled: ${tourn.enrolledCount}/${tourn.maxSlots}", fontSize = 12.sp, color = NeuTextSecondary)
                                }

                                if (tourn.mode == "GROUP" && (tourn.roomCode.isNotBlank() || tourn.inviteLink.isNotBlank())) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    NeuInsetSurface(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 10.dp,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            if (tourn.roomCode.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(text = "Room Code: ${tourn.roomCode}", fontSize = 11.sp, fontFamily = JetBrainsMonoFamily, fontWeight = FontWeight.Bold, color = NeuTextPrimary)
                                                    IconButton(
                                                        onClick = { clipboardManager.setText(AnnotatedString(tourn.roomCode)) },
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = NeuBluePrimary, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                            if (tourn.inviteLink.isNotBlank()) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(text = "Invite: ${tourn.inviteLink}", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, color = NeuBluePrimary, modifier = Modifier.weight(1f))
                                                    IconButton(
                                                        onClick = { clipboardManager.setText(AnnotatedString(tourn.inviteLink)) },
                                                        modifier = Modifier.size(24.dp)
                                                    ) {
                                                        Icon(Icons.Default.Share, contentDescription = "Copy link", tint = NeuBluePrimary, modifier = Modifier.size(14.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(10.dp))

                                val isEnrolled = registeredTournaments.contains(tourn.id)
                                val isFull = tourn.enrolledCount >= tourn.maxSlots
                                when {
                                    isEnrolled -> {
                                        Button(
                                            onClick = {},
                                            enabled = false,
                                            colors = ButtonDefaults.buttonColors(disabledContainerColor = EmeraldGreen.copy(alpha = 0.2f), disabledContentColor = EmeraldGreen),
                                            modifier = Modifier.fillMaxWidth().height(40.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Registered for Tournament ✓", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    !tourn.isActive -> {
                                        Button(
                                            onClick = {},
                                            enabled = false,
                                            colors = ButtonDefaults.buttonColors(disabledContainerColor = Color.LightGray.copy(alpha = 0.4f), disabledContentColor = Color.DarkGray),
                                            modifier = Modifier.fillMaxWidth().height(40.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Tournament Paused by Admin", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    isFull -> {
                                        Button(
                                            onClick = {},
                                            enabled = false,
                                            colors = ButtonDefaults.buttonColors(disabledContainerColor = DangerRed.copy(alpha = 0.15f), disabledContentColor = DangerRed),
                                            modifier = Modifier.fillMaxWidth().height(40.dp),
                                            shape = RoundedCornerShape(10.dp)
                                        ) {
                                            Text("Slots Full", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                    else -> {
                                        NeuButton(
                                            onClick = {
                                                onRegisterTournament(tourn.id)
                                                registeredTournaments = registeredTournaments + tourn.id
                                            },
                                            isVibrantBlue = true,
                                            modifier = Modifier.fillMaxWidth().height(40.dp),
                                            shape = RoundedCornerShape(10.dp),
                                            cornerRadius = 10.dp
                                        ) {
                                            Icon(Icons.Default.SportsScore, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Join Tournament", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(60.dp))
        }
    }

    // Task Proof Submission Dialog
    if (taskForProofSubmission != null) {
        val task = taskForProofSubmission!!
        val effectiveProof = (selectedImageDataUri ?: proofContentInput.trim()).trim()
        AlertDialog(
            onDismissRequest = {
                taskForProofSubmission = null
                selectedImageDataUri = null
                imagePickError = null
            },
            containerColor = NeuBackground,
            title = {
                Text(
                    text = "Submit Proof: ${task.title}",
                    fontWeight = FontWeight.Bold,
                    color = NeuTextPrimary
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = task.description,
                        fontSize = 12.sp,
                        color = NeuTextSecondary
                    )

                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (task.rewardType == "WALLET") Color(0xFFE8F5E9) else Color(0xFFFFF8E1)
                    ) {
                        Text(
                            text = if (task.rewardType == "WALLET") "Reward: +₹${task.rewardAmount} Wallet Balance" else "Reward: +${task.rewardAmount} Sparks",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (task.rewardType == "WALLET") EmeraldGreen else Color(0xFFFFA000),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (task.extractorHint.isNotBlank()) {
                        NeuInsetSurface(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Admin Extractor / Verification Requirement:",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = NeuBluePrimary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = task.extractorHint,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = NeuTextPrimary
                                )
                            }
                        }
                    }

                    if (task.proofType == "IMAGE") {
                        Text(
                            text = "Upload Screenshot from Device OR Paste Image Link:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )

                        NeuButton(
                            onClick = {
                                imagePickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            isVibrantBlue = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("pick_proof_image_button"),
                            shape = RoundedCornerShape(12.dp),
                            cornerRadius = 12.dp
                        ) {
                            if (isEncodingProofImage) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Processing Photo...", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            } else {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = "Pick Screenshot", tint = Color.White, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (selectedImageDataUri != null) "Change Device Photo" else "Pick Photo from Gallery",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }

                        if (imagePickError != null) {
                            Text(
                                text = imagePickError!!,
                                fontSize = 11.sp,
                                color = DangerRed,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        val previewModel = remember(selectedImageDataUri, proofContentInput) {
                            ProofImageUtils.resolveProofImageModel(selectedImageDataUri ?: proofContentInput)
                        }
                        if (previewModel != null) {
                            NeuInsetSurface(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 12.dp,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Box(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                                    AsyncImage(
                                        model = previewModel,
                                        contentDescription = "Selected Proof Preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(140.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    )
                                    if (selectedImageDataUri != null) {
                                        IconButton(
                                            onClick = { selectedImageDataUri = null },
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp)
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.6f))
                                        ) {
                                            Icon(Icons.Default.Close, contentDescription = "Remove Photo", tint = Color.White, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }

                        Text(
                            text = "Or paste Google Drive / Image URL:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NeuTextSecondary
                        )

                        NeuTextField(
                            value = proofContentInput,
                            onValueChange = {
                                proofContentInput = it
                                if (it.isNotBlank()) selectedImageDataUri = null
                            },
                            placeholder = "https://..."
                        )
                    } else {
                        Text(
                            text = "Enter Proof Details (referral code, username, or required text):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NeuTextPrimary
                        )

                        NeuTextField(
                            value = proofContentInput,
                            onValueChange = { proofContentInput = it },
                            placeholder = task.extractorHint.ifBlank { "Enter proof details..." }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (effectiveProof.isNotBlank()) {
                            onSubmitTaskProof(
                                task.id,
                                task.title,
                                effectiveProof,
                                task.proofType,
                                task.rewardType,
                                task.rewardAmount,
                                task.extractorHint
                            )
                            taskForProofSubmission = null
                            proofContentInput = ""
                            selectedImageDataUri = null
                            imagePickError = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeuBluePrimary),
                    enabled = effectiveProof.isNotBlank() && !isEncodingProofImage,
                    modifier = Modifier.testTag("confirm_submit_proof_button")
                ) {
                    Text("Submit for Review", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        taskForProofSubmission = null
                        selectedImageDataUri = null
                        imagePickError = null
                    }
                ) {
                    Text("Cancel", color = NeuTextSecondary)
                }
            }
        )
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)
