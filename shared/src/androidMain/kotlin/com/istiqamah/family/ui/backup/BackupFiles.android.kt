package com.istiqamah.family.ui.backup

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberBackupFiles(
    content: suspend () -> String,
    onSaved: (SaveResult) -> Unit,
    onOpened: (OpenResult) -> Unit,
): BackupFiles {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val currentContent by rememberUpdatedState(content)
    val saved by rememberUpdatedState(onSaved)
    val opened by rememberUpdatedState(onOpened)
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME)) { uri ->
        if (uri == null) saved(SaveResult.CANCELLED) else scope.launch { saved(resolver.save(uri, currentContent)) }
    }
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) opened(OpenResult.Cancelled) else scope.launch { opened(resolver.open(uri)) }
    }
    return object : BackupFiles {
        override fun save(fileName: String) = try {
            saver.launch(fileName)
        } catch (e: ActivityNotFoundException) {
            saved(SaveResult.FAILED)
        }

        // Some file apps don't know the .json type, so any file can be picked; its contents are checked.
        override fun open() = try {
            opener.launch(arrayOf("*/*"))
        } catch (e: ActivityNotFoundException) {
            opened(OpenResult.Failed)
        }
    }
}

private suspend fun ContentResolver.save(uri: Uri, content: suspend () -> String): SaveResult = try {
    val bytes = content().encodeToByteArray()
    // "wt" empties an older, longer file first.
    withContext(Dispatchers.IO) { requireNotNull(openOutputStream(uri, "wt")).use { it.write(bytes) } }
    SaveResult.SAVED
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    SaveResult.FAILED
}

private suspend fun ContentResolver.open(uri: Uri): OpenResult = try {
    withContext(Dispatchers.IO) {
        val bytes = requireNotNull(openInputStream(uri)).use { it.readAtMost(MAX_BYTES + 1) }
        // Far bigger than any backup: a photo or video picked by mistake reads as "not a backup".
        OpenResult.Opened(if (bytes.size > MAX_BYTES) "" else bytes.decodeToString())
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    OpenResult.Failed
}

private fun java.io.InputStream.readAtMost(limit: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(16 * 1024)
    while (out.size() < limit) {
        val n = read(buffer, 0, minOf(buffer.size, limit - out.size()))
        if (n < 0) break
        out.write(buffer, 0, n)
    }
    return out.toByteArray()
}

private const val MAX_BYTES = 32 * 1024 * 1024
