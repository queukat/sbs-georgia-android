package com.queukat.sbsgeorgia.domain.repository

import com.queukat.sbsgeorgia.domain.model.ApprovedImportedStatementRow
import com.queukat.sbsgeorgia.domain.model.ConfirmImportedStatementResult
import com.queukat.sbsgeorgia.domain.model.DeclarationFormConfig
import com.queukat.sbsgeorgia.domain.model.FxRate
import com.queukat.sbsgeorgia.domain.model.ImportedStatementImportInfo
import com.queukat.sbsgeorgia.domain.model.IncomeEntry
import com.queukat.sbsgeorgia.domain.model.IncomeFxUpdate
import com.queukat.sbsgeorgia.domain.model.MonthlyDeclarationRecord
import com.queukat.sbsgeorgia.domain.model.MonthlyDeclarationSnapshot
import com.queukat.sbsgeorgia.domain.model.ReminderConfig
import com.queukat.sbsgeorgia.domain.model.SmallBusinessStatusConfig
import com.queukat.sbsgeorgia.domain.model.TaxpayerProfile
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow

data class QuickStartGuideState(val initialized: Boolean = false, val dismissed: Boolean = false)

interface AppPreferencesRepository {
    fun observeQuickStartGuideState(): Flow<QuickStartGuideState>

    suspend fun initializeQuickStartGuide(hasCompletedSetup: Boolean)

    suspend fun markQuickStartGuideDismissed()
}

interface SettingsRepository {
    fun observeTaxpayerProfile(): Flow<TaxpayerProfile?>

    fun observeStatusConfig(): Flow<SmallBusinessStatusConfig?>

    fun observeReminderConfig(): Flow<ReminderConfig?>

    suspend fun upsertReminderConfig(config: ReminderConfig)

    /** Persist profile, status, reminders and optional copy fields atomically. */
    suspend fun upsertSettings(
        profile: TaxpayerProfile,
        config: SmallBusinessStatusConfig,
        reminders: ReminderConfig,
        formConfig: DeclarationFormConfig? = null
    )
}

interface DeclarationFormConfigRepository {
    fun observeConfig(): Flow<DeclarationFormConfig?>

    suspend fun upsertConfig(config: DeclarationFormConfig)
}

interface IncomeRepository {
    fun observeAll(): Flow<List<IncomeEntry>>

    fun observeByMonth(yearMonth: YearMonth): Flow<List<IncomeEntry>>

    suspend fun getById(id: Long): IncomeEntry?

    suspend fun upsert(entry: IncomeEntry): Long

    suspend fun deleteById(id: Long)

    /** Atomically compare each complete expected row and change only its FX fields. */
    suspend fun applyFxUpdates(updates: List<IncomeFxUpdate>): Int

    /** Atomically verify the expected row, persist the manual FX override, and update the entry. */
    suspend fun applyManualFxOverride(update: IncomeFxUpdate, units: Int, rateToGel: java.math.BigDecimal): Boolean =
        applyFxUpdates(listOf(update)) == 1
}

interface MonthlyDeclarationRepository {
    suspend fun upsert(record: MonthlyDeclarationRecord)

    /** Validate the financial snapshot and persist completion in one transaction. */
    suspend fun completeIfUnchanged(expected: MonthlyDeclarationSnapshot, completed: MonthlyDeclarationRecord): Boolean
}

interface FxRateRepository {
    suspend fun getBestRate(rateDate: LocalDate, currencyCode: String): FxRate?

    suspend fun getRate(rateDate: LocalDate, currencyCode: String, manualOverride: Boolean): FxRate?

    suspend fun fetchOfficialRate(rateDate: LocalDate, currencyCode: String): FxRateFetchResult

    suspend fun upsertManualOverride(
        rateDate: LocalDate,
        currencyCode: String,
        units: Int,
        rateToGel: java.math.BigDecimal
    ): FxRate
}

sealed interface FxRateFetchResult {
    data class Success(val rate: FxRate) : FxRateFetchResult

    data object NotFound : FxRateFetchResult

    data class Error(val message: String) : FxRateFetchResult
}

interface StatementImportRepository {
    suspend fun getStatementImportInfo(sourceFingerprint: String): ImportedStatementImportInfo?

    suspend fun existingTransactionFingerprints(fingerprints: Set<String>): Set<String>

    /**
     * Previously excluded bank transactions without a live income entry can be
     * manually included again. This is never an automatic income re-import.
     */
    suspend fun recoverableTransactionFingerprints(fingerprints: Set<String>): Set<String> = emptySet()

    suspend fun confirmImport(
        sourceFileName: String,
        sourceFingerprint: String,
        rows: List<ApprovedImportedStatementRow>,
        importedAtEpochMillis: Long
    ): ConfirmImportedStatementResult
}
