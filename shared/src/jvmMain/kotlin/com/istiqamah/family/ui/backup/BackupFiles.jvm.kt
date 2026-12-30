package com.istiqamah.family.ui.backup

import androidx.compose.runtime.Composable

/** The JVM target only runs tests and previews, so it has no file screens. */
@Composable
actual fun rememberBackupFiles(
    content: suspend () -> String,
    onSaved: (SaveResult) -> Unit,
    onOpened: (OpenResult) -> Unit,
): BackupFiles = object : BackupFiles {
    override fun save(fileName: String) = onSaved(SaveResult.FAILED)
    override fun open() = onOpened(OpenResult.Failed)
}
