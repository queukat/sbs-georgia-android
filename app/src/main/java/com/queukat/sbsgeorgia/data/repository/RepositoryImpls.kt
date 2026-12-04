package com.queukat.sbsgeorgia.data.repository

import androidx.room.withTransaction
import com.queukat.sbsgeorgia.data.local.DeclarationFormConfigDao
import com.queukat.sbsgeorgia.data.local.FxRateEntity
import com.queukat.sbsgeorgia.data.local.ImportedTransactionDao
import com.queukat.sbsgeorgia.data.local.IncomeEntryDao
import com.queukat.sbsgeorgia.data.local.IncomeEntryEntity
import com.queukat.sbsgeorgia.data.local.MonthlyDeclarationRecordDao
import com.queukat.sbsgeorgia.data.local.MonthlyDeclarationRecordEntity
import com.queukat.sbsgeorgia.data.local.ReminderConfigDao
import com.queukat.sbsgeorgia.data.local.SbsGeorgiaDatabase
import com.queukat.sbsgeorgia.data.local.SmallBusinessStatusConfigDao
import com.queukat.sbsgeorgia.data.local.TaxpayerProfileDao
import com.queukat.sbsgeorgia.data.local.toDomain
import com.queukat.sbsgeorgia.data.local.toEntity
import com.queukat.sbsgeorgia.domain.model.DeclarationFormConfig
import com.queukat.sbsgeorgia.domain.model.DeclarationInclusion
import com.queukat.sbsgeorgia.domain.model.FxRateSource
import com.queukat.sbsgeorgia.domain.model.IncomeEntry
import com.queukat.sbsgeorgia.domain.model.IncomeFxUpdate
import com.queukat.sbsgeorgia.domain.model.MonthlyDeclarationRecord
import com.queukat.sbsgeorgia.domain.model.MonthlyDeclarationSnapshot
import com.queukat.sbsgeorgia.domain.model.MonthlyWorkflowStatus
import com.queukat.sbsgeorgia.domain.model.ReminderConfig
import com.queukat.sbsgeorgia.domain.model.SmallBusinessStatusConfig
import com.queukat.sbsgeorgia.domain.model.TaxpayerProfile
import com.queukat.sbsgeorgia.domain.model.isIsoLikeCurrencyCode
import com.queukat.sbsgeorgia.domain.model.normalizeCurrencyCode
import com.queukat.sbsgeorgia.domain.repository.DeclarationFormConfigRepository
import com.queukat.sbsgeorgia.domain.repository.IncomeRepository
import com.queukat.sbsgeorgia.domain.repository.MonthlyDeclarationRepository
import com.queukat.sbsgeorgia.domain.repository.SettingsRepository
import com.queukat.sbsgeorgia.domain.service.MonthlyDeclarationPlanner
import java.math.BigDecimal
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class SettingsRepositoryImpl
@Inject
constructor(
    private val database: SbsGeorgiaDatabase,
    private val taxpayerProfileDao: TaxpayerProfileDao,
    private val statusConfigDao: SmallBusinessStatusConfigDao,
    private val reminderConfigDao: ReminderConfigDao,
    private val declarationFormConfigDao: DeclarationFormConfigDao = database.declarationFormConfigDao()
) : SettingsRepository {
    override fun observeTaxpayerProfile(): Flow<TaxpayerProfile?> = taxpayerProfileDao.observe().map {
        it?.toDomain()
    }

    override fun observeStatusConfig(): Flow<SmallBusinessStatusConfig?> = statusConfigDao.observe().map {
        it?.toDomain()
    }

    override fun observeReminderConfig(): Flow<ReminderConfig?> = reminderConfigDao.observe().map {
        it?.toDomain()
    }

    override suspend fun upsertReminderConfig(config: ReminderConfig) {
        reminderConfigDao.upsert(config.toEntity())
    }

    override suspend fun upsertSettings(
        profile: TaxpayerProfile,
        config: SmallBusinessStatusConfig,
        reminders: ReminderConfig,
        formConfig: DeclarationFormConfig?
    ) {
        database.withTransaction {
            taxpayerProfileDao.upsert(profile.toEntity())
            statusConfigDao.upsert(config.toEntity())
            reminderConfigDao.upsert(reminders.toEntity())
            formConfig?.let { declarationFormConfigDao.upsert(it.toEntity()) }
        }
    }
}

@Singleton
class DeclarationFormConfigRepositoryImpl
@Inject
constructor(
    private val declarationFormConfigDao: DeclarationFormConfigDao
) : DeclarationFormConfigRepository {
    override fun observeConfig(): Flow<DeclarationFormConfig?> = declarationFormConfigDao.observe().map {
        it?.toDomain()
    }

    override suspend fun upsertConfig(config: DeclarationFormConfig) {
        declarationFormConfigDao.upsert(config.toEntity())
    }
}

@Singleton
class IncomeRepositoryImpl
@Inject
constructor(
    private val database: SbsGeorgiaDatabase,
    private val incomeEntryDao: IncomeEntryDao,
    private val importedTransactionDao: ImportedTransactionDao
) : IncomeRepository {
    override fun observeAll(): Flow<List<IncomeEntry>> = incomeEntryDao.observeAll().map { entities ->
        entities.map(IncomeEntryEntity::toDomain)
    }

    override fun observeByMonth(yearMonth: YearMonth): Flow<List<IncomeEntry>> = incomeEntryDao
        .observeByMonth(
            startDate = yearMonth.atDay(1).toString(),
            endDate = yearMonth.atEndOfMonth().toString()
        ).map { entities -> entities.map(IncomeEntryEntity::toDomain) }

    override suspend fun getById(id: Long): IncomeEntry? = incomeEntryDao.getById(id)?.toDomain()

    override suspend fun upsert(entry: IncomeEntry): Long = database.withTransaction {
        val id = incomeEntryDao.upsert(entry.toEntity())
        entry.sourceTransactionFingerprint
            ?.takeIf(String::isNotBlank)
            ?.let { fingerprint ->
                importedTransactionDao.updateFinalInclusionByFingerprint(
                    transactionFingerprint = fingerprint,
                    finalInclusion = entry.declarationInclusion
                )
            }
        if (entry.id != 0L) entry.id else id
    }

    override suspend fun applyFxUpdates(updates: List<IncomeFxUpdate>): Int = database.withTransaction {
        val fxRateDao = database.fxRateDao()
        var applied = 0
        updates.forEach { update ->
            val current = incomeEntryDao.getById(update.expected.id)?.toDomain()
            if (current != null && current == update.expected) {
                val blockedByManualOverride =
                    !update.manualOverride &&
                        fxRateDao.getRate(
                            rateDate = current.incomeDate,
                            currencyCode = normalizeCurrencyCode(current.originalCurrency),
                            manualOverride = true
                        ) != null
                if (!blockedByManualOverride) {
                    applied += incomeEntryDao.updateFx(
                        id = current.id,
                        gelEquivalent = update.gelEquivalent,
                        rateSource = update.rateSource,
                        manualOverride = update.manualOverride,
                        updatedAtEpochMillis = update.updatedAtEpochMillis
                    )
                }
            }
        }
        applied
    }

    override suspend fun applyManualFxOverride(update: IncomeFxUpdate, units: Int, rateToGel: BigDecimal): Boolean {
        require(units > 0 && rateToGel.signum() > 0) { "FX rate and units must be positive." }
        val normalizedCurrency = normalizeCurrencyCode(update.expected.originalCurrency)
        require(isIsoLikeCurrencyCode(normalizedCurrency)) { "Invalid currency code." }
        return database.withTransaction {
            val current = incomeEntryDao.getById(update.expected.id)?.toDomain()
            if (current == null || current != update.expected) {
                return@withTransaction false
            }
            database.fxRateDao().saveManualOverride(
                FxRateEntity(
                    rateDate = current.incomeDate,
                    currencyCode = normalizedCurrency,
                    units = units,
                    rateToGel = rateToGel,
                    source = FxRateSource.MANUAL_OVERRIDE,
                    manualOverride = true
                )
            )
            incomeEntryDao.updateFx(
                id = current.id,
                gelEquivalent = update.gelEquivalent,
                rateSource = update.rateSource,
                manualOverride = update.manualOverride,
                updatedAtEpochMillis = update.updatedAtEpochMillis
            ) == 1
        }
    }

    override suspend fun deleteById(id: Long) {
        database.withTransaction {
            val existing = incomeEntryDao.getById(id) ?: return@withTransaction
            incomeEntryDao.deleteById(id)
            existing.sourceTransactionFingerprint
                ?.takeIf(String::isNotBlank)
                ?.let { fingerprint ->
                    importedTransactionDao.updateFinalInclusionByFingerprint(
                        transactionFingerprint = fingerprint,
                        finalInclusion = DeclarationInclusion.EXCLUDED
                    )
                }
        }
    }
}

@Singleton
class MonthlyDeclarationRepositoryImpl
@Inject
constructor(
    private val monthlyDeclarationRecordDao: MonthlyDeclarationRecordDao,
    private val database: SbsGeorgiaDatabase,
    private val planner: MonthlyDeclarationPlanner
) : MonthlyDeclarationRepository {
    override suspend fun upsert(record: MonthlyDeclarationRecord) {
        monthlyDeclarationRecordDao.upsert(record.toEntity())
    }

    override suspend fun completeIfUnchanged(
        expected: MonthlyDeclarationSnapshot,
        completed: MonthlyDeclarationRecord
    ): Boolean = database.withTransaction {
        require(completed.yearMonth == expected.period.incomeMonth)
        val current = planner.buildYearSnapshots(
            year = completed.yearMonth.year,
            profile = database.taxpayerProfileDao().get()?.toDomain(),
            config = database.smallBusinessStatusConfigDao().get()?.toDomain(),
            entries = database.incomeEntryDao().getAll().map { it.toDomain() },
            records = monthlyDeclarationRecordDao.getAll().map { it.toDomain() }
        ).firstOrNull { it.period.incomeMonth == completed.yearMonth }
        if (current != expected) return@withTransaction false
        monthlyDeclarationRecordDao.upsert(completed.toEntity())
        true
    }
}

internal fun IncomeEntryEntity.toDomain(): IncomeEntry = IncomeEntry(
    id = id,
    sourceType = sourceType,
    incomeDate = incomeDate,
    originalAmount = originalAmount,
    originalCurrency = originalCurrency,
    sourceCategory = sourceCategory,
    note = note,
    declarationInclusion = declarationInclusion,
    gelEquivalent = gelEquivalent,
    rateSource = rateSource,
    manualFxOverride = manualFxOverride,
    sourceStatementId = sourceStatementId,
    sourceTransactionFingerprint = sourceTransactionFingerprint,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

private fun IncomeEntry.toEntity(): IncomeEntryEntity = IncomeEntryEntity(
    id = id,
    sourceType = sourceType,
    incomeDate = incomeDate,
    originalAmount = originalAmount,
    originalCurrency = originalCurrency,
    sourceCategory = sourceCategory,
    note = note,
    declarationInclusion = declarationInclusion,
    gelEquivalent = gelEquivalent,
    rateSource = rateSource,
    manualFxOverride = manualFxOverride,
    sourceStatementId = sourceStatementId,
    sourceTransactionFingerprint = sourceTransactionFingerprint,
    createdAtEpochMillis = createdAtEpochMillis,
    updatedAtEpochMillis = updatedAtEpochMillis
)

internal fun MonthlyDeclarationRecordEntity.toDomain(): MonthlyDeclarationRecord = MonthlyDeclarationRecord(
    yearMonth = YearMonth.of(year, month),
    workflowStatus = MonthlyWorkflowStatus.fromPersisted(workflowStatus),
    zeroDeclarationPrepared = zeroDeclarationPrepared,
    declarationFiledDate = declarationFiledDate,
    paymentSentDate = paymentSentDate,
    paymentCreditedDate = paymentCreditedDate,
    paymentAmountGel = paymentAmountGel,
    notes = notes
)

private fun MonthlyDeclarationRecord.toEntity(): MonthlyDeclarationRecordEntity = MonthlyDeclarationRecordEntity(
    periodKey = yearMonth.toString(),
    year = yearMonth.year,
    month = yearMonth.monthValue,
    workflowStatus = workflowStatus.dbCode,
    zeroDeclarationPrepared = zeroDeclarationPrepared,
    declarationFiledDate = declarationFiledDate,
    paymentSentDate = paymentSentDate,
    paymentCreditedDate = paymentCreditedDate,
    paymentAmountGel = paymentAmountGel,
    notes = notes
)
