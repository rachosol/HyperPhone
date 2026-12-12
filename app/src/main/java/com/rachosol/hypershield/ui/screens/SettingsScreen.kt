package com.rachosol.hypershield.ui.screens

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.service.CallerAlertOverlayService
import com.rachosol.hypershield.ui.AiDiagnosticUiState
import com.rachosol.hypershield.ui.IpqsTestUiState
import com.rachosol.hypershield.ui.components.AiDiagnosticTestDialog
import com.rachosol.hypershield.ui.components.DeveloperCreditsFooterCard
import com.rachosol.hypershield.ui.components.HyperCard
import com.rachosol.hypershield.ui.components.SettingToggleRow
import com.rachosol.hypershield.ui.theme.HyperAmber
import com.rachosol.hypershield.ui.theme.HyperBlue
import com.rachosol.hypershield.ui.theme.HyperEmerald
import com.rachosol.hypershield.ui.theme.HyperRed
import com.rachosol.hypershield.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
  privacySettings: PrivacySettings,
  aiDiagnosticState: AiDiagnosticUiState,
  onUpdatePrivacy: ((PrivacySettings) -> PrivacySettings) -> Unit,
  onTestAiScreening: (String, String?, StirShakenStatus) -> Unit,
  onClearAiDiagnostic: () -> Unit,
  onOpenFilteringTab: () -> Unit,
  onSaveSimulatedCall: () -> Unit = {},
  cachedReputationCount: Int = 0,
  onClearReputationCache: () -> Unit = {},
  ipqsTestState: IpqsTestUiState = IpqsTestUiState.Idle,
  onTestIpqsKey: (String) -> Unit = {},
  onClearIpqsTestState: () -> Unit = {},
  initialRoleHeldOverride: Boolean? = null,
  initialOverlayGrantedOverride: Boolean? = null,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var showAiTestDialog by remember { mutableStateOf(false) }
  var geminiKeyDraft by remember(privacySettings.geminiApiKey) {
    mutableStateOf(privacySettings.geminiApiKey)
  }
  var showGeminiKeyPlain by remember { mutableStateOf(false) }
  var ipqsKeyDraft by remember(privacySettings.ipqsApiKey) {
    mutableStateOf(privacySettings.ipqsApiKey)
  }
  var showIpqsKeyPlain by remember { mutableStateOf(false) }

  var isScreeningRoleHeld by remember {
    mutableStateOf(initialRoleHeldOverride ?: isCallScreeningRoleHeld(context))
  }
  var isOverlayPermissionGranted by remember {
    mutableStateOf(
      initialOverlayGrantedOverride ?: CallerAlertOverlayService.canDrawOverlays(context)
    )
  }

  fun refreshSystemPermissionStates() {
    if (initialRoleHeldOverride == null) {
      isScreeningRoleHeld = isCallScreeningRoleHeld(context)
    }
    if (initialOverlayGrantedOverride == null) {
      isOverlayPermissionGranted = CallerAlertOverlayService.canDrawOverlays(context)
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshSystemPermissionStates()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val roleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      refreshSystemPermissionStates()
    }

  val overlayLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
      refreshSystemPermissionStates()
    }

  LaunchedEffect(Unit) { refreshSystemPermissionStates() }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("settings_screen_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column {
          Text(
            text = stringResource(R.string.settings_screen_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = stringResource(R.string.settings_screen_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Hero Shield Banner + Direct ROLE_CALL_SCREENING Activation Card
      item {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(28.dp))
              .testTag("settings_role_banner_card")
        ) {
          Image(
            painter = painterResource(R.drawable.img_hyper_shield_banner),
            contentDescription = stringResource(R.string.privacy_banner_cd),
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
          )
          Box(
            modifier =
              Modifier.matchParentSize()
                .background(
                  Brush.verticalGradient(
                    listOf(Color(0xD80A1838), Color(0xF00F2557))
                  )
                )
          )
          Column(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = if (isScreeningRoleHeld) Icons.Filled.VerifiedUser else Icons.Filled.Shield,
                contentDescription = null,
                tint = if (isScreeningRoleHeld) HyperEmerald else Color.White,
                modifier = Modifier.size(24.dp),
              )
              Text(
                text =
                  if (isScreeningRoleHeld) stringResource(R.string.privacy_role_active)
                  else stringResource(R.string.privacy_role_ready),
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
              )
            }

            Surface(
              shape = RoundedCornerShape(10.dp),
              color = (if (isScreeningRoleHeld) HyperEmerald else HyperAmber).copy(alpha = 0.22f),
              modifier = Modifier.testTag("screening_role_status_badge"),
            ) {
              Text(
                text =
                  if (isScreeningRoleHeld) stringResource(R.string.default_app_status_default)
                  else stringResource(R.string.default_app_status_not_default),
                style = MaterialTheme.typography.labelMedium,
                color = if (isScreeningRoleHeld) Color(0xFF9BF5D0) else Color(0xFFFFD8A8),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }

            Text(
              text =
                if (isScreeningRoleHeld) stringResource(R.string.privacy_role_active_desc)
                else stringResource(R.string.privacy_role_ready_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.88f),
            )

            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Button(
                onClick = {
                  requestCallScreeningRoleOrSettings(
                    context = context,
                    onLaunchIntent = { intent -> roleLauncher.launch(intent) },
                  )
                },
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = if (isScreeningRoleHeld) HyperEmerald else HyperBlue,
                    contentColor = Color.White,
                  ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("activate_call_screening_role_button"),
              ) {
                Icon(
                  imageVector = if (isScreeningRoleHeld) Icons.Filled.CheckCircle else Icons.Filled.Shield,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.privacy_role_activate_btn))
              }

              OutlinedButton(
                onClick = onOpenFilteringTab,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("settings_open_filtering_button"),
              ) {
                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.privacy_open_history_btn))
              }
            }
          }
        }
      }

      // Optional Gemini AI Engine & Call Screening Simulator
      item {
        HyperCard(modifier = Modifier.testTag("ai_engine_settings_card")) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.Psychology, contentDescription = null, tint = HyperBlue)
            Text(
              text = stringResource(R.string.privacy_ai_section_title),
              style = MaterialTheme.typography.titleMedium,
            )
          }

          SettingToggleRow(
            title = stringResource(R.string.privacy_ai_toggle),
            subtitle = stringResource(R.string.privacy_ai_toggle_desc),
            checked = privacySettings.aiScreeningEnabled,
            testTag = "toggle_ai_screening",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(aiScreeningEnabled = enabled) }
            },
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.privacy_autoblock_high),
            subtitle = stringResource(R.string.privacy_autoblock_high_desc),
            checked = privacySettings.autoBlockHighRisk,
            testTag = "toggle_autoblock_high",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(autoBlockHighRisk = enabled) }
            },
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.privacy_warn_medium),
            subtitle = stringResource(R.string.privacy_warn_medium_desc),
            checked = privacySettings.warnMediumRisk,
            testTag = "toggle_warn_medium",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(warnMediumRisk = enabled) }
            },
          )

          GeminiApiKeySettingsPanel(
            savedApiKey = privacySettings.geminiApiKey,
            draftApiKey = geminiKeyDraft,
            showPlain = showGeminiKeyPlain,
            onDraftChange = { geminiKeyDraft = it },
            onTogglePlain = { showGeminiKeyPlain = !showGeminiKeyPlain },
            onSave = { onUpdatePrivacy { it.copy(geminiApiKey = geminiKeyDraft.trim()) } },
            onClear = {
              geminiKeyDraft = ""
              onUpdatePrivacy { it.copy(geminiApiKey = "") }
            },
          )

          IpqsApiKeySettingsPanel(
            savedApiKey = privacySettings.ipqsApiKey,
            draftApiKey = ipqsKeyDraft,
            showPlain = showIpqsKeyPlain,
            cachedCount = cachedReputationCount,
            testState = ipqsTestState,
            onDraftChange = {
              ipqsKeyDraft = it
              onClearIpqsTestState()
            },
            onTogglePlain = { showIpqsKeyPlain = !showIpqsKeyPlain },
            onSave = {
              onClearIpqsTestState()
              onUpdatePrivacy { it.copy(ipqsApiKey = ipqsKeyDraft.trim()) }
            },
            onClear = {
              ipqsKeyDraft = ""
              onClearIpqsTestState()
              onUpdatePrivacy { it.copy(ipqsApiKey = "") }
            },
            onTestKey = { onTestIpqsKey(ipqsKeyDraft.trim().ifBlank { privacySettings.ipqsApiKey }) },
            onClearCache = onClearReputationCache,
          )

          Button(
            onClick = {
              onClearAiDiagnostic()
              showAiTestDialog = true
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("test_ai_filter_button"),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.privacy_test_ai_btn))
          }
        }
      }

      // HyperOS / MIUI Background Protection Quick Guide
      item {
        HyperCard(modifier = Modifier.testTag("hyperos_guide_card")) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = HyperAmber)
            Text(
              text = stringResource(R.string.hyperos_guide_title),
              style = MaterialTheme.typography.titleMedium,
            )
          }
          Text(
            text = stringResource(R.string.hyperos_guide_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.hyperos_overlay_title),
            subtitle =
              if (isOverlayPermissionGranted) {
                stringResource(R.string.hyperos_overlay_status_granted)
              } else {
                stringResource(R.string.hyperos_overlay_status_missing)
              },
            checked = isOverlayPermissionGranted,
            testTag = "hyperos_overlay_toggle",
            onCheckedChange = {
              openOverlayPermissionSettings(
                context = context,
                onLaunchIntent = { intent -> overlayLauncher.launch(intent) },
              )
            },
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = HyperAmber.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth().testTag("hyperos_overlay_xiaomi_note"),
          ) {
            Text(
              text = stringResource(R.string.hyperos_overlay_xiaomi_note),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = {
                openOverlayPermissionSettings(
                  context = context,
                  onLaunchIntent = { intent -> overlayLauncher.launch(intent) },
                )
              },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("hyperos_overlay_button"),
            ) {
              Icon(Icons.Filled.Layers, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.hyperos_overlay_btn))
            }
            FilledTonalButton(
              onClick = { openHyperOsAutostartSettings(context) },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("hyperos_autostart_button"),
            ) {
              Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.hyperos_autostart_btn))
            }
            OutlinedButton(
              onClick = { openHyperOsBatterySettings(context) },
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.testTag("hyperos_battery_button"),
            ) {
              Icon(
                Icons.Filled.BatteryChargingFull,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.hyperos_battery_btn))
            }
          }
        }
      }

      // Developer Credits Footer Card
      item { DeveloperCreditsFooterCard() }

      item { Spacer(Modifier.height(24.dp)) }
    }
  }

  if (showAiTestDialog) {
    AiDiagnosticTestDialog(
      diagnosticState = aiDiagnosticState,
      onDismiss = {
        showAiTestDialog = false
        onClearAiDiagnostic()
      },
      onRunEvaluation = onTestAiScreening,
      onSaveToHistory = onSaveSimulatedCall,
      onResetDiagnostic = onClearAiDiagnostic,
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeminiApiKeySettingsPanel(
  savedApiKey: String,
  draftApiKey: String,
  showPlain: Boolean,
  onDraftChange: (String) -> Unit,
  onTogglePlain: () -> Unit,
  onSave: () -> Unit,
  onClear: () -> Unit,
) {
  val hasSavedKey = savedApiKey.isNotBlank()
  val isDirty = draftApiKey.trim() != savedApiKey.trim()
  val statusColor = if (hasSavedKey) HyperBlue else HyperEmerald
  val statusText =
    if (hasSavedKey) stringResource(R.string.privacy_gemini_api_key_status_configured)
    else stringResource(R.string.privacy_gemini_api_key_status_offline)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_section"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Key,
          contentDescription = null,
          tint = statusColor,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = stringResource(R.string.privacy_gemini_api_key_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Surface(
        shape = RoundedCornerShape(8.dp),
        color = statusColor.copy(alpha = 0.14f),
        modifier = Modifier.testTag("gemini_api_key_status_badge"),
      ) {
        Text(
          text = statusText,
          style = MaterialTheme.typography.labelSmall,
          color = statusColor,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }

      OutlinedTextField(
        value = draftApiKey,
        onValueChange = onDraftChange,
        label = { Text(stringResource(R.string.privacy_gemini_api_key_hint)) },
        singleLine = true,
        visualTransformation =
          if (showPlain) VisualTransformation.None else PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
        trailingIcon = {
          IconButton(
            onClick = onTogglePlain,
            modifier = Modifier.testTag("gemini_api_key_toggle_visibility"),
          ) {
            Icon(
              imageVector = if (showPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
            )
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input"),
      )

      val context = LocalContext.current
      val studioUrl = stringResource(R.string.gemini_api_key_studio_url)
      var guideExpanded by remember { mutableStateOf(false) }

      Text(
        text = stringResource(R.string.privacy_gemini_api_key_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("gemini_api_key_offline_note"),
      )

      // Collapsible 4-step quick guide for obtaining a free Google AI Studio API Key
      Surface(
        onClick = { guideExpanded = !guideExpanded },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("gemini_api_key_guide_toggle"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = null,
              tint = HyperBlue,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.gemini_api_key_guide_title),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = if (guideExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
              contentDescription = stringResource(R.string.gemini_api_key_guide_title),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }

          AnimatedVisibility(visible = guideExpanded) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 2.dp).testTag("gemini_api_key_guide_steps"),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Text(
                text = stringResource(R.string.gemini_api_key_guide_step_1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.gemini_api_key_guide_step_2),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.gemini_api_key_guide_step_3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.gemini_api_key_guide_step_4),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onSave,
          enabled = isDirty,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("gemini_api_key_save_button"),
        ) {
          Text(stringResource(R.string.action_save))
        }
        FilledTonalButton(
          onClick = { openExternalUrl(context, studioUrl) },
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier.testTag("gemini_api_key_get_free_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.gemini_api_key_get_free_btn))
        }
        if (hasSavedKey || draftApiKey.isNotBlank()) {
          OutlinedButton(
            onClick = onClear,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("gemini_api_key_clear_button"),
          ) {
            Text(stringResource(R.string.privacy_gemini_api_key_clear_btn))
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IpqsApiKeySettingsPanel(
  savedApiKey: String,
  draftApiKey: String,
  showPlain: Boolean,
  cachedCount: Int,
  testState: IpqsTestUiState,
  onDraftChange: (String) -> Unit,
  onTogglePlain: () -> Unit,
  onSave: () -> Unit,
  onClear: () -> Unit,
  onTestKey: () -> Unit,
  onClearCache: () -> Unit,
) {
  val hasSavedKey = savedApiKey.isNotBlank()
  val isDirty = draftApiKey.trim() != savedApiKey.trim()
  val statusColor = if (hasSavedKey) HyperBlue else HyperEmerald
  val statusText =
    if (hasSavedKey) stringResource(R.string.ipqs_api_key_status_configured)
    else stringResource(R.string.ipqs_api_key_status_optional)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("ipqs_api_key_section"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Shield,
          contentDescription = null,
          tint = statusColor,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = stringResource(R.string.ipqs_api_key_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = statusColor.copy(alpha = 0.14f),
          modifier = Modifier.testTag("ipqs_api_key_status_badge"),
        ) {
          Text(
            text = statusText,
            style = MaterialTheme.typography.labelSmall,
            color = statusColor,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = HyperBlue.copy(alpha = 0.12f),
          modifier = Modifier.testTag("ipqs_cache_count_badge"),
        ) {
          Text(
            text = stringResource(R.string.ipqs_cache_30d_badge, cachedCount),
            style = MaterialTheme.typography.labelSmall,
            color = HyperBlue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
          )
        }
      }

      OutlinedTextField(
        value = draftApiKey,
        onValueChange = onDraftChange,
        label = { Text(stringResource(R.string.ipqs_api_key_hint)) },
        singleLine = true,
        visualTransformation =
          if (showPlain) VisualTransformation.None else PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
        trailingIcon = {
          IconButton(
            onClick = onTogglePlain,
            modifier = Modifier.testTag("ipqs_api_key_toggle_visibility"),
          ) {
            Icon(
              imageVector = if (showPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
            )
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("ipqs_api_key_input"),
      )

      val context = LocalContext.current
      val ipqsUrl = stringResource(R.string.ipqs_api_key_signup_url)
      var guideExpanded by remember { mutableStateOf(false) }

      Text(
        text = stringResource(R.string.ipqs_api_key_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        onClick = { guideExpanded = !guideExpanded },
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .testTag("ipqs_api_key_guide_toggle"),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.HelpOutline,
              contentDescription = null,
              tint = HyperBlue,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.ipqs_api_key_guide_title),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            Icon(
              imageVector = if (guideExpanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
              contentDescription = stringResource(R.string.ipqs_api_key_guide_title),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }

          AnimatedVisibility(visible = guideExpanded) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(top = 2.dp).testTag("ipqs_api_key_guide_steps"),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              Text(
                text = stringResource(R.string.ipqs_api_key_guide_step_1),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.ipqs_api_key_guide_step_2),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = stringResource(R.string.ipqs_api_key_guide_step_3),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = HyperAmber.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth().testTag("ipqs_api_key_guide_step_4"),
              ) {
                Text(
                  text = stringResource(R.string.ipqs_api_key_guide_step_4),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                )
              }
            }
          }
        }
      }

      val isTesting = testState is IpqsTestUiState.Loading
      val hasAnyKey = hasSavedKey || draftApiKey.isNotBlank()

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onSave,
          enabled = isDirty,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("ipqs_api_key_save_button"),
        ) {
          Text(stringResource(R.string.action_save))
        }
        FilledTonalButton(
          onClick = onTestKey,
          enabled = !isTesting && hasAnyKey,
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier.testTag("ipqs_test_key_button"),
        ) {
          if (isTesting) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.ipqs_testing_key))
          } else {
            Icon(
              imageVector = Icons.Filled.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.ipqs_test_key_btn))
          }
        }
        OutlinedButton(
          onClick = onClearCache,
          enabled = cachedCount > 0,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("ipqs_clear_cache_button"),
        ) {
          Text(stringResource(R.string.ipqs_clear_cache_btn))
        }
        FilledTonalButton(
          onClick = { openExternalUrl(context, ipqsUrl) },
          shape = RoundedCornerShape(12.dp),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
          modifier = Modifier.testTag("ipqs_api_key_get_free_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.ipqs_api_key_get_free_btn))
        }
        if (hasAnyKey) {
          OutlinedButton(
            onClick = onClear,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("ipqs_api_key_clear_button"),
          ) {
            Text(stringResource(R.string.privacy_gemini_api_key_clear_btn))
          }
        }
      }

      if (testState !is IpqsTestUiState.Idle && testState !is IpqsTestUiState.Loading) {
        val bannerColor = if (testState is IpqsTestUiState.Success) HyperEmerald else HyperRed
        val bannerText =
          when (testState) {
            is IpqsTestUiState.Success -> testState.message
            is IpqsTestUiState.Error -> testState.message
            else -> ""
          }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = bannerColor.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, bannerColor.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth().testTag("ipqs_test_result_banner"),
        ) {
          Text(
            text = bannerText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }
  }
}

internal fun openExternalUrl(context: Context, url: String) {
  try {
    val intent =
      Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    context.startActivity(intent)
  } catch (_: Exception) {
    // Gracefully ignore when no browser activity is installed on the device
  }
}

internal fun isCallScreeningRoleHeld(context: Context): Boolean {
  return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val rm = context.getSystemService(RoleManager::class.java)
    rm?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true
  } else {
    false
  }
}

internal fun requestCallScreeningRoleOrSettings(
  context: Context,
  onLaunchIntent: (Intent) -> Unit,
) {
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
    val rm = context.getSystemService(RoleManager::class.java)
    if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
      val roleIntent = rm.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
      runCatching {
          onLaunchIntent(roleIntent)
          return
        }
    }
  }
  openDefaultAppsSettings(context)
}

internal fun openDefaultAppsSettings(context: Context) {
  val candidates =
    listOf(
      Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
      },
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return
  }
}

internal fun openHyperOsAutostartSettings(context: Context) {
  val candidates =
    listOf(
      Intent().apply {
        component =
          ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
          )
      },
      Intent().apply {
        component =
          ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartActivity",
          )
      },
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
      },
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return
  }
}

internal fun openHyperOsBatterySettings(context: Context) {
  val candidates =
    listOf(
      Intent().apply {
        component =
          ComponentName(
            "com.miui.powerkeeper",
            "com.miui.powerkeeper.ui.HiddenAppsConfigActivity",
          )
        putExtra("package_name", context.packageName)
        putExtra("package_label", context.getString(R.string.app_name))
      },
      Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
      Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
        data = Uri.fromParts("package", context.packageName, null)
      },
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return
  }
}

internal fun openOverlayPermissionSettings(
  context: Context,
  onLaunchIntent: ((Intent) -> Unit)? = null,
) {
  val overlayIntent =
    Intent(
      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
      Uri.parse("package:${context.packageName}"),
    )
  if (onLaunchIntent != null) {
    if (runCatching { onLaunchIntent(overlayIntent) }.isSuccess) return
  } else {
    overlayIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(overlayIntent) }.isSuccess) return
  }

  val fallback =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.fromParts("package", context.packageName, null)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  runCatching { context.startActivity(fallback) }
}
