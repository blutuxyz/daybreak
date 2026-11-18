package com.bdersolutions.daybreak.data.assistant

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID

/**
 * The .pptx of a slides card on the phone: written into the cache (shared through the FileProvider, which
 * already exposes `cache/shared/`) and handed to PowerPoint, Drive, the share sheet and so on. Every file
 * gets its own folder, so a share sheet that is still open never loses its file to the next deck, and
 * folders older than a day are removed. Logout removes the whole `shared/` folder.
 */
internal object SlidesFiles {
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000

    private fun root(context: Context) = File(context.cacheDir, "shared/slides")

    fun write(context: Context, card: SlidesCard, bytes: ByteArray, now: Long = System.currentTimeMillis()): File {
        sweep(context, now)
        val folder = File(root(context), UUID.randomUUID().toString()).apply { mkdirs() }
        return File(folder, Slides.fileName(card.title)).apply { writeBytes(bytes) }
    }

    /** Removes the folders of decks made more than a day ago. */
    fun sweep(context: Context, now: Long = System.currentTimeMillis()) {
        root(context).listFiles()?.filter { now - it.lastModified() > MAX_AGE_MS }?.forEach { it.deleteRecursively() }
    }

    /** [open] hands the file to an app that opens presentations; otherwise the share sheet offers apps and "save". */
    fun send(context: Context, file: File, open: Boolean, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = if (open) {
            Intent(Intent.ACTION_VIEW).apply { setDataAndType(uri, SLIDES_MIME) }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = SLIDES_MIME
                putExtra(Intent.EXTRA_STREAM, uri)
            }
        }.apply {
            clipData = ClipData.newRawUri("", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val launch = if (open) intent else Intent.createChooser(intent, chooserTitle)
        if (context !is android.app.Activity) launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
    }
}
