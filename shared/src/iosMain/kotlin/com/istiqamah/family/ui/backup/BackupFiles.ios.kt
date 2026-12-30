package com.istiqamah.family.ui.backup

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.uikit.LocalUIViewController
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import platform.Foundation.NSFileManager
import platform.Foundation.NSString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.stringWithContentsOfURL
import platform.Foundation.writeToURL
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.darwin.NSObject

@Composable
actual fun rememberBackupFiles(
    content: suspend () -> String,
    onSaved: (SaveResult) -> Unit,
    onOpened: (OpenResult) -> Unit,
): BackupFiles {
    val host = LocalUIViewController.current
    val scope = rememberCoroutineScope()
    val currentContent by rememberUpdatedState(content)
    val saved by rememberUpdatedState(onSaved)
    val opened by rememberUpdatedState(onOpened)
    return remember(host) { IosBackupFiles(host, scope, { currentContent() }, { saved(it) }, { opened(it) }) }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private class IosBackupFiles(
    private val host: UIViewController,
    private val scope: CoroutineScope,
    private val content: suspend () -> String,
    private val onSaved: (SaveResult) -> Unit,
    private val onOpened: (OpenResult) -> Unit,
) : BackupFiles {
    /** UIKit keeps only a weak reference to the delegate, so it is held here while the picker is open. */
    private var delegate: PickerDelegate? = null

    override fun save(fileName: String) {
        scope.launch {
            val url = NSURL.fileURLWithPath(NSTemporaryDirectory() + fileName)
            val written = try {
                NSString.create(string = content()).writeToURL(url, atomically = true, encoding = NSUTF8StringEncoding, error = null)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
            if (!written) return@launch onSaved(SaveResult.FAILED)
            show(UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)) { picked ->
                // The copy the parent saved is theirs; the app's own temporary one goes.
                NSFileManager.defaultManager.removeItemAtURL(url, error = null)
                onSaved(if (picked == null) SaveResult.CANCELLED else SaveResult.SAVED)
            }
        }
    }

    override fun open() {
        show(UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON), asCopy = true)) { picked ->
            if (picked == null) {
                onOpened(OpenResult.Cancelled)
            } else {
                val text = NSString.stringWithContentsOfURL(picked, encoding = NSUTF8StringEncoding, error = null)
                NSFileManager.defaultManager.removeItemAtURL(picked, error = null)
                onOpened(text?.let { OpenResult.Opened(it) } ?: OpenResult.Failed)
            }
        }
    }

    private fun show(picker: UIDocumentPickerViewController, onDone: (NSURL?) -> Unit) {
        delegate = PickerDelegate {
            delegate = null
            onDone(it)
        }
        picker.delegate = delegate
        host.presentViewController(picker, animated = true, completion = null)
    }
}

private class PickerDelegate(private val onDone: (NSURL?) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) =
        onDone(didPickDocumentsAtURLs.firstOrNull() as? NSURL)

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) = onDone(null)
}
