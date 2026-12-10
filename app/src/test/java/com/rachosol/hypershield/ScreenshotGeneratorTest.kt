package com.rachosol.hypershield

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GppMaybe
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.style.TextOverflow
import com.github.takahirom.roborazzi.captureRoboImage
import com.rachosol.hypershield.data.local.CallDirection
import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.ReputationStatus
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.RuleAction
import com.rachosol.hypershield.data.local.RuleType
import com.rachosol.hypershield.data.local.SmartBlockRuleEntity
import com.rachosol.hypershield.data.local.SpamReputationEntity
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.ui.AiDiagnosticUiState
import com.rachosol.hypershield.ui.FilteredHistoryTab
import com.rachosol.hypershield.ui.screens.FilteringScreen
import com.rachosol.hypershield.ui.screens.RulesAndListsScreen
import com.rachosol.hypershield.ui.screens.SettingsScreen
import com.rachosol.hypershield.ui.theme.HyperShieldTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "en-w412dp-h915dp-xxhdpi")
class ScreenshotGeneratorTest {

  @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

  private val baseTimestamp = 1_735_689_600_000L

  @Test
  fun capture01FilteringScreen() {
    val sampleLogs =
      listOf(
        CallLogEntity(
          id = 1L,
          phoneNumber = "+34 902 104 820",
          direction = CallDirection.BLOCKED,
          timestamp = baseTimestamp - 3 * 60_000L,
          cnapLabel = "Ofertas Fibra Telecom",
          countryRegion = "Spain (+34)",
          classificationSource = "SMART_RULE",
          screeningReason = "Smart rule: Premium prefix 902/803",
          stirShakenStatus = StirShakenStatus.FAILED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Smart rule: Premium prefix 902/803",
        ),
        CallLogEntity(
          id = 2L,
          phoneNumber = "+34 902 104 820",
          direction = CallDirection.BLOCKED,
          timestamp = baseTimestamp - 28 * 60_000L,
          cnapLabel = "Ofertas Fibra Telecom",
          countryRegion = "Spain (+34)",
          classificationSource = "SMART_RULE",
          screeningReason = "Smart rule: Premium prefix 902/803",
          stirShakenStatus = StirShakenStatus.FAILED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Smart rule: Premium prefix 902/803",
        ),
        CallLogEntity(
          id = 3L,
          phoneNumber = "+44 20 7946 0958",
          direction = CallDirection.SCREENED_CAUTION,
          timestamp = baseTimestamp - 42 * 60_000L,
          cnapLabel = "Global Market Survey",
          countryRegion = "United Kingdom (+44)",
          classificationSource = "LOCAL_HEURISTIC",
          screeningReason = "Suspicious unknown number • possible commercial call",
          stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
          riskLevel = RiskLevel.CAUTION,
          blockReason = "Suspicious unknown number • possible commercial call",
        ),
        CallLogEntity(
          id = 4L,
          phoneNumber = "Private number",
          direction = CallDirection.BLOCKED,
          timestamp = baseTimestamp - 95 * 60_000L,
          countryRegion = "Local / National",
          classificationSource = "HIDDEN_SHIELD",
          screeningReason = "Hidden or private number blocked by HyperShield",
          stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Hidden or private number blocked by HyperShield",
        ),
        CallLogEntity(
          id = 5L,
          phoneNumber = "+34 611 223 344",
          direction = CallDirection.BLOCKED,
          timestamp = baseTimestamp - 160 * 60_000L,
          countryRegion = "Spain (+34)",
          classificationSource = "STIR_SHAKEN",
          screeningReason = "STIR/SHAKEN verification failed (possible spoofing)",
          stirShakenStatus = StirShakenStatus.FAILED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "STIR/SHAKEN verification failed (possible spoofing)",
        ),
      )

    composeRule.setContent {
      HyperShieldTheme(darkTheme = false) {
        PreviewScaffold(selectedTabIndex = 0) {
          FilteringScreen(
            logs = sampleLogs,
            activeTab = FilteredHistoryTab.ALERTS,
            totalBlockedCount = 14,
            totalCautionCount = 5,
            isShieldActive = true,
            hasContactsPermission = true,
            onSelectTab = {},
            onMarkSafe = {},
            onReportSpam = {},
            onDeleteLog = {},
            onDeleteGroupLogs = {},
            onClearAllLogs = {},
          )
        }
      }
    }

    composeRule.waitForIdle()
    composeRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/01_filtering.png")
  }

  @Test
  fun capture02RulesScreen() {
    val sampleReputations =
      listOf(
        SpamReputationEntity(
          normalizedNumber = "34902104820",
          phoneNumber = "+34 902 104 820",
          status = ReputationStatus.SPAM_REPORTED,
          reason = "Telemarketing spam",
          reportCount = 3,
          updatedAt = baseTimestamp - 10 * 60_000L,
        ),
        SpamReputationEntity(
          normalizedNumber = "34612345678",
          phoneNumber = "+34 612 345 678",
          status = ReputationStatus.WHITELISTED,
          reason = "Delivery courier",
          reportCount = 1,
          updatedAt = baseTimestamp - 60 * 60_000L,
        ),
      )
    val sampleRules =
      listOf(
        SmartBlockRuleEntity(
          id = 1L,
          label = "Premium prefix 902/803",
          pattern = "902",
          ruleType = RuleType.PREFIX,
          action = RuleAction.REJECT,
          isEnabled = true,
          hitCount = 12,
        ),
        SmartBlockRuleEntity(
          id = 2L,
          label = "International +44 Telemarketing",
          pattern = "+44",
          ruleType = RuleType.INTERNATIONAL,
          action = RuleAction.SCREEN_CAUTION,
          isEnabled = true,
          hitCount = 4,
        ),
      )

    composeRule.setContent {
      HyperShieldTheme(darkTheme = false) {
        PreviewScaffold(selectedTabIndex = 1) {
          RulesAndListsScreen(
            privacySettings =
              PrivacySettings(
                blockHiddenNumbers = true,
                blockFailedStirShaken = true,
                blockInternationalUnknown = false,
                quietHoursEnabled = true,
                allowContactsInQuietHours = true,
              ),
            reputations = sampleReputations,
            rules = sampleRules,
            onUpdatePrivacy = {},
            onAddReputation = { _, _, _ -> },
            onDeleteReputation = {},
            onAddRule = { _, _, _, _ -> },
            onToggleRule = {},
            onDeleteRule = {},
          )
        }
      }
    }

    composeRule.waitForIdle()
    composeRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/02_rules.png")
  }

  @Test
  fun capture03SettingsScreen() {
    composeRule.setContent {
      HyperShieldTheme(darkTheme = false) {
        PreviewScaffold(selectedTabIndex = 2) {
          SettingsScreen(
            privacySettings =
              PrivacySettings(
                aiScreeningEnabled = true,
                autoBlockHighRisk = true,
                warnMediumRisk = true,
                geminiApiKey = "",
              ),
            aiDiagnosticState = AiDiagnosticUiState.Idle,
            onUpdatePrivacy = {},
            onTestAiScreening = { _, _, _ -> },
            onClearAiDiagnostic = {},
            onOpenFilteringTab = {},
            initialRoleHeldOverride = true,
          )
        }
      }
    }

    composeRule.waitForIdle()
    composeRule.onRoot().captureRoboImage(filePath = "../docs/screenshots/03_settings.png")
  }
}

private data class PreviewNavItem(
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

@Composable
private fun PreviewScaffold(selectedTabIndex: Int, content: @Composable () -> Unit) {
  val items =
    listOf(
      PreviewNavItem(R.string.nav_filtered, Icons.Filled.GppMaybe, Icons.Outlined.GppMaybe),
      PreviewNavItem(R.string.nav_rules, Icons.AutoMirrored.Filled.Rule, Icons.AutoMirrored.Outlined.Rule),
      PreviewNavItem(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings),
    )

  Scaffold(
    containerColor = MaterialTheme.colorScheme.background,
    bottomBar = {
      NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        items.forEachIndexed { index, item ->
          val selected = index == selectedTabIndex
          val label = stringResource(item.labelRes)
          NavigationBarItem(
            selected = selected,
            onClick = {},
            icon = {
              Icon(
                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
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
