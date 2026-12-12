package com.rachosol.hypershield.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SmsFailed
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rachosol.hypershield.R
import com.rachosol.hypershield.data.local.CallDirection
import com.rachosol.hypershield.data.local.CallLogEntity
import com.rachosol.hypershield.data.local.RiskLevel
import com.rachosol.hypershield.data.local.StirShakenStatus
import com.rachosol.hypershield.data.repository.FilteredHistoryGroup
import com.rachosol.hypershield.data.repository.groupFilteredHistoryLogs
import com.rachosol.hypershield.ui.FilteredHistoryTab
import com.rachosol.hypershield.ui.components.ConfirmDeleteDialog
import com.rachosol.hypershield.ui.components.HyperCard
import com.rachosol.hypershield.ui.components.StirShakenBadge
import com.rachosol.hypershield.ui.components.formatTimestamp
import com.rachosol.hypershield.ui.theme.HyperAmber
import com.rachosol.hypershield.ui.theme.HyperBlue
import com.rachosol.hypershield.ui.theme.HyperEmerald
import com.rachosol.hypershield.ui.theme.HyperRed
import com.rachosol.hypershield.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilteringScreen(
  logs: List<CallLogEntity>,
  activeTab: FilteredHistoryTab,
  totalBlockedCount: Int,
  totalCautionCount: Int,
  isShieldActive: Boolean,
  hasContactsPermission: Boolean = true,
  onRequestContactsPermission: () -> Unit = {},
  onSelectTab: (FilteredHistoryTab) -> Unit,
  onMarkSafe: (String) -> Unit,
  onReportSpam: (String) -> Unit,
  onDeleteLog: (Long) -> Unit,
  onDeleteGroupLogs: (List<Long>) -> Unit,
  onClearAllLogs: () -> Unit,
  onOpenSettings: () -> Unit = {},
  pendingSuspiciousCount: Int = 0,
  isReevaluatingSuspicious: Boolean = false,
  onAnalyzePendingSuspicious: () -> Unit = {},
) {
  val groupedLogs = remember(logs) { groupFilteredHistoryLogs(logs) }
  var selectedGroupKey by remember { mutableStateOf<String?>(null) }
  val selectedGroup = remember(groupedLogs, selectedGroupKey) {
    groupedLogs.firstOrNull { it.groupKey == selectedGroupKey }
  }
  var pendingDeleteGroup by remember { mutableStateOf<FilteredHistoryGroup?>(null) }
  var pendingDeleteSingleLog by remember { mutableStateOf<CallLogEntity?>(null) }
  var showConfirmClearAll by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 680.dp)) {
      FilteringTopAppBar(
        showClearAll = logs.isNotEmpty(),
        onClearAllClick = { showConfirmClearAll = true },
      )
      LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth().testTag("filtering_screen_list"),
        contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            ShieldStatusPill(
              isActive = isShieldActive,
              onClick = onOpenSettings,
            )
          }
        }

      if (!hasContactsPermission) {
        item {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = HyperBlue.copy(alpha = 0.08f),
            border = BorderStroke(1.dp, HyperBlue.copy(alpha = 0.25f)),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("contacts_permission_banner"),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Contacts,
                contentDescription = null,
                tint = HyperBlue,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = stringResource(R.string.filtering_contacts_perm_banner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              FilledTonalButton(
                onClick = onRequestContactsPermission,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("grant_contacts_permission_button"),
              ) {
                Text(
                  text = stringResource(R.string.filtering_grant_btn),
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          ScreeningStatCard(
            label = stringResource(R.string.filtered_stat_blocked),
            count = totalBlockedCount,
            color = HyperRed,
            icon = Icons.Filled.Block,
            modifier = Modifier.weight(1f).testTag("stat_blocked_card"),
          )
          ScreeningStatCard(
            label = stringResource(R.string.filtered_stat_suspicious),
            count = totalCautionCount,
            color = HyperAmber,
            icon = Icons.Filled.GppMaybe,
            modifier = Modifier.weight(1f).testTag("stat_suspicious_card"),
          )
        }
      }

      if (pendingSuspiciousCount > 0 || isReevaluatingSuspicious) {
        item {
          FilledTonalButton(
            onClick = onAnalyzePendingSuspicious,
            enabled = !isReevaluatingSuspicious,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 16.dp)
                .testTag("analyze_pending_suspicious_button"),
          ) {
            if (isReevaluatingSuspicious) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.filtering_analyzing_pending),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            } else {
              Icon(
                imageVector = Icons.Filled.Psychology,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.filtering_analyze_pending_btn, pendingSuspiciousCount),
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      item {
        LazyRow(
          modifier = Modifier.fillMaxWidth().testTag("filtering_chips_row"),
          contentPadding = PaddingValues(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item {
            FilterChip(
              selected = activeTab == FilteredHistoryTab.ALERTS,
              onClick = { onSelectTab(FilteredHistoryTab.ALERTS) },
              label = {
                Text(
                  text = stringResource(R.string.filtered_tab_alerts),
                  softWrap = false,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("filtered_tab_alerts"),
            )
          }
          item {
            FilterChip(
              selected = activeTab == FilteredHistoryTab.SMS_ALERTS,
              onClick = { onSelectTab(FilteredHistoryTab.SMS_ALERTS) },
              label = {
                Text(
                  text = stringResource(R.string.filtered_tab_sms_alerts),
                  softWrap = false,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("filtered_tab_sms"),
            )
          }
          item {
            FilterChip(
              selected = activeTab == FilteredHistoryTab.BLOCKED,
              onClick = { onSelectTab(FilteredHistoryTab.BLOCKED) },
              label = {
                Text(
                  text = stringResource(R.string.filtered_tab_blocked),
                  softWrap = false,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("filtered_tab_blocked"),
            )
          }
          item {
            FilterChip(
              selected = activeTab == FilteredHistoryTab.CAUTION,
              onClick = { onSelectTab(FilteredHistoryTab.CAUTION) },
              label = {
                Text(
                  text = stringResource(R.string.filtered_tab_suspicious),
                  softWrap = false,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("filtered_tab_caution"),
            )
          }
          item {
            FilterChip(
              selected = activeTab == FilteredHistoryTab.SAFE,
              onClick = { onSelectTab(FilteredHistoryTab.SAFE) },
              label = {
                Text(
                  text = stringResource(R.string.filtered_tab_safe),
                  softWrap = false,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("filtered_tab_safe"),
            )
          }
          item {
            FilterChip(
              selected = activeTab == FilteredHistoryTab.ALL,
              onClick = { onSelectTab(FilteredHistoryTab.ALL) },
              label = {
                Text(
                  text = stringResource(R.string.filter_all),
                  softWrap = false,
                  maxLines = 1,
                )
              },
              modifier = Modifier.testTag("filtered_tab_all"),
            )
          }
        }
      }

      if (groupedLogs.isEmpty()) {
        item {
          HyperCard(
            modifier = Modifier.padding(horizontal = 16.dp).testTag("filtered_empty_card")
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.VerifiedUser,
                contentDescription = null,
                tint = HyperBlue,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = stringResource(R.string.filtered_empty_title),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = stringResource(R.string.filtered_empty_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(groupedLogs, key = { it.groupKey }) { group ->
          Box(modifier = Modifier.padding(horizontal = 16.dp)) {
            GroupedScreeningCard(
              group = group,
              onClick = { selectedGroupKey = group.groupKey },
              onDeleteGroup = { pendingDeleteGroup = group },
            )
          }
        }
      }

      item { Spacer(Modifier.height(24.dp)) }
      }
    }
  }

  selectedGroup?.let { group ->
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { selectedGroupKey = null },
      sheetState = sheetState,
      modifier = Modifier.testTag("filtered_group_detail_sheet"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = group.displayName ?: group.phoneNumber,
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = group.phoneNumber,
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!group.countryRegion.isNullOrBlank()) {
              Text(
                text = group.countryRegion,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (group.latestEvent.stirShakenStatus != StirShakenStatus.NOT_VERIFIED) {
              Spacer(Modifier.height(4.dp))
              StirShakenBadge(status = group.latestEvent.stirShakenStatus)
            }
          }
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = HyperBlue.copy(alpha = 0.14f),
          ) {
            Text(
              text =
                pluralStringResource(
                  R.plurals.filtered_attempts_count,
                  group.attemptCount,
                  group.attemptCount,
                ),
              style = MaterialTheme.typography.labelMedium,
              color = HyperBlue,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { onMarkSafe(group.phoneNumber) },
            colors = ButtonDefaults.buttonColors(containerColor = HyperEmerald),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("sheet_mark_safe_btn"),
          ) {
            Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.action_mark_safe),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = { onReportSpam(group.phoneNumber) },
            colors = ButtonDefaults.outlinedButtonColors(contentColor = HyperRed),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("sheet_report_spam_btn"),
          ) {
            Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.action_block),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        HorizontalDivider()

        Text(
          text = stringResource(R.string.filtered_sheet_title),
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.SemiBold,
        )

        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(300.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(group.events, key = { it.id }) { event ->
            TimelineEventRow(
              log = event,
              onDelete = { pendingDeleteSingleLog = event },
            )
          }
        }

        Spacer(Modifier.height(12.dp))
      }
    }
  }

  pendingDeleteGroup?.let { group ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message =
        stringResource(
          R.string.filtered_delete_group_msg,
          group.attemptCount,
          group.displayName ?: group.phoneNumber,
        ),
      onConfirm = {
        onDeleteGroupLogs(group.events.map { it.id })
        if (selectedGroupKey == group.groupKey) selectedGroupKey = null
        pendingDeleteGroup = null
      },
      onDismiss = { pendingDeleteGroup = null },
    )
  }

  pendingDeleteSingleLog?.let { log ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_single_msg),
      onConfirm = {
        onDeleteLog(log.id)
        pendingDeleteSingleLog = null
      },
      onDismiss = { pendingDeleteSingleLog = null },
    )
  }

  if (showConfirmClearAll) {
    ConfirmDeleteDialog(
      title = stringResource(R.string.recents_clear_logs),
      message = stringResource(R.string.confirm_delete_single_msg),
      onConfirm = {
        onClearAllLogs()
        showConfirmClearAll = false
      },
      onDismiss = { showConfirmClearAll = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilteringTopAppBar(
  showClearAll: Boolean,
  onClearAllClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  TopAppBar(
    modifier = modifier.testTag("filtering_top_app_bar"),
    windowInsets = WindowInsets(0, 0, 0, 0),
    colors =
      TopAppBarDefaults.topAppBarColors(
        containerColor = Color.Transparent,
        titleContentColor = MaterialTheme.colorScheme.onBackground,
        actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
      ),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Image(
          painter = painterResource(R.drawable.hyper_icon_fg),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier =
            Modifier.size(28.dp)
              .clip(CircleShape)
              .border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = CircleShape,
              )
              .testTag("main_app_brand_icon"),
        )
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    },
    actions = {
      if (showClearAll) {
        IconButton(
          onClick = onClearAllClick,
          modifier = Modifier.testTag("filtering_clear_all_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.DeleteSweep,
            contentDescription = stringResource(R.string.recents_clear_logs),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    },
  )
}

@Composable
private fun ShieldStatusPill(
  isActive: Boolean,
  onClick: () -> Unit,
) {
  val accent = if (isActive) HyperEmerald else HyperAmber
  val label =
    if (isActive) stringResource(R.string.recents_shield_active)
    else stringResource(R.string.recents_shield_paused)
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(14.dp),
    color = accent.copy(alpha = 0.12f),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
    modifier = Modifier.testTag("filtering_shield_status_pill"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.Shield,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        color = accent,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Clip,
      )
    }
  }
}

@Composable
private fun ScreeningStatCard(
  label: String,
  count: Int,
  color: Color,
  icon: ImageVector,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(22.dp),
    color = color.copy(alpha = 0.10f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.30f)),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier = Modifier.size(38.dp).clip(CircleShape).background(color.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
      }
      Column {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
          color = color,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun GroupedScreeningCard(
  group: FilteredHistoryGroup,
  onClick: () -> Unit,
  onDeleteGroup: () -> Unit,
) {
  val latest = group.latestEvent
  val isSmsAlert = latest.classificationSource?.startsWith("SMS_SMISHING") == true
  val isBlocked = latest.direction == CallDirection.BLOCKED || latest.riskLevel == RiskLevel.HIGH
  val isCaution =
    !isBlocked &&
      (latest.direction == CallDirection.SCREENED_CAUTION || latest.riskLevel == RiskLevel.CAUTION)

  val accentColor =
    when {
      isBlocked -> HyperRed
      isCaution -> HyperAmber
      else -> HyperEmerald
    }
  val riskLabel =
    when {
      isSmsAlert -> stringResource(R.string.sms_smishing_badge)
      isBlocked -> stringResource(R.string.risk_high_badge)
      isCaution -> stringResource(R.string.risk_medium_badge)
      else -> stringResource(R.string.risk_low_badge)
    }
  val reasonText = latest.screeningReason ?: latest.blockReason

  HyperCard(
    onClick = onClick,
    modifier = Modifier.testTag("filtered_group_card_${group.groupKey}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier.size(42.dp).clip(CircleShape).background(accentColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            when {
              isSmsAlert -> Icons.Filled.SmsFailed
              isBlocked -> Icons.Filled.Block
              isCaution -> Icons.Filled.GppMaybe
              else -> Icons.Filled.VerifiedUser
            },
          contentDescription = riskLabel,
          tint = accentColor,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = group.displayName ?: group.phoneNumber,
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = accentColor.copy(alpha = 0.14f),
            modifier = Modifier.testTag("filtered_attempt_badge_${group.groupKey}"),
          ) {
            Text(
              text =
                pluralStringResource(
                  R.plurals.filtered_attempts_count,
                  group.attemptCount,
                  group.attemptCount,
                ),
              style = MaterialTheme.typography.labelSmall,
              color = accentColor,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
          }
        }

        if (group.displayName != null) {
          Text(
            text = group.phoneNumber,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(shape = RoundedCornerShape(8.dp), color = accentColor.copy(alpha = 0.12f)) {
            Text(
              text = riskLabel,
              style = MaterialTheme.typography.labelSmall,
              color = accentColor,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(
            text = formatTimestamp(group.latestTimestamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      IconButton(
        onClick = onDeleteGroup,
        modifier = Modifier.testTag("delete_filtered_group_${group.groupKey}"),
      ) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = stringResource(R.string.cd_delete_log),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (!reasonText.isNullOrBlank()) {
      Text(
        text = reasonText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
    }

    val hasExplicitStirBadge = latest.stirShakenStatus != StirShakenStatus.NOT_VERIFIED
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement =
        if (hasExplicitStirBadge) Arrangement.SpaceBetween else Arrangement.End,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (hasExplicitStirBadge) {
        StirShakenBadge(status = latest.stirShakenStatus)
      }
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.History,
          contentDescription = null,
          tint = HyperBlue,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = stringResource(R.string.filtered_tap_for_timeline),
          style = MaterialTheme.typography.labelSmall,
          color = HyperBlue,
        )
      }
    }
  }
}

@Composable
private fun TimelineEventRow(
  log: CallLogEntity,
  onDelete: () -> Unit,
) {
  val isBlocked = log.direction == CallDirection.BLOCKED || log.riskLevel == RiskLevel.HIGH
  val isCaution =
    !isBlocked &&
      (log.direction == CallDirection.SCREENED_CAUTION || log.riskLevel == RiskLevel.CAUTION)
  val accentColor =
    when {
      isBlocked -> HyperRed
      isCaution -> HyperAmber
      else -> HyperEmerald
    }
  val actionLabel =
    when {
      isBlocked -> stringResource(R.string.filtered_action_blocked)
      isCaution -> stringResource(R.string.filtered_action_alerted)
      else -> stringResource(R.string.filtered_action_allowed)
    }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    modifier = Modifier.fillMaxWidth().testTag("timeline_event_${log.id}"),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Surface(shape = RoundedCornerShape(6.dp), color = accentColor.copy(alpha = 0.16f)) {
            Text(
              text = actionLabel,
              style = MaterialTheme.typography.labelSmall,
              color = accentColor,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
          Text(
            text = formatTimestamp(log.timestamp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        val reason = log.screeningReason ?: log.blockReason
        if (!reason.isNullOrBlank()) {
          Text(text = reason, style = MaterialTheme.typography.bodySmall)
        }
        StirShakenBadge(status = log.stirShakenStatus)
        if (!log.classificationSource.isNullOrBlank()) {
          Text(
            text = stringResource(R.string.filtered_source_label, log.classificationSource),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      IconButton(onClick = onDelete, modifier = Modifier.testTag("delete_timeline_event_${log.id}")) {
        Icon(
          imageVector = Icons.Filled.DeleteOutline,
          contentDescription = stringResource(R.string.cd_delete_log),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
