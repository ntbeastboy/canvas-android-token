/*
 * Copyright (C) 2026 - present Instructure, Inc.
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, version 3 of the License.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package com.instructure.student.mobius.assignmentDetails.submissionDetails.content

import android.annotation.SuppressLint
import android.view.LayoutInflater
import android.widget.FrameLayout
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import com.instructure.pandautils.utils.PDFUtils
import com.instructure.pandautils.utils.onClick
import com.instructure.pandautils.utils.setGone
import com.instructure.pandautils.utils.setVisible
import com.instructure.student.R
import com.instructure.student.databinding.ViewPdfStudentSubmissionBinding
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@SuppressLint("ViewConstructor")
class PdfStudentSubmissionView(
    private val activity: FragmentActivity,
    private val pdfUrl: String,
    private val courseId: Long,
    private val fragmentManager: FragmentManager,
    private val studentAnnotationSubmit: Boolean = false,
    private val studentAnnotationView: Boolean = false,
) : FrameLayout(activity) {

    private val binding = ViewPdfStudentSubmissionBinding.inflate(LayoutInflater.from(context), this, true)
    private var openPdfJob: Job? = null

    init {
        binding.openPdfButton.onClick { openPdfExternally() }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        openPdfExternally()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        openPdfJob?.cancel()
    }

    private fun openPdfExternally() {
        openPdfJob?.cancel()
        setLoading(true)

        openPdfJob = activity.lifecycleScope.launch {
            val opened = try {
                PDFUtils.downloadAndOpenPdfExternally(context, pdfUrl)
            } catch (e: Exception) {
                false
            }

            setLoading(false)
            if (opened) {
                binding.contentRoot.setVisible()
                binding.statusText.setText(R.string.pdfOpenedExternally)
            } else {
                showFileError()
            }
        }
    }

    private fun setLoading(isLoading: Boolean) {
        binding.loadingView.setVisible(isLoading)
        binding.contentRoot.setVisible(!isLoading)
        binding.retryLoadingContainer.setGone()
    }

    private fun showFileError() {
        binding.loadingView.setGone()
        binding.contentRoot.setGone()
        binding.retryLoadingContainer.setVisible()
        binding.retryLoadingButton.onClick { openPdfExternally() }
    }

}
