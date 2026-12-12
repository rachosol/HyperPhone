package com.rachosol.hypershield.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.rachosol.hypershield.HyperShieldApp
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.CallDirection
import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.ReputationStatus
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.RuleAction
import com.rachosol.hypershield.data.local.RuleType
import com.rachosol.hypershield.data.local.SmartBlockRuleEntity
import com.rachosol.hypershield.data.local.SpamReputationEntity
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.network.IpqsLookupResult
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import com.rachosol.hypershield.data.repository.ScreeningSimulationResult
import com.rachosol.hypershield.service.ScreeningEventBus
import com.rachosol.hypershield.service.SuspiciousCallAlert
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class FilteredHistoryTab {
  ALERTS,
  SMS_ALERTS,
  BLOCKED,
  CAUTION,
  SAFE,
  ALL,
}

sealed interface AiDiagnosticUiState {
  data object Idle : AiDiagnosticUiState

  data object Loading : AiDiagnosticUiState

  data class Success(
    val result: ScreeningSimulationResult,
    val savedToHistory: Boolean = false,
  ) : AiDiagnosticUiState

  data class Error(val message: String) : AiDiagnosticUiState
}

sealed interface IpqsTestUiState {
  data object Idle : IpqsTestUiState

  data object Loading : IpqsTestUiState

  data class Success(val message: String) : IpqsTestUiState

  data class Error(val message: String) : IpqsTestUiState
}

class HyperShieldViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as HyperShieldApp
  private val repository = app.repository

  val callLogs: StateFlow<List<CallLogEntity>> =
    repository.callLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val blockRules: StateFlow<List<SmartBlockRuleEntity>> =
    repository.blockRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val spamReputations: StateFlow<List<SpamReputationEntity>> =
    repository.spamReputations.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      emptyList(),
    )

  val privacySettings: StateFlow<PrivacySettings> =
    repository.privacySettings.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      PrivacySettings(),
    )

  val activeReputationCacheCount: StateFlow<Int> =
    repository.activeReputationCacheCount.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      0,
    )

  val suspiciousAlert: StateFlow<SuspiciousCallAlert?> = ScreeningEventBus.suspiciousAlert

  private val _historyTab = MutableStateFlow(FilteredHistoryTab.ALERTS)
  val historyTab: StateFlow<FilteredHistoryTab> = _historyTab.asStateFlow()

  private val _aiDiagnosticState = MutableStateFlow<AiDiagnosticUiState>(AiDiagnosticUiState.Idle)
  val aiDiagnosticState: StateFlow<AiDiagnosticUiState> = _aiDiagnosticState.asStateFlow()

  private val _ipqsTestState = MutableStateFlow<IpqsTestUiState>(IpqsTestUiState.Idle)
  val ipqsTestState: StateFlow<IpqsTestUiState> = _ipqsTestState.asStateFlow()

  private val _isReevaluatingSuspicious = MutableStateFlow(false)
  val isReevaluatingSuspicious: StateFlow<Boolean> = _isReevaluatingSuspicious.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  val pendingSuspiciousCount: StateFlow<Int> =
    combine(callLogs, spamReputations) { logs, reputations ->
        HyperShieldRepository.countPendingSuspiciousNumbers(logs, reputations)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val totalBlockedCount: StateFlow<Int> =
    callLogs
      .map { logs ->
        logs.count { it.direction == CallDirection.BLOCKED || it.riskLevel == RiskLevel.HIGH }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val totalCautionCount: StateFlow<Int> =
    callLogs
      .map { logs ->
        logs.count {
          it.direction == CallDirection.SCREENED_CAUTION || it.riskLevel == RiskLevel.CAUTION
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val filteredScreeningLogs: StateFlow<List<CallLogEntity>> =
    combine(callLogs, _historyTab) { logs, tab ->
        when (tab) {
          FilteredHistoryTab.ALERTS ->
            logs.filter {
              it.direction == CallDirection.BLOCKED ||
                it.direction == CallDirection.SCREENED_CAUTION ||
                it.riskLevel == RiskLevel.HIGH ||
                it.riskLevel == RiskLevel.CAUTION
            }
          FilteredHistoryTab.SMS_ALERTS ->
            logs.filter { it.classificationSource?.startsWith("SMS_SMISHING") == true }
          FilteredHistoryTab.BLOCKED ->
            logs.filter {
              it.direction == CallDirection.BLOCKED || it.riskLevel == RiskLevel.HIGH
            }
          FilteredHistoryTab.CAUTION ->
            logs.filter {
              it.direction == CallDirection.SCREENED_CAUTION || it.riskLevel == RiskLevel.CAUTION
            }
          FilteredHistoryTab.SAFE ->
            logs.filter {
              it.direction == CallDirection.SCREENED_ALLOWED && it.riskLevel == RiskLevel.SAFE
            }
          FilteredHistoryTab.ALL -> logs
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  fun setHistoryTab(tab: FilteredHistoryTab) {
    _historyTab.value = tab
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun showMessage(message: String) {
    _statusMessage.value = message
  }

  fun dismissSuspiciousAlert() {
    ScreeningEventBus.clearAlert()
  }

  fun updatePrivacy(transform: (PrivacySettings) -> PrivacySettings) {
    viewModelScope.launch { repository.updatePrivacySettings(transform) }
  }

  fun markNumberAsSafe(phoneNumber: String, note: String? = null) {
    viewModelScope.launch {
      repository.markNumberAsSafe(phoneNumber, note)
      ScreeningEventBus.clearAlert()
      _statusMessage.value = app.getString(R.string.msg_marked_safe, phoneNumber)
    }
  }

  fun reportNumberAsSpam(phoneNumber: String, reason: String? = null) {
    viewModelScope.launch {
      repository.reportNumberAsSpam(phoneNumber, reason)
      ScreeningEventBus.clearAlert()
      _statusMessage.value = app.getString(R.string.msg_reported_spam, phoneNumber)
    }
  }

  fun addManualReputation(
    phoneNumber: String,
    status: ReputationStatus,
    note: String?,
  ) {
    val clean = phoneNumber.trim()
    if (clean.isBlank()) return
    when (status) {
      ReputationStatus.SPAM_REPORTED -> reportNumberAsSpam(clean, note)
      ReputationStatus.WHITELISTED -> markNumberAsSafe(clean, note)
    }
  }

  fun deleteReputation(normalizedNumber: String) {
    viewModelScope.launch {
      repository.deleteReputation(normalizedNumber)
      _statusMessage.value = app.getString(R.string.msg_reputation_removed)
    }
  }

  fun addSmartRule(label: String, pattern: String, ruleType: RuleType, action: RuleAction) {
    if (label.isBlank() || pattern.isBlank()) return
    viewModelScope.launch {
      repository.addSmartRule(label, pattern, ruleType, action)
      _statusMessage.value = app.getString(R.string.msg_rule_activated)
    }
  }

  fun toggleRuleEnabled(rule: SmartBlockRuleEntity) {
    viewModelScope.launch { repository.toggleRuleEnabled(rule) }
  }

  fun deleteRule(id: Long) {
    viewModelScope.launch { repository.deleteRule(id) }
  }

  fun deleteCallLog(id: Long) {
    viewModelScope.launch { repository.deleteCallLog(id) }
  }

  fun deleteCallLogs(ids: List<Long>) {
    viewModelScope.launch { repository.deleteCallLogs(ids) }
  }

  fun clearAllLogs() {
    viewModelScope.launch {
      repository.clearAllLogs()
      _statusMessage.value = app.getString(R.string.msg_logs_cleared)
    }
  }

  fun clearReputationCache() {
    viewModelScope.launch {
      repository.clearReputationCache()
      _statusMessage.value = app.getString(R.string.msg_cache_cleared)
    }
  }

  fun clearIpqsTestState() {
    _ipqsTestState.value = IpqsTestUiState.Idle
  }

  fun testIpqsApiKey(draftApiKey: String) {
    val effectiveKey = draftApiKey.trim().ifBlank { privacySettings.value.ipqsApiKey.trim() }
    if (effectiveKey.isBlank()) {
      _ipqsTestState.value = IpqsTestUiState.Error(app.getString(R.string.ipqs_test_key_missing))
      return
    }
    viewModelScope.launch(Dispatchers.IO) {
      _ipqsTestState.value = IpqsTestUiState.Loading
      when (val outcome = repository.testIpqsApiKey(effectiveKey)) {
        is IpqsLookupResult.Success -> {
          val rep = outcome.reputation
          val voipLabel =
            if (rep.isVoip) app.getString(R.string.ipqs_voip_yes)
            else app.getString(R.string.ipqs_voip_no)
          val baseMsg = app.getString(R.string.ipqs_test_success, rep.fraudScore, voipLabel)
          val fullMsg = if (!rep.carrier.isNullOrBlank()) "$baseMsg • ${rep.carrier}" else baseMsg
          _ipqsTestState.value = IpqsTestUiState.Success(fullMsg)
        }
        is IpqsLookupResult.Failure -> {
          _ipqsTestState.value =
            IpqsTestUiState.Error(app.getString(R.string.ipqs_test_error, outcome.errorMessage))
        }
      }
    }
  }

  fun reevaluatePendingSuspiciousCalls() {
    if (_isReevaluatingSuspicious.value) return
    viewModelScope.launch(Dispatchers.IO) {
      _isReevaluatingSuspicious.value = true
      try {
        val summary = repository.reevaluatePendingSuspiciousCalls()
        _statusMessage.value =
          if (summary.analyzedCount == 0) {
            app.getString(R.string.msg_reevaluate_none)
          } else {
            app.getString(
              R.string.msg_reevaluate_summary,
              summary.analyzedCount,
              summary.movedToBlockedCount,
            )
          }
      } catch (e: Exception) {
        Log.e(TAG, "Failed to re-evaluate pending suspicious calls", e)
        _statusMessage.value =
          e.localizedMessage?.takeIf { it.isNotBlank() }
            ?: app.getString(R.string.ai_error_generic)
      } finally {
        _isReevaluatingSuspicious.value = false
      }
    }
  }

  /**
   * Evaluates a simulated incoming call through the real HyperShield pipeline on [Dispatchers.IO],
   * automatically persists the evaluated verdict to the Filtering Room database, and keeps the
   * simulator modal open with the complete diagnosis.
   */
  fun testAiCallScreening(
    phoneNumber: String,
    cnapDisplayName: String?,
    stirShakenStatus: StirShakenStatus,
  ) {
    val cleanNumber = phoneNumber.trim()
    if (cleanNumber.isBlank()) return
    viewModelScope.launch(Dispatchers.IO) {
      _aiDiagnosticState.value = AiDiagnosticUiState.Loading
      try {
        val result =
          repository.simulateIncomingCallEvaluation(
            phoneNumber = cleanNumber,
            stirShakenStatus = stirShakenStatus,
            cnapDisplayName = cnapDisplayName,
          )
        val saved =
          try {
            repository.persistScreeningVerdict(
              phoneNumber = result.phoneNumber,
              stirShakenStatus = result.stirShakenStatus,
              verdict = result.verdict,
              timestamp = result.timestamp,
            )
            true
          } catch (persistErr: Exception) {
            Log.e(TAG, "Failed to persist simulated screening verdict", persistErr)
            false
          }
        _aiDiagnosticState.value = AiDiagnosticUiState.Success(result = result, savedToHistory = saved)
      } catch (e: Exception) {
        Log.e(TAG, "Unexpected error during call screening simulation", e)
        _aiDiagnosticState.value =
          AiDiagnosticUiState.Error(
            e.localizedMessage?.takeIf { it.isNotBlank() }
              ?: app.getString(R.string.ai_error_generic)
          )
      }
    }
  }

  fun saveSimulatedCallToHistory() {
    val current = _aiDiagnosticState.value as? AiDiagnosticUiState.Success ?: return
    if (current.savedToHistory) return
    viewModelScope.launch(Dispatchers.IO) {
      try {
        repository.persistScreeningVerdict(
          phoneNumber = current.result.phoneNumber,
          stirShakenStatus = current.result.stirShakenStatus,
          verdict = current.result.verdict,
          timestamp = current.result.timestamp,
        )
        _aiDiagnosticState.value = current.copy(savedToHistory = true)
        _statusMessage.value = app.getString(R.string.msg_sim_saved_history)
      } catch (e: Exception) {
        Log.e(TAG, "Failed to manually persist simulated call", e)
      }
    }
  }

  fun clearAiDiagnosticState() {
    _aiDiagnosticState.value = AiDiagnosticUiState.Idle
  }

  companion object {
    private const val TAG = "HyperShieldVM"
  }
}
