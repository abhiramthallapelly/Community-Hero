package com.example.data

import java.util.UUID

enum class IssueCategory(val displayName: String, val iconName: String) {
    POTHOLE("Pothole", "add_road"),
    WATER_LEAKAGE("Water Leakage", "water_drop"),
    GARBAGE_DUMP("Garbage Dump", "delete"),
    DAMAGED_STREETLIGHT("Damaged Streetlight", "lightbulb"),
    BROKEN_ROAD("Broken Road", "dangerous"),
    FLOODING("Flooding", "flood"),
    FALLEN_TREE("Fallen Tree", "park"),
    SEWAGE_OVERFLOW("Sewage Overflow", "waves")
}

enum class SeverityLevel(val score: Int, val colorHex: String) {
    LOW(1, "#34D399"),      // Emerald Green
    MEDIUM(2, "#FBBF24"),   // Amber Yellow
    HIGH(3, "#FB923C"),     // Orange
    CRITICAL(4, "#EF4444")  // Emergency Red
}

enum class ReportStatus(val displayName: String) {
    REPORTED("Reported"),
    VERIFIED("Verified"),
    ASSIGNED("Assigned"),
    IN_PROGRESS("In Progress"),
    RESOLVED("Resolved"),
    ESCALATED("Escalated")
}

data class Verification(
    val id: String = UUID.randomUUID().toString(),
    val userId: String,
    val userName: String,
    val timestamp: Long = System.currentTimeMillis(),
    val imageUrl: String? = null,
    val comment: String = ""
)

data class Comment(
    val id: String = UUID.randomUUID().toString(),
    val userName: String,
    val commentText: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class Report(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val category: IssueCategory,
    val severity: SeverityLevel,
    val status: ReportStatus = ReportStatus.REPORTED,
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val reporterName: String,
    val imageUrl: String? = null, // base64 payload / placeholder identifier
    val voiceNoteUrl: String? = null,
    val timestamp: Long = System.currentTimeMillis(),
    val upvotes: Int = 0,
    val publicImpactScore: Int = 5, // 1-10
    val assignedDepartment: String = "Public Works",
    val estimatedResolutionTime: String = "24-48 hours",
    val verifications: List<Verification> = emptyList(),
    val comments: List<Comment> = emptyList(),
    val priorityScore: Double = 0.0,
    val isSpamOrDuplicate: Boolean = false,
    val spamReason: String? = null
)

data class DisasterAlert(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String,
    val category: String, // "Flood", "Infrastructure Collapse", "Water Hazard"
    val severity: SeverityLevel,
    val latitude: Double,
    val longitude: Double,
    val radiusMeters: Double = 400.0,
    val predictedSpreadArea: String = "4 blocks radius",
    val riskAssessment: String,
    val authorityEscalationReport: String,
    val emergencyRecommendations: List<String>,
    val timestamp: Long = System.currentTimeMillis(),
    val isActive: Boolean = true
)

data class UserProfile(
    val id: String = "user_default",
    val name: String = "Abhiram Thallapelli",
    val email: String = "abhiramthallapelli95@gmail.com",
    val points: Int = 240,
    val badge: String = "City Protector",
    val badgeIcon: String = "🥈",
    val reportsSubmitted: Int = 4,
    val reportsVerified: Int = 9
)

data class LeaderboardEntry(
    val id: String,
    val name: String,
    val points: Int,
    val badge: String,
    val rank: Int,
    val isCurrentUser: Boolean = false
)

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)
