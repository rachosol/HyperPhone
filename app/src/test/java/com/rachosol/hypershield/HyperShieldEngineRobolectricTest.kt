package com.rachosol.hypershield

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.telecom.Call
import android.telecom.TelecomManager
import android.view.WindowManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.rachosol.hypershield.ai.GeminiCallRiskClassifier
import com.rachosol.hypershield.ai.SmsSmishingAnalyzer
import com.rachosol.hypershield.ai.SmsSmishingVerdict
import com.rachosol.hypershield.data.local.CallDirection
import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.HyperDatabase
import com.rachosol.hypershield.data.local.PhoneReputationCacheEntity
import com.rachosol.hypershield.data.local.ReputationStatus
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.RuleAction
import com.rachosol.hypershield.data.local.RuleType
import com.rachosol.hypershield.data.local.SpamReputationEntity
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.network.IpQualityScoreClient
import com.rachosol.hypershield.data.network.IpqsLookupResult
import com.rachosol.hypershield.data.network.IpqsPhoneReputation
import com.rachosol.hypershield.data.preferences.PrivacyPreferences
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import com.rachosol.hypershield.data.repository.ScreeningStepOutcome
import com.rachosol.hypershield.data.repository.ScreeningVerdict
import com.rachosol.hypershield.data.repository.groupFilteredHistoryLogs
import com.rachosol.hypershield.service.CallerAlertOverlayService
import com.rachosol.hypershield.service.HyperCallScreeningService
import com.rachosol.hypershield.service.LiveOverlayWindowController
import com.rachosol.hypershield.service.SmsSmishingReceiver
import com.rachosol.hypershield.service.SuspiciousCallAlert
import com.rachosol.hypershield.ui.AiDiagnosticUiState
import com.rachosol.hypershield.ui.FilteredHistoryTab
import com.rachosol.hypershield.ui.IpqsTestUiState
import com.rachosol.hypershield.ui.screens.FilteringScreen
import com.rachosol.hypershield.ui.screens.RulesAndListsScreen
import com.rachosol.hypershield.ui.screens.SettingsScreen
import com.rachosol.hypershield.ui.theme.HyperShieldTheme
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        reputationCacheDao = database.phoneReputationCacheDao(),
        ipqsClient = IpQualityScoreClient(context),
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
        PackageManager.GET_PERMISSIONS or
          PackageManager.GET_SERVICES or
          PackageManager.GET_RECEIVERS,
      )
    val requestedPermissions = pkgInfo.requestedPermissions?.toSet().orEmpty()
    assertTrue(requestedPermissions.contains(Manifest.permission.INTERNET))
    assertTrue(requestedPermissions.contains(Manifest.permission.READ_CONTACTS))
    assertTrue(requestedPermissions.contains(Manifest.permission.POST_NOTIFICATIONS))
    assertTrue(requestedPermissions.contains(Manifest.permission.SYSTEM_ALERT_WINDOW))
    assertTrue(requestedPermissions.contains(Manifest.permission.READ_PHONE_STATE))
    assertTrue(requestedPermissions.contains(Manifest.permission.RECEIVE_SMS))

    // Forbidden dialer / recording / contact-write / SMS-history permissions must be absent
    assertFalse(requestedPermissions.contains(Manifest.permission.WRITE_CONTACTS))
    assertFalse(requestedPermissions.contains(Manifest.permission.CALL_PHONE))
    assertFalse(requestedPermissions.contains(Manifest.permission.RECORD_AUDIO))
    assertFalse(requestedPermissions.contains(Manifest.permission.USE_BIOMETRIC))
    assertFalse(requestedPermissions.contains(Manifest.permission.READ_SMS))

    val serviceNames = pkgInfo.services?.map { it.name }.orEmpty()
    assertTrue(serviceNames.any { it.endsWith("HyperCallScreeningService") })
    assertTrue(serviceNames.any { it.endsWith("CallerAlertOverlayService") })
    assertFalse(serviceNames.any { it.contains("InCallService") })
    assertFalse(serviceNames.any { it.contains("AccessibilityService") })

    val receiverNames = pkgInfo.receivers?.map { it.name }.orEmpty()
    assertTrue(receiverNames.any { it.endsWith("SmsSmishingReceiver") })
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
        cnapDisplayName = null,
      )

    assertTrue(simResult.verdict is ScreeningVerdict.WarnMedium)
    assertTrue(simResult.steps.any { it.stageKey == "LOCAL_HEURISTIC" })
    // Neutral NOT_VERIFIED STIR/SHAKEN status must not clutter the trace
    assertFalse(simResult.steps.any { it.stageKey == "STIR_SHAKEN" })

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
    composeRule.onNodeWithTag("filtering_shield_status_pill").assertIsDisplayed()
    composeRule.onNodeWithTag("filtering_chips_row").assertIsDisplayed()
    composeRule.onNodeWithTag("stat_blocked_card").assertIsDisplayed()
    composeRule.onNodeWithTag("stat_suspicious_card").assertIsDisplayed()
    composeRule.onNodeWithTag("filtered_tab_sms").assertIsDisplayed()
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
    composeRule.onNodeWithTag("toggle_block_suspicious").assertIsDisplayed()
    composeRule
      .onNodeWithTag("rules_screen_list")
      .performScrollToNode(hasTestTag("sms_smishing_shield_card"))
    composeRule.onNodeWithTag("sms_smishing_shield_card").assertIsDisplayed()
    composeRule.onNodeWithTag("toggle_sms_smishing_shield").assertIsDisplayed()
    composeRule
      .onNodeWithTag("rules_screen_list")
      .performScrollToNode(hasTestTag("quiet_hours_card"))
    composeRule.onNodeWithTag("quiet_hours_card").assertIsDisplayed()
    composeRule
      .onNodeWithTag("rules_screen_list")
      .performScrollToNode(hasTestTag("reputation_lists_card"))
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
          cachedReputationCount = 4,
          onClearReputationCache = {},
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
    // Collapse Gemini guide so IPQS panel fits comfortably in the viewport
    composeRule.onNodeWithTag("gemini_api_key_guide_toggle").performClick()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("ipqs_api_key_section"))
    composeRule.onNodeWithTag("ipqs_api_key_section").assertIsDisplayed()
    composeRule.onNodeWithTag("ipqs_cache_count_badge", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("ipqs_api_key_guide_toggle").assertIsDisplayed().performClick()
    composeRule
      .onNodeWithTag("ipqs_api_key_guide_steps", useUnmergedTree = true)
      .assertIsDisplayed()
    composeRule
      .onNodeWithTag("ipqs_api_key_guide_step_4", useUnmergedTree = true)
      .assertExists()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("hyperos_overlay_toggle"))
    composeRule.onNodeWithTag("ipqs_test_key_button").assertExists()
    composeRule.onNodeWithTag("ipqs_clear_cache_button").assertExists()
    composeRule.onNodeWithTag("ipqs_api_key_get_free_button").assertExists()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("hyperos_overlay_toggle"))
    composeRule.onNodeWithTag("hyperos_overlay_toggle").assertIsDisplayed()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("hyperos_overlay_button"))
    composeRule.onNodeWithTag("hyperos_overlay_button").assertIsDisplayed()
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("test_ai_filter_button"))
    composeRule.onNodeWithTag("test_ai_filter_button").performClick()
    composeRule.onNodeWithTag("ai_simulator_dialog").assertIsDisplayed()
  }

  @Test
  fun overlayLayoutParamsIncludeApplicationOverlayAndLockscreenFlags() {
    val params = CallerAlertOverlayService.buildOverlayLayoutParams(context)
    assertEquals(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, params.type)
    assertTrue(params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE != 0)
    @Suppress("DEPRECATION")
    assertTrue(params.flags and WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED != 0)
    @Suppress("DEPRECATION")
    assertTrue(params.flags and WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON != 0)
  }

  @Test
  fun blockSuspiciousCallsToggleRejectsMediumRiskSilentlyAndTriggersOverlay() = runTest {
    // Default (false) -> Medium Risk triggers WarnMedium + live amber overlay (isBlocked = false)
    preferences.updateSettings { it.copy(geminiApiKey = "", blockSuspiciousCalls = false) }
    var overlayEvents = mutableListOf<Pair<SuspiciousCallAlert, Boolean>>()
    var lastResponse: android.telecom.CallScreeningService.CallResponse? = null

    val warnVerdict =
      HyperCallScreeningService.handleIncomingCallScreening(
        repository = repository,
        rawNumber = "+34 902 104 820",
        stirStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplay = "Ofertas Fibra",
        fallbackAllowReason = "Allowed",
        eventTimestamp = 1_700_000_010_000L,
        onPostSuspiciousAlert = {},
        onShowLiveOverlay = { alert, blocked -> overlayEvents.add(alert to blocked) },
        onRespond = { lastResponse = it },
      )
    assertTrue(warnVerdict is ScreeningVerdict.WarnMedium)
    assertFalse(lastResponse?.disallowCall == true)
    assertEquals(1, overlayEvents.size)
    assertFalse(overlayEvents.first().second)

    // Enabled (true) -> Medium Risk is rejected silently + live red overlay (isBlocked = true)
    preferences.updateSettings { it.copy(blockSuspiciousCalls = true) }
    overlayEvents = mutableListOf()
    var blockedNotifFired = false

    val blockVerdict =
      HyperCallScreeningService.handleIncomingCallScreening(
        repository = repository,
        rawNumber = "+34 902 104 820",
        stirStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplay = "Ofertas Fibra",
        fallbackAllowReason = "Allowed",
        eventTimestamp = 1_700_000_020_000L,
        onPostSuspiciousAlert = {},
        onPostBlockedAlert = { blockedNotifFired = true },
        onShowLiveOverlay = { alert, blocked -> overlayEvents.add(alert to blocked) },
        onRespond = { lastResponse = it },
      )
    assertTrue(blockVerdict is ScreeningVerdict.Block)
    assertTrue(lastResponse?.disallowCall == true)
    assertTrue(lastResponse?.rejectCall == true)
    assertTrue(lastResponse?.silenceCall == true)
    assertTrue(blockedNotifFired)
    assertEquals(1, overlayEvents.size)
    assertTrue(overlayEvents.first().second)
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

  @Test
  fun stirShakenHidesNotVerifiedAndElevatesFailedToHighRisk() = runTest {
    // 1. Live overlay hides NOT_VERIFIED badge and renders PASSED / FAILED badges
    val unverifiedOverlay =
      LiveOverlayWindowController.buildOverlayCardView(
        context = context,
        phoneNumber = "+57 601 555 0199",
        riskTitle = "Possible Spam",
        categoryReason = "Carrier label: Llamada con fines publicitarios",
        isBlocked = false,
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        onCloseClick = {},
      )
    assertNull(unverifiedOverlay.findViewWithTag("overlay_stir_badge_not_verified"))
    assertNull(unverifiedOverlay.findViewWithTag("overlay_stir_badge_passed"))
    assertNull(unverifiedOverlay.findViewWithTag("overlay_stir_badge_failed"))

    val passedOverlay =
      LiveOverlayWindowController.buildOverlayCardView(
        context = context,
        phoneNumber = "+1 415 555 0100",
        riskTitle = "Possible Spam",
        categoryReason = "Commercial call",
        isBlocked = false,
        stirShakenStatus = StirShakenStatus.PASSED,
        onCloseClick = {},
      )
    assertNotNull(passedOverlay.findViewWithTag("overlay_stir_badge_passed"))

    val failedOverlay =
      LiveOverlayWindowController.buildOverlayCardView(
        context = context,
        phoneNumber = "+34 611 223 344",
        riskTitle = "High Risk Blocked",
        categoryReason = "Spoofing detected",
        isBlocked = true,
        stirShakenStatus = StirShakenStatus.FAILED,
        onCloseClick = {},
      )
    assertNotNull(failedOverlay.findViewWithTag("overlay_stir_badge_failed"))

    // 2. FAILED always elevates to HIGH risk even when auto-block toggles are off
    preferences.updateSettings {
      it.copy(blockFailedStirShaken = false, autoBlockHighRisk = false, geminiApiKey = "")
    }
    val warnHigh =
      repository.evaluateIncomingCall(
        phoneNumber = "+34 611 223 344",
        stirShakenStatus = StirShakenStatus.FAILED,
      )
    assertTrue(warnHigh is ScreeningVerdict.WarnMedium)
    assertEquals(RiskLevel.HIGH, (warnHigh as ScreeningVerdict.WarnMedium).riskLevel)
    assertEquals("STIR_SHAKEN", warnHigh.source)

    // 3. Compose FilteringScreen hides NOT_VERIFIED and shows PASSED / FAILED
    val logs =
      listOf(
        CallLogEntity(
          id = 10,
          phoneNumber = "+57 601 555 0199",
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = 1_700_000_030_000L,
          stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
          riskLevel = RiskLevel.CAUTION,
        ),
        CallLogEntity(
          id = 11,
          phoneNumber = "+34 611 223 344",
          direction = CallDirection.BLOCKED,
          timestamp = 1_700_000_020_000L,
          stirShakenStatus = StirShakenStatus.FAILED,
          riskLevel = RiskLevel.HIGH,
        ),
        CallLogEntity(
          id = 12,
          phoneNumber = "+1 415 555 0100",
          direction = CallDirection.SCREENED_ALLOWED,
          timestamp = 1_700_000_010_000L,
          stirShakenStatus = StirShakenStatus.PASSED,
          riskLevel = RiskLevel.SAFE,
        ),
      )

    composeRule.setContent {
      HyperShieldTheme {
        FilteringScreen(
          logs = logs,
          activeTab = FilteredHistoryTab.ALL,
          totalBlockedCount = 1,
          totalCautionCount = 1,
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

    composeRule.onNodeWithTag("stir_badge_not_verified", useUnmergedTree = true).assertDoesNotExist()
    composeRule.onNodeWithTag("stir_badge_failed", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("stir_badge_passed", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun carrierCnapRegulatoryLabelsDetectedOfflineAndFromExtras() = runTest {
    // 1. Extraction from callerDisplayName or fallback Bundle extras
    assertEquals(
      "Llamada con fines publicitarios",
      HyperCallScreeningService.extractCarrierDisplayName(
        callerDisplayName = "  Llamada con fines publicitarios  ",
        extras = null,
      ),
    )
    val extras = Bundle().apply { putString(TelecomManager.EXTRA_CALL_SUBJECT, "Alerta de llamada sospechosa") }
    assertEquals(
      "Alerta de llamada sospechosa",
      HyperCallScreeningService.extractCarrierDisplayName(
        callerDisplayName = "",
        extras = extras,
      ),
    )

    // 2. Fraud / Suspicious Alert CNAP -> High Risk (Block) offline without API key
    preferences.updateSettings {
      it.copy(geminiApiKey = "", autoBlockHighRisk = true, blockSuspiciousCalls = false)
    }
    val fraudVerdict =
      repository.evaluateIncomingCall(
        phoneNumber = "+57 310 555 0144",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "Alerta de llamada sospechosa",
      )
    assertTrue(fraudVerdict is ScreeningVerdict.Block)
    assertEquals(RiskLevel.HIGH, (fraudVerdict as ScreeningVerdict.Block).riskLevel)
    assertEquals("CARRIER_CNAP", fraudVerdict.source)
    assertTrue(fraudVerdict.reason.contains("Alerta de llamada sospechosa"))

    // 3. Advertising CNAP -> Medium Risk (WarnMedium when blockSuspiciousCalls = false)
    val adSim =
      repository.simulateIncomingCallEvaluation(
        phoneNumber = "+57 601 555 0199",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "Llamada con fines publicitarios",
      )
    assertTrue(adSim.verdict is ScreeningVerdict.WarnMedium)
    assertEquals("CARRIER_CNAP", (adSim.verdict as ScreeningVerdict.WarnMedium).source)
    assertTrue(adSim.verdict.reason.contains("Llamada con fines publicitarios"))
    assertTrue(adSim.steps.any { it.stageKey == "CARRIER_CNAP" })

    // 4. Advertising CNAP -> Blocked when user enables blockSuspiciousCalls
    preferences.updateSettings { it.copy(blockSuspiciousCalls = true) }
    val adBlocked =
      repository.evaluateIncomingCall(
        phoneNumber = "+57 601 555 0199",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "Llamada con fines publicitarios",
      )
    assertTrue(adBlocked is ScreeningVerdict.Block)
    assertEquals("CARRIER_CNAP", (adBlocked as ScreeningVerdict.Block).source)
  }

  @Test
  fun ipQualityScoreNormalizesParsesCaches30DaysAndPreservesZeroWasteCascade() = runTest {
    // 1. E.164 normalization & JSON parsing
    assertEquals("+573105550144", IpQualityScoreClient.normalizeToE164("310 555 0144"))
    assertEquals("+573105550144", IpQualityScoreClient.normalizeToE164("+57 310-555-0144"))
    assertEquals("+21622555111", IpQualityScoreClient.normalizeToE164("0021622555111"))

    val realClient = IpQualityScoreClient(context)
    val highRep =
      realClient.parseResponseJson(
        "+573001112233",
        """{"success":true,"fraud_score":92,"VOIP":true,"carrier":"VoIP Transit","recent_abuse":true}""",
      )
    assertNotNull(highRep)
    assertEquals(RiskLevel.HIGH, highRep!!.riskLevel)
    assertEquals(92, highRep.fraudScore)
    assertTrue(highRep.isVoip)

    val voipRep =
      realClient.parseResponseJson(
        "+573001112244",
        """{"success":true,"fraud_score":45,"VOIP":true,"carrier":"CloudSIP"}""",
      )
    assertEquals(RiskLevel.CAUTION, voipRep?.riskLevel)

    val cleanRep =
      realClient.parseResponseJson(
        "+573001112255",
        """{"success":true,"fraud_score":10,"VOIP":false,"carrier":"Claro"}""",
      )
    assertEquals(RiskLevel.SAFE, cleanRep?.riskLevel)

    // 2. Fake IPQS client tracking exact API call count & timeout (2,500 ms for CallScreening)
    var apiCalls = 0
    var nextResponse: IpqsPhoneReputation? = highRep
    val fakeIpqsClient =
      object : IpQualityScoreClient(context) {
        override suspend fun lookupPhoneDetailed(
          normalizedE164: String,
          apiKey: String,
          timeoutMs: Long,
        ): IpqsLookupResult {
          apiCalls++
          assertEquals(IPQS_CALL_SCREENING_TIMEOUT_MS, timeoutMs)
          val rep = nextResponse?.copy(normalizedE164 = normalizedE164)
          return if (rep != null) IpqsLookupResult.Success(rep)
          else IpqsLookupResult.Failure("Timeout (${timeoutMs} ms)", isTimeout = true)
        }
      }

    val repoWithIpqs =
      HyperShieldRepository(
        context = context,
        callLogDao = database.callLogDao(),
        ruleDao = database.smartBlockRuleDao(),
        reputationDao = database.spamReputationDao(),
        privacyPreferences = preferences,
        aiClassifier = GeminiCallRiskClassifier(context),
        reputationCacheDao = database.phoneReputationCacheDao(),
        ipqsClient = fakeIpqsClient,
      )

    preferences.updateSettings {
      it.copy(
        ipqsApiKey = "test-ipqs-key-123",
        geminiApiKey = "",
        autoBlockHighRisk = true,
        blockSuspiciousCalls = false,
      )
    }

    // First unknown lookup calls IPQS once and stores 30-day Room cache entry
    val firstVerdict =
      repoWithIpqs.evaluateIncomingCall("+57 300 111 2233", StirShakenStatus.NOT_VERIFIED)
    assertTrue(firstVerdict is ScreeningVerdict.Block)
    assertEquals("IPQUALITYSCORE", (firstVerdict as ScreeningVerdict.Block).source)
    assertEquals(1, apiCalls)

    val cachedEntries = database.phoneReputationCacheDao().getAllOnce()
    assertEquals(1, cachedEntries.size)
    assertEquals("+573001112233", cachedEntries.first().normalizedE164)
    assertEquals(
      IpQualityScoreClient.CACHE_TTL_30_DAYS_MS,
      cachedEntries.first().expiresAt - cachedEntries.first().cachedAt,
    )

    // Second lookup within 30 days hits CACHE_30D with 0 extra API calls!
    val secondVerdict =
      repoWithIpqs.evaluateIncomingCall("+57 300 111 2233", StirShakenStatus.NOT_VERIFIED)
    assertTrue(secondVerdict is ScreeningVerdict.Block)
    assertEquals("CACHE_30D", (secondVerdict as ScreeningVerdict.Block).source)
    assertEquals(1, apiCalls)

    // Expired cache entry triggers a fresh lookup
    database.phoneReputationCacheDao().upsert(
      PhoneReputationCacheEntity(
        normalizedE164 = "+573001112233",
        phoneNumber = "+57 300 111 2233",
        fraudScore = 92,
        isVoip = true,
        carrier = "VoIP Transit",
        riskLevel = RiskLevel.HIGH,
        reason = "Expired entry",
        cachedAt = 1_000L,
        expiresAt = 2_000L,
      )
    )
    nextResponse = cleanRep
    val refreshedVerdict =
      repoWithIpqs.evaluateIncomingCall("+57 300 111 2233", StirShakenStatus.NOT_VERIFIED)
    assertTrue(refreshedVerdict is ScreeningVerdict.Allow)
    assertEquals(2, apiCalls)

    // Zero-waste cascade: Whitelisted, Blacklisted, CNAP, and Wangiri (+216) consume 0 IPQS calls!
    repoWithIpqs.markNumberAsSafe("+57 311 222 3344", "Trusted")
    val safeVerdict =
      repoWithIpqs.evaluateIncomingCall("+57 311 222 3344", StirShakenStatus.NOT_VERIFIED)
    assertTrue(safeVerdict is ScreeningVerdict.Allow)
    assertEquals(2, apiCalls)

    val wangiriVerdict =
      repoWithIpqs.evaluateIncomingCall("+216 22 555 111", StirShakenStatus.NOT_VERIFIED)
    assertTrue(wangiriVerdict is ScreeningVerdict.Block)
    assertEquals("WANGIRI_SHIELD", (wangiriVerdict as ScreeningVerdict.Block).source)
    assertEquals(2, apiCalls)

    val cnapVerdict =
      repoWithIpqs.evaluateIncomingCall(
        phoneNumber = "+57 312 888 9999",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "Alerta de llamada sospechosa",
      )
    assertTrue(cnapVerdict is ScreeningVerdict.Block)
    assertEquals("CARRIER_CNAP", (cnapVerdict as ScreeningVerdict.Block).source)
    assertEquals(2, apiCalls)

    // Timeout / null from IPQS gracefully continues without blocking
    nextResponse = null
    val fallbackVerdict =
      repoWithIpqs.evaluateIncomingCall("+57 315 444 5566", StirShakenStatus.NOT_VERIFIED)
    assertFalse(fallbackVerdict is ScreeningVerdict.Block)
    assertEquals(3, apiCalls)
  }

  @Test
  fun antiSmishingPreFilterJsonParsingAndReceiverWorkWithZeroWaste() = runTest {
    // 1. Local pre-filter skips normal chat SMS (0 AI calls)
    val normal = SmsSmishingAnalyzer.runLocalPreFilter("Hola, nos vemos a las 6pm en la oficina?")
    assertFalse(normal.shouldAnalyze)
    assertFalse(normal.hasSuspiciousUrl)
    assertTrue(normal.matchedKeywords.isEmpty())

    // 2. Local pre-filter detects Colombia lures & risky links
    val parcelScam =
      SmsSmishingAnalyzer.runLocalPreFilter(
        "4-72: Su paquete retenido requiere pago de aduana en https://envios-472.xyz/pagar"
      )
    assertTrue(parcelScam.shouldAnalyze)
    assertTrue(parcelScam.hasSuspiciousUrl)
    assertTrue(parcelScam.matchedKeywords.contains("4-72"))
    assertTrue(parcelScam.matchedKeywords.contains("paquete retenido"))

    val bankScam =
      SmsSmishingAnalyzer.runLocalPreFilter(
        "Nequi alerta: tu cuenta suspendida, actualiza tus datos en bit.ly/nequi-seguro"
      )
    assertTrue(bankScam.shouldAnalyze)
    assertTrue(bankScam.hasSuspiciousUrl)
    assertTrue(bankScam.matchedKeywords.contains("nequi"))
    assertTrue(bankScam.matchedKeywords.contains("cuenta suspendida"))

    // 3. Strict JSON parsing from Gemini smishing response
    val analyzer = SmsSmishingAnalyzer(context, GeminiCallRiskClassifier(context))
    val parsed =
      analyzer.parseSmishingJson(
        """{"is_smishing":true,"risk_level":"HIGH","brand_impersonated":"4-72","reason":"Enlace falso suplantando a 4-72 para robar datos."}""",
        fromAi = true,
      )
    assertTrue(parsed.isSmishing)
    assertEquals(RiskLevel.HIGH, parsed.riskLevel)
    assertEquals("4-72", parsed.brandImpersonated)
    assertTrue(parsed.fromAi)

    // 4. Receiver helper skips when disabled or whitelisted, persists & notifies when enabled
    val fakeAnalyzer =
      object : SmsSmishingAnalyzer(context, GeminiCallRiskClassifier(context)) {
        var calls = 0
        override suspend fun analyzeIncomingSms(
          sender: String,
          body: String,
          geminiApiKey: String,
        ): SmsSmishingVerdict? {
          calls++
          return parsed
        }
      }

    var notifiedCount = 0
    // Disabled -> 0 calls, 0 logs
    SmsSmishingReceiver.processIncomingSmsWithSettings(
      enabled = false,
      geminiApiKey = "fake-key",
      repository = repository,
      analyzer = fakeAnalyzer,
      sender = "890123",
      body = "4-72 paquete retenido https://envios-472.xyz/pagar",
      onNotifySmishing = { notifiedCount++ },
    )
    assertEquals(0, fakeAnalyzer.calls)
    assertEquals(0, notifiedCount)

    // Whitelisted sender -> 0 calls, 0 logs
    repository.markNumberAsSafe("890999", "Official bank alert")
    SmsSmishingReceiver.processIncomingSmsWithSettings(
      enabled = true,
      geminiApiKey = "fake-key",
      repository = repository,
      analyzer = fakeAnalyzer,
      sender = "890999",
      body = "Bancolombia enlace https://ejemplo.xyz",
      onNotifySmishing = { notifiedCount++ },
    )
    assertEquals(0, fakeAnalyzer.calls)
    assertEquals(0, notifiedCount)

    // Enabled + unknown sender -> analyzes, persists SMS_SMISHING_AI to Room, fires alert
    SmsSmishingReceiver.processIncomingSmsWithSettings(
      enabled = true,
      geminiApiKey = "fake-key",
      repository = repository,
      analyzer = fakeAnalyzer,
      sender = "+573009998877",
      body = "4-72 paquete retenido https://envios-472.xyz/pagar",
      timestamp = 1_700_000_050_000L,
      onNotifySmishing = { notifiedCount++ },
    )
    assertEquals(1, fakeAnalyzer.calls)
    assertEquals(1, notifiedCount)

    val persisted = database.callLogDao().getAllLogsOnce()
    assertEquals(1, persisted.size)
    assertEquals(SmsSmishingReceiver.SOURCE_SMS_AI, persisted.first().classificationSource)
    assertEquals("4-72", persisted.first().cnapLabel)
    assertEquals(RiskLevel.HIGH, persisted.first().riskLevel)
  }

  @Test
  fun ipqsEndpointStripsPlusAddsColombiaCountryParamReportsExactErrorAndAutoBlocksVoip() = runTest {
    val realClient = IpQualityScoreClient(context)

    // 1. Endpoint URL strips leading '+', encodes key & phone, adds country[]=CO for Colombian numbers
    val coUrl = realClient.buildEndpointUrl("key+123", "+573001234567")
    assertTrue(
      "URL must strip '+' from phone segment: $coUrl",
      coUrl.contains("/phone/key%2B123/573001234567?"),
    )
    assertFalse("URL must not contain %2B in phone digits: $coUrl", coUrl.contains("%2B57"))
    assertTrue(
      "Colombian numbers must include encoded country[]=CO param: $coUrl",
      coUrl.endsWith("country%5B%5D=CO"),
    )

    val usUrl = realClient.buildEndpointUrl("abc", "+14155550199")
    assertEquals("https://www.ipqualityscore.com/api/json/phone/abc/14155550199", usUrl)

    // 2. Exact IPQS JSON error message is preserved when success=false
    val errOutcome =
      realClient.parseResponseDetailed(
        "+573001234567",
        """{"success":false,"message":"Invalid or unauthorized API key."}""",
      )
    assertTrue(errOutcome is IpqsLookupResult.Failure)
    assertEquals(
      "Invalid or unauthorized API key.",
      (errOutcome as IpqsLookupResult.Failure).errorMessage,
    )

    // 3. Simulator uses 5,000 ms timeout, surfaces exact IPQS message on error, and caches 30d on success
    val observedTimeouts = mutableListOf<Long>()
    var nextOutcome: IpqsLookupResult =
      IpqsLookupResult.Failure("Insufficient credits or invalid key.")
    val fakeIpqs =
      object : IpQualityScoreClient(context) {
        override suspend fun lookupPhoneDetailed(
          normalizedE164: String,
          apiKey: String,
          timeoutMs: Long,
        ): IpqsLookupResult {
          observedTimeouts.add(timeoutMs)
          return nextOutcome
        }
      }

    val repoWithFakeIpqs =
      HyperShieldRepository(
        context = context,
        callLogDao = database.callLogDao(),
        ruleDao = database.smartBlockRuleDao(),
        reputationDao = database.spamReputationDao(),
        privacyPreferences = preferences,
        aiClassifier = GeminiCallRiskClassifier(context),
        reputationCacheDao = database.phoneReputationCacheDao(),
        ipqsClient = fakeIpqs,
      )

    preferences.updateSettings {
      it.copy(
        ipqsApiKey = "my-ipqs-key",
        geminiApiKey = "",
        autoBlockHighRisk = true,
        blockSuspiciousCalls = false,
      )
    }

    val errorSim =
      repoWithFakeIpqs.simulateIncomingCallEvaluation(
        phoneNumber = "+573001234567",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
      )
    assertEquals(listOf(IpQualityScoreClient.IPQS_DIAGNOSTIC_TIMEOUT_MS), observedTimeouts)
    val ipqsErrorStep = errorSim.steps.firstOrNull { it.stageKey == "IPQUALITYSCORE" }
    assertNotNull(ipqsErrorStep)
    assertEquals(ScreeningStepOutcome.ERROR, ipqsErrorStep!!.outcome)
    assertTrue(
      "Step 7 must display exact IPQS error message, got: ${ipqsErrorStep.detail}",
      ipqsErrorStep.detail.contains("Insufficient credits or invalid key."),
    )
    assertEquals(0, database.phoneReputationCacheDao().getAllOnce().size)

    // 4. Valid VoIP response in Simulator saves 30-day cache AND auto-blocks when autoBlockHighRisk=true
    nextOutcome =
      IpqsLookupResult.Success(
        IpqsPhoneReputation(
          normalizedE164 = "+573001234567",
          fraudScore = 62,
          isVoip = true,
          carrier = "CloudSIP",
          riskLevel = RiskLevel.CAUTION,
          reason = "IPQualityScore suspicious VoIP line (score 62/100) (CloudSIP)",
        )
      )
    val voipSim =
      repoWithFakeIpqs.simulateIncomingCallEvaluation(
        phoneNumber = "+573001234567",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
      )
    assertTrue(
      "Suspicious VoIP should auto-block when autoBlockHighRisk=true",
      voipSim.verdict is ScreeningVerdict.Block,
    )
    assertEquals(1, database.phoneReputationCacheDao().getAllOnce().size)

    // 5. testIpqsApiKey uses 5,000 ms timeout and caches valid lookup
    val testOutcome = repoWithFakeIpqs.testIpqsApiKey("my-ipqs-key", "+573009990000")
    assertTrue(testOutcome is IpqsLookupResult.Success)
    assertEquals(IpQualityScoreClient.IPQS_DIAGNOSTIC_TIMEOUT_MS, observedTimeouts.last())
    assertEquals(2, database.phoneReputationCacheDao().getAllOnce().size)
  }

  @Test
  fun reevaluatePendingSuspiciousCallsPromotesConfirmedFraudAndVoipToBlockedAndBlacklist() =
    runTest {
      // Seed 3 suspicious calls:
      // 1) +573001111111 -> IPQS confirms fraud_score=91 -> must move to BLOCKED + Blacklist
      // 2) +573002222222 -> IPQS confirms VoIP=true -> must move to BLOCKED + Blacklist
      // 3) +573003333333 -> IPQS returns clean (score 5) -> stays SCREENED_CAUTION
      // 4) +573004444444 -> Already manually whitelisted -> must be skipped (0 API calls)
      database.callLogDao().insertLog(
        CallLogEntity(
          phoneNumber = "+573001111111",
          contactName = null,
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = 1_700_000_100_000L,
          classificationSource = "LOCAL_HEURISTIC",
          screeningReason = "Suspicious unknown number",
          riskLevel = RiskLevel.CAUTION,
        )
      )
      database.callLogDao().insertLog(
        CallLogEntity(
          phoneNumber = "+573002222222",
          contactName = null,
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = 1_700_000_200_000L,
          classificationSource = "LOCAL_HEURISTIC",
          screeningReason = "Suspicious unknown number",
          riskLevel = RiskLevel.CAUTION,
        )
      )
      database.callLogDao().insertLog(
        CallLogEntity(
          phoneNumber = "+573003333333",
          contactName = null,
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = 1_700_000_300_000L,
          classificationSource = "LOCAL_HEURISTIC",
          screeningReason = "Suspicious unknown number",
          riskLevel = RiskLevel.CAUTION,
        )
      )
      database.callLogDao().insertLog(
        CallLogEntity(
          phoneNumber = "+573004444444",
          contactName = null,
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = 1_700_000_400_000L,
          classificationSource = "LOCAL_HEURISTIC",
          screeningReason = "Already whitelisted later",
          riskLevel = RiskLevel.CAUTION,
        )
      )
      database.spamReputationDao().upsert(
        SpamReputationEntity(
          normalizedNumber = "573004444444",
          phoneNumber = "+573004444444",
          status = ReputationStatus.WHITELISTED,
          reason = "Safe contact",
        )
      )

      val queriedNumbers = mutableListOf<String>()
      val fakeIpqs =
        object : IpQualityScoreClient(context) {
          override suspend fun lookupPhoneDetailed(
            normalizedE164: String,
            apiKey: String,
            timeoutMs: Long,
          ): IpqsLookupResult {
            queriedNumbers.add(normalizedE164)
            assertEquals(IPQS_DIAGNOSTIC_TIMEOUT_MS, timeoutMs)
            return when (normalizedE164) {
              "+573001111111" ->
                IpqsLookupResult.Success(
                  IpqsPhoneReputation(
                    normalizedE164 = normalizedE164,
                    fraudScore = 91,
                    isVoip = false,
                    carrier = "SpamTel",
                    riskLevel = RiskLevel.HIGH,
                    reason = "IPQualityScore high fraud risk (score 91/100)",
                  )
                )
              "+573002222222" ->
                IpqsLookupResult.Success(
                  IpqsPhoneReputation(
                    normalizedE164 = normalizedE164,
                    fraudScore = 60,
                    isVoip = true,
                    carrier = "VoipNet",
                    riskLevel = RiskLevel.CAUTION,
                    reason = "IPQualityScore suspicious VoIP line (score 60/100)",
                  )
                )
              else ->
                IpqsLookupResult.Success(
                  IpqsPhoneReputation(
                    normalizedE164 = normalizedE164,
                    fraudScore = 5,
                    isVoip = false,
                    carrier = "Claro",
                    riskLevel = RiskLevel.SAFE,
                    reason = "IPQualityScore clean reputation (score 5/100)",
                  )
                )
            }
          }
        }

      val repo =
        HyperShieldRepository(
          context = context,
          callLogDao = database.callLogDao(),
          ruleDao = database.smartBlockRuleDao(),
          reputationDao = database.spamReputationDao(),
          privacyPreferences = preferences,
          aiClassifier = GeminiCallRiskClassifier(context),
          reputationCacheDao = database.phoneReputationCacheDao(),
          ipqsClient = fakeIpqs,
        )

      preferences.updateSettings { it.copy(ipqsApiKey = "valid-key", geminiApiKey = "") }

      val summary = repo.reevaluatePendingSuspiciousCalls()
      assertEquals(3, summary.analyzedCount)
      assertEquals(2, summary.movedToBlockedCount)
      assertFalse(queriedNumbers.contains("+573004444444"))

      val updatedLogs = database.callLogDao().getAllLogsOnce().associateBy { it.phoneNumber }
      assertEquals(CallDirection.BLOCKED, updatedLogs["+573001111111"]?.direction)
      assertEquals(RiskLevel.HIGH, updatedLogs["+573001111111"]?.riskLevel)
      assertEquals("IPQUALITYSCORE", updatedLogs["+573001111111"]?.classificationSource)

      assertEquals(CallDirection.BLOCKED, updatedLogs["+573002222222"]?.direction)
      assertEquals(RiskLevel.HIGH, updatedLogs["+573002222222"]?.riskLevel)

      assertEquals(CallDirection.SCREENED_CAUTION, updatedLogs["+573003333333"]?.direction)

      val reps = database.spamReputationDao().getAllOnce().associateBy { it.normalizedNumber }
      assertEquals(ReputationStatus.SPAM_REPORTED, reps["573001111111"]?.status)
      assertEquals(ReputationStatus.SPAM_REPORTED, reps["573002222222"]?.status)
      assertNull(reps["573003333333"])
      assertEquals(3, database.phoneReputationCacheDao().getAllOnce().size)
    }

  @Test
  fun filteringScreenRendersAndTriggersAnalyzePendingSuspiciousButton() {
    var analyzeClicked = false

    composeRule.setContent {
      HyperShieldTheme {
        FilteringScreen(
          logs = emptyList(),
          activeTab = FilteredHistoryTab.ALERTS,
          totalBlockedCount = 1,
          totalCautionCount = 2,
          isShieldActive = true,
          pendingSuspiciousCount = 2,
          isReevaluatingSuspicious = false,
          onAnalyzePendingSuspicious = { analyzeClicked = true },
          onSelectTab = {},
          onMarkSafe = {},
          onReportSpam = {},
          onDeleteLog = {},
          onDeleteGroupLogs = {},
          onClearAllLogs = {},
        )
      }
    }

    composeRule.onNodeWithTag("filtering_top_app_bar").assertIsDisplayed()
    composeRule.onNodeWithTag("main_app_brand_icon", useUnmergedTree = true).assertIsDisplayed()
    composeRule.onNodeWithTag("analyze_pending_suspicious_button").assertIsDisplayed().performClick()
    assertTrue(analyzeClicked)
  }

  @Test
  fun rulesScreenExposesAutoBlockIpqsAiToggleEnabledByDefault() {
    composeRule.setContent {
      HyperShieldTheme {
        RulesAndListsScreen(
          privacySettings = PrivacySettings(),
          reputations = emptyList(),
          rules = emptyList(),
          onUpdatePrivacy = {},
          onAddReputation = { _, _, _ -> },
          onDeleteReputation = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
        )
      }
    }
    composeRule
      .onNodeWithTag("rules_screen_list")
      .performScrollToNode(hasTestTag("toggle_auto_block_high_risk"))
    composeRule.onNodeWithTag("toggle_auto_block_high_risk").assertIsDisplayed()
  }

  @Test
  fun settingsScreenRendersTestIpqsKeyButtonAndDiagnosticResultBanner() {
    var testKeyClicked = false

    composeRule.setContent {
      HyperShieldTheme {
        SettingsScreen(
          privacySettings = PrivacySettings(ipqsApiKey = "demo-key"),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          cachedReputationCount = 3,
          ipqsTestState = IpqsTestUiState.Success("IPQS OK • Score 12/100 • VoIP: No • Cached 30d"),
          onTestIpqsKey = { testKeyClicked = true },
          onUpdatePrivacy = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteringTab = {},
          initialRoleHeldOverride = true,
          initialOverlayGrantedOverride = true,
        )
      }
    }
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("ipqs_test_key_button"))
    composeRule.onNodeWithTag("ipqs_test_key_button").assertIsDisplayed().performClick()
    assertTrue(testKeyClicked)
    composeRule
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("ipqs_test_result_banner"))
    composeRule.onNodeWithTag("ipqs_test_result_banner").assertIsDisplayed()
  }
}
