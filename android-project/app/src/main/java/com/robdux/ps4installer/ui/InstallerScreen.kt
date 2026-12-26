package com.robdux.ps4installer.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.robdux.ps4installer.data.ApkInspectionResult
import com.robdux.ps4installer.data.LogLevel
import com.robdux.ps4installer.data.PortState
import com.robdux.ps4installer.data.SafFileHelper
import com.robdux.ps4installer.data.SelectedFile
import com.robdux.ps4installer.ui.theme.RobduxColors

@Composable
fun InstallerScreen(viewModel: InstallerViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = Strings.forLanguage(state.language)
    val context = LocalContext.current
    var showAdvanced by remember { mutableStateOf(false) }

    val apkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectApk(uri)
    }
    val pkgPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectPkg(uri)
    }
    val bridgePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectBridge(uri)
    }
    val settingsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectSettingsOverride(uri)
    }
    val flagNamesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.selectFlagNames(uri)
    }

    if (state.errorDialogMessage != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissError,
            containerColor = RobduxColors.Surface,
            titleContentColor = RobduxColors.ErrorRed,
            textContentColor = RobduxColors.TextPrimary,
            title = { Text("ROBDUX PS4 Installer", fontWeight = FontWeight.Bold) },
            text = { Text(state.errorDialogMessage ?: "") },
            confirmButton = {
                TextButton(onClick = viewModel::dismissError) {
                    Text("OK", color = RobduxColors.CyanAccent)
                }
            }
        )
    }

    Scaffold(
        containerColor = RobduxColors.Background
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = s.title,
                        color = RobduxColors.CyanAccent,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = s.subtitle,
                        color = RobduxColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = RobduxColors.SurfaceRaised,
                    border = BorderStroke(1.dp, RobduxColors.Border),
                    modifier = Modifier.clickable(onClick = viewModel::toggleLanguage)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = RobduxColors.CyanAccent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = s.langToggle,
                            color = RobduxColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            // Connection Target Card
            Card(
                colors = CardDefaults.cardColors(containerColor = RobduxColors.Surface),
                border = BorderStroke(1.dp, RobduxColors.Border),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = state.host,
                            onValueChange = viewModel::updateHost,
                            label = { Text(s.hostLabel) },
                            singleLine = true,
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(2f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                            colors = robduxTextFieldColors()
                        )
                        OutlinedTextField(
                            value = state.ftpPortText,
                            onValueChange = viewModel::updateFtpPort,
                            label = { Text(s.ftpPortLabel) },
                            singleLine = true,
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = robduxTextFieldColors()
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PortStatusPill(
                            label = "FTP ${state.ftpPortText.ifBlank { "2121" }}",
                            state = state.connectionStatus.ftpPort,
                            modifier = Modifier.weight(1f)
                        )
                        PortStatusPill(
                            label = "BIN 9090",
                            state = state.connectionStatus.binLoaderPort,
                            modifier = Modifier.weight(1f)
                        )
                        PortStatusPill(
                            label = "DBG 744",
                            state = state.connectionStatus.debugPort,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::checkPorts,
                            enabled = !state.isBusy,
                            border = BorderStroke(1.dp, RobduxColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RobduxColors.CyanAccent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.NetworkCheck, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.btnCheckPorts, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = viewModel::testFetchFastFlags,
                            enabled = !state.isBusy,
                            border = BorderStroke(1.dp, RobduxColors.Border),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RobduxColors.TextPrimary),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.SettingsEthernet, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.btnFetchFlags, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            // File Selection Card
            Card(
                colors = CardDefaults.cardColors(containerColor = RobduxColors.Surface),
                border = BorderStroke(1.dp, RobduxColors.Border),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilePickerRow(
                        icon = Icons.Rounded.Android,
                        label = s.apkLabel,
                        file = state.apkFile,
                        placeholder = s.notSelected,
                        browseText = s.browse,
                        enabled = !state.isBusy,
                        onBrowse = { apkPicker.launch(arrayOf("*/*")) },
                        onClear = viewModel::clearApk
                    )
                    HorizontalDivider(color = RobduxColors.Border.copy(alpha = 0.6f))
                    FilePickerRow(
                        icon = Icons.Rounded.Inventory2,
                        label = s.runtimePkgLabel,
                        file = state.pkgFile,
                        placeholder = s.notSelected,
                        browseText = s.browse,
                        enabled = !state.isBusy,
                        onBrowse = { pkgPicker.launch(arrayOf("*/*")) },
                        onClear = viewModel::clearPkg
                    )
                    HorizontalDivider(color = RobduxColors.Border.copy(alpha = 0.6f))
                    FilePickerRow(
                        icon = Icons.Rounded.Memory,
                        label = s.bridgeBinLabel,
                        file = state.bridgeFile,
                        placeholder = s.notSelected,
                        browseText = s.browse,
                        enabled = !state.isBusy,
                        onBrowse = { bridgePicker.launch(arrayOf("*/*")) },
                        onClear = viewModel::clearBridge
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showAdvanced = !showAdvanced }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = s.advancedTitle,
                            color = RobduxColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Icon(
                            imageVector = if (showAdvanced) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = RobduxColors.TextSecondary
                        )
                    }

                    AnimatedVisibility(visible = showAdvanced) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FilePickerRow(
                                icon = Icons.Rounded.FolderOpen,
                                label = s.settingsLabel,
                                file = state.settingsFile,
                                placeholder = s.optional,
                                browseText = s.browse,
                                enabled = !state.isBusy,
                                onBrowse = { settingsPicker.launch(arrayOf("application/json", "*/*")) },
                                onClear = viewModel::clearSettingsOverride
                            )
                            FilePickerRow(
                                icon = Icons.Rounded.FolderOpen,
                                label = s.flagNamesLabel,
                                file = state.flagNamesFile,
                                placeholder = s.optional,
                                browseText = s.browse,
                                enabled = !state.isBusy,
                                onBrowse = { flagNamesPicker.launch(arrayOf("text/plain", "*/*")) },
                                onClear = viewModel::clearFlagNames
                            )
                        }
                    }

                    if (state.apkFile != null) {
                        OutlinedButton(
                            onClick = viewModel::inspectApkOnly,
                            enabled = !state.isBusy,
                            border = BorderStroke(1.dp, RobduxColors.CyanAccent.copy(alpha = 0.5f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = RobduxColors.CyanAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Search, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.btnInspectApk, fontSize = 13.sp)
                        }
                    }

                    state.lastInspection?.let { info ->
                        ApkSummaryBanner(info)
                    }
                }
            }

            // Action Buttons
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    text = s.btnProvision,
                    color = RobduxColors.ProvisionBlue,
                    icon = Icons.Rounded.Android,
                    enabled = !state.isBusy,
                    onClick = viewModel::provisionApk
                )
                ActionButton(
                    text = s.btnPkg,
                    color = RobduxColors.PkgGreen,
                    icon = Icons.Rounded.Inventory2,
                    enabled = !state.isBusy,
                    onClick = viewModel::uploadPkg
                )
                ActionButton(
                    text = s.btnBridge,
                    color = RobduxColors.BridgePurple,
                    icon = Icons.Rounded.Bolt,
                    enabled = !state.isBusy,
                    onClick = viewModel::loadBridge
                )
                ActionButton(
                    text = s.btnAll,
                    color = RobduxColors.FullSetupAmber,
                    contentColor = Color(0xFF111622),
                    icon = Icons.Rounded.RocketLaunch,
                    enabled = !state.isBusy,
                    onClick = viewModel::runFullSetup
                )
            }

            // Progress Bar
            AnimatedVisibility(visible = state.isBusy) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = RobduxColors.Surface),
                    border = BorderStroke(1.dp, RobduxColors.CyanAccent.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.progress.phase,
                                color = RobduxColors.CyanAccent,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = viewModel::cancelActiveOperation) {
                                Icon(Icons.Rounded.Cancel, null, Modifier.size(16.dp), tint = RobduxColors.ErrorRed)
                                Spacer(Modifier.width(4.dp))
                                Text(s.btnCancel, color = RobduxColors.ErrorRed, fontSize = 12.sp)
                            }
                        }
                        if (state.progress.fraction != null) {
                            LinearProgressIndicator(
                                progress = { state.progress.fraction ?: 0f },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = RobduxColors.CyanAccent,
                                trackColor = RobduxColors.InputBg
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                color = RobduxColors.CyanAccent,
                                trackColor = RobduxColors.InputBg
                            )
                        }
                        if (state.progress.detail.isNotEmpty()) {
                            Text(
                                text = state.progress.detail,
                                color = RobduxColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 11.sp
                            )
                        }
                    }
                }
            }

            // Verification & Status Log
            Card(
                colors = CardDefaults.cardColors(containerColor = RobduxColors.Surface),
                border = BorderStroke(1.dp, RobduxColors.Border),
                shape = RoundedCornerShape(12.dp)
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.logLabel,
                            color = RobduxColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row {
                            TextButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("ROBDUX Log", viewModel.exportLogsText()))
                            }) {
                                Icon(Icons.Rounded.ContentCopy, null, Modifier.size(14.dp), tint = RobduxColors.TextSecondary)
                                Spacer(Modifier.width(4.dp))
                                Text(s.copyLog, color = RobduxColors.TextSecondary, fontSize = 11.sp)
                            }
                            TextButton(onClick = viewModel::clearLogs) {
                                Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(14.dp), tint = RobduxColors.TextSecondary)
                                Spacer(Modifier.width(4.dp))
                                Text(s.clearLog, color = RobduxColors.TextSecondary, fontSize = 11.sp)
                            }
                        }
                    }

                    val listState = rememberLazyListState()
                    LaunchedEffect(state.logs.size) {
                        if (state.logs.isNotEmpty()) {
                            listState.animateScrollToItem(state.logs.lastIndex)
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(RobduxColors.LogBg)
                            .padding(10.dp)
                    ) {
                        LazyColumn(
                            state = listState,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(state.logs, key = { it.id }) { entry ->
                                val color = when (entry.level) {
                                    LogLevel.INFO -> RobduxColors.LogText
                                    LogLevel.SUCCESS -> RobduxColors.SuccessGreen
                                    LogLevel.WARN -> RobduxColors.WarnAmber
                                    LogLevel.ERROR -> RobduxColors.ErrorRed
                                }
                                Text(
                                    text = "[${entry.timestamp}] ${entry.message}",
                                    color = color,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PortStatusPill(label: String, state: PortState, modifier: Modifier = Modifier) {
    val dotColor = when (state) {
        PortState.OPEN -> RobduxColors.SuccessGreen
        PortState.CLOSED -> RobduxColors.ErrorRed
        PortState.CHECKING -> RobduxColors.WarnAmber
        PortState.UNKNOWN -> RobduxColors.TextSecondary.copy(alpha = 0.5f)
    }
    Surface(
        modifier = modifier,
        color = RobduxColors.InputBg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, RobduxColors.Border)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = RobduxColors.TextPrimary,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun FilePickerRow(
    icon: ImageVector,
    label: String,
    file: SelectedFile?,
    placeholder: String,
    browseText: String,
    enabled: Boolean,
    onBrowse: () -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(text = label, color = RobduxColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                modifier = Modifier.weight(1f),
                color = RobduxColors.InputBg,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, RobduxColors.Border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, null, tint = if (file != null) RobduxColors.CyanAccent else RobduxColors.TextSecondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = file?.displayName ?: placeholder,
                            color = if (file != null) RobduxColors.TextPrimary else RobduxColors.TextSecondary,
                            fontFamily = if (file != null) FontFamily.Monospace else FontFamily.Default,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (file?.sizeBytes != null) {
                            Text(
                                text = SafFileHelper.formatBytes(file.sizeBytes),
                                color = RobduxColors.TextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                    if (file != null && enabled) {
                        IconButton(onClick = onClear, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Rounded.Close, null, tint = RobduxColors.TextSecondary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            Button(
                onClick = onBrowse,
                enabled = enabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RobduxColors.SurfaceRaised,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(browseText, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun ApkSummaryBanner(info: ApkInspectionResult) {
    Surface(
        color = RobduxColors.InputBg,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, RobduxColors.SuccessGreen.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = RobduxColors.SuccessGreen, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "Engine ${info.engineVersion}  •  ${info.assetCount} assets",
                    color = RobduxColors.SuccessGreen,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
            Text(
                text = "token: ${info.token}",
                color = RobduxColors.CyanAccent,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
            Text(
                text = "libroblox.so sha256: ${info.engineSha256.take(24)}...",
                color = RobduxColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
            Text(
                text = "assets.apk sha256:   ${info.apkSha256.take(24)}...",
                color = RobduxColors.TextSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp
            )
        }
    }
}

@Composable
private fun ActionButton(
    text: String,
    color: Color,
    icon: ImageVector,
    enabled: Boolean,
    contentColor: Color = Color.White,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = contentColor,
            disabledContainerColor = color.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.6f)
        )
    ) {
        Icon(icon, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
private fun robduxTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = RobduxColors.CyanAccent,
    unfocusedBorderColor = RobduxColors.Border,
    focusedTextColor = RobduxColors.TextPrimary,
    unfocusedTextColor = RobduxColors.TextPrimary,
    focusedLabelColor = RobduxColors.CyanAccent,
    unfocusedLabelColor = RobduxColors.TextSecondary,
    cursorColor = RobduxColors.CyanAccent,
    focusedContainerColor = RobduxColors.InputBg,
    unfocusedContainerColor = RobduxColors.InputBg
)
