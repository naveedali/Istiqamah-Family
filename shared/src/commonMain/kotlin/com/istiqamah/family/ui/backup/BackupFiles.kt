package com.istiqamah.family.ui.backup

import androidx.compose.runtime.Composable

enum class SaveResult { SAVED, CANCELLED, FAILED }

sealed interface OpenResult {
    data class Opened(val text: String) : OpenResult
    data object Cancelled : OpenResult
    data object Failed : OpenResult
}

/** The phone's own "save to" and "choose a file" screens. The app needs no storage permission. */
interface BackupFiles {
    fun save(fileName: String)
    fun open()
}

/** [content] is asked for once the parent has picked a place, so the file is never out of date. */
@Composable
expect fun rememberBackupFiles(
    content: suspend () -> String,
    onSaved: (SaveResult) -> Unit,
    onOpened: (OpenResult) -> Unit,
): BackupFiles

const val BACKUP_MIME = "application/json"
