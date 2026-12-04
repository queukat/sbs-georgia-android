package com.queukat.sbsgeorgia.testing

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.queukat.sbsgeorgia.R
import com.queukat.sbsgeorgia.domain.model.DashboardSummary
import com.queukat.sbsgeorgia.domain.model.DeclarationInclusion
import com.queukat.sbsgeorgia.domain.model.ExtractionConfidence
import com.queukat.sbsgeorgia.domain.model.FilingWindow
import com.queukat.sbsgeorgia.domain.model.FxRateSource
import com.queukat.sbsgeorgia.domain.model.IncomeEntry
import com.queukat.sbsgeorgia.domain.model.IncomeSourceType
import com.queukat.sbsgeorgia.domain.model.MonthlyCurrencyTotal
import com.queukat.sbsgeorgia.domain.model.MonthlyDeclarationPeriod
import com.queukat.sbsgeorgia.domain.model.MonthlyDeclarationSnapshot
import com.queukat.sbsgeorgia.domain.model.MonthlyWorkflowStatus
import com.queukat.sbsgeorgia.domain.model.OnboardingDocumentType
import com.queukat.sbsgeorgia.domain.model.OnboardingImportPreview
import com.queukat.sbsgeorgia.domain.model.OnboardingPreviewNote
import com.queukat.sbsgeorgia.domain.model.ParsedDateField
import com.queukat.sbsgeorgia.domain.model.ParsedTextField
import com.queukat.sbsgeorgia.domain.model.StatementMoney
import com.queukat.sbsgeorgia.domain.model.ThemeMode
import com.queukat.sbsgeorgia.domain.service.MonthlyDeclarationActionPlanner
import com.queukat.sbsgeorgia.domain.service.buildRollingIncomeSummary
import com.queukat.sbsgeorgia.domain.usecase.ChartPoint
import com.queukat.sbsgeorgia.domain.usecase.buildDeclarationCopyBundle
import com.queukat.sbsgeorgia.ui.charts.ChartsScreen
import com.queukat.sbsgeorgia.ui.charts.ChartsUiState
import com.queukat.sbsgeorgia.ui.common.formatMonthYear
import com.queukat.sbsgeorgia.ui.common.sbsNavigationBarItemColors
import com.queukat.sbsgeorgia.ui.home.HomeDuePeriodQuickAccess
import com.queukat.sbsgeorgia.ui.home.HomeScreen
import com.queukat.sbsgeorgia.ui.home.HomeUiState
import com.queukat.sbsgeorgia.ui.importstatement.ImportStatementRowUiState
import com.queukat.sbsgeorgia.ui.importstatement.ImportStatementScreen
import com.queukat.sbsgeorgia.ui.importstatement.ImportStatementUiState
import com.queukat.sbsgeorgia.ui.monthdetails.MonthDetailScreen
import com.queukat.sbsgeorgia.ui.monthdetails.MonthDetailUiState
import com.queukat.sbsgeorgia.ui.months.MonthsMonthItemUiState
import com.queukat.sbsgeorgia.ui.months.MonthsScreen
import com.queukat.sbsgeorgia.ui.months.MonthsUiState
import com.queukat.sbsgeorgia.ui.months.MonthsYearSection
import com.queukat.sbsgeorgia.ui.onboarding.OnboardingScreen
import com.queukat.sbsgeorgia.ui.onboarding.OnboardingUiState
import com.queukat.sbsgeorgia.ui.theme.SbsGeorgiaTheme
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

enum class PlayScreenshotScenario(val id: String, val fileName: String) {
    OnboardingRegistry(
        id = "onboarding-registry",
        fileName = "01-onboarding-registry-preview"
    ),
    HomeDashboard(
        id = "home-dashboard",
        fileName = "02-home-dashboard"
    ),
    MonthsOverview(
        id = "months-overview",
        fileName = "03-months-overview"
    ),
    MonthDetail(
        id = "month-detail",
        fileName = "04-month-detail-copy-tools"
    ),
    ImportPreview(
        id = "import-preview",
        fileName = "05-import-preview"
    ),
    Charts(
        id = "charts",
        fileName = "06-charts"
    )
    ;

    companion object {
        fun fromId(id: String?): PlayScreenshotScenario = entries.firstOrNull { it.id == id } ?: HomeDashboard
    }
}

@Composable
fun PlayScreenshotContent(scenario: PlayScreenshotScenario, localeTag: String) {
    val baseContext = LocalContext.current
    val localizedContext =
        remember(baseContext, localeTag) {
            baseContext.withLocale(localeTag)
        }
    val localizedConfiguration =
        remember(localizedContext) {
            Configuration(localizedContext.resources.configuration)
        }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfiguration
    ) {
        SbsGeorgiaTheme(themeMode = ThemeMode.LIGHT) {
            Box(
                modifier =
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .testTag("screenshot-ready-${scenario.id}")
            ) {
                when (scenario) {
                    PlayScreenshotScenario.OnboardingRegistry -> OnboardingRegistryScenario()
                    PlayScreenshotScenario.HomeDashboard -> HomeDashboardScenario()
                    PlayScreenshotScenario.MonthsOverview -> MonthsOverviewScenario()
                    PlayScreenshotScenario.MonthDetail -> MonthDetailScenario()
                    PlayScreenshotScenario.ImportPreview -> ImportPreviewScenario()
                    PlayScreenshotScenario.Charts -> ChartsScenario()
                }
            }
        }
    }
}

@Composable
private fun OnboardingRegistryScenario() {
    OnboardingScreen(
        innerPadding = PaddingValues(),
        uiState =
        OnboardingUiState(
            preview =
            OnboardingImportPreview(
                sourceFileName = "registry-extract.pdf",
                sourceFingerprint = "registry-demo",
                documentType = OnboardingDocumentType.REGISTRY_EXTRACT,
                displayName =
                ParsedTextField(
                    value = "Individual Entrepreneur Alex Example",
                    confidence = ExtractionConfidence.CONFIDENT
                ),
                legalForm =
                ParsedTextField(
                    value = "Individual Entrepreneur",
                    confidence = ExtractionConfidence.CONFIDENT
                ),
                registrationId =
                ParsedTextField(
                    value = "123456789",
                    confidence = ExtractionConfidence.CONFIDENT
                ),
                registrationDate =
                ParsedDateField(
                    value = LocalDate.of(2023, 11, 24),
                    confidence = ExtractionConfidence.CONFIDENT
                ),
                legalAddress =
                ParsedTextField(
                    value = "Georgia, Tbilisi, Demo District, Sample Street N1",
                    confidence = ExtractionConfidence.REVIEW_REQUIRED
                ),
                notes =
                listOf(
                    OnboardingPreviewNote.REGISTRY_EFFECTIVE_DATE_MANUAL,
                    OnboardingPreviewNote.REVIEW_BEFORE_APPLY
                )
            ),
            displayName = "Individual Entrepreneur Alex Example",
            legalForm = "Individual Entrepreneur",
            registrationId = "123456789",
            registrationDate = "2023-11-24",
            legalAddress = "Georgia, Tbilisi, Demo District, Sample Street N1",
            effectiveDate = LocalDate.of(2026, 3, 7)
        ),
        onImportRegistryExtract = {},
        onImportCertificate = {},
        onRestoreBackup = {},
        onApplyPreview = {},
        onDisplayNameChanged = {},
        onLegalFormChanged = {},
        onRegistrationIdChanged = {},
        onRegistrationDateChanged = {},
        onLegalAddressChanged = {},
        onActivityTypeChanged = {},
        onCertificateNumberChanged = {},
        onCertificateIssuedDateChanged = {},
        onEffectiveDateChanged = {},
        onTaxRatePercentChanged = {},
        onComplete = {}
    )
}

@Composable
private fun HomeDashboardScenario() {
    TopLevelScreenshotFrame(selectedIndex = 0) { innerPadding ->
        HomeScreen(
            innerPadding = innerPadding,
            uiState = sampleHomeUiState(),
            onOpenMonths = {},
            onOpenDueMonth = {},
            onAddIncome = {},
            onImportStatement = {},
            onOpenSettings = {},
            onSettleCurrentDuePeriod = {}
        )
    }
}

@Composable
private fun MonthsOverviewScenario() {
    TopLevelScreenshotFrame(selectedIndex = 1) { innerPadding ->
        MonthsScreen(
            innerPadding = innerPadding,
            uiState =
            MonthsUiState(
                sections =
                listOf(
                    MonthsYearSection(
                        year = 2026,
                        items =
                        listOf(
                            MonthsMonthItemUiState(
                                snapshot =
                                sampleSnapshot(
                                    month = YearMonth.of(2026, 3),
                                    graph20 = "2700.00",
                                    graph15 = "5400.00",
                                    tax = "27.00",
                                    originalTotal = "1000.00",
                                    workflowStatus = MonthlyWorkflowStatus.READY_TO_FILE
                                ),
                                canQuickSettleMonth = true,
                                monthAlreadySettled = false
                            ),
                            MonthsMonthItemUiState(
                                snapshot =
                                sampleSnapshot(
                                    month = YearMonth.of(2026, 2),
                                    graph20 = "2700.00",
                                    graph15 = "2700.00",
                                    tax = "27.00",
                                    originalTotal = "1000.00",
                                    workflowStatus = MonthlyWorkflowStatus.FILED
                                ),
                                canQuickSettleMonth = false,
                                monthAlreadySettled = true
                            )
                        )
                    )
                )
            ),
            onMonthClick = {},
            onSettleMonth = {},
            onAddIncome = {},
            onImportStatement = {},
            onOpenCharts = {}
        )
    }
}

@Composable
private fun MonthDetailScenario() {
    val snapshot =
        sampleSnapshot(
            month = YearMonth.of(2026, 3),
            graph20 = "2700.00",
            graph15 = "5400.00",
            tax = "27.00",
            originalTotal = "1000.00",
            workflowStatus = MonthlyWorkflowStatus.READY_TO_FILE
        )
    MonthDetailScreen(
        innerPadding = PaddingValues(),
        uiState =
        MonthDetailUiState(
            yearMonth = snapshot.period.incomeMonth,
            snapshot = snapshot,
            entries =
            listOf(
                IncomeEntry(
                    id = 1L,
                    sourceType = IncomeSourceType.IMPORTED_STATEMENT,
                    incomeDate = LocalDate.of(2026, 3, 12),
                    originalAmount = BigDecimal("1000.00"),
                    originalCurrency = "USD",
                    sourceCategory = "Software services",
                    note = "Invoice 2026-03",
                    declarationInclusion = DeclarationInclusion.INCLUDED,
                    gelEquivalent = BigDecimal("2700.00"),
                    rateSource = FxRateSource.OFFICIAL_NBG_JSON,
                    manualFxOverride = false,
                    createdAtEpochMillis = 1L,
                    updatedAtEpochMillis = 1L
                )
            ),
            copyBundle =
            buildDeclarationCopyBundle(
                snapshot = snapshot,
                registrationId = "123456789",
                yearMonth = snapshot.period.incomeMonth
            ),
            actionState = MonthlyDeclarationActionPlanner(Clock.systemUTC()).plan(
                snapshot,
                "123456789",
                LocalDate.of(2026, 4, 10)
            ),
            isFilingWindowOpen = true
        ),
        snackbarHostState = SnackbarHostState(),
        onBack = {},
        onAddIncome = {},
        onEditEntry = {},
        onOpenFxOverride = {},
        onOpenWorkflowStatus = {},
        onOpenPaymentHelper = {},
        onDeleteEntry = {},
        onResolveOfficialRates = {},
        onToggleZeroPrepared = {}
    )
}

@Composable
private fun ImportPreviewScenario() {
    ImportStatementScreen(
        innerPadding = PaddingValues(),
        uiState =
        ImportStatementUiState(
            sourceFileName = "statement-demo-2026-03.pdf",
            rows =
            listOf(
                ImportStatementRowUiState(
                    transactionFingerprint = "tx-1",
                    incomeDate = LocalDate.of(2026, 3, 15),
                    description = "FOR SOFTWARE SERVICES",
                    additionalInformation = "Invoice 001",
                    paidOut = StatementMoney(BigDecimal("0.00"), "USD"),
                    paidIn = StatementMoney(BigDecimal("1000.00"), "USD"),
                    balance = StatementMoney(BigDecimal("4280.15"), "USD"),
                    suggestedInclusion = DeclarationInclusion.INCLUDED,
                    finalInclusion = DeclarationInclusion.INCLUDED,
                    amount = "1000.00",
                    currency = "USD",
                    sourceCategory = "Software services",
                    isTaxPaymentCandidate = false,
                    duplicate = false
                ),
                ImportStatementRowUiState(
                    transactionFingerprint = "tx-2",
                    incomeDate = LocalDate.of(2026, 3, 17),
                    description = "Internal transfer",
                    additionalInformation = "Own account transfer",
                    paidOut = StatementMoney(BigDecimal("0.00"), "USD"),
                    paidIn = StatementMoney(BigDecimal("250.00"), "USD"),
                    balance = StatementMoney(BigDecimal("4530.15"), "USD"),
                    suggestedInclusion = DeclarationInclusion.EXCLUDED,
                    finalInclusion = DeclarationInclusion.EXCLUDED,
                    amount = "250.00",
                    currency = "USD",
                    sourceCategory = "Own transfer",
                    isTaxPaymentCandidate = false,
                    duplicate = false
                )
            ),
            selectedIncomeCount = 1,
            detectedTaxPaymentCount = 0,
            recognizedOutgoingCount = 0,
            invalidIncludedCount = 0,
            canImport = true
        ),
        snackbarHostState = SnackbarHostState(),
        onBack = {},
        onPickPdf = {},
        onIncludeAsTaxableChanged = { _, _ -> },
        onDateChanged = { _, _ -> },
        onAmountChanged = { _, _ -> },
        onCurrencyChanged = { _, _ -> },
        onSourceCategoryChanged = { _, _ -> },
        onExcludePendingReviewRows = {},
        onImportApproved = {},
        onOpenMonth = {},
        onOpenMonths = {}
    )
}

@Composable
private fun ChartsScenario() {
    var selectedYear by remember { mutableIntStateOf(2026) }
    val yearStates = remember { sampleTwoYearChartsUiStates() }
    val currentState = yearStates[selectedYear] ?: yearStates.getValue(2026)

    ChartsScreen(
        innerPadding = PaddingValues(),
        uiState = currentState,
        onYearSelected = { year ->
            if (year in yearStates) {
                selectedYear = year
            }
        },
        onBack = {}
    )
}

private fun sampleTwoYearChartsUiStates(): Map<Int, ChartsUiState> {
    val availableYears = listOf(2026, 2025)
    val startAmounts = mapOf(2025 to 100, 2026 to 1300)
    return availableYears.associateWith { year ->
        val baseAmount = startAmounts.getValue(year)
        var cumulative = BigDecimal.ZERO
        val monthlyPoints = mutableListOf<ChartPoint>()
        val cumulativePoints = mutableListOf<ChartPoint>()
        var peakMonth = YearMonth.of(year, 1)
        var peakAmount = BigDecimal.ZERO

        for (month in 1..12) {
            val yearMonth = YearMonth.of(year, month)
            val amount = BigDecimal(baseAmount + (month - 1) * 100).setScale(2)
            cumulative = cumulative.add(amount)
            val label = yearMonth.screenshotChartLabel()
            monthlyPoints += ChartPoint(label, amount)
            cumulativePoints += ChartPoint(label, cumulative)
            if (amount >= peakAmount) {
                peakAmount = amount
                peakMonth = yearMonth
            }
        }

        ChartsUiState(
            year = year,
            availableYears = availableYears,
            monthlyIncomePoints = monthlyPoints,
            cumulativePoints = cumulativePoints,
            ytdIncomeGel = cumulative,
            peakMonthLabel = peakMonth.formatMonthYear(),
            peakMonthIncomeGel = peakAmount,
            incomeMonthsCount = 12,
            unresolvedMonthsCount = 0
        )
    }
}

@Composable
private fun TopLevelScreenshotFrame(selectedIndex: Int, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val labels =
                    listOf(
                        stringResource(R.string.nav_home),
                        stringResource(R.string.nav_months),
                        stringResource(R.string.nav_settings)
                    )
                val icons =
                    listOf(
                        Icons.Outlined.Home,
                        Icons.Outlined.CalendarMonth,
                        Icons.Outlined.Settings
                    )
                labels.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = {},
                        icon = { Icon(imageVector = icons[index], contentDescription = null) },
                        label = { Text(label) },
                        colors = sbsNavigationBarItemColors()
                    )
                }
            }
        }
    ) { innerPadding ->
        content(innerPadding)
    }
}

private fun sampleDashboardSummary(): DashboardSummary {
    val currentDuePeriod =
        sampleSnapshot(
            month = YearMonth.of(2026, 3),
            graph20 = "2700.00",
            graph15 = "5400.00",
            tax = "27.00",
            originalTotal = "1000.00",
            workflowStatus = MonthlyWorkflowStatus.READY_TO_FILE
        )
    return DashboardSummary(
        taxpayerName = "Alex Example",
        registrationId = "123456789",
        setupComplete = true,
        ytdIncomeGel = BigDecimal("5400.00"),
        unresolvedFxCount = 0,
        unsettledMonthsCount = 1,
        paidTaxAmountGel = BigDecimal("27.00"),
        paymentMismatchMonthsCount = 0,
        currentDuePeriod = currentDuePeriod,
        nextReminderDay = 13
    )
}

private fun sampleHomeUiState(): HomeUiState {
    val summary = sampleDashboardSummary()
    val duePeriod = summary.currentDuePeriod ?: return HomeUiState(summary = summary)
    val asOf = LocalDate.of(2026, 4, 8)
    val rollingEntries =
        (0 until 12).map { offset ->
            val month = YearMonth.of(2025, 5).plusMonths(offset.toLong())
            val amount = BigDecimal(3500 + offset * 300).setScale(2)
            IncomeEntry(
                id = (offset + 1).toLong(),
                sourceType = IncomeSourceType.MANUAL,
                incomeDate = month.atDay(5),
                originalAmount = amount,
                originalCurrency = "GEL",
                sourceCategory = "Software services",
                note = "",
                declarationInclusion = DeclarationInclusion.INCLUDED,
                gelEquivalent = amount,
                rateSource = FxRateSource.NONE,
                manualFxOverride = false,
                createdAtEpochMillis = 0L,
                updatedAtEpochMillis = 0L
            )
        }
    return HomeUiState(
        summary = summary,
        rollingIncome = buildRollingIncomeSummary(rollingEntries, asOf),
        duePeriodQuickAccess =
        HomeDuePeriodQuickAccess(
            snapshot = duePeriod,
            copyBundle =
            buildDeclarationCopyBundle(
                snapshot = duePeriod,
                registrationId = summary.registrationId,
                yearMonth = duePeriod.period.incomeMonth
            ),
            canCopyDeclarationValues = true,
            canCopyPaymentText = true,
            canQuickSettleMonth = true,
            monthAlreadySettled = false,
            filingOpensOn = null
        )
    )
}

private fun sampleSnapshot(
    month: YearMonth,
    graph20: String,
    graph15: String,
    tax: String,
    originalTotal: String,
    workflowStatus: MonthlyWorkflowStatus
): MonthlyDeclarationSnapshot = MonthlyDeclarationSnapshot(
    period =
    MonthlyDeclarationPeriod(
        incomeMonth = month,
        filingWindow =
        FilingWindow(
            start = month.plusMonths(1).atDay(1),
            endInclusive = month.plusMonths(1).atDay(15),
            dueDate = month.plusMonths(1).atDay(15)
        ),
        inScope = true,
        outOfScope = false
    ),
    workflowStatus = workflowStatus,
    graph20TotalGel = BigDecimal(graph20),
    graph15CumulativeGel = BigDecimal(graph15),
    originalCurrencyTotals = listOf(MonthlyCurrencyTotal("USD", BigDecimal(originalTotal))),
    estimatedTaxAmountGel = BigDecimal(tax),
    unresolvedFxCount = 0,
    zeroDeclarationSuggested = false,
    zeroDeclarationPrepared = false,
    reviewNeeded = false,
    setupRequired = false,
    record = null
)

private fun Context.withLocale(localeTag: String): Context {
    val locale = Locale.forLanguageTag(localeTag.ifBlank { "en-US" })
    Locale.setDefault(locale)
    val configuration = Configuration(resources.configuration)
    configuration.setLocales(LocaleList(locale))
    configuration.setLayoutDirection(locale)
    return createConfigurationContext(configuration)
}

private fun YearMonth.screenshotChartLabel(): String = atDay(1)
    .format(java.time.format.DateTimeFormatter.ofPattern("LLL", Locale.getDefault()))
    .uppercase(Locale.getDefault())
