package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.*
import com.example.ui.theme.MyApplicationTheme
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

// Tabs enum
enum class DgTab(val displayName: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    FEED("Feed", Icons.Default.Newspaper),
    MAPS("Maps", Icons.Default.Map),
    REPORT("AI Report", Icons.Default.AddCircle),
    CHAT("AI Support", Icons.AutoMirrored.Filled.Chat),
    PROFILE("Badges", Icons.Default.EmojiEvents),
    ADMIN("Admin", Icons.Default.AdminPanelSettings)
}

/**
 * Shared Application State ViewModel
 */
class DisasterGuardViewModel(context: Context) : ViewModel() {
    private val repo = DisasterGuardRepository(context)

    // Flows
    val reports = repo.reports
    val alerts = repo.alerts
    val notifications = repo.notifications
    val chatMessages = repo.chatMessages
    val leaderboard = repo.leaderboard
    val currentUser = repo.currentUser

    // UI States
    var activeTab by mutableStateOf(DgTab.FEED)
    var selectedReportForDetails: Report? by mutableStateOf(null)
    var isAnalyzingReport by mutableStateOf(false)
    var analysisProgress by mutableStateOf(0.0f)
    var preAnalysisTitle by mutableStateOf("")

    // Map Specific Coordinates
    var myLatitude by mutableStateOf(37.7712)
    var myLongitude by mutableStateOf(-122.4080)
    var selectedReportOnMap: Report? by mutableStateOf(null)
    var isNavigatingToReport: Report? by mutableStateOf(null)

    // Chat states
    var chatInput by mutableStateOf("")
    var isRecordingChatVoice by mutableStateOf(false)

    // Form states
    var manualReportDesc by mutableStateOf("")
    var attachedBase64: String? by mutableStateOf(null)
    var attachedVoiceUrl: String? by mutableStateOf(null)
    var isRecordingAttachment by mutableStateOf(false)

    // Admin Metrics
    var activeFilterStatus: ReportStatus? by mutableStateOf(null)

    init {
        // Trigger initial alert evaluation
        repo.submitReport("Initial scan context initializing", 37.7712, -122.4080, "Auto Baseline Grid", null, null) { _ -> }
    }

    fun submitNewReport(context: Context, desc: String, onCompleted: () -> Unit) {
        if (desc.isBlank()) {
            Toast.makeText(context, "Please write a safety concerns description.", Toast.LENGTH_SHORT).show()
            return
        }
        isAnalyzingReport = true
        analysisProgress = 0.0f
        
        // Let's animate a progressive core scanner trigger
        viewModelScopeLaunch {
            val steps = listOf("Scanning Image...", "Core AI Parsing Category...", "Spam/Duplicate Scanning...", "Triage Priority Scoring...")
            steps.forEachIndexed { index, step ->
                preAnalysisTitle = step
                delay(700)
                analysisProgress = (index + 1) * 0.25f
            }

            repo.submitReport(
                textDescription = desc,
                latitude = myLatitude + (Random.nextDouble() - 0.5) * 0.02,
                longitude = myLongitude + (Random.nextDouble() - 0.5) * 0.02,
                address = "Near SF Center Block " + Random.nextInt(100, 999),
                base64Image = attachedBase64,
                voiceNoteUrl = attachedVoiceUrl
            ) { result ->
                isAnalyzingReport = false
                manualReportDesc = ""
                attachedBase64 = null
                attachedVoiceUrl = null
                activeTab = DgTab.FEED
                onCompleted()
            }
        }
    }

    fun verifyReport(reportId: String, comment: String) {
        repo.verifyReport(reportId, comment)
    }

    fun addComment(reportId: String, comment: String) {
        repo.addComment(reportId, comment)
    }

    fun pushStatusUpdate(reportId: String, status: ReportStatus) {
        repo.updateReportStatus(reportId, status)
    }

    fun sendChatMessage() {
        val query = chatInput
        if (query.isNotBlank()) {
            chatInput = ""
            repo.sendChatMessage(query)
        }
    }

    fun simulateVoiceChatInput() {
        isRecordingChatVoice = true
        viewModelScopeLaunch {
            delay(2000) // simulated speech
            isRecordingChatVoice = false
            chatInput = "Is there an active flooding alert in Mission Block?"
            sendChatMessage()
        }
    }

    fun toggleVoiceAttachment() {
        isRecordingAttachment = !isRecordingAttachment
        if (!isRecordingAttachment) {
            attachedVoiceUrl = "voice_memo_${System.currentTimeMillis()}.mp3"
        }
    }

    private fun viewModelScopeLaunch(block: suspend () -> Unit) {
        kotlinx.coroutines.GlobalScope.launch(Dispatchers.Main) {
            block()
        }
    }
}

/**
 * Root Application Composable Entry Point
 */
@Composable
fun DisasterGuardApp() {
    val context = LocalContext.current
    val vm: DisasterGuardViewModel = viewModel { DisasterGuardViewModel(context) }
    val reports by vm.reports.collectAsState()
    val alerts by vm.alerts.collectAsState()
    val commentsNotifications by vm.notifications.collectAsState()
    val chatMessages by vm.chatMessages.collectAsState()
    val leaderboard by vm.leaderboard.collectAsState()
    val currentUser by vm.currentUser.collectAsState()

    var showCommentSheetForReport: Report? by remember { mutableStateOf(null) }
    var showVerifySheetForReport: Report? by remember { mutableStateOf(null) }

    MyApplicationTheme {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    modifier = Modifier
                        .navigationBarsPadding()
                        .testTag("app_navigation_bar"),
                    tonalElevation = 8.dp
                ) {
                    DgTab.values().forEach { tab ->
                        NavigationBarItem(
                            selected = vm.activeTab == tab,
                            onClick = { vm.activeTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.displayName) },
                            label = { Text(tab.displayName, fontSize = 11.sp) },
                            alwaysShowLabel = true
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // Main content Switcher
                AnimatedContent(
                    targetState = vm.activeTab,
                    transitionSpec = {
                        slideInHorizontally { width -> width } + fadeIn() togetherWith
                                slideOutHorizontally { width -> -width } + fadeOut()
                    },
                    modifier = Modifier.fillMaxSize()
                ) { targetTab ->
                    when (targetTab) {
                        DgTab.FEED -> FeedScreen(
                            reports = reports,
                            alerts = alerts,
                            notifications = commentsNotifications,
                            onReportClicked = { vm.selectedReportForDetails = it },
                            onUpvoteVerifyClicked = { showVerifySheetForReport = it }
                        )
                        DgTab.MAPS -> MapsScreen(
                            reports = reports,
                            alerts = alerts,
                            viewModel = vm
                        )
                        DgTab.REPORT -> ReportScreen(
                            viewModel = vm,
                            onCompleted = {
                                Toast.makeText(context, "AI Diagnostics submitted securely!", Toast.LENGTH_LONG).show()
                            }
                        )
                        DgTab.CHAT -> ChatScreen(
                            messages = chatMessages,
                            viewModel = vm
                        )
                        DgTab.PROFILE -> ProfileScreen(
                            user = currentUser,
                            leaderboard = leaderboard
                        )
                        DgTab.ADMIN -> AdminScreen(
                            reports = reports,
                            viewModel = vm
                        )
                    }
                }

                // AI Processing Overlay Dialog
                if (vm.isAnalyzingReport) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.82f))
                            .clickable(enabled = false) {},
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(32.dp)
                        ) {
                            Text(
                                text = "DisasterGuard AI Engine",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Invoking Google Gemini Agents",
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.padding(bottom = 24.dp)
                            )

                            // Circular Loader with outer rotation
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(140.dp)) {
                                CircularProgressIndicator(
                                    progress = vm.analysisProgress,
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 6.dp,
                                    modifier = Modifier.matchParentSize()
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.Psychology,
                                        contentDescription = "Thinking",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(48.dp)
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "${(vm.analysisProgress * 100).toInt()}%",
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        fontSize = 18.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(32.dp))
                            Text(
                                text = vm.preAnalysisTitle,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                fontSize = 16.sp,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Cross-referencing telemetry, checking spatial duplicates, auto-tagging authorities...",
                                fontSize = 11.sp,
                                color = Color.LightGray,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Detailed bottom sheet representation
                vm.selectedReportForDetails?.let { report ->
                    ReportDetailDialog(
                        report = report,
                        onDismiss = { vm.selectedReportForDetails = null },
                        onSendComment = { vm.addComment(report.id, it) },
                        onVerifyPressed = {
                            vm.selectedReportForDetails = null
                            showVerifySheetForReport = report
                        }
                    )
                }

                // Append Verification Sheet
                showVerifySheetForReport?.let { report ->
                    ConfirmationVerifyDialog(
                        report = report,
                        onDismiss = { showVerifySheetForReport = null },
                        onConfirm = { note ->
                            vm.verifyReport(report.id, note)
                            showVerifySheetForReport = null
                        }
                    )
                }
            }
        }
    }
}

/**
 * MODULE 1 & 5: REPORT FEED & FLOATING ALERT SCREEN
 */
@Composable
fun FeedScreen(
    reports: List<Report>,
    alerts: List<DisasterAlert>,
    notifications: List<String>,
    onReportClicked: (Report) -> Unit,
    onUpvoteVerifyClicked: (Report) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // TOP Header Inspired by Rapido & Design systems
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color(0xFF1E40AF), Color(0xFF2563EB))
                        )
                    )
                }
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "🌍 DisasterGuard AI",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = Color.White,
                            fontFamily = FontFamily.SansSerif
                        )
                        HorizontalDivider(
                            modifier = Modifier.width(60.dp).padding(vertical = 4.dp),
                            thickness = 2.dp,
                            color = Color(0xFFFBBF24)
                        )
                        Text(
                            text = "Report. Verify. Resolve. Protect.",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .padding(8.dp)
                    ) {
                        Icon(
                            Icons.Default.NotificationsActive,
                            contentDescription = "Alerts",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp)
        ) {
            // SPECIAL FLAGSHIP DISASTER ALERTS LAYER
            val activeAlerts = alerts.filter { it.isActive }
            if (activeAlerts.isNotEmpty()) {
                item {
                    Text(
                        text = "🚨 CRITICAL DISASTER THREATS",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.Red,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                items(activeAlerts) { alert ->
                    EmergencyThreatCard(alert)
                }
            }

            // Quick Community Activity Ticker
            if (notifications.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Default.Campaign,
                                contentDescription = "Announcement",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = notifications.first(),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Public Feeds section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Community Reports Feed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${reports.size} Active Concerns",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }

            // FILTER spam/valid reports
            val validReports = reports.filter { !it.isSpamOrDuplicate }.sortedByDescending { it.priorityScore }
            if (validReports.isEmpty()) {
                item {
                    EmptyFeedPlaceholder()
                }
            } else {
                items(validReports) { report ->
                    InstagramStyleReportCard(
                        report = report,
                        onClicked = { onReportClicked(report) },
                        onUpvoteClicked = { onUpvoteVerifyClicked(report) }
                    )
                }
            }
        }
    }
}

/**
 * INSTAGRAM-STYLE HIGH FIDELITY REPORT CARD WITH VERIFICATION TRIGGERS
 */
@Composable
fun InstagramStyleReportCard(
    report: Report,
    onClicked: () -> Unit,
    onUpvoteClicked: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClicked)
            .testTag("report_item_card_${report.id}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column {
            // Instagram styled poster row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (report.category) {
                                IssueCategory.POTHOLE -> Icons.Default.AddRoad
                                IssueCategory.WATER_LEAKAGE -> Icons.Default.WaterDrop
                                IssueCategory.GARBAGE_DUMP -> Icons.Default.Delete
                                IssueCategory.DAMAGED_STREETLIGHT -> Icons.Default.Lightbulb
                                IssueCategory.BROKEN_ROAD -> Icons.Default.Dangerous
                                IssueCategory.FLOODING -> Icons.Default.Flood
                                IssueCategory.FALLEN_TREE -> Icons.Default.Park
                                IssueCategory.SEWAGE_OVERFLOW -> Icons.Default.Waves
                            },
                            contentDescription = report.category.displayName,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = report.reporterName,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = report.address,
                            fontSize = 11.sp,
                            color = Color.Gray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(180.dp)
                        )
                    }
                }

                // AI Calculated PRIORITY SCORE PILL
                PriorityPill(score = report.priorityScore, severity = report.severity)
            }

            // Dynamic Image Area or Map Graphic
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Drawing aesthetic schematic of the hazard
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val width = size.width
                    val height = size.height
                    // Draw localized gridlines
                    for (i in 0..10) {
                        drawLine(
                            color = Color.White.copy(alpha = 0.3f),
                            start = Offset(0f, i * height / 10),
                            end = Offset(width, i * height / 10),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = Color.White.copy(alpha = 0.3f),
                            start = Offset(i * width / 10, 0f),
                            end = Offset(i * width / 10, height),
                            strokeWidth = 1f
                        )
                    }
                }
                
                // Visual hazard type title
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = report.category.displayName.uppercase(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "HYPERLOCAL SENSORY SNAPSHOT",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Light,
                        color = Color.DarkGray
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            Icons.Default.LocationOn,
                            contentDescription = "Pos",
                            tint = Color.Red,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Coords: ${report.latitude.toFloat()}, ${report.longitude.toFloat()}",
                            fontSize = 10.sp,
                            color = Color.Black
                        )
                    }
                }
            }

            // Description, Upvote counts & comment logs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                Text(
                    text = report.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = report.description,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                // Progress timeline of resolution tracker
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    when (report.status) {
                                        ReportStatus.REPORTED -> Color.Gray
                                        ReportStatus.VERIFIED -> Color.Blue
                                        ReportStatus.ASSIGNED -> Color.Cyan
                                        ReportStatus.IN_PROGRESS -> Color.Yellow
                                        ReportStatus.RESOLVED -> Color.Green
                                        ReportStatus.ESCALATED -> Color.Red
                                    }
                                )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Status: ${report.status.displayName}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Text(
                        text = "Agency: ${report.assignedDepartment}",
                        fontSize = 11.sp,
                        color = Color.Gray,
                        fontWeight = FontWeight.Medium
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant, thickness = 1.dp)
                Spacer(modifier = Modifier.height(8.dp))

                // Bottom Interactions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .clickable(onClick = onUpvoteClicked)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Default.Verified,
                            contentDescription = "Confirm",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Verify (${report.upvotes})",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Forum,
                            contentDescription = "Chatter",
                            tint = Color.Gray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${report.comments.size} comments",
                            fontSize = 12.sp,
                            color = Color.Gray
                        )
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "View detail",
                            tint = Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * INTERACTIVE GOOGLE MAPS DIRECT DRAWING CANVAS PLOT
 */
@Composable
fun MapsScreen(
    reports: List<Report>,
    alerts: List<DisasterAlert>,
    viewModel: DisasterGuardViewModel
) {
    var queryText by remember { mutableStateOf("") }
    var selectedHotspotMapFilter by remember { mutableStateOf("All Hazards") }

    Column(modifier = Modifier.fillMaxSize()) {
        // Map search header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = queryText,
                onValueChange = { queryText = it },
                placeholder = { Text("Search location or hazard coordinate...", fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp)),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )
        }

        // Active Hazards Dropdown Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf("All Hazards", "Flooding Heatmap", "Pothole Density", "High-Risk Zones")
            filters.forEach { item ->
                val active = selectedHotspotMapFilter == item
                FilterChip(
                    selected = active,
                    onClick = { selectedHotspotMapFilter = item },
                    label = { Text(item, fontSize = 11.sp) }
                )
            }
        }

        // CANVAS MAP CONTAINER
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(2.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .background(Color(0xFFE8ECEF))
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(reports) {
                        detectTapGestures { offset ->
                            // Convert touch coordinate to simulated reports click
                            val mapWidth = size.width.toFloat()
                            val mapHeight = size.height.toFloat()

                            // Check bounding box projection
                            val relativeX = offset.x / mapWidth
                            val relativeY = offset.y / mapHeight

                            // Match report lat/lng bounds
                            val match = reports.firstOrNull { r ->
                                val xInCanvas = ((r.longitude - (-122.43)) / 0.04) * mapWidth
                                val yInCanvas = ((37.79 - r.latitude) / 0.035) * mapHeight
                                Math.abs(xInCanvas - offset.x) < 40f && Math.abs(yInCanvas - offset.y) < 40f
                            }
                            if (match != null) {
                                viewModel.selectedReportOnMap = match
                            }
                        }
                    }
            ) {
                val mapWidth = size.width
                val mapHeight = size.height

                // 1. Draw Simulated Downtown Street Grids
                val horizontalGrids = listOf(0.15f, 0.35f, 0.55f, 0.75f, 0.90f)
                val verticalGrids = listOf(0.10f, 0.30f, 0.50f, 0.70f, 0.85f)

                // Streets Drawing
                horizontalGrids.forEach { h ->
                    drawLine(
                        color = Color.White,
                        start = Offset(0f, h * mapHeight),
                        end = Offset(mapWidth, h * mapHeight),
                        strokeWidth = 14f
                    )
                }
                verticalGrids.forEach { v ->
                    drawLine(
                        color = Color.White,
                        start = Offset(v * mapWidth, 0f),
                        end = Offset(v * mapWidth, mapHeight),
                        strokeWidth = 14f
                    )
                }

                // 2. Heatmaps Underlay Visualization
                if (selectedHotspotMapFilter == "All Hazards" || selectedHotspotMapFilter == "Flooding Heatmap") {
                    // Draw red circles matching flooding risks
                    drawCircle(
                        color = Color(0x66EF4444), // Semi-transparent alert red
                        radius = 180f,
                        center = Offset(0.3f * mapWidth, 0.55f * mapHeight)
                    )
                    drawCircle(
                        color = Color(0x33EF4444),
                        radius = 280f,
                        center = Offset(0.3f * mapWidth, 0.55f * mapHeight)
                    )
                }

                if (selectedHotspotMapFilter == "All Hazards" || selectedHotspotMapFilter == "High-Risk Zones") {
                    // Structural warning heatmap (Guerrero corridor)
                    drawCircle(
                        color = Color(0x44F59E0B), // Amber structural risk
                        radius = 120f,
                        center = Offset(0.7f * mapWidth, 0.35f * mapHeight)
                    )
                }

                // 3. Draw Active Emergency disaster alerts radius bounds
                alerts.forEach { alert ->
                    if (alert.isActive) {
                        val px = ((alert.longitude - (-122.43)) / 0.04) * mapWidth
                        val py = ((37.79 - alert.latitude) / 0.035) * mapHeight

                        drawCircle(
                            color = Color(0xFFEF4444),
                            radius = 12f,
                            center = Offset(px.toFloat(), py.toFloat())
                        )
                        drawCircle(
                            color = Color(0x44EF4444),
                            radius = 140.0f,
                            center = Offset(px.toFloat(), py.toFloat()),
                            style = Stroke(width = 4f)
                        )
                    }
                }

                // 4. Draw Citizen Pin dot location
                val myX = ((viewModel.myLongitude - (-122.43)) / 0.04) * mapWidth
                val myY = ((37.79 - viewModel.myLatitude) / 0.035) * mapHeight
                drawCircle(
                    color = Color.Blue,
                    radius = 14f,
                    center = Offset(myX.toFloat(), myY.toFloat())
                )
                drawCircle(
                    color = Color.Blue.copy(alpha = 0.3f),
                    radius = 35f,
                    center = Offset(myX.toFloat(), myY.toFloat())
                )

                // 5. Drawing Path route mapping lines if navigation is active
                viewModel.isNavigatingToReport?.let { target ->
                    val tarX = ((target.longitude - (-122.43)) / 0.04) * mapWidth
                    val tarY = ((37.79 - target.latitude) / 0.035) * mapHeight

                    // Drawn navigation pathway connecting dot to target along grid lines
                    val pathColor = Color(0xFF10B981)
                    drawLine(
                        color = pathColor,
                        start = Offset(myX.toFloat(), myY.toFloat()),
                        end = Offset(myX.toFloat(), tarY.toFloat()),
                        strokeWidth = 8f
                    )
                    drawLine(
                        color = pathColor,
                        start = Offset(myX.toFloat(), tarY.toFloat()),
                        end = Offset(tarX.toFloat(), tarY.toFloat()),
                        strokeWidth = 8f
                    )
                }

                // 6. Draw Issue Pin Icons
                reports.filter { !it.isSpamOrDuplicate }.forEach { r ->
                    // Transform coords linearly onto Canvas coordinates SF boundary bounds
                    val px = ((r.longitude - (-122.43)) / 0.04) * mapWidth
                    val py = ((37.79 - r.latitude) / 0.035) * mapHeight

                    // Colored Marker
                    val markerColor = when (r.severity) {
                        SeverityLevel.LOW -> Color(0xFF10B981)
                        SeverityLevel.MEDIUM -> Color(0xFFFBBF24)
                        SeverityLevel.HIGH -> Color(0xFFF57C00)
                        SeverityLevel.CRITICAL -> Color(0xFFD32F2F)
                    }

                    drawCircle(
                        color = markerColor,
                        radius = 10f,
                        center = Offset(px.toFloat(), py.toFloat())
                    )
                    drawCircle(
                        color = Color.White,
                        radius = 4f,
                        center = Offset(px.toFloat(), py.toFloat())
                    )
                }
            }

            // High-risk floating warning indicator
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xE61E293B)),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.Red))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Live Simulation Node Active", color = Color.White, fontSize = 10.sp)
                }
            }
        }

        // Selected Pin Card Overlay details
        AnimatedVisibility(
            visible = viewModel.selectedReportOnMap != null,
            enter = slideInVertically(initialOffsetY = { it }),
            exit = slideOutVertically(targetOffsetY = { it })
        ) {
            viewModel.selectedReportOnMap?.let { r ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(r.title, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(r.address, fontSize = 11.sp, color = Color.Gray)
                            }
                            IconButton(onClick = { viewModel.selectedReportOnMap = null }) {
                                Icon(Icons.Default.Close, contentDescription = "Close", modifier = Modifier.size(18.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Severity: ${r.severity.name}",
                                color = Color(android.graphics.Color.parseColor(r.severity.colorHex)),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { viewModel.selectedReportForDetails = r },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text("Diagnose", fontSize = 11.sp)
                                }

                                Button(
                                    onClick = {
                                        if (viewModel.isNavigatingToReport?.id == r.id) {
                                            viewModel.isNavigatingToReport = null
                                        } else {
                                            viewModel.isNavigatingToReport = r
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (viewModel.isNavigatingToReport?.id == r.id) "Stop Navigation" else "Navigate",
                                        fontSize = 11.sp,
                                        color = Color.White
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

/**
 * MODULE 1 & 2: REPORT CREATION WITH PROGRESS SCANNERS
 */
@Composable
fun ReportScreen(
    viewModel: DisasterGuardViewModel,
    onCompleted: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "AI Smart Report Dispatch",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black
        )
        Text(
            text = "Generate validated citizen reports with automated authority allocation using Gemini Vision & Triage agents.",
            fontSize = 11.sp,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 16.dp)
        )

        // Image attaching placeholder card
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .clickable {
                    // Simulate uploading a photographic hazard snapshot
                    viewModel.attachedBase64 = "photomock_base64_payload"
                    Toast
                        .makeText(context, "Hazard snapshot camera preview attached", Toast.LENGTH_SHORT)
                        .show()
                },
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (viewModel.attachedBase64 != null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = "Success",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(32.dp)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Photo Attached (MOCK_CAMERA_SUCCESS)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Tap to capture another snapshot", fontSize = 10.sp, color = Color.Gray)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.AddAPhoto,
                            contentDescription = "Attach picture",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text("Capture / Upload Spatial Photo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text("Required for Gemini Auto Category identification.", fontSize = 10.sp, color = Color.Gray)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Manual text descriptive inputs
        Text("Manual Hazard Description", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(modifier = Modifier.height(4.dp))
        TextField(
            value = viewModel.manualReportDesc,
            onValueChange = { viewModel.manualReportDesc = it },
            placeholder = { Text("Describe water leak, potholes depth, active flooding level, electrical damage warnings...", fontSize = 12.sp) },
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .testTag("report_issue_input_text")
                .clip(RoundedCornerShape(12.dp)),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent
            )
        )

        Spacer(modifier = Modifier.height(16.dp))

        // VOICE MEDIA INPUT WORKFLOW
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Record Audio Memo Context", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(
                    text = if (viewModel.attachedVoiceUrl != null) "Speech attached successfully" else "No audio memo added",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }

            IconButton(
                onClick = { viewModel.toggleVoiceAttachment() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (viewModel.isRecordingAttachment) Color.Red else MaterialTheme.colorScheme.primary
                    )
            ) {
                Icon(
                    imageVector = if (viewModel.isRecordingAttachment) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = "Voice input",
                    tint = Color.White
                )
            }
        }

        if (viewModel.isRecordingAttachment) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Red.copy(alpha = 0.08f))
            ) {
                Text(
                    text = "🔴 Recording spatial noise telemetry... Speak details now.",
                    fontSize = 11.sp,
                    color = Color.Red,
                    modifier = Modifier
                        .padding(10.dp)
                        .align(Alignment.Center)
                )
            }
        }

        Spacer(modifier = Modifier.weight(1f))
        Spacer(modifier = Modifier.height(24.dp))

        // Main action trigger
        Button(
            onClick = {
                viewModel.submitNewReport(context, viewModel.manualReportDesc) {
                    onCompleted()
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("submit_report_button"),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.AutoAwesome, contentDescription = "AI Scan")
            Spacer(modifier = Modifier.width(8.dp))
            Text("Generate with DisasterGuard AI", fontWeight = FontWeight.Bold)
        }
    }
}

/**
 * MODULE 9: INTERACTIVE VOICE-ENABLED chatbot CHAT
 */
@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    viewModel: DisasterGuardViewModel
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primary)
                .padding(16.dp)
        ) {
            Column {
                Text(
                    text = "🤖 Citizen Assistant Bot",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Ask for active emergency risks, safety training guides, or check report queues.",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }

        // Chat conversation timeline scroll
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(bottom = 12.dp)
        ) {
            items(messages) { msg ->
                ChatBubble(msg = msg)
            }
        }

        if (viewModel.isRecordingChatVoice) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Red.copy(alpha = 0.12f))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(Color.Red))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI captures voice input. Speak statement clearly...", fontSize = 11.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Input Actions Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { viewModel.simulateVoiceChatInput() },
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
            ) {
                Icon(Icons.Default.Mic, contentDescription = "Voice memo query", tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }

            Spacer(modifier = Modifier.width(10.dp))

            TextField(
                value = viewModel.chatInput,
                onValueChange = { viewModel.chatInput = it },
                placeholder = { Text("Query AI on community alerts...", fontSize = 13.sp) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_input_text_field"),
                colors = TextFieldDefaults.colors(
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                singleLine = true
            )

            Spacer(modifier = Modifier.width(10.dp))

            IconButton(onClick = { viewModel.sendChatMessage() }) {
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * MODULE 8: GAMIFICATION, POINTS & PROFILE RANKS
 */
@Composable
fun ProfileScreen(
    user: UserProfile,
    leaderboard: List<LeaderboardEntry>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // High fidelity rank banner
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = user.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(user.email, fontSize = 12.sp, color = Color.DarkGray)
                    }

                    Text(
                        text = user.badgeIcon,
                        fontSize = 36.sp
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("CITIZEN EXPERIENCE", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        Text("${user.points} XP Points", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }

                    Column {
                        Text("GUARDIAN RANK", fontSize = 10.sp, color = Color.Gray, fontWeight = FontWeight.Bold)
                        Text(user.badge, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Submissions metrics dashboard
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Reports Raised", fontSize = 10.sp, color = Color.Gray)
                    Text("${user.reportsSubmitted}", fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
            }

            Card(
                modifier = Modifier.weight(1f),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Verifications Made", fontSize = 10.sp, color = Color.Gray)
                    Text("${user.reportsVerified}", fontSize = 20.sp, fontWeight = FontWeight.Black)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // LEADERBOARD MODULE
        Text(
            text = "Weekly Citizen Shield Leaderboard",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Leaderboard ranks citizens resolving safety vulnerabilities.",
            fontSize = 11.sp,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                leaderboard.forEach { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (entry.isCurrentUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                else Color.Transparent
                            )
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "#${entry.rank}",
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.width(36.dp),
                                fontSize = 13.sp,
                                color = if (entry.rank == 1) Color.Red else Color.Black
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = entry.name,
                                fontWeight = if (entry.isCurrentUser) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 13.sp
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(entry.badge, fontSize = 11.sp, color = Color.Gray)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "${entry.points} XP",
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    HorizontalDivider(color = Color.LightGray.copy(alpha = 0.3f))
                }
            }
        }
    }
}

/**
 * MODULE 10: ADMIN MONITOR CONTROL CENTER
 */
@Composable
fun AdminScreen(
    reports: List<Report>,
    viewModel: DisasterGuardViewModel
) {
    val context = LocalContext.current
    var selectedTabFilter by remember { mutableStateOf("Triage Queue") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "🚨 Municipal Control Deck",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Secure Emergency Services Supervisor authorization interface",
                    fontSize = 11.sp,
                    color = Color.Gray
                )
            }
        }

        // Segmented Analytics Selector
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("Triage Queue", "Resource Statistics").forEach { tab ->
                val active = selectedTabFilter == tab
                Button(
                    onClick = { selectedTabFilter = tab },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                        contentColor = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Text(tab, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (selectedTabFilter == "Triage Queue") {
            // Queue lists
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(reports) { r ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = r.title,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.width(200.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(Color(android.graphics.Color.parseColor(r.severity.colorHex)))
                                        .padding(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text(r.severity.name, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Black)
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))
                            Text("Assigned to: ${r.assignedDepartment} | Estimated: ${r.estimatedResolutionTime}", fontSize = 11.sp, color = Color.Gray)
                            Text("Address: ${r.address}", fontSize = 11.sp, color = Color.Black)
                            if (r.isSpamOrDuplicate) {
                                Text("⛔ BLOCKED STATE: ${r.spamReason}", fontSize = 11.sp, color = Color.Red, fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Status: ${r.status.name}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Button(
                                        onClick = { viewModel.pushStatusUpdate(r.id, ReportStatus.IN_PROGRESS) },
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text("Work On", fontSize = 10.sp)
                                    }

                                    Button(
                                        onClick = { viewModel.pushStatusUpdate(r.id, ReportStatus.RESOLVED) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                        shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text("Resolve", fontSize = 10.sp, color = Color.White)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Resource Stats breakdown analytics
            Column(modifier = Modifier.padding(8.dp)) {
                Text("Municipal Operations Allocation Matrix", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(modifier = Modifier.height(12.dp))

                // Custom charts using compose Canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val metrics = listOf(40f, 75f, 20f, 90f, 60f)
                        val labels = listOf("Road", "Water", "Clean", "Elect", "Emergency")
                        val barWidth = size.width / metrics.size
                        val barSpacing = 40f

                        metrics.forEachIndexed { i, scale ->
                            drawRect(
                                color = Color(0xFF1E40AF),
                                size = Size(barWidth - barSpacing, scale / 100f * size.height),
                                topLeft = Offset(i * barWidth + barSpacing / 2, size.height - (scale / 100f * size.height))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text("Total Municipal Reports Registered: ${reports.size}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text("- Critical Incidents Escalated: ${reports.count { it.status == ReportStatus.ESCALATED }}", fontSize = 11.sp, color = Color.Red)
                Text("- Resolved successfully local: ${reports.count { it.status == ReportStatus.RESOLVED }}", fontSize = 11.sp, color = Color.Green)
            }
        }
    }
}

// Sub-composables & dialog widgets

@Composable
fun EmergencyThreatCard(alert: DisasterAlert) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFEF2F2)),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, Color(0xFFFCA5A5))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = "Alert Triggered",
                    tint = Color.Red,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = alert.title,
                    fontWeight = FontWeight.Black,
                    fontSize = 14.sp,
                    color = Color(0xFF991B1B)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))
            Text(alert.description, fontSize = 12.sp, color = Color(0xFF7F1D1D))

            Spacer(modifier = Modifier.height(8.dp))
            Text("Risk Assessment Zone:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
            Text(alert.riskAssessment, fontSize = 11.sp, color = Color.Black)

            Spacer(modifier = Modifier.height(8.dp))
            Text("Emergency Guidelines:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
            alert.emergencyRecommendations.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("• ", fontSize = 12.sp, color = Color.Red)
                    Text(r, fontSize = 11.sp, color = Color.Black)
                }
            }
        }
    }
}

@Composable
fun PriorityPill(score: Double, severity: SeverityLevel) {
    val barColor = when {
        score >= 80 -> Color(0xFFEF4444) // Critical Red
        score >= 55 -> Color(0xFFF57C00) // Orange
        else -> Color(0xFF10B981) // Emerald Green
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(barColor.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(barColor))
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Priority: ${score.toInt()}/100",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = barColor
        )
    }
}

@Composable
fun ChatBubble(msg: ChatMessage) {
    val container = if (msg.isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
    val align = if (msg.isUser) Alignment.End else Alignment.Start
    val onColor = if (msg.isUser) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = align) {
        Box(
            modifier = Modifier
                .clip(
                    RoundedCornerShape(
                        topStart = 12.dp,
                        topEnd = 12.dp,
                        bottomStart = if (msg.isUser) 12.dp else 0.dp,
                        bottomEnd = if (msg.isUser) 0.dp else 12.dp
                    )
                )
                .background(container)
                .padding(10.dp)
        ) {
            Text(msg.text, fontSize = 13.sp, color = onColor)
        }
        val timestamp = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(msg.timestamp))
        Text(timestamp, fontSize = 9.sp, color = Color.Gray, modifier = Modifier.padding(top = 2.dp, start = 4.dp, end = 4.dp))
    }
}

@Composable
fun ReportDetailDialog(
    report: Report,
    onDismiss: () -> Unit,
    onSendComment: (String) -> Unit,
    onVerifyPressed: () -> Unit
) {
    var chatCommentValue by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = onVerifyPressed) {
                Text("Approve Verification")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        title = { Text(report.title, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("CATEGORY: ${report.category.displayName}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text("COORDINATES: Lat ${report.latitude.toFloat()}, Lng ${report.longitude.toFloat()}", fontSize = 12.sp)
                Text("ASSIGNED GOVERNMENT AGENCY: ${report.assignedDepartment}", fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Text("ESTIMATED REPAIR TIMEOUT: ${report.estimatedResolutionTime}", fontSize = 12.sp)
                
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(10.dp))

                Text("Description:", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(report.description, fontSize = 12.sp)

                Spacer(modifier = Modifier.height(16.dp))
                Text("Public Verification Checklist (${report.verifications.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                if (report.verifications.isEmpty()) {
                    Text("No confirmation telemetry filed yet. Be the first to verify and earn XP!", fontSize = 11.sp, color = Color.Gray)
                } else {
                    report.verifications.forEach { v ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                        ) {
                            Text(
                                text = "${v.userName}: '${v.comment}'",
                                fontSize = 11.sp,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                Text("Citizen Discussions (${report.comments.size})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                report.comments.forEach { c ->
                    Text("${c.userName}: ${c.commentText}", fontSize = 11.sp, color = Color.DarkGray)
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    TextField(
                        value = chatCommentValue,
                        onValueChange = { chatCommentValue = it },
                        placeholder = { Text("Add detail comment...", fontSize = 11.sp) },
                        modifier = Modifier.weight(1f),
                        singleLine = true
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    IconButton(onClick = {
                        if (chatCommentValue.isNotBlank()) {
                            onSendComment(chatCommentValue)
                            chatCommentValue = ""
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    )
}

@Composable
fun ConfirmationVerifyDialog(
    report: Report,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var verifyNote by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = { onConfirm(verifyNote) }) {
                Text("Verify Hazard")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        title = { Text("Confirm Hazard Presence", fontWeight = FontWeight.Bold, fontSize = 15.sp) },
        text = {
            Column {
                Text("Flagging confirmation for '${report.title}'.", fontSize = 12.sp)
                Text("Verification telemetry increases issue credibility score and speeds municipal dispatcher assignments. You will earn 15 Experience Points (XP).", fontSize = 11.sp, color = Color.Gray)
                Spacer(modifier = Modifier.height(12.dp))
                TextField(
                    value = verifyNote,
                    onValueChange = { verifyNote = it },
                    placeholder = { Text("Add supporting inspection details (e.g. depth of pothole, flowing rate)...", fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}

@Composable
fun EmptyFeedPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.CloudQueue, contentDescription = "Empty", tint = Color.LightGray, modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(8.dp))
        Text("Our neighborhood is safe! No unverified disaster issues currently active.", textAlign = TextAlign.Center, fontSize = 12.sp, color = Color.Gray)
    }
}

@Composable
fun EmptyPlaceholder() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text("Formulation ongoing", fontSize = 12.sp)
    }
}
