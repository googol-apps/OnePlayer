/*
 *  Copyright (c) 2025 Zakir Sheikh
 *
 *  Created by Zakir Sheikh on $today.date.
 *
 *  Licensed under the Apache License, Version 2.0 (the "License");
 *  you may not use this file except in compliance with the License.
 *  You may obtain a copy of the License at
 *
 *   https://www.apache.org/licenses/LICENSE-2.0
 *
 *  Unless required by applicable law or agreed to in writing, software
 *  distributed under the License is distributed on an "AS IS" BASIS,
 *  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 */

package com.zs.audiofy.settings

import android.view.Gravity
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.NonRestartableComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.DialogProperties
import com.zs.audiofy.common.AppConfig
import com.zs.audiofy.common.Res
import com.zs.audiofy.common.compose.LocalSystemFacade
import com.zs.audiofy.common.compose.toCssHex
import com.zs.audiofy.common.vectorResource
import com.zs.compose.foundation.textResource
import com.zs.compose.theme.AlertDialog
import com.zs.compose.theme.AppTheme
import com.zs.compose.theme.BaseListItem
import com.zs.compose.theme.Chip
import com.zs.compose.theme.ChipDefaults
import com.zs.compose.theme.Icon
import com.zs.compose.theme.LocalWindowSize
import com.zs.compose.theme.Preference
import com.zs.compose.theme.TextButton
import com.zs.compose.theme.minimumInteractiveComponentSize
import com.zs.compose.theme.text.Label
import com.zs.core.BuildConfig

@Composable
context(_: RouteSettings, scope: ColumnScope)
fun AboutUs() {
    with(scope){
        // The app version and check for updates.
        val facade = LocalSystemFacade.current
        BaseListItem(
            heading = { Label(textResource(Res.string.version), fontWeight = FontWeight.Bold) },
            subheading = {
                Label(
                    textResource(Res.string.version_info_s, AppConfig.VERSION_NAME)
                )
            },
            footer = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Res.space.small),
                    content = {
                        TextButton(
                            textResource(Res.string.update_audiofy),
                            onClick = { facade.initiateUpdateFlow(true) })
                        TextButton(
                            textResource(Res.string.join_the_beta),
                            onClick = { facade.launch(Res.app.intent_join_beta) },
                            enabled = false
                        )
                    }
                )
            },
            leading = {
                Icon(
                    imageVector = vectorResource(Res.drawable.ic_release_alert),
                    contentDescription = null
                )
            },
        )

        // Privacy Policy
        var expanded by remember { mutableStateOf(false) }
        if (expanded)
            PrivacyPolicyDialog { expanded = false }
        Preference(
            text = textResource(Res.string.pref_privacy_policy),
            icon = vectorResource(Res.drawable.ic_privacy_tip),
            modifier = Modifier
                .clip(AppTheme.shapes.medium)
                .clickable { expanded = true },
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(Res.space.small)
        ) {
            val colors = ChipDefaults.chipColors(
                backgroundColor = AppTheme.colors.background(1.dp),
                contentColor = AppTheme.colors.accent
            )
            Chip(
                content = { Label(textResource(Res.string.star_and_review)) },
                leadingIcon = { Icon(vectorResource(Res.drawable.ic_rate_review_outline), null) },
                onClick = {
                    when (BuildConfig.FLAVOR){
                        BuildConfig.FLAVOR_COMMUNITY -> facade.launch(Res.app.intent_github)
                        else -> facade.launchAppStore()
                    }
                },
                colors = colors,
                shape = AppTheme.shapes.xSmall
            )

            Chip(
                content = { Label(textResource(Res.string.share_app_label)) },
                leadingIcon = { Icon(vectorResource(Res.drawable.ic_share), null) },
                onClick = { facade.launch(Res.app.intent_share_app) },
                colors = colors,
                shape = AppTheme.shapes.xSmall
            )
        }
    }
}

/**
 * URL of the flavor-specific privacy policy page, hosted on GitHub Pages.
 *
 * - gold     -> `privacy_policy_gold`
 * - standard -> `privacy_policy`
 * - plus     -> `privacy_policy_plus`
 * - other (e.g. community/FOSS) -> `privacy_policy_foss`
 */
private val FLAVORED_PRIVACY_POLICY_URL = "https://googol-apps.github.io/oneplayer/" + when(BuildConfig.FLAVOR){
    BuildConfig.FLAVOR_GOLD -> "privacy_policy_gold"
    BuildConfig.FLAVOR_STANDARD -> "privacy_policy"
    BuildConfig.FLAVOR_PLUS -> "privacy_policy_plus"
    else -> "privacy_policy_foss"
}

/**
 * Dialog showing the flavor-specific privacy policy in a [WebView].
 *
 * Structure:
 * - **Dialog shell:** full-width [AlertDialog], centered in landscape and bottom-anchored
 *   in portrait, with a title and a decorative privacy icon.
 * - **Content:** a [WebView] whose page is restyled at load time to match [AppTheme]
 *   (transparent background, theme text and link colors) via injected CSS.
 * - **Error handling:** if loading fails, theming is skipped so the error page isn't restyled.
 *
 * @param onDismissRequest Called when the user dismisses the dialog.
 */
@Composable
@NonRestartableComposable
private fun PrivacyPolicyDialog(onDismissRequest: () -> Unit) {
    val size = LocalWindowSize.current
    val (width, height) = size
    AlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        gravity = if (width > height) Gravity.CENTER else Gravity.BOTTOM,
        title = { Label(textResource(Res.string.scr_privacy_policy_title), fontWeight = FontWeight.Light) },
        navigationIcon = {
            Icon(
                imageVector = vectorResource(Res.drawable.ic_privacy_tip),
                contentDescription = null,
                modifier = Modifier.minimumInteractiveComponentSize()
            )
        },
    ) {
        val colors = AppTheme.colors

        val maxHeight = if (width > height) size.rawValue.height * 0.9f else size.rawValue.height * 0.5f
        /*
         * WebView hosting the policy page.
         * - Height is clamped to 200-500dp and animates as content size changes.
         * - Background is transparent so the dialog surface shows through.
         * - JavaScript is enabled only to inject theme CSS (page is our own).
         */
        AndroidView(
            modifier = Modifier
                .heightIn(200.dp, maxHeight)
                .animateContentSize(AppTheme.motionScheme.fastEffectsSpec()),
            factory = { context ->
                WebView(context).apply {
                    setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    settings.javaScriptEnabled = true // needed to inject CSS; fine for your own page

                    /*
                     * Load callbacks and theming.
                     * - onPageFinished: injects a <style> tag overriding background, text and
                     *   link colors with the app theme (`!important` beats the page's own CSS).
                     * - onReceivedError: sets [isError] so theming is skipped on failed loads.
                     */
                    var isError = false
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (isError) return

                            // One raw string: JS wrapper with the CSS inside a backtick
                            // template literal, which allows multi-line content.
                            val js = """
                                var s = document.createElement('style');
                                s.textContent = `
                                    html, body {
                                        background: transparent !important;
                                        color: ${colors.onBackground.toCssHex()} !important;
                                    }
                                    a {
                                        color: ${colors.accent.toCssHex()} !important;
                                    }
                                `;
                                document.head.appendChild(s);
                            """.trimIndent()

                            view?.evaluateJavascript(js, null)
                        }

                        override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                            isError = true
                        }
                    }

                    // Start loading the flavor-specific policy page.
                    loadUrl(FLAVORED_PRIVACY_POLICY_URL)
                }
            }
        )
    }
}