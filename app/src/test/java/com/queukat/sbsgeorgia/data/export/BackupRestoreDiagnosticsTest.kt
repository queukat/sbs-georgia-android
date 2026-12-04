package com.queukat.sbsgeorgia.data.export

import com.queukat.sbsgeorgia.R
import java.io.IOException
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreDiagnosticsTest {
    @Test
    fun diagnosticSummaryRedactsRawSerializationAndIoMessages() {
        val rawCause = SerializationException("Unexpected JSON token at offset 42: \"registrationId\":\"01024088888\"")
        val error = BackupValidationException("Backup JSON is invalid.", rawCause)

        val summary = error.toBackupDiagnosticSummary()

        assertTrue(summary.contains("BackupValidationException: Backup JSON is invalid."))
        assertTrue(summary.contains("Caused by: SerializationException"))
        assertFalse(summary.contains("01024088888"))
        assertFalse(summary.contains("registrationId"))
    }

    @Test
    fun diagnosticSummaryRedactsRawIoExceptionPathAndUri() {
        val error = IOException("Cannot open content://com.android.externalstorage/secret-tax-file.json")

        assertEquals("IOException", error.toBackupDiagnosticSummary())
    }

    @Test
    fun safeUriDiagnosticOmitsDocumentPath() {
        val diag = safeUriDiagnostic("content://com.android.externalstorage.documents/document/primary%3Asecret.json")

        assertTrue(diag.contains("scheme=content"))
        assertTrue(diag.contains("authority=com.android.externalstorage.documents"))
        assertFalse(diag.contains("secret.json"))
    }

    @Test
    fun userBackupErrorMapsExceptionTypesToLocalizedResources() {
        val fallback = R.string.onboarding_restore_backup_failed
        assertEquals(
            R.string.backup_error_unsupported_version,
            BackupValidationException("Unsupported backup format version 99.").toUserBackupErrorRes(fallback)
        )
        assertEquals(
            R.string.backup_error_invalid_json,
            BackupValidationException("Backup JSON is invalid.", SerializationException("bad")).toUserBackupErrorRes(
                fallback
            )
        )
        assertEquals(
            R.string.backup_error_invalid_data,
            BackupValidationException("Backup contains duplicate income entry ids.").toUserBackupErrorRes(fallback)
        )
        assertEquals(
            R.string.backup_error_unreadable_file,
            IOException("Permission denied").toUserBackupErrorRes(fallback)
        )
        assertEquals(
            fallback,
            IllegalStateException("Unexpected").toUserBackupErrorRes(fallback)
        )
    }
}
