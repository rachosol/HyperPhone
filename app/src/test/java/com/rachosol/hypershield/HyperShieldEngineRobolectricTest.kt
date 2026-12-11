package com.rachosol.hypershield

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.Call
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rachosol.hypershield.ai.GeminiCallRiskClassifier
import com.rachosol.hypershield.data.local.CallDirection
import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.HyperDatabase
import com.rachosol.hypershield.data.local.ReputationStatus
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.RuleAction
import com.rachosol.hypershield.data.local.RuleType
import com.rachosol.hypershield.data.local.SpamReputationEntity
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.preferences.PrivacyPreferences
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import com.rachosol.hypershield.data.repository.ScreeningVerdict
import com.rachosol.hypershield.data.repository.groupFilteredHistoryLogs
import com.rachosol.hypershield.service.HyperCallScreeningService
import com.rachosol.hypershield.ui.AiDiagnosticUiState
import com.rachosol.hypershield.ui.FilteredHistoryTab
import com.rachosol.hypershield.ui.screens.FilteringScreen
import com.rachosol.hypershield.ui.screens.RulesAndListsScreen
import com.rachosol.hypershield.ui.screens.SettingsScreen
import com.rachosol.hypershield.ui.theme.HyperShieldTheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "en-w412dp-h915dp-xxhdpi")
class HyperShieldEngineRobolectricTest {

  @get:Rule val composeRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var database: HyperDatabase
  private lateinit var preferences: PrivacyPreferences
  private lateinit var repository: HyperShieldRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    database = Room.inMemoryDatabaseBuilder(context, HyperDatabase::class.java).allowMainThreadQueries().build()
    preferences = PrivacyPreferences(context)
    repository =
      HyperShieldRepository(
        context = context,
        callLogDao = database.callLogDao(),
        ruleDao = database.smartBlockRuleDao(),
        reputationDao = database.spamReputationDao(),
        privacyPreferences = preferences,
        aiClassifier = GeminiCallRiskClassifier(context),
      )
  }

  @After
  fun tearDown() {
    database.close()
  }

  @Test
  fun manifestContainsOnlyMinimalPermissionsAndCallScreeningService() {
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES,
      )
    val requestedPermissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertTrue(requestedPermissions.contains(Manifest.permission.INTERNET))
    assertTrue(requestedPermissions.contains(Manifest.permission.READ_CONTACTS))
    assertTrue(requestedPermissions.contains(Manifest.permission.POST_NOTIFICATIONS))

    // Forbidden dialer / recording / contact-write permissions must be absent
    assertFalse(requestedPermissions.contains(Manifest.permission.WRITE_CONTACTS))
    assertFalse(requestedPermissions.contains(Manifest.permission.CALL_PHONE))
    assertFalse(requestedPermissions.contains(Manifest.permission.RECORD_AUDIO))
    assertFalse(requestedPermissions.contains(Manifest.permission.USE_BIOMETRIC))

    val serviceNames = pkgInfo.services?.map { it.name }.orEmpty()
    assertTrue(serviceNames.any { it.endsWith("HyperCallScreeningService") })
    assertFalse(serviceNames.any { it.contains("InCallService") })
    assertFalse(serviceNames.any { it.contains("AccessibilityService") })
  }

  @Test
  fun outgoingCallsAreAlwaysSkippedByScreeningService() {
    assertTrue(HyperCallScreeningService.shouldSkipCallScreening(Call.Details.DIRECTION_OUTGOING))
    assertFalse(HyperCallScreeningService.shouldSkipCallScreening(Call.Details.DIRECTION_INCOMING))
  }

  @Test
  fun callScreeningServiceBlocksSpamAndPersistsLogAtomically() = runTest {
    repository.reportNumberAsSpam("+34 902 555 123", "Telemarketing spam")
    var capturedResponse: android.telecom.CallScreeningService.CallResponse? = null

    val verdict =
      HyperCallScreeningService.handleIncomingCallScreening(
        repository = repository,
        rawNumber = "+34 902 555 123",
        stirStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplay = "Promo Fibra",
        fallbackAllowReason = "Allowed",
        eventTimestamp = 1_700_000_000_000L,
        onPostSuspiciousAlert = {},
        onRespond = { capturedResponse = it },
      )

    assertTrue(verdict is ScreeningVerdict.Block)
    assertTrue(capturedResponse?.disallowCall == true)
    assertTrue(capturedResponse?.rejectCall == true)
    assertTrue(capturedResponse?.silenceCall == true)

    val savedLogs = database.callLogDao().getAllLogsOnce()
    assertEquals(1, savedLogs.size)
    assertEquals(CallDirection.BLOCKED, savedLogs.first().direction)
    assertEquals("BLACKLIST", savedLogs.first().classificationSource)
  }

  @Test
  fun simulatorRunsOfflineWithoutApiKeyAndPersistsToFilteringDb() = runTest {
    preferences.updateSettings { it.copy(geminiApiKey = "", blockFailedStirShaken = true) }

    val simResult =
      repository.simulateIncomingCallEvaluation(
        phoneNumber = "+34 902 104 820",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "Ofertas Fibra Telecom",
      )

    assertTrue(simResult.verdict is ScreeningVerdict.WarnMedium)
    assertTrue(simResult.steps.any { it.stageKey == "LOCAL_HEURISTIC" })

    repository.persistScreeningVerdict(
      phoneNumber = simResult.phoneNumber,
      stirShakenStatus = simResult.stirShakenStatus,
      verdict = simResult.verdict,
      timestamp = simResult.timestamp,
    )
    val logs = database.callLogDao().getAllLogsOnce()
    assertEquals(1, logs.size)
    assertEquals(CallDirection.SCREENED_CAUTION, logs.first().direction)
  }

  @Test
  fun groupedHistoryOrdersByMaxTimestampDescWithAttemptCount() {
    val logs =
      listOf(
        CallLogEntity(
          id = 1,
          phoneNumber = "+34 902 111 222",
          direction = CallDirection.BLOCKED,
          timestamp = 1_000L,
          riskLevel = RiskLevel.HIGH,
        ),
        CallLogEntity(
          id = 2,
          phoneNumber = "+44 20 7946 0958",
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = 2_000L,
          riskLevel = RiskLevel.CAUTION,
        ),
        CallLogEntity(
          id = 3,
          phoneNumber = "+34 902 111 222",
          direction = CallDirection.BLOCKED,
          timestamp = 5_000L,
          riskLevel = RiskLevel.HIGH,
        ),
      )

    val groups = groupFilteredHistoryLogs(logs)
    assertEquals(2, groups.size)
    assertEquals("+34 902 111 222", groups[0].phoneNumber)
    assertEquals(2, groups[0].attemptCount)
    assertEquals(5_000L, groups[0].latestTimestamp)
    assertEquals("+44 20 7946 0958", groups[1].phoneNumber)
    assertEquals(1, groups[1].attemptCount)
  }

  @Test
  fun filteringScreenRendersStatsAndGroupedAttemptBadge() {
    val logs =
      listOf(
        CallLogEntity(
          id = 1,
          phoneNumber = "+34 902 104 820",
          direction = CallDirection.BLOCKED,
          timestamp = 1_700_000_005_000L,
          cnapLabel = "Ofertas Fibra",
          classificationSource = "SMART_RULE",
          screeningReason = "Prefix 902 blocked",
          riskLevel = RiskLevel.HIGH,
        ),
        CallLogEntity(
          id = 2,
          phoneNumber = "+34 902 104 820",
          direction = CallDirection.BLOCKED,
          timestamp = 1_700_000_001_000L,
          riskLevel = RiskLevel.HIGH,
        ),
      )

    composeRule.setContent {
      HyperShieldTheme {
        FilteringScreen(
          logs = logs,
          activeTab = FilteredHistoryTab.ALERTS,
          totalBlockedCount = 2,
          totalCautionCount = 0,
          isShieldActive = true,
          onSelectTab = {},
          onMarkSafe = {},
          onReportSpam = {},
          onDeleteLog = {},
          onDeleteGroupLogs = {},
          onClearAllLogs = {},
        )
      }
    }

    val expectedGroupKey = groupFilteredHistoryLogs(logs).first().groupKey
    composeRule.onNodeWithTag("stat_blocked_card").assertIsDisplayed()
    composeRule.onNodeWithTag("stat_suspicious_card").assertIsDisplayed()
    composeRule
      .onNodeWithTag("filtered_attempt_badge_$expectedGroupKey", useUnmergedTree = true)
      .assertIsDisplayed()
  }

  @Test
  fun rulesAndSettingsScreensRenderKeyControlsAndCredits() {
    var deletedNumber = ""
    var addedPresetPattern = ""
    composeRule.setContent {
      HyperShieldTheme {
        RulesAndListsScreen(
          privacySettings = PrivacySettings(),
          reputations =
            listOf(
              SpamReputationEntity(
                normalizedNumber = "34902104820",
                phoneNumber = "+34 902 104 820",
                status = ReputationStatus.SPAM_REPORTED,
                reason = "Telemarketing",
              )
            ),
          rules = emptyList(),
          onUpdatePrivacy = {},
          onAddReputation = { _, _, _ -> },
          onDeleteReputation = { deletedNumber = it },
          onAddRule = { _, pattern, _, _ -> addedPresetPattern = pattern },
          onToggleRule = {},
          onDeleteRule = {},
        )
      }
    }

    composeRule.onNodeWithTag("smart_blocking_card").assertIsDisplayed()
    composeRule.onNodeWithTag("quiet_hours_card").assertIsDisplayed()
    composeRule.onNodeWithTag("reputation_lists_card").assertIsDisplayed()
    composeRule.onNodeWithTag("add_reputation_button").assertIsDisplayed()
    composeRule.onNodeWithTag("delete_reputation_34902104820").assertIsDisplayed()

    composeRule
      .onNodeWithTag("rules_screen_list")
      .performScrollToNode(hasTestTag("custom_rules_card"))
    composeRule.onNodeWithTag("preset_rule_902").performClick()
    assertEquals("902", addedPresetPattern)
    assertEquals("", deletedNumber)
  }

  @Test
  fun settingsScreenRendersRoleBannerAndSimulatorDialog() {
    composeRule.setContent {
      HyperShieldTheme {
        SettingsScreen(
          privacySettings = PrivacySettings(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteringTab = {},
          initialRoleHeldOverride = true,
        )
      }
    }

    composeRule.onNodeWithTag("settings_role_banner_card").assertIsDisplayed()
    composeRule.onNodeWithTag("activate_call_screening_role_button").assertIsDisplayed()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("gemini_api_key_guide_toggle"))
    composeRule.onNodeWithTag("gemini_api_key_guide_toggle").assertIsDisplayed().performClick()
    composeRule
      .onNodeWithTag("gemini_api_key_guide_steps", useUnmergedTree = true)
      .assertIsDisplayed()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("gemini_api_key_get_free_button"))
    composeRule.onNodeWithTag("gemini_api_key_get_free_button").assertIsDisplayed()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("test_ai_filter_button"))
    composeRule.onNodeWithTag("test_ai_filter_button").performClick()
    composeRule.onNodeWithTag("ai_simulator_dialog").assertIsDisplayed()
  }

  @Test
  fun geminiClassifierUsesActiveModelsAndSkipsThoughtParts() {
    val classifier = GeminiCallRiskClassifier(context)
    val candidates = GeminiCallRiskClassifier.SCREENING_MODEL_CANDIDATES
    assertTrue(candidates.isNotEmpty())
    assertTrue(candidates.none { it.modelId.contains("2.5") || it.modelId.contains("2.0") })
    assertEquals("gemini-3.5-flash-lite", candidates.first().modelId)

    val payload = org.json.JSONObject(classifier.buildRestRequestBody("test prompt", thinkingLevel = "minimal"))
    val genConfig = payload.getJSONObject("generationConfig")
    assertEquals("minimal", genConfig.getJSONObject("thinkingConfig").getString("thinkingLevel"))
    assertEquals("application/json", genConfig.getString("responseMimeType"))

    val rawWithThought =
      """
      {
        "candidates": [
          {
            "content": {
              "parts": [
                { "thought": true, "text": "Internal reasoning..." },
                { "text": "{\"riskLevel\":\"HIGH\",\"category\":\"Spam\",\"reason\":\"Telemarketing\"}" }
              ]
            }
          }
        ]
      }
      """
        .trimIndent()
    val extracted = classifier.extractTextFromRestResponse(rawWithThought)
    val parsed = classifier.parseJsonResult(extracted, fromAi = true)
    assertEquals(RiskLevel.HIGH, parsed.riskLevel)
    assertEquals("Spam", parsed.category)
    assertTrue(parsed.fromAi)
  }
}
