package com.rachosol.hypershield.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmsFailed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.ReputationStatus
import com.rachosol.hypershield.data.local.RuleAction
import com.rachosol.hypershield.data.local.RuleType
import com.rachosol.hypershield.data.local.SmartBlockRuleEntity
import com.rachosol.hypershield.data.local.SpamReputationEntity
import com.rachosol.hypershield.data.preferences.PrivacySettings
import com.rachosol.hypershield.ui.components.ConfirmDeleteDialog
import com.rachosol.hypershield.ui.components.HyperCard
import com.rachosol.hypershield.ui.components.SettingToggleRow
import com.rachosol.hypershield.ui.theme.HyperAmber
import com.rachosol.hypershield.ui.theme.HyperBlue
import com.rachosol.hypershield.ui.theme.HyperEmerald
import com.rachosol.hypershield.ui.theme.HyperRed
import com.rachosol.hypershield.ui.theme.JetBrainsMono

@Composable
fun RulesAndListsScreen(
  privacySettings: PrivacySettings,
  reputations: List<SpamReputationEntity>,
  rules: List<SmartBlockRuleEntity>,
  onUpdatePrivacy: ((PrivacySettings) -> PrivacySettings) -> Unit,
  onAddReputation: (String, ReputationStatus, String?) -> Unit,
  onDeleteReputation: (String) -> Unit,
  onAddRule: (String, String, RuleType, RuleAction) -> Unit,
  onToggleRule: (SmartBlockRuleEntity) -> Unit,
  onDeleteRule: (Long) -> Unit,
) {
  val context = LocalContext.current
  var showAddRuleDialog by remember { mutableStateOf(false) }
  var showAddReputationDialog by remember { mutableStateOf(false) }
  var pendingDeleteRule by remember { mutableStateOf<SmartBlockRuleEntity?>(null) }
  var pendingDeleteReputation by remember { mutableStateOf<SpamReputationEntity?>(null) }

  var hasSmsPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
        PackageManager.PERMISSION_GRANTED
    )
  }
  val smsPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      hasSmsPermission = granted
      onUpdatePrivacy { it.copy(smsSmishingShieldEnabled = granted) }
    }

  val preset902Label = stringResource(R.string.privacy_preset_902_label)
  val preset803Label = stringResource(R.string.privacy_preset_803_label)

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 680.dp).testTag("rules_screen_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column {
          Text(
            text = stringResource(R.string.rules_screen_title),
            style = MaterialTheme.typography.headlineMedium,
          )
          Text(
            text = stringResource(R.string.rules_screen_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Smart Blocking Toggles
      item {
        HyperCard(modifier = Modifier.testTag("smart_blocking_card")) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.GppBad, contentDescription = null, tint = HyperRed)
            Text(
              text = stringResource(R.string.privacy_smart_blocking_section),
              style = MaterialTheme.typography.titleMedium,
            )
          }
          SettingToggleRow(
            title = stringResource(R.string.privacy_block_hidden),
            subtitle = stringResource(R.string.privacy_block_hidden_desc),
            checked = privacySettings.blockHiddenNumbers,
            testTag = "toggle_block_hidden",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(blockHiddenNumbers = enabled) }
            },
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.privacy_block_stir),
            subtitle = stringResource(R.string.privacy_block_stir_desc),
            checked = privacySettings.blockFailedStirShaken,
            testTag = "toggle_block_stir",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(blockFailedStirShaken = enabled) }
            },
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.privacy_block_intl),
            subtitle = stringResource(R.string.privacy_block_intl_desc),
            checked = privacySettings.blockInternationalUnknown,
            testTag = "toggle_block_intl",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(blockInternationalUnknown = enabled) }
            },
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.rules_autoblock_ipqs_ai_title),
            subtitle = stringResource(R.string.rules_autoblock_ipqs_ai_desc),
            checked = privacySettings.autoBlockHighRisk,
            testTag = "toggle_auto_block_high_risk",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(autoBlockHighRisk = enabled) }
            },
          )
          HorizontalDivider()
          SettingToggleRow(
            title = stringResource(R.string.rules_block_suspicious_title),
            subtitle = stringResource(R.string.rules_block_suspicious_desc),
            checked = privacySettings.blockSuspiciousCalls,
            testTag = "toggle_block_suspicious",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(blockSuspiciousCalls = enabled) }
            },
          )
        }
      }

      // Optional Anti-Smishing SMS Shield
      item {
        HyperCard(modifier = Modifier.testTag("sms_smishing_shield_card")) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.SmsFailed, contentDescription = null, tint = HyperBlue)
            Text(
              text = stringResource(R.string.rules_sms_smishing_section),
              style = MaterialTheme.typography.titleMedium,
            )
          }
          SettingToggleRow(
            title = stringResource(R.string.rules_sms_smishing_title),
            subtitle = stringResource(R.string.rules_sms_smishing_desc),
            checked = privacySettings.smsSmishingShieldEnabled,
            testTag = "toggle_sms_smishing_shield",
            onCheckedChange = { enabled ->
              if (!enabled) {
                onUpdatePrivacy { it.copy(smsSmishingShieldEnabled = false) }
              } else {
                val granted =
                  ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) ==
                    PackageManager.PERMISSION_GRANTED
                hasSmsPermission = granted
                if (granted) {
                  onUpdatePrivacy { it.copy(smsSmishingShieldEnabled = true) }
                } else {
                  smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
                }
              }
            },
          )
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = HyperBlue.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, HyperBlue.copy(alpha = 0.24f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Text(
              text =
                if (privacySettings.smsSmishingShieldEnabled && !hasSmsPermission) {
                  stringResource(R.string.rules_sms_smishing_perm_missing)
                } else {
                  stringResource(R.string.rules_sms_smishing_note)
                },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
        }
      }

      // Smart Quiet Hours
      item {
        HyperCard(modifier = Modifier.testTag("quiet_hours_card")) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Filled.DoNotDisturbOn, contentDescription = null, tint = HyperAmber)
            Text(
              text = stringResource(R.string.privacy_quiet_hours_section),
              style = MaterialTheme.typography.titleMedium,
            )
          }
          SettingToggleRow(
            title = stringResource(R.string.privacy_quiet_hours_enable),
            subtitle =
              stringResource(
                R.string.privacy_quiet_hours_desc,
                privacySettings.quietHoursStartHour,
                privacySettings.quietHoursEndHour,
              ),
            checked = privacySettings.quietHoursEnabled,
            testTag = "toggle_quiet_hours",
            onCheckedChange = { enabled ->
              onUpdatePrivacy { it.copy(quietHoursEnabled = enabled) }
            },
          )
          if (privacySettings.quietHoursEnabled) {
            HorizontalDivider()
            SettingToggleRow(
              title = stringResource(R.string.privacy_allow_contacts_quiet),
              subtitle = stringResource(R.string.privacy_allow_contacts_quiet_desc),
              checked = privacySettings.allowContactsInQuietHours,
              testTag = "toggle_quiet_allow_contacts",
              onCheckedChange = { enabled ->
                onUpdatePrivacy { it.copy(allowContactsInQuietHours = enabled) }
              },
            )
          }
        }
      }

      // Blacklist & Whitelist Management
      item {
        HyperCard(modifier = Modifier.testTag("reputation_lists_card")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Filled.Shield, contentDescription = null, tint = HyperBlue)
              Text(
                text =
                  pluralStringResource(
                    R.plurals.reputation_lists_title,
                    reputations.size,
                    reputations.size,
                  ),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            FilledTonalButton(
              onClick = { showAddReputationDialog = true },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("add_reputation_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(stringResource(R.string.reputation_add_btn))
            }
          }

          if (reputations.isEmpty()) {
            Text(
              text = stringResource(R.string.reputation_empty_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            reputations.forEachIndexed { index, entry ->
              val isSafe = entry.status == ReputationStatus.WHITELISTED
              val accent = if (isSafe) HyperEmerald else HyperRed
              val badgeText =
                if (isSafe) stringResource(R.string.reputation_whitelist_badge)
                else stringResource(R.string.reputation_blacklist_badge)

              if (index > 0) HorizontalDivider()
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = if (isSafe) Icons.Filled.CheckCircle else Icons.Filled.Block,
                  contentDescription = badgeText,
                  tint = accent,
                  modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = entry.phoneNumber,
                    style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
                    fontWeight = FontWeight.SemiBold,
                  )
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = 0.14f)) {
                      Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                    if (entry.reason.isNotBlank()) {
                      Text(
                        text = entry.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                  }
                }
                IconButton(
                  onClick = { pendingDeleteReputation = entry },
                  modifier = Modifier.testTag("delete_reputation_${entry.normalizedNumber}"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }

      // Custom Prefix & Number Rules
      item {
        HyperCard(modifier = Modifier.testTag("custom_rules_card")) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(1f),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.AutoMirrored.Filled.Rule, contentDescription = null, tint = HyperBlue)
              Text(
                text =
                  pluralStringResource(R.plurals.privacy_custom_rules_title, rules.size, rules.size),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            FilledTonalButton(
              onClick = { showAddRuleDialog = true },
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
              modifier = Modifier.testTag("add_smart_rule_button"),
            ) {
              Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text(stringResource(R.string.privacy_new_rule_btn))
            }
          }

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
              AssistChip(
                onClick = { onAddRule(preset902Label, "902", RuleType.PREFIX, RuleAction.REJECT) },
                label = { Text(stringResource(R.string.privacy_preset_902_chip)) },
                modifier = Modifier.testTag("preset_rule_902"),
              )
            }
            item {
              AssistChip(
                onClick = { onAddRule(preset803Label, "803", RuleType.PREFIX, RuleAction.REJECT) },
                label = { Text(stringResource(R.string.privacy_preset_803_chip)) },
                modifier = Modifier.testTag("preset_rule_803"),
              )
            }
          }

          rules.forEachIndexed { idx, rule ->
            if (idx > 0) HorizontalDivider()
            val ruleTypeLabel =
              when (rule.ruleType) {
                RuleType.PREFIX -> stringResource(R.string.rule_type_prefix)
                RuleType.EXACT -> stringResource(R.string.rule_type_exact)
                RuleType.INTERNATIONAL -> stringResource(R.string.rule_type_international)
              }
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = rule.label,
                  style = MaterialTheme.typography.bodyLarge,
                  fontWeight = FontWeight.SemiBold,
                )
                Text(
                  text =
                    pluralStringResource(
                      R.plurals.privacy_rule_hits,
                      rule.hitCount,
                      ruleTypeLabel,
                      rule.pattern,
                      rule.hitCount,
                    ),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = rule.isEnabled,
                onCheckedChange = { onToggleRule(rule) },
                modifier = Modifier.testTag("toggle_rule_${rule.id}"),
              )
              IconButton(
                onClick = { pendingDeleteRule = rule },
                modifier = Modifier.testTag("delete_rule_${rule.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = stringResource(R.string.privacy_delete_rule_cd),
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      item { Spacer(Modifier.height(24.dp)) }
    }
  }

  if (showAddReputationDialog) {
    AddReputationDialog(
      onDismiss = { showAddReputationDialog = false },
      onConfirm = { number, status, note ->
        onAddReputation(number, status, note)
        showAddReputationDialog = false
      },
    )
  }

  if (showAddRuleDialog) {
    AddSmartRuleDialog(
      onDismiss = { showAddRuleDialog = false },
      onConfirm = { label, pattern, type, action ->
        onAddRule(label, pattern, type, action)
        showAddRuleDialog = false
      },
    )
  }

  pendingDeleteRule?.let { rule ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_rule_msg, rule.label),
      onConfirm = {
        onDeleteRule(rule.id)
        pendingDeleteRule = null
      },
      onDismiss = { pendingDeleteRule = null },
    )
  }

  pendingDeleteReputation?.let { entry ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_reputation_msg, entry.phoneNumber),
      onConfirm = {
        onDeleteReputation(entry.normalizedNumber)
        pendingDeleteReputation = null
      },
      onDismiss = { pendingDeleteReputation = null },
    )
  }
}

@Composable
private fun AddReputationDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, ReputationStatus, String?) -> Unit,
) {
  var number by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var selectedStatus by remember { mutableStateOf(ReputationStatus.SPAM_REPORTED) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.reputation_add_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = number,
          onValueChange = { number = it },
          label = { Text(stringResource(R.string.reputation_number_label)) },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
          modifier = Modifier.fillMaxWidth().testTag("reputation_number_input"),
        )
        OutlinedTextField(
          value = note,
          onValueChange = { note = it },
          label = { Text(stringResource(R.string.reputation_reason_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("reputation_note_input"),
        )
        Text(
          text = stringResource(R.string.reputation_list_type_label),
          style = MaterialTheme.typography.labelLarge,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = selectedStatus == ReputationStatus.SPAM_REPORTED,
            onClick = { selectedStatus = ReputationStatus.SPAM_REPORTED },
            label = { Text(stringResource(R.string.reputation_blacklist_badge)) },
            modifier = Modifier.testTag("reputation_type_blacklist"),
          )
          FilterChip(
            selected = selectedStatus == ReputationStatus.WHITELISTED,
            onClick = { selectedStatus = ReputationStatus.WHITELISTED },
            label = { Text(stringResource(R.string.reputation_whitelist_badge)) },
            modifier = Modifier.testTag("reputation_type_whitelist"),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(number.trim(), selectedStatus, note.trim().ifBlank { null }) },
        enabled = number.isNotBlank(),
        modifier = Modifier.testTag("reputation_save_button"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
private fun AddSmartRuleDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, String, RuleType, RuleAction) -> Unit,
) {
  var label by remember { mutableStateOf("") }
  var pattern by remember { mutableStateOf("") }
  var selectedType by remember { mutableStateOf(RuleType.PREFIX) }
  var selectedAction by remember { mutableStateOf(RuleAction.REJECT) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.rule_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text(stringResource(R.string.rule_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rule_label_input"),
        )
        OutlinedTextField(
          value = pattern,
          onValueChange = { pattern = it },
          label = {
            Text(
              when (selectedType) {
                RuleType.PREFIX -> stringResource(R.string.rule_pattern_prefix)
                RuleType.EXACT -> stringResource(R.string.rule_pattern_exact)
                RuleType.INTERNATIONAL -> stringResource(R.string.rule_pattern_intl)
              }
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rule_pattern_input"),
        )
        Text(stringResource(R.string.rule_match_type), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(RuleType.entries) { type ->
            FilterChip(
              selected = selectedType == type,
              onClick = { selectedType = type },
              label = {
                Text(
                  when (type) {
                    RuleType.PREFIX -> stringResource(R.string.rule_type_prefix)
                    RuleType.EXACT -> stringResource(R.string.rule_type_exact)
                    RuleType.INTERNATIONAL -> stringResource(R.string.rule_type_international)
                  }
                )
              },
            )
          }
        }
        Text(stringResource(R.string.rule_action_label), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(RuleAction.entries) { action ->
            FilterChip(
              selected = selectedAction == action,
              onClick = { selectedAction = action },
              label = {
                Text(
                  when (action) {
                    RuleAction.REJECT -> stringResource(R.string.rule_action_reject)
                    RuleAction.SCREEN_CAUTION -> stringResource(R.string.rule_action_caution)
                    RuleAction.ALLOW -> stringResource(R.string.rule_action_allow)
                  }
                )
              },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(label, pattern, selectedType, selectedAction) },
        enabled = label.isNotBlank() && pattern.isNotBlank(),
        modifier = Modifier.testTag("rule_save_button"),
      ) {
        Text(stringResource(R.string.rule_save_btn))
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}
