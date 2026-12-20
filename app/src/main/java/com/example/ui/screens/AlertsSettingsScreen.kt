package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddAlert
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AlertType
import com.example.data.CustomAlert
import com.example.data.UserPreferences
import com.example.notifications.NotificationHelper
import com.example.payments.RazorpayManager
import com.example.payments.SubscriptionPlan
import com.example.ui.state.UiState
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.AmberAlertMuted
import com.example.ui.theme.CrimsonBear
import com.example.ui.theme.EmeraldBull
import com.example.ui.theme.EmeraldBullMuted
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import java.util.Locale

private tailrec fun Context?.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
fun AlertsSettingsScreen(
    userEmail: String,
    alertsState: UiState<List<CustomAlert>>,
    preferences: UserPreferences,
    cachedArticleCount: Int,
    onCreateAlert: (AlertType, String, String, String) -> Unit,
    onToggleAlert: (CustomAlert, Boolean) -> Unit,
    onResetAlert: (CustomAlert) -> Unit,
    onDeleteAlert: (CustomAlert) -> Unit,
    onSendTestNotification: () -> Unit,
    onUpdatePreferences: (Long, Boolean, Boolean, Boolean) -> Unit,
    onSubscriptionSuccess: (billingCode: String, paymentId: String) -> Unit,
    onShowMessage: (String) -> Unit,
    onClearCache: () -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var hasNotifPermission by remember { mutableStateOf(NotificationHelper.hasNotificationPermission(context)) }
    val isPro = preferences.planTier == "PRO"
    val razorpayReady = remember { RazorpayManager.isConfigured() }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasNotifPermission = granted },
    )

    val refreshChoices = remember {
        listOf(
            15L to "15s",
            30L to "30s",
            60L to "1m",
            300L to "5m",
            0L to "Off",
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp, start = 16.dp, end = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Alerts & Controls",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "Custom triggers, refresh rate & offline cache",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = EmeraldBull,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.height(48.dp).testTag("create_alert_button"),
                ) {
                    Icon(Icons.Rounded.AddAlert, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("New")
                }
            }
        }

        // PulseWire Pro Subscription (Razorpay INR)
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isPro) EmeraldBullMuted else ObsidianSurface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isPro) EmeraldBull else EmeraldBull.copy(alpha = 0.45f),
                ),
                modifier = Modifier.fillMaxWidth().testTag("subscription_pro_card"),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = if (isPro) Icons.Rounded.Verified else Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = EmeraldBull,
                                modifier = Modifier.size(22.dp),
                            )
                            Column {
                                Text(
                                    text = if (isPro) "PulseWire Pro Active" else "Go Ad-Free with Pro",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (isPro) {
                                        "Zero ads · ${preferences.subscriptionBilling.lowercase(Locale.US)} plan via Razorpay"
                                    } else {
                                        "Remove AdMob ads & unlock 15s live refresh · Powered by Razorpay (₹ INR)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    if (isPro) {
                        if (preferences.lastPaymentId.isNotBlank()) {
                            Text(
                                text = "Ref: ${preferences.lastPaymentId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = EmeraldBull,
                            )
                        }
                    } else {
                        if (!razorpayReady) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmberAlertMuted,
                                border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Setup needed: Add RAZORPAY_KEY_ID in AI Studio Secrets panel to enable live Razorpay UPI/Card checkout.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AmberAlert,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SubscriptionPlan.entries.forEach { plan ->
                                val isYearly = plan == SubscriptionPlan.YEARLY
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isYearly) ObsidianSurfaceElevated else ObsidianSurface,
                                    border = BorderStroke(
                                        width = 1.dp,
                                        color = if (isYearly) EmeraldBull else ObsidianBorder,
                                    ),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (plan.badge != null) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = EmeraldBull,
                                            ) {
                                                Text(
                                                    text = plan.badge,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = plan.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = plan.priceInrDisplay,
                                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                            color = EmeraldBull,
                                        )
                                        Button(
                                            onClick = {
                                                val activity = context.findHostActivity()
                                                if (activity == null) {
                                                    onShowMessage("Unable to open Razorpay checkout.")
                                                } else {
                                                    RazorpayManager.startSubscriptionCheckout(
                                                        activity = activity,
                                                        plan = plan,
                                                        userEmail = userEmail,
                                                        onSuccess = { paymentId, completedPlan ->
                                                            onSubscriptionSuccess(completedPlan.billingCode, paymentId)
                                                        },
                                                        onError = { err -> onShowMessage(err) },
                                                    )
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (isYearly) EmeraldBull else ObsidianSurfaceElevated,
                                                contentColor = if (isYearly) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("razorpay_pay_${plan.billingCode.lowercase(Locale.US)}"),
                                        ) {
                                            Text("Subscribe", style = MaterialTheme.typography.labelLarge)
                                        }
                                    }
                                }
                            }
                        }
                        Text(
                            text = "Supports UPI, RuPay, Credit/Debit Cards & Netbanking · Free tier displays AdMob test ads.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Runtime notification permission banner (Android 13+)
        if (!hasNotifPermission) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AmberAlertMuted,
                    border = BorderStroke(1.dp, AmberAlert.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = AmberAlert)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Push Alerts",
                                style = MaterialTheme.typography.titleSmall,
                                color = AmberAlert,
                            )
                            Text(
                                text = "Allow notifications so price & keyword triggers alert you immediately.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    hasNotifPermission = NotificationHelper.hasNotificationPermission(context)
                                }
                            },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = AmberAlert,
                                contentColor = MaterialTheme.colorScheme.onTertiary,
                            ),
                            modifier = Modifier.testTag("enable_notifications_button"),
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        // Custom Alerts List
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "YOUR CUSTOM ALERTS",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        if (!hasNotifPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onSendTestNotification()
                        }
                    },
                    modifier = Modifier.testTag("test_notification_button"),
                ) {
                    Text("Send Test Alert", color = IceCyan, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        when (alertsState) {
            is UiState.Loading -> {
                item {
                    Text("Syncing alerts...", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Error -> {
                item {
                    Text(alertsState.message, color = CrimsonBear, style = MaterialTheme.typography.bodyMedium)
                }
            }
            is UiState.Success -> {
                val alerts = alertsState.data
                if (alerts.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianSurface,
                            border = BorderStroke(1.dp, ObsidianBorder),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = EmeraldBull, modifier = Modifier.size(30.dp))
                                Text("No custom alerts yet", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Create price triggers (e.g. RELIANCE above ₹3,000) or breaking news keyword alerts (e.g. \"RBI rate\").",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    items(alerts, key = { it.id }) { alert ->
                        AlertRuleCard(
                            alert = alert,
                            onToggle = { enabled -> onToggleAlert(alert, enabled) },
                            onReset = { onResetAlert(alert) },
                            onDelete = { onDeleteAlert(alert) },
                        )
                    }
                }
            }
        }

        // Auto-Refresh & Dashboard Controls Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, tint = EmeraldBull, modifier = Modifier.size(18.dp))
                        Text(
                            text = "Auto-Refresh Cadence",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(refreshChoices, key = { it.first }) { (sec, label) ->
                            val selected = preferences.refreshIntervalSec == sec
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    onUpdatePreferences(
                                        sec,
                                        preferences.pushNotificationsEnabled,
                                        preferences.compactMode,
                                        preferences.breakingOnlyAlerts,
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = EmeraldBull.copy(alpha = 0.2f),
                                    selectedLabelColor = EmeraldBull,
                                    containerColor = ObsidianSurfaceElevated,
                                    labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = ObsidianBorder,
                                    selectedBorderColor = EmeraldBull,
                                ),
                                modifier = Modifier.testTag("refresh_interval_$sec"),
                            )
                        }
                    }

                    HorizontalDivider(color = ObsidianBorder)

                    SettingSwitchRow(
                        title = "Push Alert Notifications",
                        subtitle = "Evaluate custom alerts on every live refresh",
                        checked = preferences.pushNotificationsEnabled,
                        onCheckedChange = { checked ->
                            onUpdatePreferences(
                                preferences.refreshIntervalSec,
                                checked,
                                preferences.compactMode,
                                preferences.breakingOnlyAlerts,
                            )
                        },
                    )
                    SettingSwitchRow(
                        title = "Breaking Only Mode",
                        subtitle = "Keyword alerts notify only on urgent headlines",
                        checked = preferences.breakingOnlyAlerts,
                        onCheckedChange = { checked ->
                            onUpdatePreferences(
                                preferences.refreshIntervalSec,
                                preferences.pushNotificationsEnabled,
                                preferences.compactMode,
                                checked,
                            )
                        },
                    )
                    SettingSwitchRow(
                        title = "Compact Headlines Density",
                        subtitle = "Show more scannable headlines per screen",
                        checked = preferences.compactMode,
                        onCheckedChange = { checked ->
                            onUpdatePreferences(
                                preferences.refreshIntervalSec,
                                preferences.pushNotificationsEnabled,
                                checked,
                                preferences.breakingOnlyAlerts,
                            )
                        },
                    )
                }
            }
        }

        // Offline Cache & Account Card
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                border = BorderStroke(1.dp, ObsidianBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Storage, contentDescription = null, tint = IceCyan, modifier = Modifier.size(18.dp))
                            Column {
                                Text("Offline Cache", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "$cachedArticleCount articles stored on device",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onClearCache,
                            border = BorderStroke(1.dp, ObsidianBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("clear_cache_button"),
                        ) {
                            Text("Clear", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    HorizontalDivider(color = ObsidianBorder)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Signed in", style = MaterialTheme.typography.labelSmall, color = EmeraldBull)
                            Text(
                                text = userEmail.ifBlank { "Google Account" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        OutlinedButton(
                            onClick = onSignOut,
                            border = BorderStroke(1.dp, CrimsonBear.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(48.dp).testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                tint = CrimsonBear,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sign Out", color = CrimsonBear)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreateAlertDialog(
            onDismiss = { showCreateDialog = false },
            onSave = { type, target, threshold, label ->
                onCreateAlert(type, target, threshold, label)
                showCreateDialog = false
            },
        )
    }
}

@Composable
private fun AlertRuleCard(
    alert: CustomAlert,
    onToggle: (Boolean) -> Unit,
    onReset: () -> Unit,
    onDelete: () -> Unit,
) {
    val type = AlertType.fromRaw(alert.alertType)
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        border = BorderStroke(
            1.dp,
            if (alert.triggered) EmeraldBull.copy(alpha = 0.6f) else ObsidianBorder,
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (type == AlertType.NEWS_KEYWORD) IceCyan.copy(alpha = 0.16f) else EmeraldBull.copy(alpha = 0.16f),
                    ) {
                        Text(
                            text = type.label.uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = if (type == AlertType.NEWS_KEYWORD) IceCyan else EmeraldBull,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                    if (alert.triggered) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = AmberAlertMuted,
                        ) {
                            Text(
                                text = "TRIGGERED",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = AmberAlert,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Text(
                    text = alert.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (alert.triggered) {
                    TextButton(
                        onClick = onReset,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                    ) {
                        Text("Re-arm alert", color = EmeraldBull, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(
                    checked = alert.enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = EmeraldBull,
                    ),
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete alert",
                        tint = CrimsonBear.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = EmeraldBull,
            ),
        )
    }
}

@Composable
private fun CreateAlertDialog(
    onDismiss: () -> Unit,
    onSave: (AlertType, String, String, String) -> Unit,
) {
    var selectedType by remember { mutableStateOf(AlertType.PRICE_ABOVE) }
    var target by remember { mutableStateOf("") }
    var threshold by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Create Custom Alert", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AlertType.entries) { type ->
                        val selected = selectedType == type
                        FilterChip(
                            selected = selected,
                            onClick = { selectedType = type },
                            label = { Text(type.label, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = EmeraldBull.copy(alpha = 0.2f),
                                selectedLabelColor = EmeraldBull,
                            ),
                        )
                    }
                }
                OutlinedTextField(
                    value = target,
                    onValueChange = { target = it.take(40) },
                    label = {
                        Text(
                            if (selectedType == AlertType.NEWS_KEYWORD) "Keyword (e.g. RBI rate, Nifty)"
                            else "Ticker (e.g. RELIANCE.NS, TCS.NS)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("alert_target_input"),
                )
                if (selectedType != AlertType.NEWS_KEYWORD) {
                    OutlinedTextField(
                        value = threshold,
                        onValueChange = { threshold = it },
                        label = { Text("Price Threshold (₹ INR)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().testTag("alert_threshold_input"),
                    )
                }
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it.take(120) },
                    label = { Text("Custom Label (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            FilledTonalButton(
                onClick = { onSave(selectedType, target, threshold, label) },
                enabled = target.isNotBlank() && (selectedType == AlertType.NEWS_KEYWORD || threshold.toDoubleOrNull() != null),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = EmeraldBull,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("alert_save_button"),
            ) {
                Text("Create Alert")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
