/*
 * Copyright (C) 2026 - present Instructure, Inc.
 *
 *     Licensed under the Apache License, Version 2.0 (the "License");
 *     you may not use this file except in compliance with the License.
 *     You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *     Unless required by applicable law or agreed to in writing, software
 *     distributed under the License is distributed on an "AS IS" BASIS,
 *     WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *     See the License for the specific language governing permissions and
 *     limitations under the License.
 *
 */
package com.instructure.loginapi.login.activities

import android.net.Uri
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.annotation.ColorInt
import androidx.annotation.StringRes
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.instructure.canvasapi2.StatusCallback
import com.instructure.canvasapi2.managers.UserManager
import com.instructure.canvasapi2.models.User
import com.instructure.canvasapi2.utils.APIHelper
import com.instructure.canvasapi2.utils.ApiPrefs
import com.instructure.canvasapi2.utils.ApiType
import com.instructure.canvasapi2.utils.LinkHeaders
import com.instructure.loginapi.login.LoginNavigation
import com.instructure.loginapi.login.R
import com.instructure.loginapi.login.databinding.ActivityLoginWithTokenBinding
import com.instructure.loginapi.login.dialog.NoInternetConnectionDialog
import com.instructure.loginapi.login.model.SignedInUser
import com.instructure.loginapi.login.util.LoginPrefs
import com.instructure.loginapi.login.util.PreviousUsersUtils
import com.instructure.loginapi.login.viewmodel.LoginViewModel
import com.instructure.pandautils.base.BaseCanvasActivity
import com.instructure.pandautils.binding.viewBinding
import com.instructure.pandautils.utils.Utils
import com.instructure.pandautils.utils.ViewStyler
import com.instructure.pandautils.utils.applyTopSystemBarInsets
import com.instructure.pandautils.utils.onClick
import com.instructure.pandautils.utils.setGone
import com.instructure.pandautils.utils.setVisible
import com.instructure.pandautils.utils.setupAsBackButton
import retrofit2.Call
import retrofit2.Response
import java.util.Locale
import javax.inject.Inject

abstract class BaseLoginWithTokenActivity : BaseCanvasActivity() {

    @Inject
    lateinit var navigation: LoginNavigation

    private val binding by viewBinding(ActivityLoginWithTokenBinding::inflate)
    private val viewModel: LoginViewModel by viewModels()
    private var previousPrefs: PrefSnapshot? = null

    @ColorInt
    protected abstract fun themeColor(): Int

    protected abstract fun userAgent(): String

    protected abstract fun refreshWidgets()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(binding.root)
        setupWindowInsets()
        setupViews()
        applyTheme()
    }

    private fun setupWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.updatePadding(
                left = insets.left,
                right = insets.right,
                bottom = insets.bottom
            )
            windowInsets
        }
    }

    private fun setupViews() = with(binding) {
        toolbar.apply {
            applyTopSystemBarInsets()
            title = getString(R.string.loginWithUserToken)
            navigationIcon?.isAutoMirrored = true
            setupAsBackButton { finish() }
        }

        loginButton.onClick { login() }
        tokenInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                login()
                true
            } else {
                false
            }
        }
    }

    private fun applyTheme() {
        ViewStyler.themeStatusBar(this)
        binding.loginButton.setTextColor(themeColor())
    }

    private fun login() = with(binding) {
        canvasUrlInput.error = null
        tokenInput.error = null
        errorText.setGone()

        val canvasUrl = normalizeCanvasUrl(canvasUrlInput.text.toString())
        val token = tokenInput.text.toString().trim()

        if (canvasUrl == null) {
            canvasUrlInput.error = getString(R.string.loginWithTokenInvalidUrl)
            return
        }

        if (token.isBlank()) {
            tokenInput.error = getString(R.string.loginWithTokenMissingToken)
            return
        }

        if (!APIHelper.hasNetworkConnection()) {
            NoInternetConnectionDialog.show(supportFragmentManager)
            return
        }

        setLoading(true)
        previousPrefs = PrefSnapshot.capture()
        applyTokenPrefs(canvasUrl, token)
        validateToken(canvasUrl, token)
    }

    private fun applyTokenPrefs(canvasUrl: CanvasUrl, token: String) {
        ApiPrefs.protocol = canvasUrl.protocol
        ApiPrefs.domain = canvasUrl.domain
        ApiPrefs.accessToken = token
        ApiPrefs.refreshToken = ""
        @Suppress("DEPRECATION")
        ApiPrefs.token = ""
        ApiPrefs.clientId = ""
        ApiPrefs.clientSecret = ""
        ApiPrefs.canvasRegion = null
        ApiPrefs.userAgent = Utils.generateUserAgent(this, userAgent())
    }

    private fun validateToken(canvasUrl: CanvasUrl, token: String) {
        UserManager.getSelf(true, object : StatusCallback<User>() {
            override fun onResponse(response: Response<User>, linkHeaders: LinkHeaders, type: ApiType) {
                if (type.isCache) return

                val user = response.body()
                if (response.isSuccessful && user != null) {
                    finishTokenLogin(canvasUrl, token, user)
                } else {
                    restorePrefs()
                    setLoading(false)
                    showError(errorMessageFor(response))
                }
            }

            override fun onFail(call: Call<User>?, error: Throwable, response: Response<*>?) {
                restorePrefs()
                setLoading(false)
                showError(errorMessageFor(response))
            }
        })
    }

    private fun finishTokenLogin(canvasUrl: CanvasUrl, token: String, user: User) {
        ApiPrefs.user = user
        refreshWidgets()
        LoginPrefs.lastSavedLogin = null
        PreviousUsersUtils.add(
            context = this,
            signedInUser = SignedInUser(
                user = user,
                domain = canvasUrl.domain,
                protocol = canvasUrl.protocol,
                token = "",
                accessToken = token,
                refreshToken = "",
                clientId = null,
                clientSecret = null,
                calendarFilterPrefs = null
            ),
            domain = canvasUrl.domain,
            user = user
        )
        navigation.startLogin(viewModel, false)
    }

    private fun setLoading(loading: Boolean) = with(binding) {
        loginButton.isEnabled = !loading
        canvasUrlInput.isEnabled = !loading
        tokenInput.isEnabled = !loading
        if (loading) progressBar.setVisible() else progressBar.setGone()
    }

    private fun restorePrefs() {
        previousPrefs?.restore()
        previousPrefs = null
    }

    private fun showError(@StringRes message: Int) = with(binding) {
        errorText.setText(message)
        errorText.setVisible()
    }

    @StringRes
    private fun errorMessageFor(response: Response<*>?): Int {
        return when (response?.code()) {
            401, 403 -> R.string.loginWithTokenUnauthorized
            else -> R.string.loginWithTokenInvalid
        }
    }

    private fun normalizeCanvasUrl(rawUrl: String): CanvasUrl? {
        val trimmedUrl = rawUrl.trim().trimEnd('/')
        if (trimmedUrl.isBlank()) return null

        val urlWithScheme = if (trimmedUrl.contains("://")) trimmedUrl else "https://$trimmedUrl"
        val uri = Uri.parse(urlWithScheme)
        val protocol = uri.scheme?.lowercase(Locale.US)
        if (protocol != "http" && protocol != "https") return null

        val host = uri.host?.lowercase(Locale.US) ?: return null
        val domain = if (uri.port == -1) host else "$host:${uri.port}"
        return CanvasUrl(protocol, domain)
    }

    private data class CanvasUrl(val protocol: String, val domain: String)

    private data class PrefSnapshot(
        val protocol: String,
        val domain: String,
        val accessToken: String,
        val refreshToken: String,
        val token: String,
        val clientId: String,
        val clientSecret: String,
        val canvasRegion: String?,
        val userAgent: String,
        val user: User?
    ) {
        fun restore() {
            ApiPrefs.protocol = protocol
            ApiPrefs.domain = domain
            ApiPrefs.accessToken = accessToken
            ApiPrefs.refreshToken = refreshToken
            @Suppress("DEPRECATION")
            ApiPrefs.token = token
            ApiPrefs.clientId = clientId
            ApiPrefs.clientSecret = clientSecret
            ApiPrefs.canvasRegion = canvasRegion
            ApiPrefs.userAgent = userAgent
            ApiPrefs.user = user
        }

        companion object {
            fun capture(): PrefSnapshot {
                return PrefSnapshot(
                    protocol = ApiPrefs.protocol,
                    domain = ApiPrefs.domain,
                    accessToken = ApiPrefs.accessToken,
                    refreshToken = ApiPrefs.refreshToken,
                    token = ApiPrefs.token,
                    clientId = ApiPrefs.clientId,
                    clientSecret = ApiPrefs.clientSecret,
                    canvasRegion = ApiPrefs.canvasRegion,
                    userAgent = ApiPrefs.userAgent,
                    user = ApiPrefs.user
                )
            }
        }
    }
}
