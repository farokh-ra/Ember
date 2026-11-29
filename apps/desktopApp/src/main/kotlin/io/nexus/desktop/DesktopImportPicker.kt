package io.nexus.desktop

import io.nexus.core.api.ImportPicker
import io.nexus.core.api.ImportReader
import io.nexus.core.api.ImportSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.Path

/**
 * Native Windows file chooser for the local library.
 *
 * The dialog only selects a path; the core never sees it. Bytes are streamed
 * later by [PathImportSource], and cancelling returns null without touching the
 * file system.
 */
internal class DesktopImportPicker : ImportPicker {
    override suspend fun pick(): ImportSource? = withContext(Dispatchers.IO) { showDialog() }

    private fun showDialog(): ImportSource? {
        var selected: Path? = null
        EventQueue.invokeAndWait {
            val dialog = FileDialog(null as Frame?, "Choose a file to import", FileDialog.LOAD)
            dialog.isMultipleMode = false
            dialog.isVisible = true
            val directory = dialog.directory
            val file = dialog.file
            dialog.dispose()
            if (directory != null && file != null) {
                selected = Path.of(directory, file)
            }
        }
        return selected?.let(::PathImportSource)
    }
}

/** Streams one file from disk; the core receives bytes only. */
internal class PathImportSource(
    private val path: Path,
) : ImportSource {
    override val displayName: String = path.fileName.toString()

    override val sizeBytes: Long = runCatching { Files.size(path) }.getOrDefault(-1L)

    override fun open(): ImportReader {
        val stream = Files.newInputStream(path)
        return StreamImportReader(stream)
    }
}

private class StreamImportReader(
    private val stream: InputStream,
) : ImportReader {
    override fun read(buffer: ByteArray): Int = stream.read(buffer)

    override fun close() {
        stream.close()
    }
}
