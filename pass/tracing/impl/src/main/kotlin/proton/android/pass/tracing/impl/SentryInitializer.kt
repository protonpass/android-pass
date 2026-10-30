/*
 * Copyright (c) 2023-2026 Proton AG
 * This file is part of Proton AG and Proton Pass.
 *
 * Proton Pass is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Pass is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Pass.  If not, see <https://www.gnu.org/licenses/>.
 */

/*
 * Copyright (c) 2022 Proton Technologies AG
 * This file is part of Proton Technologies AG and Proton Mail.
 *
 * Proton Mail is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * Proton Mail is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with Proton Mail. If not, see <https://www.gnu.org/licenses/>.
 */

package proton.android.pass.tracing.impl

import android.content.Context
import androidx.startup.Initializer
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.sentry.SentryLevel
import io.sentry.SentryOptions
import io.sentry.android.core.SentryAndroid
import me.proton.core.util.android.sentry.TimberLoggerIntegration
import me.proton.core.util.android.sentry.project.AccountSentryHubBuilder
import proton.android.pass.account.api.DeviceSettingsListener
import proton.android.pass.appconfig.api.AppConfig
import proton.android.pass.appconfig.api.BuildFlavor.Companion.toValue
import proton.android.pass.log.api.PrivacySanitizer
import java.util.concurrent.atomic.AtomicBoolean

class SentryInitializer : Initializer<Unit> {

    override fun create(context: Context) {
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            SentryInitializerEntryPoint::class.java
        )
        val appConfig = entryPoint.appConfig()
        val privacySanitizer = entryPoint.privacySanitizer()
        val isCrashReportEnabled = AtomicBoolean(true)

        entryPoint.deviceSettingsListener()
            .onChanged { settings ->
                isCrashReportEnabled.set(settings.isCrashReportEnabled)

                // By default true, but should always minimal sentry logs.
                if (settings.isCrashReportEnabled) {
                    if (appConfig.sentryDSN?.isNotBlank() == true) {
                        SentryAndroid.init(context) { options ->
                            options.isDebug = appConfig.isDebug
                            options.dsn = appConfig.sentryDSN
                            options.release = appConfig.versionName
                            options.environment = appConfig.flavor.toValue()
                            options.isAttachAnrThreadDump = true
                            options.beforeBreadcrumb = sanitizingBeforeBreadcrumbCallback(privacySanitizer)
                            options.beforeSend = sanitizingBeforeSendCallback(privacySanitizer)
                            if (!appConfig.isDebug) {
                                options.addIntegration(
                                    TimberLoggerIntegration(
                                        minEventLevel = SentryLevel.ERROR,
                                        minBreadcrumbLevel = SentryLevel.INFO
                                    )
                                )
                            }
                        }
                    }
                } else {
                    SentryAndroid.init(context) { options ->
                        options.dsn = ""
                    }
                }
            }

        entryPoint.accountSentryHubBuilder().invoke(
            sentryDsn = appConfig.accountSentryDSN ?: ""
        ) { options ->
            options.isEnableAppLifecycleBreadcrumbs = false
            configureAccountHubSanitization(options, privacySanitizer, isCrashReportEnabled)
        }
    }

    private fun configureAccountHubSanitization(
        options: SentryOptions,
        privacySanitizer: PrivacySanitizer,
        isCrashReportEnabled: AtomicBoolean
    ) {
        options.beforeBreadcrumb = sanitizingBeforeBreadcrumbCallback(privacySanitizer)
        val sanitizeEvent = sanitizingBeforeSendCallback(privacySanitizer)
        options.beforeSend = SentryOptions.BeforeSendCallback { event, hint ->
            if (isCrashReportEnabled.get()) sanitizeEvent.execute(event, hint) else null
        }
    }

    override fun dependencies(): List<Class<out Initializer<*>>> = emptyList()

    private fun sanitizingBeforeBreadcrumbCallback(privacySanitizer: PrivacySanitizer) =
        SentryOptions.BeforeBreadcrumbCallback { breadcrumb, _ ->
            breadcrumb.apply {
                message = message?.let(privacySanitizer::sanitize)
            }
        }

    private fun sanitizingBeforeSendCallback(privacySanitizer: PrivacySanitizer) =
        SentryOptions.BeforeSendCallback { event, _ ->
            event.apply {
                message?.let { msg ->
                    msg.message = msg.message?.let(privacySanitizer::sanitize)
                    msg.formatted = msg.formatted?.let(privacySanitizer::sanitize)
                    msg.params = msg.params?.map(privacySanitizer::sanitize)
                }
                exceptions?.forEach { exception ->
                    exception.value = exception.value?.let(privacySanitizer::sanitize)
                }
                breadcrumbs?.forEach { breadcrumb ->
                    breadcrumb.message = breadcrumb.message?.let(privacySanitizer::sanitize)
                }
            }
        }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface SentryInitializerEntryPoint {
        fun accountSentryHubBuilder(): AccountSentryHubBuilder
        fun appConfig(): AppConfig
        fun deviceSettingsListener(): DeviceSettingsListener
        fun privacySanitizer(): PrivacySanitizer
    }
}
