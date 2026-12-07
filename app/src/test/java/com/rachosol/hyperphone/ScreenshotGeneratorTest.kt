package com.rachosol.hyperphone

import android.telecom.CallAudioState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Contacts
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.style.TextOverflow
import com.rachosol.hyperphone.audio.ActiveRecordingState
import com.rachosol.hyperphone.audio.PlaybackState
import com.rachosol.hyperphone.data.local.CallDirection
import com.rachosol.hyperphone.data.local.CallLogEntity
import com.rachosol.hyperphone.data.local.CallRecordingEntity
import com.rachosol.hyperphone.data.local.RiskLevel
import com.rachosol.hyperphone.data.local.RuleAction
import com.rachosol.hyperphone.data.local.RuleType
import com.rachosol.hyperphone.data.local.SmartBlockRuleEntity
import com.rachosol.hyperphone.data.local.StirShakenStatus
import com.rachosol.hyperphone.data.preferences.AutoRecordMode
import com.rachosol.hyperphone.data.preferences.PrivacySettings
import com.rachosol.hyperphone.service.ActiveInCallUiState
import com.rachosol.hyperphone.service.InCallPhase
import com.rachosol.hyperphone.ui.AiDiagnosticUiState
import com.rachosol.hyperphone.ui.CallLogFilter
import com.rachosol.hyperphone.ui.screens.InCallScreen
import com.rachosol.hyperphone.ui.screens.PrivacyScreen
import com.rachosol.hyperphone.ui.screens.RecentsScreen
import com.rachosol.hyperphone.ui.screens.RecordingsScreen
import com.rachosol.hyperphone.ui.theme.HyperBlue
import com.rachosol.hyperphone.ui.theme.HyperPhoneTheme
import com.github.takahirom.roborazzi.captureRoboImage
import java.io.File
import java.util.Locale
import java.util.TimeZone
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Automated Roborazzi screenshot generator for the 4 README showcase captures:
 * - docs/screenshots/01_home.png
 * - docs/screenshots/02_incall.png
 * - docs/screenshots/03_recordings.png
 * - docs/screenshots/04_settings.png
 *
 * Run with: `./gradlew recordRoborazziDebug` (or `gradle :app:recordRoborazziDebug`).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-rUS-w411dp-h915dp-xhdpi")
class ScreenshotGeneratorTest {

  @get:Rule val composeTestRule = createComposeRule()

  private var previousLocale: Locale? = null
  private var previousTimeZone: TimeZone? = null

  @Before
  fun setUpDeterministicEnvironment() {
    previousLocale = Locale.getDefault()
    previousTimeZone = TimeZone.getDefault()
    Locale.setDefault(Locale.US)
    TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
  }

  @After
  fun tearDownDeterministicEnvironment() {
    previousLocale?.let { Locale.setDefault(it) }
    previousTimeZone?.let { TimeZone.setDefault(it) }
  }

  private fun screenshotFile(fileName: String): File {
    val configuredDir = System.getProperty("roborazzi.output.dir")
    val dir =
      if (!configuredDir.isNullOrBlank()) File(configuredDir)
      else File("../docs/screenshots")
    dir.mkdirs()
    return File(dir, fileName)
  }

  @Test
  fun generate01HomeScreenshot() {
    val sampleLogs =
      listOf(
        CallLogEntity(
          id = 1L,
          phoneNumber = "+34 612 890 421",
          contactName = "Elena Navarro",
          direction = CallDirection.INCOMING,
          timestamp = FIXED_BASE_TIMESTAMP,
          durationSeconds = 312,
          stirShakenStatus = StirShakenStatus.PASSED,
          riskLevel = RiskLevel.SAFE,
          recordingId = 10L,
        ),
        CallLogEntity(
          id = 2L,
          phoneNumber = "+34 902 104 820",
          contactName = "Fiber Promo Offers",
          direction = CallDirection.BLOCKED,
          timestamp = FIXED_BASE_TIMESTAMP - 2_400_000L,
          durationSeconds = 0,
          cnapLabel = "Fiber Promo Offers",
          countryRegion = "Spain (+34)",
          classificationSource = "RULE_BLOCK",
          blockReason = "Blocked by custom prefix rule: Commercial 902",
          stirShakenStatus = StirShakenStatus.FAILED,
          riskLevel = RiskLevel.HIGH,
        ),
        CallLogEntity(
          id = 3L,
          phoneNumber = "+44 20 7946 0958",
          contactName = null,
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = FIXED_BASE_TIMESTAMP - 7_200_000L,
          durationSeconds = 0,
          countryRegion = "United Kingdom (+44)",
          classificationSource = "LOCAL_HEURISTIC",
          screeningReason = "Suspicious unknown international number",
          stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
          riskLevel = RiskLevel.CAUTION,
        ),
        CallLogEntity(
          id = 4L,
          phoneNumber = "+34 655 204 118",
          contactName = "Carlos Mendez",
          direction = CallDirection.OUTGOING,
          timestamp = FIXED_BASE_TIMESTAMP - 14_400_000L,
          durationSeconds = 185,
          stirShakenStatus = StirShakenStatus.PASSED,
          riskLevel = RiskLevel.SAFE,
        ),
        CallLogEntity(
          id = 5L,
          phoneNumber = "+34 699 441 002",
          contactName = "Sofia Morales",
          direction = CallDirection.MISSED,
          timestamp = FIXED_BASE_TIMESTAMP - 28_800_000L,
          durationSeconds = 0,
          stirShakenStatus = StirShakenStatus.PASSED,
          riskLevel = RiskLevel.SAFE,
        ),
      )

    composeTestRule.setContent {
      HyperPhoneTheme(darkTheme = false) {
        ScreenshotPhoneChrome(selectedIndex = 0, showDialpadFab = true) {
          RecentsScreen(
            logs = sampleLogs,
            activeFilter = CallLogFilter.ALL,
            privacySettings = PrivacySettings(aiScreeningEnabled = true),
            onSelectFilter = {},
            onCallNumber = {},
            onOpenDialpad = {},
            onOpenFilteredHistory = {},
            onDeleteLog = {},
            onClearAllLogs = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onRoot().captureRoboImage(file = screenshotFile("01_home.png"))
  }

  @Test
  fun generate02InCallScreenshot() {
    composeTestRule.mainClock.autoAdvance = false
    val activeCall =
      ActiveInCallUiState(
        phoneNumber = "+34 612 890 421",
        callerDisplayName = "Elena Navarro",
        phase = InCallPhase.ACTIVE,
        isOutgoing = false,
        isMuted = false,
        currentAudioRoute = CallAudioState.ROUTE_BLUETOOTH,
        supportedAudioRoutes =
          CallAudioState.ROUTE_EARPIECE or
            CallAudioState.ROUTE_SPEAKER or
            CallAudioState.ROUTE_BLUETOOTH,
        connectedAtMillis = System.currentTimeMillis() - 154_500L,
        canMergeConference = false,
      )
    val activeRecording =
      ActiveRecordingState(
        isRecording = true,
        phoneNumber = "+34 612 890 421",
        contactName = "Elena Navarro",
        elapsedSeconds = 92,
        amplitudes = listOf(0.25f, 0.55f, 0.78f, 0.42f, 0.85f, 0.64f, 0.35f, 0.72f),
        capturedViaAccessibility = true,
      )

    composeTestRule.setContent {
      HyperPhoneTheme(darkTheme = true) {
        InCallScreen(
          callState = activeCall,
          recordingState = activeRecording,
          onAnswer = {},
          onHangup = {},
          onToggleMute = {},
          onToggleSpeakerOrEarpiece = {},
          onSelectAudioRoute = {},
          onSendDtmf = {},
          onToggleHold = {},
          onAddCall = {},
          onMergeConference = {},
          onSwapCalls = {},
          onToggleRecording = {},
        )
      }
    }
    composeTestRule.mainClock.advanceTimeByFrame()
    composeTestRule.mainClock.advanceTimeBy(300L)
    composeTestRule.onRoot().captureRoboImage(file = screenshotFile("02_incall.png"))
  }

  @Test
  fun generate03RecordingsScreenshot() {
    val sampleRecordings =
      listOf(
        CallRecordingEntity(
          id = 10L,
          phoneNumber = "+34 612 890 421",
          contactName = "Elena Navarro",
          filePath = "/data/user/0/com.rachosol.hyperphone/files/recordings/call_01.m4a",
          durationSeconds = 312,
          fileSizeBytes = 2_645_800L,
          timestamp = FIXED_BASE_TIMESTAMP,
          transcript = "Project delivery schedule and final milestone agreement.",
          isProtected = true,
          consentAnnounced = true,
        ),
        CallRecordingEntity(
          id = 11L,
          phoneNumber = "+34 655 204 118",
          contactName = "Carlos Mendez",
          filePath = "/data/user/0/com.rachosol.hyperphone/files/recordings/call_02.m4a",
          durationSeconds = 185,
          fileSizeBytes = 1_580_240L,
          timestamp = FIXED_BASE_TIMESTAMP - 14_400_000L,
          transcript = "Insurance policy confirmation number and renewal summary.",
          isProtected = true,
          consentAnnounced = true,
        ),
        CallRecordingEntity(
          id = 12L,
          phoneNumber = "+34 699 441 002",
          contactName = "Sofia Morales",
          filePath = "/data/user/0/com.rachosol.hyperphone/files/recordings/call_03.m4a",
          durationSeconds = 94,
          fileSizeBytes = 812_400L,
          timestamp = FIXED_BASE_TIMESTAMP - 86_400_000L,
          isProtected = true,
          consentAnnounced = false,
        ),
      )

    val playbackState =
      PlaybackState(
        playingRecordingId = 10L,
        isPlaying = true,
        currentPositionMs = 118_000,
        durationMs = 312_000,
        speed = 1.0f,
        isSpeakerOutput = true,
        isVoiceBoostEnabled = true,
      )

    composeTestRule.setContent {
      HyperPhoneTheme(darkTheme = false) {
        ScreenshotPhoneChrome(selectedIndex = 3, showDialpadFab = false) {
          RecordingsScreen(
            recordings = sampleRecordings,
            recordingState = ActiveRecordingState(isRecording = false),
            playbackState = playbackState,
            privacySettings =
              PrivacySettings(
                autoRecordMode = AutoRecordMode.UNKNOWN_ONLY,
                vaultLockEnabled = true,
                vaultBiometricEnabled = true,
                recordConsentPrompt = true,
              ),
            vaultUnlocked = true,
            onUnlockVault = { true },
            onUnlockVaultWithBiometric = {},
            onLockVault = {},
            onStartRecording = { _, _ -> },
            onStopRecording = {},
            onTogglePlay = {},
            onTogglePlaybackOutput = {},
            onToggleVoiceBoost = {},
            onDisposeRecordingsScreen = {},
            onCycleSpeed = {},
            onSeek = {},
            onDeleteRecording = {},
            onDeleteRecordings = {},
            onShowMessage = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onRoot().captureRoboImage(file = screenshotFile("03_recordings.png"))
  }

  @Test
  fun generate04SettingsScreenshot() {
    val sampleRules =
      listOf(
        SmartBlockRuleEntity(
          id = 1L,
          label = "Commercial 902",
          pattern = "902",
          ruleType = RuleType.PREFIX,
          action = RuleAction.REJECT,
          isEnabled = true,
          hitCount = 14,
        ),
        SmartBlockRuleEntity(
          id = 2L,
          label = "Premium prefix 803",
          pattern = "803",
          ruleType = RuleType.PREFIX,
          action = RuleAction.REJECT,
          isEnabled = true,
          hitCount = 5,
        ),
      )

    composeTestRule.setContent {
      HyperPhoneTheme(darkTheme = false) {
        ScreenshotPhoneChrome(selectedIndex = 4, showDialpadFab = false) {
          PrivacyScreen(
            privacySettings =
              PrivacySettings(
                aiScreeningEnabled = true,
                autoBlockHighRisk = true,
                warnMediumRisk = true,
                blockHiddenNumbers = true,
                blockFailedStirShaken = true,
                blockInternationalUnknown = false,
                quietHoursEnabled = true,
                allowVipInQuietHours = true,
                autoRecordMode = AutoRecordMode.UNKNOWN_ONLY,
                recordConsentPrompt = true,
                geminiApiKey = "",
              ),
            rules = sampleRules,
            aiDiagnosticState = AiDiagnosticUiState.Idle,
            onUpdatePrivacy = {},
            onSetAutoRecordMode = {},
            onAddRule = { _, _, _, _ -> },
            onToggleRule = {},
            onDeleteRule = {},
            onConfigureVaultPin = { _, _ -> },
            onConfigureVaultBiometric = {},
            onBiometricUnavailable = {},
            onTestAiScreening = { _, _, _ -> },
            onClearAiDiagnostic = {},
            onOpenFilteredHistory = {},
          )
        }
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onRoot().captureRoboImage(file = screenshotFile("04_settings.png"))
  }

  private data class ShowcaseNavTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
  )

  @Composable
  private fun ScreenshotPhoneChrome(
    selectedIndex: Int,
    showDialpadFab: Boolean,
    content: @Composable () -> Unit,
  ) {
    val tabs =
      listOf(
        ShowcaseNavTab(R.string.nav_recents, Icons.Filled.Call, Icons.Outlined.Call),
        ShowcaseNavTab(R.string.nav_filtered, Icons.Filled.GppMaybe, Icons.Outlined.GppMaybe),
        ShowcaseNavTab(R.string.nav_contacts, Icons.Filled.Contacts, Icons.Outlined.Contacts),
        ShowcaseNavTab(R.string.nav_recordings, Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
        ShowcaseNavTab(R.string.nav_privacy, Icons.Filled.Shield, Icons.Outlined.Shield),
      )

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      floatingActionButton = {
        if (showDialpadFab) {
          FloatingActionButton(
            onClick = {},
            containerColor = HyperBlue,
            contentColor = MaterialTheme.colorScheme.onPrimary,
          ) {
            Icon(
              imageVector = Icons.Filled.Dialpad,
              contentDescription = stringResource(R.string.cd_dialpad),
            )
          }
        }
      },
      bottomBar = {
        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
          tabs.forEachIndexed { index, tab ->
            val selected = index == selectedIndex
            val label = stringResource(tab.labelRes)
            NavigationBarItem(
              selected = selected,
              onClick = {},
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = label,
                )
              },
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
          }
        }
      },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) { content() }
    }
  }

  companion object {
    // Fixed deterministic UTC timestamp: 2026-05-15 10:30:00 UTC
    private const val FIXED_BASE_TIMESTAMP = 1_778_841_000_000L
  }
}
