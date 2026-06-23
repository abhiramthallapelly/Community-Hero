package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class DisasterGuardRepository(private val context: Context) {
    private val TAG = "DGRepository"
    private val coroutineScope = CoroutineScope(Dispatchers.Default)

    // Current logged-in user profile
    private val _currentUser = MutableStateFlow(UserProfile())
    val currentUser: StateFlow<UserProfile> = _currentUser.asStateFlow()

    // Database Collections
    private val _reports = MutableStateFlow<List<Report>>(emptyList())
    val reports: StateFlow<List<Report>> = _reports.asStateFlow()

    private val _alerts = MutableStateFlow<List<DisasterAlert>>(emptyList())
    val alerts: StateFlow<List<DisasterAlert>> = _alerts.asStateFlow()

    private val _notifications = MutableStateFlow<List<String>>(emptyList())
    val notifications: StateFlow<List<String>> = _notifications.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _leaderboard = MutableStateFlow<List<LeaderboardEntry>>(emptyList())
    val leaderboard: StateFlow<List<LeaderboardEntry>> = _leaderboard.asStateFlow()

    init {
        loadData()
        if (_reports.value.isEmpty()) {
            loadPrepopulatedDatasets()
        }
        if (_leaderboard.value.isEmpty()) {
            loadMockLeaderboard()
        }
    }

    private fun loadPrepopulatedDatasets() {
        val sampleList = listOf(
            Report(
                id = "sample_pothole_1",
                title = "Critical Pothole - Main Bus Lane",
                description = "Deep crater in center-left lane causing heavy transit buses and motorcycles to swerve dangerously into oncoming lanes.",
                category = IssueCategory.POTHOLE,
                severity = SeverityLevel.HIGH,
                status = ReportStatus.ASSIGNED,
                latitude = 37.7749,
                longitude = -122.4194,
                address = "852 Main Blvd, Civic Center SF",
                reporterName = "Marcus Aurelius",
                upvotes = 12,
                publicImpactScore = 8,
                assignedDepartment = "Municipal Road Authority",
                estimatedResolutionTime = "48 hours",
                priorityScore = 78.5,
                timestamp = System.currentTimeMillis() - 86400000 * 2 // 2 days ago
            ),
            Report(
                id = "sample_leak_1",
                title = "Substantial Water Main Leak",
                description = "Clean drinking water bubbling up aggressively through asphalt cracks, eroding pavement edges. Loss of local pressure.",
                category = IssueCategory.WATER_LEAKAGE,
                severity = SeverityLevel.MEDIUM,
                status = ReportStatus.IN_PROGRESS,
                latitude = 37.7699,
                longitude = -122.4140,
                address = "405 Valencia St, Mission District",
                reporterName = "Dana Scully",
                upvotes = 3,
                publicImpactScore = 5,
                assignedDepartment = "Water Resource Board",
                estimatedResolutionTime = "12 hours",
                priorityScore = 52.0,
                timestamp = System.currentTimeMillis() - 3600000 * 6 // 6 hrs ago
            ),
            Report(
                id = "sample_dump_1",
                title = "Illegal Mattress & Bulk Electronic Dump",
                description = "Multiple mattresses, cathode-ray televisions, and chemical solvents dumped overnight against the railway chain link boundary.",
                category = IssueCategory.GARBAGE_DUMP,
                severity = SeverityLevel.LOW,
                status = ReportStatus.REPORTED,
                latitude = 37.7812,
                longitude = -122.4110,
                address = "1098 Folsom St, SOMA Area",
                reporterName = "Sherlock Holmes",
                upvotes = 2,
                publicImpactScore = 3,
                assignedDepartment = "Department of Sanitation",
                estimatedResolutionTime = "3 days",
                priorityScore = 24.0,
                timestamp = System.currentTimeMillis() - 3600000 * 2 // 2 hrs ago
            ),
            Report(
                id = "sample_flood_1",
                title = "Severe Drainage Clog & Flooding",
                description = "Underpass storm catch drains fully clogged by cardboard layers and organic drift. Water pooled 1.5 feet deep, stalling small vehicles.",
                category = IssueCategory.FLOODING,
                severity = SeverityLevel.CRITICAL,
                status = ReportStatus.ESCALATED,
                latitude = 37.7712,
                longitude = -122.3995,
                address = "612 Mission Bay Parkway",
                reporterName = "Abhiram Thallapelli",
                upvotes = 18,
                publicImpactScore = 10,
                assignedDepartment = "Disaster & Flooding Response Team",
                estimatedResolutionTime = "6 hours",
                priorityScore = 95.0,
                timestamp = System.currentTimeMillis() - 3600000 * 18 // 18 hrs ago
            ),
            Report(
                id = "sample_light_1",
                title = "Flickering/Blown Streetlights Corridor",
                description = "Entire line of three consecutive tall streetlights fully unlit, casting the high-pedestrian intersection in deep darkness.",
                category = IssueCategory.DAMAGED_STREETLIGHT,
                severity = SeverityLevel.MEDIUM,
                status = ReportStatus.VERIFIED,
                latitude = 37.7635,
                longitude = -122.4245,
                address = "220 Guerrero St, Castro Ward",
                reporterName = "Ada Lovelace",
                upvotes = 7,
                publicImpactScore = 4,
                assignedDepartment = "Electrical Grid Authority",
                estimatedResolutionTime = "24 hours",
                priorityScore = 58.0,
                timestamp = System.currentTimeMillis() - 86400000 // 1 day ago
            )
        )
        _reports.value = sampleList
        _notifications.value = listOf(
            "Local warning: Mission Bay sewer backlog team has been assigned.",
            "Water pipe patch-up scheduled for 405 Valencia St today.",
            "Marcus Aurelius thanked you for verifying his issue report!"
        )
        _chatMessages.value = listOf(
            ChatMessage("welcome_bot", "Hi Abhiram, I am DisasterGuard's AI Community Assistant! Tap the mic button to query local safety updates or generate reports via voice.", false)
        )
        _alerts.value = listOf(
            DisasterAlert(
                id = "disaster_alert_pre_1",
                title = "Preemptive Flash Flood Concern: Mission Bay Parkway Area",
                description = "High density drainage clogging and rain inflows triggered an active localized street flood warning.",
                category = "Flood",
                severity = SeverityLevel.HIGH,
                latitude = 37.7712,
                longitude = -122.3995,
                radiusMeters = 500.0,
                predictedSpreadArea = "Mission Bay Basin & Terminal block",
                riskAssessment = "Minor damage expected in underground cellars; high possibility of stalled cars.",
                authorityEscalationReport = "SYS_AUTOGENT: Level 3 Hydrology warning initiated.",
                emergencyRecommendations = listOf(
                    "Avoid coastal parkway underpass lanes.",
                    "Ensure stormwater channels are clear of debris."
                )
            )
        )
        saveData()
    }

    private fun loadMockLeaderboard() {
        _leaderboard.value = listOf(
            LeaderboardEntry("u1", "Sarah Connor", 580, "🥈 Disaster Guardian", 1),
            LeaderboardEntry("u2", "Alan Turing", 420, "🥇 Community Hero", 2),
            LeaderboardEntry("user_default", "Abhiram Thallapelli", 240, "🥈 City Protector", 3, isCurrentUser = true),
            LeaderboardEntry("u3", "John Watson", 120, "🥉 Community Helper", 4),
            LeaderboardEntry("u4", "Elon Lane", 90, "🥉 Community Helper", 5)
        )
    }

    /**
     * Submits a fresh issue report and kicks off AI agents.
     */
    fun submitReport(
        textDescription: String,
        latitude: Double,
        longitude: Double,
        address: String,
        base64Image: String? = null,
        voiceNoteUrl: String? = null,
        onComplete: (Report) -> Unit
    ) {
        coroutineScope.launch {
            // 1. Run Core AI Generation Agent & Vision Agent
            val aiResponse = GeminiService.analyzeAndGenerateReport(textDescription, base64Image)

            // 2. Draft initial Report
            val baseReport = Report(
                title = aiResponse.title,
                description = aiResponse.description,
                category = aiResponse.category,
                severity = aiResponse.severity,
                latitude = latitude,
                longitude = longitude,
                address = address,
                reporterName = _currentUser.value.name,
                imageUrl = base64Image,
                voiceNoteUrl = voiceNoteUrl,
                publicImpactScore = aiResponse.publicImpactScore,
                assignedDepartment = aiResponse.assignedDepartment,
                estimatedResolutionTime = aiResponse.estimatedResolutionTime
            )

            // 3. Verify Integrity (Is duplicate or spam?)
            val integrity = GeminiService.verifyReportIntegrity(baseReport, _reports.value)
            
            val finalReport = if (integrity.isSpamOrDuplicate) {
                baseReport.copy(
                    isSpamOrDuplicate = true,
                    spamReason = integrity.reason,
                    status = ReportStatus.ESCALATED
                )
            } else {
                // 4. Calculate Priority Score
                val score = GeminiService.calculatePriorityScore(baseReport.severity, baseReport.publicImpactScore, 0)
                baseReport.copy(priorityScore = score)
            }

            // 5. Save to database
            val updated = _reports.value + finalReport
            _reports.value = updated

            // Award points for submission
            if (!finalReport.isSpamOrDuplicate) {
                awardPoints(30)
                addNotification("You earned 30 points for reporting: ${finalReport.category.displayName}!")
            }

            // 6. Monitor and trigger Special Disaster Alerts!
            evaluateDisasterPotential()

            saveData()
            onComplete(finalReport)
        }
    }

    /**
     * Confirms/Verifies a report (increases validation credibility)
     */
    fun verifyReport(reportId: String, commentValue: String, verifiedImage: String? = null) {
        coroutineScope.launch {
            _reports.value = _reports.value.map { r ->
                if (r.id == reportId) {
                    val existVer = r.verifications
                    val newVer = Verification(
                        userId = _currentUser.value.id,
                        userName = _currentUser.value.name,
                        imageUrl = verifiedImage,
                        comment = commentValue
                    )
                    val updatedVerList = existVer + newVer
                    val newVotes = updatedVerList.size
                    
                    // Recalculate priority
                    val newPriority = GeminiService.calculatePriorityScore(r.severity, r.publicImpactScore, newVotes)

                    r.copy(
                        verifications = updatedVerList,
                        upvotes = newVotes,
                        priorityScore = newPriority,
                        status = if (r.status == ReportStatus.REPORTED) ReportStatus.VERIFIED else r.status
                    )
                } else r
            }

            awardPoints(15)
            addNotification("You earned 15 points for verifying a community safety report!")
            evaluateDisasterPotential()
            saveData()
        }
    }

    /**
     * Adds general discussion comment
     */
    fun addComment(reportId: String, text: String) {
        coroutineScope.launch {
            _reports.value = _reports.value.map { r ->
                if (r.id == reportId) {
                    val comments = r.comments + Comment(userName = _currentUser.value.name, commentText = text)
                    r.copy(comments = comments)
                } else r
            }
            awardPoints(5)
            saveData()
        }
    }

    /**
     * Updates the status of a report (For Admin Controls)
     */
    fun updateReportStatus(reportId: String, newStatus: ReportStatus) {
        _reports.value = _reports.value.map { r ->
            if (r.id == reportId) {
                addNotification("Report #${r.id.take(4)} status updated to ${newStatus.displayName}.")
                r.copy(status = newStatus)
            } else r
        }
        saveData()
    }

    /**
     * FLAGSHIP FEATURE: Evaluate recent listings and trigger warnings dynamically.
     */
    private suspend fun evaluateDisasterPotential() {
        val recentList = _reports.value.filter { !it.isSpamOrDuplicate && it.status != ReportStatus.RESOLVED }
        val result = GeminiService.detectDisasterPatterns(recentList)

        if (result.triggered) {
            // Avoid creating duplicate disaster alerts if one already exists with the same title nearby
            val alreadyAlerted = _alerts.value.any { it.title == result.title && it.isActive }
            if (!alreadyAlerted) {
                val centerLat = recentList.filter { it.category == IssueCategory.FLOODING || it.category == IssueCategory.WATER_LEAKAGE }.map { it.latitude }.average().takeIf { !it.isNaN() } ?: 37.7712
                val centerLng = recentList.filter { it.category == IssueCategory.FLOODING || it.category == IssueCategory.WATER_LEAKAGE }.map { it.longitude }.average().takeIf { !it.isNaN() } ?: -122.3995

                val newDisaster = DisasterAlert(
                    title = result.title,
                    description = result.description,
                    category = result.affectCategory,
                    severity = SeverityLevel.HIGH,
                    latitude = centerLat,
                    longitude = centerLng,
                    riskAssessment = result.riskAssessment,
                    authorityEscalationReport = result.authorityEscalationReport,
                    emergencyRecommendations = result.emergencyRecommendations
                )

                _alerts.value = _alerts.value + newDisaster
                addNotification("🚨 CRITICAL SENSOR ALERT: ${result.title}!")
            }
        }
    }

    /**
     * Submits chatbot messaging
     */
    fun sendChatMessage(text: String) {
        val userMsg = ChatMessage(text = text, isUser = true)
        val history = _chatMessages.value + userMsg
        _chatMessages.value = history

        coroutineScope.launch {
            val response = GeminiService.chatAssistant(text, history, _reports.value)
            _chatMessages.value = _chatMessages.value + ChatMessage(text = response, isUser = false)
            saveData()
        }
    }

    /**
     * Dynamic gamified point rewards
     */
    private fun awardPoints(amount: Int) {
        val currentProfile = _currentUser.value
        val nextPoints = currentProfile.points + amount
        
        // Compute new ranks
        val badgeDetails = when {
            nextPoints >= 500 -> Pair("🏆 Disaster Guardian", "🏆")
            nextPoints >= 350 -> Pair("🥇 Community Hero", "🥇")
            nextPoints >= 200 -> Pair("🥈 City Protector", "🥈")
            else -> Pair("🥉 Community Helper", "🥉")
        }

        _currentUser.value = currentProfile.copy(
            points = nextPoints,
            badge = badgeDetails.first,
            badgeIcon = badgeDetails.second,
            reportsSubmitted = if (amount == 30) currentProfile.reportsSubmitted + 1 else currentProfile.reportsSubmitted,
            reportsVerified = if (amount == 15) currentProfile.reportsVerified + 1 else currentProfile.reportsVerified
        )

        // Sync Leaderboard entry
        _leaderboard.value = _leaderboard.value.map {
            if (it.id == "user_default") {
                it.copy(points = nextPoints, badge = badgeDetails.first)
            } else it
        }.sortedByDescending { it.points }.mapIndexed { index, entry ->
            entry.copy(rank = index + 1)
        }
    }

    private fun addNotification(msg: String) {
        _notifications.value = listOf(msg) + _notifications.value.take(20)
    }

    // ==========================================
    // PERSISTENCE ENGINE (JSON EXPORT/IMPORT)
    // ==========================================
    @Suppress("RECEIVER_NULLABILITY_MISMATCH_BASED_ON_JAVA_ANNOTATIONS")
    private fun saveData() {
        try {
            val root = JSONObject()
            
            // Save User
            val u = _currentUser.value
            val userJson = JSONObject()
            userJson.put("points", u.points)
            userJson.put("badge", u.badge)
            userJson.put("badgeIcon", u.badgeIcon)
            userJson.put("reportsSubmitted", u.reportsSubmitted)
            userJson.put("reportsVerified", u.reportsVerified)
            root.put("userProfile", userJson)

            // Save Reports
            val repArr = JSONArray()
            _reports.value.forEach { r ->
                val rj = JSONObject()
                rj.put("id", r.id)
                rj.put("title", r.title)
                rj.put("description", r.description)
                rj.put("category", r.category.name)
                rj.put("severity", r.severity.name)
                rj.put("status", r.status.name)
                rj.put("latitude", r.latitude)
                rj.put("longitude", r.longitude)
                rj.put("address", r.address)
                rj.put("reporter", r.reporterName)
                rj.put("upvotes", r.upvotes)
                rj.put("impact", r.publicImpactScore)
                rj.put("department", r.assignedDepartment)
                rj.put("resTime", r.estimatedResolutionTime)
                rj.put("priorityScore", r.priorityScore)
                rj.put("isSpam", r.isSpamOrDuplicate)
                rj.put("spamReason", r.spamReason ?: "")
                rj.put("timestamp", r.timestamp)
                rj.put("image", r.imageUrl ?: "")

                // Save Comments
                val commArr = JSONArray()
                r.comments.forEach { c ->
                    val cj = JSONObject()
                    cj.put("userName", c.userName)
                    cj.put("commentText", c.commentText)
                    cj.put("timestamp", c.timestamp)
                    commArr.put(cj)
                }
                rj.put("comments", commArr)

                // Save Verifications
                val verArr = JSONArray()
                r.verifications.forEach { v ->
                    val vj = JSONObject()
                    vj.put("id", v.id)
                    vj.put("userId", v.userId)
                    vj.put("userName", v.userName)
                    vj.put("comment", v.comment)
                    vj.put("image", v.imageUrl ?: "")
                    vj.put("timestamp", v.timestamp)
                    verArr.put(vj)
                }
                rj.put("verifications", verArr)

                repArr.put(rj)
            }
            root.put("reports", repArr)

            // Save Notification string lists
            val notifArr = JSONArray()
            _notifications.value.forEach { notifArr.put(it) }
            root.put("notifications", notifArr)

            // Write File
            val file = File(context.filesDir, "disaster_guard_db.json")
            file.writeText(root.toString())
        } catch (e: Exception) {
            Log.e(TAG, "Failed serialization: ", e)
        }
    }

    private fun loadData() {
        val file = File(context.filesDir, "disaster_guard_db.json")
        if (!file.exists()) return
        try {
            val text = file.readText()
            val root = JSONObject(text)

            // Parse User
            if (root.has("userProfile")) {
                val u = root.getJSONObject("userProfile")
                val def = UserProfile()
                val points = u.optInt("points", def.points)
                val badge = u.optString("badge", def.badge)
                val badgeIcon = u.optString("badgeIcon", def.badgeIcon)
                _currentUser.value = def.copy(
                    points = points,
                    badge = badge,
                    badgeIcon = badgeIcon,
                    reportsSubmitted = u.optInt("reportsSubmitted", def.reportsSubmitted),
                    reportsVerified = u.optInt("reportsVerified", def.reportsVerified)
                )
            }

            // Parse Reports
            if (root.has("reports")) {
                val repArr = root.getJSONArray("reports")
                val reportsList = mutableListOf<Report>()
                for (i in 0 until repArr.length()) {
                    val rj = repArr.getJSONObject(i)
                    
                    val cat = IssueCategory.valueOf(rj.optString("category", "POTHOLE"))
                    val sev = SeverityLevel.valueOf(rj.optString("severity", "MEDIUM"))
                    val stat = ReportStatus.valueOf(rj.optString("status", "REPORTED"))

                    // Parse comments
                    val cArr = rj.optJSONArray("comments") ?: JSONArray()
                    val commentsList = mutableListOf<Comment>()
                    for (j in 0 until cArr.length()) {
                        val cj = cArr.getJSONObject(j)
                        commentsList.add(Comment(
                            userName = cj.getString("userName"),
                            commentText = cj.getString("commentText"),
                            timestamp = cj.getLong("timestamp")
                        ))
                    }

                    // Parse verifications
                    val vArr = rj.optJSONArray("verifications") ?: JSONArray()
                    val verificationsList = mutableListOf<Verification>()
                    for (j in 0 until vArr.length()) {
                        val vj = vArr.getJSONObject(j)
                        verificationsList.add(Verification(
                            id = vj.getString("id"),
                            userId = vj.getString("userId"),
                            userName = vj.getString("userName"),
                            comment = vj.optString("comment", ""),
                            imageUrl = vj.optString("image", "").takeIf { it.isNotEmpty() },
                            timestamp = vj.getLong("timestamp")
                        ))
                    }

                    reportsList.add(Report(
                        id = rj.getString("id"),
                        title = rj.getString("title"),
                        description = rj.getString("description"),
                        category = cat,
                        severity = sev,
                        status = stat,
                        latitude = rj.getDouble("latitude"),
                        longitude = rj.getDouble("longitude"),
                        address = rj.getString("address"),
                        reporterName = rj.getString("reporter"),
                        upvotes = rj.optInt("upvotes", 0),
                        publicImpactScore = rj.optInt("impact", 5),
                        assignedDepartment = rj.optString("department", "Public Works"),
                        estimatedResolutionTime = rj.optString("resTime", "48 Hours"),
                        priorityScore = rj.optDouble("priorityScore", 0.0),
                        isSpamOrDuplicate = rj.optBoolean("isSpam", false),
                        spamReason = rj.optString("spamReason", "").takeIf { it.isNotEmpty() },
                        timestamp = rj.getLong("timestamp"),
                        imageUrl = rj.optString("image", "").takeIf { it.isNotEmpty() },
                        comments = commentsList,
                        verifications = verificationsList
                    ))
                }
                _reports.value = reportsList
            }

            // Parse Notifications
            if (root.has("notifications")) {
                val notifArr = root.getJSONArray("notifications")
                val notifList = mutableListOf<String>()
                for (i in 0 until notifArr.length()) {
                    notifList.add(notifArr.getString(i))
                }
                _notifications.value = notifList
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed data parsing: ", e)
        }
    }
}
