package io.nexus.android

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import io.nexus.core.api.ImportPicker
import io.nexus.core.api.ImportReader
import io.nexus.core.api.ImportSource
import kotlinx.coroutines.CompletableDeferred

/**
 * Storage Access Framework picker for the local library.
 *
 * The selected content URI is read through [ContentResolver]; the core receives
 * bytes only and never learns the URI. Cancelling completes with null.
 */
@Composable
internal fun rememberAndroidImportPicker(): ImportPicker {
    val resolver = LocalContext.current.contentResolver
    var pending by remember { mutableStateOf<CompletableDeferred<ImportSource?>?>(null) }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            val deferred = pending
            pending = null
            if (deferred == null) {
                return@rememberLauncherForActivityResult
            }
            if (uri == null) {
                deferred.complete(null)
                return@rememberLauncherForActivityResult
            }
            val metadata = queryMetadata(resolver, uri)
            deferred.complete(ContentUriImportSource(resolver, uri, metadata.first, metadata.second))
        }
    return ImportPicker {
        val deferred = CompletableDeferred<ImportSource?>()
        pending = deferred
        launcher.launch(arrayOf("*/*"))
        deferred.await()
    }
}

private fun queryMetadata(
    resolver: ContentResolver,
    uri: Uri,
): Pair<String, Long> {
    var name = uri.lastPathSegment ?: "imported-file"
    var size = -1L
    val projection = arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
    resolver.query(uri, projection, null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                name = cursor.getString(nameIndex)
            }
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {
                size = cursor.getLong(sizeIndex)
            }
        }
    }
    return name to size
}

private class ContentUriImportSource(
    private val resolver: ContentResolver,
    private val uri: Uri,
    override val displayName: String,
    override val sizeBytes: Long,
) : ImportSource {
    override fun open(): ImportReader {
        val stream = resolver.openInputStream(uri) ?: error("the selected file cannot be opened")
        return object : ImportReader {
            override fun read(buffer: ByteArray): Int = stream.read(buffer)

            override fun close() {
                stream.close()
            }
        }
    }
}
