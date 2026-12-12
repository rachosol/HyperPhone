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
import com.rachosol.hypershield.data.network.IpqsPhoneReputation
import com.rachosol.hypershield.data.preferences.PrivacyPreferences
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.data.repository.HyperShieldRepository
import com.rachosol.hypershield.data.repository.ScreeningVerdict
import com.rachosol.hypershield.data.repository.groupFilteredHistoryLogs
import com.rachosol.hypershield.service.CallerAlertOverlayService
import com.rachosol.hypershield.service.HyperCallScreeningService
import com.rachosol.hypershield.service.LiveOverlayWindowController
import com.rachosol.hypershield.service.SmsSmishingReceiver
import com.rachosol.hypershield.service.SuspiciousCallAlert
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
      .onNodeWithTag("settings_screen_list")
      .performScrollToNode(hasTestTag("hyperos_overlay_toggle"))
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

    // 2. Fake IPQS client tracking exact API call count
    var apiCalls = 0
    var nextResponse: IpqsPhoneReputation? = highRep
    val fakeIpqsClient =
      object : IpQualityScoreClient(context) {
        override suspend fun lookupPhone(
          normalizedE164: String,
          apiKey: String,
          timeoutMs: Long,
        ): IpqsPhoneReputation? {
          apiCalls++
          assertEquals(IPQS_TIMEOUT_MS, timeoutMs)
          return nextResponse?.copy(normalizedE164 = normalizedE164)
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
}
