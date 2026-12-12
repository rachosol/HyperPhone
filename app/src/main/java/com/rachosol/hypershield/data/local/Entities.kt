package com.rachosol.hypershield.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class CallDirection {
  SCREENED_ALLOWED,
  SCREENED_CAUTION,
  BLOCKED,
}

enum class StirShakenStatus {
  PASSED,
  FAILED,
  NOT_VERIFIED,
}

enum class RiskLevel {
  SAFE,
  CAUTION,
  HIGH,
}

enum class ReputationStatus {
  WHITELISTED,
  SPAM_REPORTED,
}

@Entity(tableName = "spam_reputation")
data class SpamReputationEntity(
  @PrimaryKey val normalizedNumber: String,
  val phoneNumber: String,
  val status: ReputationStatus,
  val reason: String,
  val reportCount: Int = 1,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val phoneNumber: String,
  val contactName: String? = null,
  val direction: CallDirection,
  val timestamp: Long = System.currentTimeMillis(),
  val cnapLabel: String? = null,
  val countryRegion: String? = null,
  val classificationSource: String? = null,
  val screeningReason: String? = null,
  val stirShakenStatus: StirShakenStatus = StirShakenStatus.NOT_VERIFIED,
  val riskLevel: RiskLevel = RiskLevel.SAFE,
  val blockReason: String? = null,
)

enum class RuleType {
  EXACT,
  PREFIX,
  INTERNATIONAL,
}

enum class RuleAction {
  REJECT,
  SCREEN_CAUTION,
  ALLOW,
}

@Entity(tableName = "smart_block_rules")
data class SmartBlockRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val label: String,
  val pattern: String,
  val ruleType: RuleType,
  val action: RuleAction = RuleAction.REJECT,
  val isEnabled: Boolean = true,
  val hitCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "phone_reputation_cache")
data class PhoneReputationCacheEntity(
  @PrimaryKey val normalizedE164: String,
  val phoneNumber: String,
  val fraudScore: Int,
  val isVoip: Boolean,
  val carrier: String? = null,
  val riskLevel: RiskLevel,
  val reason: String,
  val cachedAt: Long,
  val expiresAt: Long,
)

