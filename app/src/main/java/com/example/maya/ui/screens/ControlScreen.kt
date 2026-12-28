package com.example.maya.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.maya.service.MayaAccessibilityService
import com.example.maya.ui.MayaViewModel
import com.example.maya.ui.components.FormattedAiText
import com.example.maya.ui.components.MayaSectionHeader
import com.example.maya.util.DeviceControlHelper

private data class QuickActionItem(
    val label: String,
    val icon: ImageVector,
    val action: () -> Unit
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ControlScreen(
    viewModel: MayaViewModel,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val isBusy by viewModel.isVisionBusy.collectAsStateWithLifecycle()
    val visionOutput by viewModel.visionOutput.collectAsStateWithLifecycle()
    val visionError by viewModel.visionError.collectAsStateWithLifecycle()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var instruction by remember { mutableStateOf("") }
    var accessibilityDump by remember { mutableStateOf<String?>(null) }

    var micEnabled by remember { mutableStateOf(DeviceControlHelper.isMicrophoneGranted(context)) }
    var accEnabled by remember { mutableStateOf(DeviceControlHelper.isAccessibilityEnabled(context)) }
    var notifEnabled by remember { mutableStateOf(DeviceControlHelper.isNotificationListenerEnabled(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        micEnabled = DeviceControlHelper.isMicrophoneGranted(context)
        accEnabled = DeviceControlHelper.isAccessibilityEnabled(context)
        notifEnabled = DeviceControlHelper.isNotificationListenerEnabled(context)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = DeviceControlHelper.loadScaledBitmap(context, uri)
            if (bmp != null) {
                selectedBitmap = bmp
            } else {
                onShowMessage("Could not load selected screenshot.")
            }
        }
    }

    val quickActions = remember(context) {
        listOf(
            QuickActionItem("Settings", Icons.Rounded.Settings) {
                onShowMessage(DeviceControlHelper.openSystemSettings(context).message)
            },
            QuickActionItem("Wi-Fi", Icons.Rounded.Wifi) {
                onShowMessage(DeviceControlHelper.openWifiSettings(context).message)
            },
            QuickActionItem("Display", Icons.Rounded.Brightness6) {
                onShowMessage(DeviceControlHelper.openDisplaySettings(context).message)
            },
            QuickActionItem("Camera", Icons.Rounded.CameraAlt) {
                onShowMessage(DeviceControlHelper.openCamera(context).message)
            },
            QuickActionItem("Browser", Icons.Rounded.Public) {
                onShowMessage(DeviceControlHelper.openBrowser(context).message)
            },
            QuickActionItem("Dialer", Icons.Rounded.Phone) {
                onShowMessage(DeviceControlHelper.openDialer(context).message)
            },
            QuickActionItem("Calculator", Icons.Rounded.Calculate) {
                onShowMessage(DeviceControlHelper.openCalculator(context).message)
            },
            QuickActionItem("Calendar", Icons.Rounded.CalendarMonth) {
                onShowMessage(DeviceControlHelper.openCalendar(context).message)
            },
            QuickActionItem("Alarms", Icons.Rounded.Alarm) {
                onShowMessage(DeviceControlHelper.openAlarms(context).message)
            }
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .widthIn(max = 680.dp)
    ) {
        MayaSectionHeader(
            title = stringResource(R.string.vision_title),
            subtitle = stringResource(R.string.vision_subtitle)
        )

        // Screenshot OCR & UI Understanding Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                val bmp = selectedBitmap
                if (bmp != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Selected screenshot for OCR analysis",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(MaterialTheme.shapes.medium)
                        )
                        IconButton(
                            onClick = { selectedBitmap = null },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .background(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    CircleShape
                                )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear screenshot"
                            )
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 26.dp, horizontal = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Screenshot,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Tap to pick a screenshot or photo",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Zero-permission Android Photo Picker · OCR + UI guidance",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = instruction,
                    onValueChange = { instruction = it },
                    label = { Text("What should Maya check?") },
                    placeholder = { Text("e.g., Read errors, explain buttons, suggest next tap") },
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vision_instruction_input")
                )

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("vision_pick_button")
                    ) {
                        Text(stringResource(R.string.vision_pick_screenshot))
                    }
                    Button(
                        enabled = !isBusy && (selectedBitmap != null || !accessibilityDump.isNullOrBlank()),
                        onClick = {
                            viewModel.analyzeScreen(instruction, selectedBitmap, accessibilityDump)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("vision_analyze_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Analyze")
                        }
                    }
                }

                if (accEnabled) {
                    OutlinedButton(
                        onClick = {
                            val svc = MayaAccessibilityService.instance
                            val dump = svc?.captureVisibleNodeSummary().orEmpty()
                            if (dump.isNotBlank()) {
                                accessibilityDump = dump
                                onShowMessage("Captured visible UI nodes.")
                            } else {
                                onShowMessage("Accessibility service ready — open another screen and return to inspect.")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("vision_capture_nodes_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessibilityNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.vision_capture_accessibility))
                    }
                }

                AnimatedVisibility(visible = !visionError.isNullOrBlank()) {
                    Text(
                        text = visionError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                AnimatedVisibility(visible = visionOutput.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        FormattedAiText(
                            text = visionOutput,
                            onCopied = onShowMessage,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        }

        // Quick Apps & Settings grid
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MayaSectionHeader(title = stringResource(R.string.apps_section_title))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                quickActions.forEach { item ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .widthIn(min = 104.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { item.action() }
                            .testTag("quick_action_${item.label.lowercase()}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // Permissions / Device Services Status
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MayaSectionHeader(
                title = stringResource(R.string.permissions_section_title),
                subtitle = "Honest opt-in status — Maya never accesses private data silently."
            )
            ServiceStatusRow(
                title = "Voice & Microphone",
                subtitle = if (micEnabled) "Granted for 'Hey Maya' voice commands" else "Tap to review app permissions",
                icon = Icons.Rounded.Mic,
                enabled = micEnabled,
                onClick = { DeviceControlHelper.openAppDetailsSettings(context) }
            )
            ServiceStatusRow(
                title = "Accessibility Screen Helper",
                subtitle = if (accEnabled) "Active (only reads when you tap Capture)" else "Optional · enable in Android Settings",
                icon = Icons.Rounded.AccessibilityNew,
                enabled = accEnabled,
                onClick = { DeviceControlHelper.openAccessibilitySettings(context) }
            )
            ServiceStatusRow(
                title = "Notification Access",
                subtitle = if (notifEnabled) "Enabled in system settings" else "Manage in Android Notification Access",
                icon = Icons.Rounded.NotificationsActive,
                enabled = notifEnabled,
                onClick = { DeviceControlHelper.openNotificationListenerSettings(context) }
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun ServiceStatusRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(
            1.dp,
            if (enabled) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable { onClick() }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (enabled) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHighest
                    )
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (enabled) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Enabled",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Text(
                    text = "Open",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}
