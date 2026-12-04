@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.queukat.sbsgeorgia.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.queukat.sbsgeorgia.R
import com.queukat.sbsgeorgia.data.export.BackupRestoreLog
import com.queukat.sbsgeorgia.data.export.safeUriDiagnostic
import com.queukat.sbsgeorgia.domain.model.DeclarationFormConfig
import com.queukat.sbsgeorgia.domain.model.DeclarationFormField
import com.queukat.sbsgeorgia.domain.model.ThemeMode
import com.queukat.sbsgeorgia.domain.service.ReminderType
import com.queukat.sbsgeorgia.ui.common.SbsScreenScaffold
import com.queukat.sbsgeorgia.ui.common.StickyPrimaryAction
import com.queukat.sbsgeorgia.ui.common.document.DocumentImportAction
import com.queukat.sbsgeorgia.ui.help.HelpFaqDialog
import com.queukat.sbsgeorgia.ui.help.openFeedbackPage
import com.queukat.sbsgeorgia.ui.settings.components.AppearanceSettingsSection
import com.queukat.sbsgeorgia.ui.settings.components.DataManagementSection
import com.queukat.sbsgeorgia.ui.settings.components.DeclarationFormSettingsSection
import com.queukat.sbsgeorgia.ui.settings.components.DocumentImportSection
import com.queukat.sbsgeorgia.ui.settings.components.DocumentPreviewSection
import com.queukat.sbsgeorgia.ui.settings.components.HelpFeedbackSection
import com.queukat.sbsgeorgia.ui.settings.components.ReminderSettingsSection
import com.queukat.sbsgeorgia.ui.settings.components.SmallBusinessStatusSection
import com.queukat.sbsgeorgia.ui.settings.components.TaxpayerSettingsSection
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun SettingsRoute(innerPadding: PaddingValues) {
    val viewModel: SettingsViewModel = hiltViewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(R.string.settings_saved)
    val openFeedbackFailedMessage = stringResource(R.string.help_open_feedback_failed)
    var notificationPermissionGranted by remember {
        mutableStateOf(isNotificationPermissionGranted(context))
    }
    var pendingDocumentImportAction by remember { mutableStateOf<DocumentImportAction?>(null) }
    LifecycleResumeEffect(context) {
        notificationPermissionGranted = isNotificationPermissionGranted(context)
        onPauseOrDispose { }
    }
    val notificationPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            notificationPermissionGranted = granted
        }
    val exportIncomeCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv")
        ) { uri: Uri? ->
            uri?.let { viewModel.exportIncomeEntriesCsv(it.toString()) }
        }
    val exportMonthlySummariesCsvLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("text/csv")
        ) { uri: Uri? ->
            uri?.let { viewModel.exportMonthlySummariesCsv(it.toString()) }
        }
    val exportBackupJsonLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.CreateDocument("application/json")
        ) { uri: Uri? ->
            uri?.let { viewModel.exportBackupJson(it.toString()) }
        }
    var pendingBackupImportUri by rememberSaveable { mutableStateOf<String?>(null) }
    val importBackupJsonLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            if (uri != null) {
                BackupRestoreLog.info(
                    "SettingsScreen",
                    "importBackupJsonLauncher returned uri (${safeUriDiagnostic(uri.toString())})"
                )
            } else {
                BackupRestoreLog.warn("SettingsScreen", "importBackupJsonLauncher cancelled (uri=null)")
            }
            pendingBackupImportUri = uri?.toString()
        }
    val importDocumentLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri: Uri? ->
            val action = pendingDocumentImportAction
            if (uri != null && action != null) {
                viewModel.loadDocument(uri, action)
            }
            pendingDocumentImportAction = null
        }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.Saved -> snackbarHostState.showSnackbar(savedMessage)
                is SettingsEffect.Message ->
                    snackbarHostState.showSnackbar(
                        message = effect.text,
                        duration = SnackbarDuration.Long
                    )
            }
        }
    }

    SettingsScreen(
        innerPadding = innerPadding,
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        notificationPermissionGranted = notificationPermissionGranted,
        onRegistrationIdChanged = viewModel::updateRegistrationId,
        onDisplayNameChanged = viewModel::updateDisplayName,
        onLegalFormChanged = viewModel::updateLegalForm,
        onRegistrationDateChanged = viewModel::updateRegistrationDate,
        onLegalAddressChanged = viewModel::updateLegalAddress,
        onActivityTypeChanged = viewModel::updateActivityType,
        onCertificateNumberChanged = viewModel::updateCertificateNumber,
        onCertificateIssuedDateChanged = viewModel::updateCertificateIssuedDate,
        onEffectiveDateChanged = viewModel::updateEffectiveDate,
        onTaxRateChanged = viewModel::updateTaxRatePercent,
        onDefaultReminderTimeChanged = viewModel::updateDefaultReminderTime,
        onDeclarationReminderDaysChanged = viewModel::updateDeclarationReminderDays,
        onPaymentReminderDaysChanged = viewModel::updatePaymentReminderDays,
        onDeclarationEnabledChanged = viewModel::updateDeclarationEnabled,
        onPaymentEnabledChanged = viewModel::updatePaymentEnabled,
        onThemeModeChanged = viewModel::updateThemeMode,
        onIncludeCumulativeIncomeChanged = { enabled ->
            viewModel.updateDeclarationFormConfig(
                DeclarationFormConfig(
                    includeCumulativeIncome = enabled,
                    includeMonthlyIncome = uiState.includeMonthlyIncomeField,
                    monthlyIncomeField = uiState.monthlyIncomeField
                )
            )
        },
        onIncludeMonthlyIncomeChanged = { enabled ->
            viewModel.updateDeclarationFormConfig(
                DeclarationFormConfig(
                    includeCumulativeIncome = uiState.includeCumulativeIncomeField,
                    includeMonthlyIncome = enabled,
                    monthlyIncomeField = uiState.monthlyIncomeField
                )
            )
        },
        onMonthlyIncomeFieldChanged = { field ->
            viewModel.updateDeclarationFormConfig(
                DeclarationFormConfig(
                    includeCumulativeIncome = uiState.includeCumulativeIncomeField,
                    includeMonthlyIncome = uiState.includeMonthlyIncomeField,
                    monthlyIncomeField = field
                )
            )
        },
        onScheduleTestReminder = viewModel::scheduleTestReminder,
        onImportRegistryExtract = {
            pendingDocumentImportAction = DocumentImportAction.IMPORT_REGISTRY_EXTRACT
            importDocumentLauncher.launch(arrayOf("application/pdf"))
        },
        onImportCertificate = {
            pendingDocumentImportAction = DocumentImportAction.IMPORT_SMALL_BUSINESS_CERTIFICATE
            importDocumentLauncher.launch(arrayOf("application/pdf"))
        },
        onApplyPreview = viewModel::applyPreview,
        onRequestNotificationPermission = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        },
        onExportIncomeEntriesCsv = {
            exportIncomeCsvLauncher.launch("sbs-georgia-income-entries-${LocalDate.now()}.csv")
        },
        onExportMonthlySummariesCsv = {
            exportMonthlySummariesCsvLauncher.launch(
                "sbs-georgia-monthly-summaries-${LocalDate.now()}.csv"
            )
        },
        onExportBackupJson = {
            exportBackupJsonLauncher.launch("sbs-georgia-backup-${LocalDate.now()}.json")
        },
        onImportBackupJson = {
            BackupRestoreLog.info("SettingsScreen", "Launching OpenDocument for backup restore")
            importBackupJsonLauncher.launch(
                arrayOf("application/json", "text/plain", "application/octet-stream")
            )
        },
        onSendFeedback = {
            if (!openFeedbackPage(context)) {
                scope.launch {
                    snackbarHostState.showSnackbar(openFeedbackFailedMessage)
                }
            }
        },
        onSave = viewModel::save
    )

    pendingBackupImportUri?.let { uriString ->
        AlertDialog(
            onDismissRequest = { pendingBackupImportUri = null },
            title = { Text(stringResource(R.string.settings_restore_backup_confirm_title)) },
            text = { Text(stringResource(R.string.settings_restore_backup_confirm_body)) },
            dismissButton = {
                TextButton(onClick = { pendingBackupImportUri = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        BackupRestoreLog.info(
                            "SettingsScreen",
                            "Backup restore confirm clicked (${safeUriDiagnostic(uriString)})"
                        )
                        pendingBackupImportUri = null
                        viewModel.importBackupJson(uriString)
                    },
                    enabled = !uiState.isDataOperationInProgress
                ) {
                    Text(stringResource(R.string.settings_restore_backup_confirm_action))
                }
            }
        )
    }
}

@Composable
fun SettingsScreen(
    innerPadding: PaddingValues,
    uiState: SettingsUiState,
    snackbarHostState: SnackbarHostState,
    notificationPermissionGranted: Boolean,
    onRegistrationIdChanged: (String) -> Unit = {},
    onDisplayNameChanged: (String) -> Unit = {},
    onLegalFormChanged: (String) -> Unit = {},
    onRegistrationDateChanged: (String) -> Unit = {},
    onLegalAddressChanged: (String) -> Unit = {},
    onActivityTypeChanged: (String) -> Unit = {},
    onCertificateNumberChanged: (String) -> Unit = {},
    onCertificateIssuedDateChanged: (String) -> Unit = {},
    onEffectiveDateChanged: (LocalDate) -> Unit = {},
    onTaxRateChanged: (String) -> Unit = {},
    onDefaultReminderTimeChanged: (String) -> Unit = {},
    onDeclarationReminderDaysChanged: (String) -> Unit = {},
    onPaymentReminderDaysChanged: (String) -> Unit = {},
    onDeclarationEnabledChanged: (Boolean) -> Unit = {},
    onPaymentEnabledChanged: (Boolean) -> Unit = {},
    onThemeModeChanged: (ThemeMode) -> Unit = {},
    onIncludeCumulativeIncomeChanged: (Boolean) -> Unit = {},
    onIncludeMonthlyIncomeChanged: (Boolean) -> Unit = {},
    onMonthlyIncomeFieldChanged: (DeclarationFormField) -> Unit = {},
    onScheduleTestReminder: (ReminderType, Long) -> Unit = { _, _ -> },
    onImportRegistryExtract: () -> Unit = {},
    onImportCertificate: () -> Unit = {},
    onApplyPreview: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onExportIncomeEntriesCsv: () -> Unit = {},
    onExportMonthlySummariesCsv: () -> Unit = {},
    onExportBackupJson: () -> Unit = {},
    onImportBackupJson: () -> Unit = {},
    onSendFeedback: () -> Unit = {},
    onSave: () -> Unit
) {
    var showHelpFaq by rememberSaveable { mutableStateOf(false) }
    var testReminderTypeName by rememberSaveable { mutableStateOf(ReminderType.DECLARATION.name) }
    var testReminderDelaySeconds by rememberSaveable { mutableStateOf(5L) }
    val testReminderType = ReminderType.valueOf(testReminderTypeName)
    val isPrimaryActionEnabled =
        !uiState.isSaving && !uiState.isDataOperationInProgress && !uiState.isDocumentLoading
    val showPrimaryProgress =
        uiState.isSaving || uiState.isDataOperationInProgress || uiState.isDocumentLoading

    SbsScreenScaffold(
        innerPadding = innerPadding,
        title = stringResource(R.string.settings_title),
        snackbarHostState = snackbarHostState,
        bottomAction = {
            StickyPrimaryAction(
                label =
                stringResource(
                    if (uiState.isSaving) {
                        R.string.settings_saving
                    } else {
                        R.string.settings_save
                    }
                ),
                onClick = onSave,
                enabled = isPrimaryActionEnabled,
                isLoading = showPrimaryProgress,
                statusMessage = uiState.errorMessage,
                testTag = "settings-save-button"
            )
        }
    ) { contentPadding ->
        if (showHelpFaq) {
            HelpFaqDialog(
                onDismiss = { showHelpFaq = false },
                onSendFeedback = onSendFeedback
            )
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "settings-group-profile-sbs") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_profile_sbs),
                    testTag = "settings-group-profile-sbs"
                ) {
                    DocumentImportSection(
                        uiState = uiState,
                        onImportRegistryExtract = onImportRegistryExtract,
                        onImportCertificate = onImportCertificate
                    )

                    uiState.preview?.let { preview ->
                        DocumentPreviewSection(
                            preview = preview,
                            isActionEnabled = !uiState.isSaving && !uiState.isDataOperationInProgress,
                            onApplyPreview = onApplyPreview
                        )
                    }

                    TaxpayerSettingsSection(
                        uiState = uiState,
                        onRegistrationIdChanged = onRegistrationIdChanged,
                        onDisplayNameChanged = onDisplayNameChanged,
                        onLegalFormChanged = onLegalFormChanged,
                        onRegistrationDateChanged = onRegistrationDateChanged,
                        onLegalAddressChanged = onLegalAddressChanged,
                        onActivityTypeChanged = onActivityTypeChanged
                    )

                    SmallBusinessStatusSection(
                        uiState = uiState,
                        onCertificateNumberChanged = onCertificateNumberChanged,
                        onCertificateIssuedDateChanged = onCertificateIssuedDateChanged,
                        onEffectiveDateChanged = onEffectiveDateChanged,
                        onTaxRateChanged = onTaxRateChanged
                    )
                }
            }

            item(key = "settings-group-declaration") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_declaration),
                    testTag = "settings-group-declaration"
                ) {
                    DeclarationFormSettingsSection(
                        uiState = uiState,
                        onIncludeCumulativeIncomeChanged = onIncludeCumulativeIncomeChanged,
                        onIncludeMonthlyIncomeChanged = onIncludeMonthlyIncomeChanged,
                        onMonthlyIncomeFieldChanged = onMonthlyIncomeFieldChanged
                    )
                }
            }

            item(key = "settings-group-reminders") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_reminders),
                    testTag = "settings-group-reminders"
                ) {
                    ReminderSettingsSection(
                        uiState = uiState,
                        notificationPermissionGranted = notificationPermissionGranted,
                        testReminderType = testReminderType,
                        testReminderDelaySeconds = testReminderDelaySeconds,
                        onDefaultReminderTimeChanged = onDefaultReminderTimeChanged,
                        onDeclarationReminderDaysChanged = onDeclarationReminderDaysChanged,
                        onPaymentReminderDaysChanged = onPaymentReminderDaysChanged,
                        onDeclarationEnabledChanged = onDeclarationEnabledChanged,
                        onPaymentEnabledChanged = onPaymentEnabledChanged,
                        onRequestNotificationPermission = onRequestNotificationPermission,
                        onTestReminderTypeChanged = { testReminderTypeName = it.name },
                        onTestReminderDelayChanged = { testReminderDelaySeconds = it },
                        onScheduleTestReminder = onScheduleTestReminder
                    )
                }
            }

            item(key = "settings-group-data-backup") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_data_backup),
                    testTag = "settings-group-data-backup"
                ) {
                    DataManagementSection(
                        uiState = uiState,
                        onExportIncomeEntriesCsv = onExportIncomeEntriesCsv,
                        onExportMonthlySummariesCsv = onExportMonthlySummariesCsv,
                        onExportBackupJson = onExportBackupJson,
                        onImportBackupJson = onImportBackupJson
                    )
                }
            }

            item(key = "settings-group-appearance") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_appearance),
                    testTag = "settings-group-appearance"
                ) {
                    AppearanceSettingsSection(
                        selectedThemeMode = uiState.themeMode,
                        onThemeModeChanged = onThemeModeChanged
                    )
                }
            }

            item(key = "settings-group-help") {
                SettingsGroup(
                    title = stringResource(R.string.settings_group_help),
                    testTag = "settings-group-help"
                ) {
                    HelpFeedbackSection(onOpenHelpFaq = { showHelpFaq = true })
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, testTag: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        content()
    }
}

private fun isNotificationPermissionGranted(context: Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
    return ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
}
