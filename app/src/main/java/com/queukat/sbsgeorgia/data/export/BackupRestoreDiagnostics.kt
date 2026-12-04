package com.queukat.sbsgeorgia.data.export

import android.content.Context
import android.util.Log
import com.queukat.sbsgeorgia.R
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException

internal class BackupValidationException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)

internal object BackupRestoreLog {
    const val TAG = "SbsBackupRestore"

    fun info(stage: String, message: String) {
        safeLog { Log.i(TAG, "[$stage] $message") }
    }

    fun warn(stage: String, message: String) {
        safeLog { Log.w(TAG, "[$stage] $message") }
    }

    fun error(stage: String, message: String, throwable: Throwable? = null) {
        safeLog {
            val detail = throwable?.toBackupDiagnosticSummary()
            if (detail.isNullOrBlank()) {
                Log.e(TAG, "[$stage] $message")
            } else {
                Log.e(TAG, "[$stage] $message ($detail)")
            }
        }
    }

    private inline fun safeLog(block: () -> Int) {
        runCatching { block() }.onFailure { error ->
            if (error !is RuntimeException || error.message?.contains("not mocked") != true) {
                throw error
            }
        }
    }
}

internal inline fun <T> runLoggedOperation(stage: String, failureMessage: String, block: () -> T): T =
    runCatching { block() }.getOrElse { error ->
        if (error is CancellationException) {
            BackupRestoreLog.warn(stage, "cancelled ($failureMessage)")
            throw error
        }
        BackupRestoreLog.error(stage, failureMessage, error)
        throw error
    }

internal fun Throwable.toBackupDiagnosticSummary(maxCauses: Int = 5): String {
    val parts = mutableListOf<String>()
    var current: Throwable? = this
    val seen = mutableSetOf<Throwable>()
    while (current != null && seen.add(current) && parts.size < maxCauses) {
        val type = current::class.java.simpleName.ifBlank { "Throwable" }
        val detail =
            (current as? BackupValidationException)
                ?.message
                ?.trim()
                ?.takeIf(String::isNotBlank)
        parts += if (detail != null) "$type: $detail" else type
        current = current.cause
    }
    return parts.joinToString(separator = "\nCaused by: ")
}

internal fun Throwable.toUserBackupErrorRes(fallbackResId: Int): Int {
    val chain = generateSequence(this) { it.cause }.take(6).toList()
    val validation = chain.firstOrNull { it is BackupValidationException } as? BackupValidationException
    return when {
        validation != null ->
            when {
                validation.message.orEmpty().startsWith("Unsupported backup format version") ->
                    R.string.backup_error_unsupported_version
                validation.message == "Backup JSON is invalid." ||
                    chain.any { it is SerializationException } ->
                    R.string.backup_error_invalid_json
                else -> R.string.backup_error_invalid_data
            }
        chain.any { it is SerializationException } -> R.string.backup_error_invalid_json
        chain.any { it is IOException || it is SecurityException } ->
            R.string.backup_error_unreadable_file
        else -> fallbackResId
    }
}

internal fun Throwable.userFacingBackupErrorMessage(context: Context, fallbackResId: Int): String =
    context.getString(toUserBackupErrorRes(fallbackResId))

internal fun safeUriDiagnostic(uriString: String): String {
    val scheme = uriString.substringBefore("://", missingDelimiterValue = "unknown")
    val afterScheme = uriString.substringAfter("://", missingDelimiterValue = "")
    val authority = afterScheme.substringBefore('/', missingDelimiterValue = "none")
    return "scheme=$scheme, authority=$authority, uriLength=${uriString.length}"
}
