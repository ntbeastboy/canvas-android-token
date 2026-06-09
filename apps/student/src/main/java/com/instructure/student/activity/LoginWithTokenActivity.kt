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
package com.instructure.student.activity

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.instructure.loginapi.login.activities.BaseLoginWithTokenActivity
import com.instructure.pandautils.utils.Const
import com.instructure.student.R
import com.instructure.student.widget.WidgetUpdater
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LoginWithTokenActivity : BaseLoginWithTokenActivity() {

    override fun themeColor(): Int = ContextCompat.getColor(this, R.color.login_studentAppTheme)

    override fun userAgent(): String = Const.STUDENT_USER_AGENT

    override fun refreshWidgets() {
        WidgetUpdater.updateWidgets()
    }

    companion object {
        fun createIntent(context: Context): Intent {
            return Intent(context, LoginWithTokenActivity::class.java)
        }
    }
}
