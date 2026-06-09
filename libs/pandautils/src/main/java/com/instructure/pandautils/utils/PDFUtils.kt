/*
 * Copyright (C) 2026 - present Instructure, Inc.
 *
 *     Licensed under the Apache License, Version 2.0 (the "License");
 *     you may not use this file except in compliance with the License.
 *     You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.instructure.pandautils.utils

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.instructure.pandautils.R
import com.instructure.pandautils.utils.filecache.FileCache
import com.instructure.pandautils.utils.filecache.awaitFileDownload
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PDFUtils {

    const val MIME_TYPE_PDF = "application/pdf"

    suspend fun downloadPdf(
        context: Context,
        url: String,
        onProgressChanged: ((Float) -> Unit)? = null
    ): Uri? = withContext(Dispatchers.IO) {
        FileCache.awaitFileDownload(url, onProgressChanged)?.provided(context)
    }

    fun openPdfExternally(
        context: Context,
        uri: Uri,
        onNoApps: () -> Unit = { context.toast(R.string.noApps) }
    ): Boolean {
        val safeUri = uri.provided(context)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(safeUri, MIME_TYPE_PDF)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        val canOpen = context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
        if (!canOpen) {
            onNoApps()
            return false
        }

        return try {
            context.startActivity(intent)
            true
        } catch (e: ActivityNotFoundException) {
            onNoApps()
            false
        }
    }

    suspend fun downloadAndOpenPdfExternally(
        context: Context,
        url: String,
        onProgressChanged: ((Float) -> Unit)? = null,
        onNoApps: () -> Unit = { context.toast(R.string.noApps) }
    ): Boolean {
        val uri = downloadPdf(context, url, onProgressChanged) ?: return false
        return openPdfExternally(context, uri, onNoApps)
    }
}
