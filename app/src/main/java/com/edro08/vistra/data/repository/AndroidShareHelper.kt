package com.edro08.vistra.data.repository

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.edro08.vistra.R
import com.edro08.vistra.domain.repository.CbzReader
import com.edro08.vistra.domain.repository.ShareHelper
import com.edro08.vistra.domain.sort.JunkFilter
import java.io.File

class AndroidShareHelper(
    private val context: Context,
    private val cbzReader: CbzReader,
) : ShareHelper {

    override fun shareLooseMedia(filePath: String) {
        val file = File(filePath)
        if (!file.isFile) return
        shareFile(file)
    }

    override fun shareCbzPage(cbzPath: String, entryName: String) {
        val staged = cbzReader.stagePageForShare(File(cbzPath), entryName) ?: return
        shareFile(staged)
    }

    private fun shareFile(file: File) {
        val authority = "${context.packageName}.fileprovider"
        val uri = runCatching {
            FileProvider.getUriForFile(context, authority, file)
        }.getOrNull() ?: return

        val ext = JunkFilter.extractExtension(file.name)
        val isVideo = JunkFilter.isSupportedVideoExtension(file.name)
        val mime = when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "avif" -> "image/avif"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            else -> if (isVideo) "video/*" else "image/*"
        }

        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val title = if (isVideo) {
            context.getString(R.string.share_video_chooser_title)
        } else {
            context.getString(R.string.share_chooser_title)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
