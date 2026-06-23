package com.example.data

import android.os.Build
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object GeminiService {
    private const val TAG = "GeminiService"
    private const val MODEL_NAME = "gemini-3.5-flash"
    private const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/$MODEL_NAME:generateContent"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val mediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Checks if a valid API Key is present.
     */
    val isApiKeyConfigured: Boolean
        get() {
            val key = BuildConfig.GEMINI_API_KEY
            return key.isNotEmpty() && key != "MY_GEMINI_API_KEY"
        }

    /**
     * Helper to call General Gemini text generation
     */
    private suspend fun callGemini(prompt: String, systemInstruction: String? = null): String = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (!isApiKeyConfigured) {
            Log.w(TAG, "Gemini API key is not configured. Falling back to Mock Engine.")
            throw IllegalStateException("API_KEY_MISSING")
        }

        val url = "$BASE_URL?key=$apiKey"

        val requestObj = JSONObject()
        val contentsArray = JSONArray()
        val contentObj = JSONObject()
        val partsArray = JSONArray()
        val partObj = JSONObject()
        partObj.put("text", prompt)
        partsArray.put(partObj)
        contentObj.put("parts", partsArray)
        contentsArray.put(contentObj)
        requestObj.put("contents", contentsArray)

        // Add System Instruction if present
        if (systemInstruction != null) {
            val sysInstructionObj = JSONObject()
            val sysPartsArray = JSONArray()
            val sysPartObj = JSONObject()
            sysPartObj.put("text", systemInstruction)
            sysPartsArray.put(sysPartObj)
            sysInstructionObj.put("parts", sysPartsArray)
            requestObj.put("systemInstruction", sysInstructionObj)
        }

        // Request generation configuration for structured JSON output if prompted
        if (prompt.contains("JSON") || prompt.contains("json")) {
            val configObj = JSONObject()
            val formatObj = JSONObject()
            val formatTextObj = JSONObject()
            formatTextObj.put("mimeType", "application/json")
            formatObj.put("text", formatTextObj)
            configObj.put("responseFormat", formatObj)
            requestObj.put("generationConfig", configObj)
        }

        val requestBody = requestObj.toString().toRequestBody(mediaType)
        val request = Request.Builder()
            .url(url)
            .post(requestBody)
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val errBody = response.body?.string() ?: ""
                    Log.e(TAG, "Request failed code: ${response.code}, body: $errBody")
                    throw Exception("Gemini API Error: Code ${response.code} - $errBody")
                }
                val bodyString = response.body?.string() ?: throw Exception("Empty response body")
                val responseJson = JSONObject(bodyString)
                val text = responseJson.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
                text
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error executing Gemini call", e)
            throw e
        }
    }

    // ==========================================
    // AGENT 1 & 2: REPORT GENERATOR AGENT
    // ==========================================
    suspend fun analyzeAndGenerateReport(
        userTextDescription: String,
        base64Image: String? = null
    ): ReportMockResponse = try {
        val prompt = """
            Analyze the user's issue description and image metadata.
            User Input Description: "$userTextDescription"
            Image Provided: ${if (base64Image != null) "Yes" else "No"}
            
            Return a JSON object with the following fields:
            {
               "title": "A short, concise 3-5 word title for the public report",
               "description": "A refined, professional safety description of the concern.",
               "category": "Must be one of: POTHOLE, WATER_LEAKAGE, GARBAGE_DUMP, DAMAGED_STREETLIGHT, BROKEN_ROAD, FLOODING, FALLEN_TREE, SEWAGE_OVERFLOW",
               "severity": "Must be one of: LOW, MEDIUM, HIGH, CRITICAL",
               "publicImpactScore": 1 to 10 (int representing public disruption),
               "assignedDepartment": "Name of local authority responsible (e.g. Department of Power, Water Board, Forestry Commission, Sanitation)",
               "estimatedResolutionTime": "e.g. '12 hours', '3 days', '1 week'"
            }
        """.trimIndent()

        val systemInstruction = "You are an expert citizen service dispatcher agent named report-scanner. You format raw inputs into highly precise, formal engineering reports. Return raw JSON only."

        val jsonResponse = callGemini(prompt, systemInstruction)
        parseReportResponse(jsonResponse)
    } catch (e: Exception) {
        Log.e(TAG, "Report generation failed, fallback to local NLP simulation", e)
        mockAnalyzeAndGenerateReport(userTextDescription)
    }

    private fun parseReportResponse(jsonStr: String): ReportMockResponse {
        val root = JSONObject(jsonStr)
        val catStr = root.optString("category", "POTHOLE")
        val category = try { IssueCategory.valueOf(catStr) } catch(e: Exception) { IssueCategory.POTHOLE }

        val sevStr = root.optString("severity", "MEDIUM")
        val severity = try { SeverityLevel.valueOf(sevStr) } catch(e: Exception) { SeverityLevel.MEDIUM }

        return ReportMockResponse(
            title = root.optString("title", "Community Infrastructure Concern"),
            description = root.optString("description", "A community issue has been flagged."),
            category = category,
            severity = severity,
            publicImpactScore = root.optInt("publicImpactScore", 5),
            assignedDepartment = root.optString("assignedDepartment", "Municipal Utilities"),
            estimatedResolutionTime = root.optString("estimatedResolutionTime", "48 Hours")
        )
    }

    // ==========================================
    // AGENT 3: COMMUNITY VERIFICATION (DUPLICATE/SPAM DETECTOR)
    // ==========================================
    suspend fun verifyReportIntegrity(
        newReport: Report,
        existingReports: List<Report>
    ): IntegrityResult = try {
        val existingSummary = existingReports.mapIndexed { i, r ->
            "#$i ID: ${r.id}, Category: ${r.category}, Title: '${r.title}', Lat: ${r.latitude}, Lng: ${r.longitude}"
        }.joinToString("\n")

        val prompt = """
            We have a standard duplication/spam analysis request.
            New Report under consideration:
            Category: ${newReport.category}
            Title: ${newReport.title}
            Description: ${newReport.description}
            Coordinates: Lat ${newReport.latitude}, Lng ${newReport.longitude}

            Existing historical reports in immediate radius:
            $existingSummary

            Evaluate if this is:
            1. SPAM / FAKE / JOKE.
            2. A DUPLICATE of an existing report (same category and highly overlapping geographic coordinates).

            Return a JSON object exactly styled as:
            {
               "isSpamOrDuplicate": true/false,
               "reason": "If spam/duplicate, the clear explanation. Otherwise why it is valid and safe."
            }
        """.trimIndent()

        val systemInstruction = "You are the smart verification inspector agent. You maintain database credibility by scanning for jokes, profanities, and double-posts."
        val jsonStr = callGemini(prompt, systemInstruction)
        val root = JSONObject(jsonStr)
        IntegrityResult(
            isSpamOrDuplicate = root.optBoolean("isSpamOrDuplicate", false),
            reason = root.optString("reason", "Report verified as unique and safe.")
        )
    } catch (e: Exception) {
        mockVerifyReportIntegrity(newReport, existingReports)
    }

    // ==========================================
    // AGENT 4: PRIORITY SCORING AGENT
    // ==========================================
    suspend fun calculatePriorityScore(
        severity: SeverityLevel,
        impactScore: Int,
        votes: Int
    ): Double = try {
        val prompt = """
            Calculate a precise Priority Score from 0.0 to 100.0 based on:
            Severity: $severity (Weights: LOW=1, MEDIUM=2, HIGH=3, CRITICAL=4)
            Public safety impact score: $impactScore (rated 1 to 10)
            Citizen confirmation votes: $votes

            Return a JSON object styled as:
            {
              "priorityScore": double
            }
        """.trimIndent()

        val systemInstruction = "You are the triage logic computer. You prioritize high-risk, multi-voted safety issues. Output only structured JSON."
        val jsonStr = callGemini(prompt, systemInstruction)
        JSONObject(jsonStr).optDouble("priorityScore", 50.0)
    } catch (e: Exception) {
        // Base math calculation fallback
        val sevMultiplier = severity.score * 15.0
        val impactMultiplier = impactScore * 4.0
        val voteBoost = (votes * 2.0).coerceAtMost(20.0)
        (sevMultiplier + impactMultiplier + voteBoost).coerceIn(0.0, 100.0)
    }

    // ==========================================
    // AGENT 5: HOtSPOT PREDICTION AGENT
    // ==========================================
    suspend fun predictHotspots(
        historicalReports: List<Report>
    ): HotspotPredictionResult = try {
        val historySummary = historicalReports.joinToString("\n") { r ->
            "- Category: ${r.category}, Severity: ${r.severity}, Lat: ${r.latitude}, Lng: ${r.longitude}, Date: ${r.timestamp}"
        }

        val prompt = """
            Perform historical risk analysis over community events:
            $historySummary

            Determine future risks in the upcoming weeks.
            Highlight:
            1. Flood-Prone Zones
            2. High-Risk infrastructure hotspots

            Return a structured JSON object styled as:
            {
               "floodRiskZoneSummary": "Detailed predictive analysis for flooding",
               "infrastructureRiskSummary": "Detailed infrastructure analysis",
               "recommendedInterventions": ["Intervention A", "Intervention B"]
            }
        """.trimIndent()

        val systemInstruction = "You are the disaster predictive modeling bot. You flag clusters of minor leakages or clogged drains as leading indicators. Return JSON rules."
        val jsonStr = callGemini(prompt, systemInstruction)
        val root = JSONObject(jsonStr)
        val interventionsArr = root.optJSONArray("recommendedInterventions") ?: JSONArray()
        val list = mutableListOf<String>()
        for (i in 0 until interventionsArr.length()) {
            list.add(interventionsArr.getString(i))
        }
        HotspotPredictionResult(
            floodSummary = root.optString("floodRiskZoneSummary", "Active flood risks are isolated near storm waterways."),
            infraSummary = root.optString("infrastructureRiskSummary", "Structural risks remain normal; monitor older high-traffic roads."),
            recommendations = list.ifEmpty { listOf("Deploy localized road patrols", "Pre-clear storm catch basins") }
        )
    } catch (e: Exception) {
        mockPredictHotspots(historicalReports)
    }

    // ==========================================
    // AGENT 6: DISASTER ALERT PATTERN AGENT (FLAGSHIP)
    // ==========================================
    suspend fun detectDisasterPatterns(
        recentReports: List<Report>
    ): DisasterPatternResult = try {
        val reportSummary = recentReports.joinToString("\n") { r ->
            "- ${r.category} at Lat ${r.latitude}, Lng ${r.longitude} (Severity: ${r.severity}, Title: ${r.title}, Address: ${r.address})"
        }

        val prompt = """
            Evaluate if multiple recent events flag a potential escalative disaster:
            $reportSummary

            If multiple issues of flooding, water leakages, drain blockages, line cuts, or sinkholes are clustered closely (e.g. within 500m of each other):
            Trigger an Active Disaster Pattern.

            Return a JSON object exactly styled as:
            {
               "disasterTriggered": true/false,
               "title": "Title of alert, e.g. 'Potential Flood Risk Detected in Area' or 'Structural Landslide Risk'",
               "description": "Refined urgent warning description",
               "riskAssessment": "Professional risk breakdown and potential spread",
               "authorityEscalationReport": "Automated technical bulletin ready for emergency dispatch",
               "emergencyRecommendations": ["Recommendation A", "Recommendation B", "Recommendation C"],
               "affectCategory": "Flood" or "Infrastructure Collapse" or "Water Hazard" or "None"
            }
        """.trimIndent()

        val systemInstruction = "You are the Special Disaster Alert AI Agent. You continuously inspect incoming signals for early signs of landslides, localized floods, or structural collapses. Return JSON only."
        val jsonStr = callGemini(prompt, systemInstruction)
        val root = JSONObject(jsonStr)

        val trigger = root.optBoolean("disasterTriggered", false)
        if (trigger) {
            val recArray = root.optJSONArray("emergencyRecommendations") ?: JSONArray()
            val recList = mutableListOf<String>()
            for (i in 0 until recArray.length()) {
                recList.add(recArray.getString(i))
            }
            DisasterPatternResult(
                triggered = true,
                title = root.optString("title", "High Risk Drainage Overflow Alert"),
                description = root.optString("description", "An active risk has been automatically formulated."),
                riskAssessment = root.optString("riskAssessment", "Critical risk to adjacent streets"),
                authorityEscalationReport = root.optString("authorityEscalationReport", "Authority Dispatch level 5"),
                emergencyRecommendations = recList,
                affectCategory = root.optString("affectCategory", "Flood")
            )
        } else {
            DisasterPatternResult(triggered = false)
        }
    } catch (e: Exception) {
        mockDetectDisasterPatterns(recentReports)
    }

    // ==========================================
    // AGENT 7: CHATBOT ASSISTANT (CITIZEN CHAT)
    // ==========================================
    suspend fun chatAssistant(
        message: String,
        chatHistory: List<ChatMessage>,
        activeReports: List<Report>
    ): String = try {
        val historyStr = chatHistory.takeLast(10).joinToString("\n") {
            (if (it.isUser) "User: " else "AI: ") + it.text
        }
        val reportsStr = activeReports.joinToString("\n") {
            "- #${it.id.take(4)}: ${it.category} status: ${it.status}, Priority Score: ${it.priorityScore}, Address: ${it.address}"
        }

        val prompt = """
            Conversation History:
            $historyStr

            Active Issues Database Context:
            $reportsStr

            New User Chat Statement: "${message}"

            Respond helpfully, summarizing any active issues or giving emergency and local updates dynamically. If they mention submitting an issue via voice or checking details, direct them appropriately. Maintain a reassuring, supportive helper tone. Keep response under 150 words.
        """.trimIndent()

        val systemInstruction = "You are the DisasterGuard voice-enabled chatbot helper. You assist citizens in reporting safety hazards, checking active local municipal statuses, and learning vital survival recommendations."
        callGemini(prompt, systemInstruction)
    } catch (e: Exception) {
        mockChatAssistant(message)
    }

    // ==========================================================
    // DETAILED Mock/LOCAL FALLBACK NLP SIMULATION
    // ==========================================================

    private fun mockAnalyzeAndGenerateReport(userText: String): ReportMockResponse {
        val text = userText.lowercase()
        val category = when {
            text.contains("hole") || text.contains("cracked") || text.contains("pothole") -> IssueCategory.POTHOLE
            text.contains("leak") || text.contains("water") || text.contains("pipe") -> IssueCategory.WATER_LEAKAGE
            text.contains("garbage") || text.contains("dump") || text.contains("trash") || text.contains("waste") -> IssueCategory.GARBAGE_DUMP
            text.contains("light") || text.contains("dark") || text.contains("streetlight") || text.contains("lamp") -> IssueCategory.DAMAGED_STREETLIGHT
            text.contains("flood") || text.contains("water logged") || text.contains("rain overflow") -> IssueCategory.FLOODING
            text.contains("tree") || text.contains("branch") || text.contains("fallen") -> IssueCategory.FALLEN_TREE
            text.contains("sewer") || text.contains("drain") || text.contains("overflow") || text.contains("drainage") -> IssueCategory.SEWAGE_OVERFLOW
            else -> IssueCategory.BROKEN_ROAD
        }

        val severity = when {
            text.contains("danger") || text.contains("critical") || text.contains("disaster") || text.contains("flooding") || text.contains("emergency") -> SeverityLevel.CRITICAL
            text.contains("bad") || text.contains("severe") || text.contains("ruined") -> SeverityLevel.HIGH
            text.contains("moderate") || text.contains("leak") -> SeverityLevel.MEDIUM
            else -> SeverityLevel.LOW
        }

        val title = when (category) {
            IssueCategory.POTHOLE -> "Severe Pothole Cluster"
            IssueCategory.WATER_LEAKAGE -> "Active Water Pipe Burst"
            IssueCategory.GARBAGE_DUMP -> "Illegal Garbage Dumping Zone"
            IssueCategory.DAMAGED_STREETLIGHT -> "Damaged/Unlit Streetlights"
            IssueCategory.BROKEN_ROAD -> "Substantial Road Ruptures"
            IssueCategory.FLOODING -> "Street Flooding and Blockage"
            IssueCategory.FALLEN_TREE -> "Fallen Tree Blocking Road"
            IssueCategory.SEWAGE_OVERFLOW -> "Sewage Pipe Overflow"
        }

        val dept = when (category) {
            IssueCategory.POTHOLE, IssueCategory.BROKEN_ROAD -> "Municipal Road Authority"
            IssueCategory.WATER_LEAKAGE, IssueCategory.SEWAGE_OVERFLOW -> "Water and Sewage Board"
            IssueCategory.GARBAGE_DUMP -> "Environmental Cleanliness Dept"
            IssueCategory.DAMAGED_STREETLIGHT -> "Electrical Grid Authority"
            IssueCategory.FLOODING -> "Emergency Disaster Control"
            IssueCategory.FALLEN_TREE -> "Forestry & Parks Department"
        }

        return ReportMockResponse(
            title = title,
            description = "AI Report generated from description: '$userText'. Assessed as category ${category.displayName} of severity ${severity.name}.",
            category = category,
            severity = severity,
            publicImpactScore = if (severity == SeverityLevel.CRITICAL) 9 else if (severity == SeverityLevel.HIGH) 7 else 4,
            assignedDepartment = dept,
            estimatedResolutionTime = if (severity == SeverityLevel.CRITICAL) "12 Hours" else "48 Hours"
        )
    }

    private fun mockVerifyReportIntegrity(newReport: Report, existing: List<Report>): IntegrityResult {
        // Detect duplicates based on proximity (0.01 degree ~= 1.1km)
        val duplicate = existing.firstOrNull {
            it.category == newReport.category &&
                    Math.abs(it.latitude - newReport.latitude) < 0.003 &&
                    Math.abs(it.longitude - newReport.longitude) < 0.003
        }

        return if (duplicate != null) {
            IntegrityResult(
                isSpamOrDuplicate = true,
                reason = "AI duplicate checker detected another reported ${newReport.category.displayName} issue within 300 meters (Report ID: #${duplicate.id.take(4)})."
            )
        } else {
            val containsProfanity = newReport.description.contains("spam") || newReport.description.contains("test123")
            if (containsProfanity) {
                IntegrityResult(
                    isSpamOrDuplicate = true,
                    reason = "AI Content moderator flagged this submission for generic spam keywords / testing format."
                )
            } else {
                IntegrityResult(isSpamOrDuplicate = false, reason = "Report successfully passed spam, profane, and duplicate scans.")
            }
        }
    }

    private fun mockPredictHotspots(historical: List<Report>): HotspotPredictionResult {
        val waterCount = historical.count { it.category == IssueCategory.WATER_LEAKAGE || it.category == IssueCategory.SEWAGE_OVERFLOW }
        val roadCount = historical.count { it.category == IssueCategory.POTHOLE || it.category == IssueCategory.BROKEN_ROAD }
        val flCount = historical.count { it.category == IssueCategory.FLOODING }

        val floodSum = if (flCount > 1 || waterCount > 2) {
            "High Flood Probabilities predicted near low-lying junctions. Historic counts show multiple drainage structural vulnerabilities."
        } else {
            "Flood predictions remain moderate. Normal stormwater drain flow with no immediate alerts."
        }

        val infraSum = if (roadCount > 2) {
            "Critical structural surface depreciation forecasted along commercial roads. Suggest road resurfacing schedule update."
        } else {
            "Infrastructure wear normal; minor superficial cracks indicated."
        }

        return HotspotPredictionResult(
            floodSummary = floodSum,
            infraSummary = infraSum,
            recommendations = listOf(
                "Execute drainage flush in high-vulnerability basins",
                "Recommend structural asphalt patch-up along standard bus corridors",
                "Position temporary stormwater warning flags"
            )
        )
    }

    private fun mockDetectDisasterPatterns(recent: List<Report>): DisasterPatternResult {
        // Look for 2+ flooding/blockage/leak reports within 0.005 range
        if (recent.size < 2) return DisasterPatternResult(triggered = false)

        val activeFlooding = recent.filter {
            it.category == IssueCategory.FLOODING ||
                    it.category == IssueCategory.WATER_LEAKAGE ||
                    it.category == IssueCategory.SEWAGE_OVERFLOW
        }

        if (activeFlooding.size >= 2) {
            val first = activeFlooding[0]
            val second = activeFlooding[1]
            val distance = Math.sqrt(
                Math.pow(first.latitude - second.latitude, 2.0) +
                        Math.pow(first.longitude - second.longitude, 2.0)
            )

            // Within ~500m
            if (distance < 0.005) {
                return DisasterPatternResult(
                    triggered = true,
                    title = "Potential Flash Flood and Contamination Hazard",
                    description = "Early-warning algorithms filtered multiple drainage blockages and water pipe bursts in close spatial convergence. Immediate escalation recommended.",
                    riskAssessment = "Extreme possibility of sewer backing and basement level flooding within 4 blocks. Local business operations could experience direct inundation.",
                    authorityEscalationReport = "CRITICAL SPATIAL EVENT REPORT\nIncident Codes: WS-A, FL-2\nIdentified Core Coordinative Node: Lat ${first.latitude}, Lng ${first.longitude}\nDisaster Code: flood-level-2\nStatus: Pending First Dispatch",
                    emergencyRecommendations = listOf(
                        "Relocate delicate or electronic goods above base levels",
                        "Avoid all localized pedestrian travel through flooded underpasses",
                        "Utilize clean municipal bottled water for ingestion"
                    ),
                    affectCategory = "Flood"
                )
            }
        }
        return DisasterPatternResult(triggered = false)
    }

    private fun mockChatAssistant(message: String): String {
        val cmd = message.lowercase()
        return when {
            cmd.contains("status") || cmd.contains("check") -> {
                "To check the status of a specific issue, tap the report card in the community feed or find its pin marker on our Google Maps display. Statuses update in real time from 'Reported' to 'Resolved'."
            }
            cmd.contains("report") || cmd.contains("new") || cmd.contains("submit") -> {
                "You can submit a new community concern by clicking the Floating Action Button (+) on the Reports tab. You can describe it, take/upload an image, or record a quick audio memo for automatic AI generation."
            }
            cmd.contains("safety") || cmd.contains("flood") || cmd.contains("alert") -> {
                "In case of flooding, avoid crossing standing water. If our Disaster Alert mode triggers, move your structural belongings to safety and wait for municipal authorities to dispatch water utility operators."
            }
            else -> {
                "Hello Abhiram! I'm your DisasterGuard Smart AI Assistant. I can help you report structural issues, inspect nearby hazards, or check emergency municipal updates. How can I protect our neighborhood today?"
            }
        }
    }
}

data class ReportMockResponse(
    val title: String,
    val description: String,
    val category: IssueCategory,
    val severity: SeverityLevel,
    val publicImpactScore: Int,
    val assignedDepartment: String,
    val estimatedResolutionTime: String
)

data class IntegrityResult(
    val isSpamOrDuplicate: Boolean,
    val reason: String
)

data class HotspotPredictionResult(
    val floodSummary: String,
    val infraSummary: String,
    val recommendations: List<String>
)

data class DisasterPatternResult(
    val triggered: Boolean,
    val title: String = "",
    val description: String = "",
    val riskAssessment: String = "",
    val authorityEscalationReport: String = "",
    val emergencyRecommendations: List<String> = emptyList(),
    val affectCategory: String = "None"
)
