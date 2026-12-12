package com.rachosol.hypershield

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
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
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.rachosol.hypershield.ai.configureAppCheck
import com.rachosol.hypershield.service.HyperCallScreeningService
import com.rachosol.hypershield.service.SmsSmishingReceiver
import com.rachosol.hypershield.ui.FilteredHistoryTab
import com.rachosol.hypershield.ui.HyperShieldViewModel
import com.rachosol.hypershield.ui.components.SuspiciousCallAlertDialog
import com.rachosol.hypershield.ui.screens.FilteringScreen
import com.rachosol.hypershield.ui.screens.RulesAndListsScreen
import com.rachosol.hypershield.ui.screens.SettingsScreen
import com.rachosol.hypershield.ui.screens.isCallScreeningRoleHeld
import com.rachosol.hypershield.ui.theme.HyperShieldTheme

const val ROUTE_FILTERING = "filtering"
const val ROUTE_RULES = "rules"
const val ROUTE_SETTINGS = "settings"

private data class NavTab(
  val route: String,
  @StringRes val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

class MainActivity : ComponentActivity() {
  private val openFilteredHistorySignal = mutableStateOf(false)
  private val openSmsAlertsSignal = mutableStateOf(false)

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge()
    checkIncomingIntent(intent)

    setContent {
      HyperShieldTheme {
        HyperShieldRoot(
          openFilteredHistory = openFilteredHistorySignal.value,
          openSmsAlerts = openSmsAlertsSignal.value,
          onConsumedOpenFilteredHistory = {
            openFilteredHistorySignal.value = false
            openSmsAlertsSignal.value = false
          },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    checkIncomingIntent(intent)
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    (application as? HyperShieldApp)?.onLocaleConfigurationChanged(newConfig)
  }

  private fun checkIncomingIntent(intent: Intent?) {
    if (intent?.getBooleanExtra(HyperCallScreeningService.EXTRA_OPEN_FILTERED_HISTORY, false) == true) {
      openFilteredHistorySignal.value = true
    }
    if (intent?.getBooleanExtra(SmsSmishingReceiver.EXTRA_OPEN_SMS_ALERTS, false) == true) {
      openFilteredHistorySignal.value = true
      openSmsAlertsSignal.value = true
    }
  }
}

@Composable
fun HyperShieldRoot(
  viewModel: HyperShieldViewModel = viewModel(),
  openFilteredHistory: Boolean = false,
  openSmsAlerts: Boolean = false,
  onConsumedOpenFilteredHistory: () -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val filteredScreeningLogs by viewModel.filteredScreeningLogs.collectAsStateWithLifecycle()
  val totalBlockedCount by viewModel.totalBlockedCount.collectAsStateWithLifecycle()
  val totalCautionCount by viewModel.totalCautionCount.collectAsStateWithLifecycle()
  val historyTab by viewModel.historyTab.collectAsStateWithLifecycle()
  val spamReputations by viewModel.spamReputations.collectAsStateWithLifecycle()
  val blockRules by viewModel.blockRules.collectAsStateWithLifecycle()
  val privacySettings by viewModel.privacySettings.collectAsStateWithLifecycle()
  val activeReputationCacheCount by viewModel.activeReputationCacheCount.collectAsStateWithLifecycle()
  val pendingSuspiciousCount by viewModel.pendingSuspiciousCount.collectAsStateWithLifecycle()
  val isReevaluatingSuspicious by viewModel.isReevaluatingSuspicious.collectAsStateWithLifecycle()
  val ipqsTestState by viewModel.ipqsTestState.collectAsStateWithLifecycle()
  val suspiciousAlert by viewModel.suspiciousAlert.collectAsStateWithLifecycle()
  val aiDiagnosticState by viewModel.aiDiagnosticState.collectAsStateWithLifecycle()
  val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

  var hasContactsPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  var isRoleHeld by remember { mutableStateOf(isCallScreeningRoleHeld(context)) }

  fun refreshSystemStatus() {
    hasContactsPermission =
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
    isRoleHeld = isCallScreeningRoleHeld(context)
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshSystemStatus()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val minimalPermissions =
    remember {
      buildList {
        add(Manifest.permission.READ_CONTACTS)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          add(Manifest.permission.POST_NOTIFICATIONS)
        }
      }.toTypedArray()
    }

  val permissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
      refreshSystemStatus()
    }

  LaunchedEffect(Unit) {
    refreshSystemStatus()
    val anyMissing =
      minimalPermissions.any {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
      }
    if (anyMissing) {
      permissionLauncher.launch(minimalPermissions)
    }
  }

  LaunchedEffect(statusMessage) {
    val msg = statusMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(msg)
    viewModel.clearStatusMessage()
  }

  val tabs =
    remember {
      listOf(
        NavTab(
          ROUTE_FILTERING,
          R.string.nav_filtered,
          Icons.Filled.GppMaybe,
          Icons.Outlined.GppMaybe,
        ),
        NavTab(
          ROUTE_RULES,
          R.string.nav_rules,
          Icons.AutoMirrored.Filled.Rule,
          Icons.AutoMirrored.Outlined.Rule,
        ),
        NavTab(
          ROUTE_SETTINGS,
          R.string.nav_settings,
          Icons.Filled.Settings,
          Icons.Outlined.Settings,
        ),
      )
    }

  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = navBackStackEntry?.destination?.route

  fun navigateToTab(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  LaunchedEffect(openFilteredHistory, openSmsAlerts) {
    if (openFilteredHistory || openSmsAlerts) {
      if (openSmsAlerts) {
        viewModel.setHistoryTab(FilteredHistoryTab.SMS_ALERTS)
      }
      navigateToTab(ROUTE_FILTERING)
      onConsumedOpenFilteredHistory()
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Row(modifier = Modifier.fillMaxSize()) {
      if (useRail) {
        NavigationRail(
          containerColor = MaterialTheme.colorScheme.surface,
          modifier = Modifier.testTag("navigation_rail"),
        ) {
          tabs.forEach { tab ->
            val selected = currentRoute == tab.route
            val label = stringResource(tab.labelRes)
            NavigationRailItem(
              selected = selected,
              onClick = { navigateToTab(tab.route) },
              icon = {
                Icon(
                  imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                  contentDescription = label,
                )
              },
              label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
              modifier = Modifier.testTag("nav_tab_${tab.route}"),
            )
          }
        }
      }

      Scaffold(
        modifier = Modifier.weight(1f).fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
          if (!useRail) {
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              modifier = Modifier.navigationBarsPadding().testTag("bottom_navigation_bar"),
            ) {
              tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val label = stringResource(tab.labelRes)
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(tab.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                      contentDescription = label,
                    )
                  },
                  label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  modifier = Modifier.testTag("nav_tab_${tab.route}"),
                )
              }
            }
          }
        },
      ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
          NavHost(
            navController = navController,
            startDestination = ROUTE_FILTERING,
          ) {
            composable(ROUTE_FILTERING) {
              FilteringScreen(
                logs = filteredScreeningLogs,
                activeTab = historyTab,
                totalBlockedCount = totalBlockedCount,
                totalCautionCount = totalCautionCount,
                isShieldActive =
                  isRoleHeld ||
                    privacySettings.aiScreeningEnabled ||
                    privacySettings.blockHiddenNumbers ||
                    privacySettings.blockFailedStirShaken,
                hasContactsPermission = hasContactsPermission,
                onRequestContactsPermission = {
                  permissionLauncher.launch(arrayOf(Manifest.permission.READ_CONTACTS))
                },
                onSelectTab = viewModel::setHistoryTab,
                onMarkSafe = { num -> viewModel.markNumberAsSafe(num) },
                onReportSpam = { num -> viewModel.reportNumberAsSpam(num) },
                onDeleteLog = viewModel::deleteCallLog,
                onDeleteGroupLogs = viewModel::deleteCallLogs,
                onClearAllLogs = viewModel::clearAllLogs,
                onOpenSettings = { navigateToTab(ROUTE_SETTINGS) },
                pendingSuspiciousCount = pendingSuspiciousCount,
                isReevaluatingSuspicious = isReevaluatingSuspicious,
                onAnalyzePendingSuspicious = viewModel::reevaluatePendingSuspiciousCalls,
              )
            }

            composable(ROUTE_RULES) {
              RulesAndListsScreen(
                privacySettings = privacySettings,
                reputations = spamReputations,
                rules = blockRules,
                onUpdatePrivacy = viewModel::updatePrivacy,
                onAddReputation = viewModel::addManualReputation,
                onDeleteReputation = viewModel::deleteReputation,
                onAddRule = viewModel::addSmartRule,
                onToggleRule = viewModel::toggleRuleEnabled,
                onDeleteRule = viewModel::deleteRule,
              )
            }

            composable(ROUTE_SETTINGS) {
              SettingsScreen(
                privacySettings = privacySettings,
                aiDiagnosticState = aiDiagnosticState,
                cachedReputationCount = activeReputationCacheCount,
                onClearReputationCache = viewModel::clearReputationCache,
                ipqsTestState = ipqsTestState,
                onTestIpqsKey = viewModel::testIpqsApiKey,
                onClearIpqsTestState = viewModel::clearIpqsTestState,
                onUpdatePrivacy = viewModel::updatePrivacy,
                onTestAiScreening = viewModel::testAiCallScreening,
                onClearAiDiagnostic = viewModel::clearAiDiagnosticState,
                onOpenFilteringTab = { navigateToTab(ROUTE_FILTERING) },
                onSaveSimulatedCall = viewModel::saveSimulatedCallToHistory,
              )
            }
          }
        }
      }
    }

    suspiciousAlert?.let { alert ->
      SuspiciousCallAlertDialog(
        alert = alert,
        onMarkSafe = { viewModel.markNumberAsSafe(alert.phoneNumber) },
        onReportSpam = { viewModel.reportNumberAsSpam(alert.phoneNumber, alert.reason) },
        onDismiss = viewModel::dismissSuspiciousAlert,
      )
    }
  }
}
