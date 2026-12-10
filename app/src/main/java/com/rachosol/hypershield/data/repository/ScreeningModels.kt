package com.rachosol.hypershield.data.repository

import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.StirShakenStatus

data class KnownContact(
  val displayName: String,
  val isStarred: Boolean = false,
)

sealed interface ScreeningVerdict {
  data class Allow(
    val matchedContact: KnownContact?,
    val reason: String,
    val riskLevel: RiskLevel = RiskLevel.SAFE,
    val source: String = "CONTACTS",
    val countryRegion: String = "",
    val cnapLabel: String? = null,
  ) : ScreeningVerdict

  data class WarnMedium(
    val reason: String,
    val riskLevel: RiskLevel = RiskLevel.CAUTION,
    val source: String = "GEMINI_AI",
    val countryRegion: String = "",
    val cnapLabel: String? = null,
  ) : ScreeningVerdict

  data class Block(
    val reason: String,
    val riskLevel: RiskLevel = RiskLevel.HIGH,
    val source: String = "SMART_RULE",
    val countryRegion: String = "",
    val cnapLabel: String? = null,
  ) : ScreeningVerdict
}

enum class ScreeningStepOutcome {
  PASSED,
  MATCHED_ALLOW,
  MATCHED_CAUTION,
  MATCHED_BLOCK,
  SKIPPED,
  ERROR,
}

data class ScreeningTraceStep(
  val stageKey: String,
  val title: String,
  val detail: String,
  val outcome: ScreeningStepOutcome,
)

data class ScreeningSimulationResult(
  val phoneNumber: String,
  val cnapDisplayName: String?,
  val stirShakenStatus: StirShakenStatus,
  val countryRegion: String,
  val steps: List<ScreeningTraceStep>,
  val geminiSummary: String?,
  val verdict: ScreeningVerdict,
  val timestamp: Long = System.currentTimeMillis(),
)

data class FilteredHistoryGroup(
  val groupKey: String,
  val phoneNumber: String,
  val displayName: String?,
  val countryRegion: String?,
  val latestEvent: CallLogEntity,
  val latestTimestamp: Long,
  val events: List<CallLogEntity>,
) {
  val attemptCount: Int
    get() = events.size
}

fun groupFilteredHistoryLogs(logs: List<CallLogEntity>): List<FilteredHistoryGroup> {
  if (logs.isEmpty()) return emptyList()
  return logs
    .groupBy { log ->
      HyperShieldRepository.normalizePhone(log.phoneNumber).ifEmpty {
        log.phoneNumber.trim().lowercase()
      }
    }
    .map { (groupKey, groupLogs) ->
      val sortedEvents =
        groupLogs.sortedWith(
          compareByDescending<CallLogEntity> { it.timestamp }.thenByDescending { it.id }
        )
      val latest = sortedEvents.first()
      val displayName =
        sortedEvents.firstNotNullOfOrNull { it.contactName?.trim()?.takeIf(String::isNotEmpty) }
          ?: sortedEvents.firstNotNullOfOrNull { it.cnapLabel?.trim()?.takeIf(String::isNotEmpty) }
      val region =
        sortedEvents.firstNotNullOfOrNull { it.countryRegion?.trim()?.takeIf(String::isNotEmpty) }
      FilteredHistoryGroup(
        groupKey = groupKey,
        phoneNumber = latest.phoneNumber,
        displayName = displayName,
        countryRegion = region,
        latestEvent = latest,
        latestTimestamp = latest.timestamp,
        events = sortedEvents,
      )
    }
    .sortedWith(
      compareByDescending<FilteredHistoryGroup> { it.latestTimestamp }
        .thenByDescending { it.latestEvent.id }
    )
}
