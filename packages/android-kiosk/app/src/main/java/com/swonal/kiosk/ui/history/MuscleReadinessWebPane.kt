package com.swonal.kiosk.ui.history

import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.swonal.kiosk.db.history.muscleReadiness
import com.swonal.kiosk.history.toJson
import com.swonal.kiosk.model.Units
import com.swonal.kiosk.theme.SwonalFonts
import com.swonal.kiosk.ui.SwonalWebActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.WebExtension
import java.util.Locale

/** A read-only host for the bundled Companion dashboard inside the native History screen. */
internal class MuscleReadinessWebPane(private val host: HistoryHost, private val lifterId: String) {
    private val context = host.context
    private val palette = host.palette
    private val web = GeckoView(context)
    private val status = TextView(context).apply {
        text = "Loading muscle recovery…"
        textSize = 16f
        setTextColor(palette.textMuted)
        typeface = SwonalFonts.interSemiBold(context)
        gravity = Gravity.CENTER
    }
    private val endpoint = Uri.parse(host.repo.prefs.localWebBaseUrl).buildUpon()
        .appendPath("readiness.html").build()
    private var activeSession: GeckoSession? = null

    val view: View = FrameLayout(context).apply {
        setBackgroundColor(palette.bgCanvas)
        addView(web, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(status, FrameLayout.LayoutParams(MATCH, MATCH))
        addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(v: View) = open()
            override fun onViewDetachedFromWindow(v: View) = close()
        })
    }

    private fun isDashboard(url: String?): Boolean {
        val uri = url?.let(Uri::parse) ?: return false
        return uri.scheme == endpoint.scheme && uri.host == endpoint.host &&
            uri.port == endpoint.port && uri.path == endpoint.path && uri.userInfo == null
    }

    private fun open() {
        status.visibility = View.VISIBLE
        status.text = "Loading muscle recovery…"
        val runtime = try {
            SwonalWebActivity.getOrCreateRuntime(context.applicationContext, palette.isDark)
        } catch (_: Exception) {
            status.text = "Couldn’t open muscle recovery."
            return
        }
        val session = GeckoSession()
        activeSession = session
        session.navigationDelegate = object : GeckoSession.NavigationDelegate {
            override fun onLoadRequest(
                session: GeckoSession,
                request: GeckoSession.NavigationDelegate.LoadRequest
            ): GeckoResult<AllowOrDeny> =
                GeckoResult.fromValue(if (isDashboard(request.uri)) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
        }
        session.progressDelegate = object : GeckoSession.ProgressDelegate {
            override fun onPageStop(session: GeckoSession, success: Boolean) {
                if (activeSession !== session) return
                if (success) status.visibility = View.GONE else status.text = "Couldn’t open muscle recovery."
            }
        }
        runtime.webExtensionController.ensureBuiltIn(EXTENSION_PATH, EXTENSION_ID).then<Void>(
            { extension ->
                if (extension != null) web.post {
                    if (activeSession !== session) return@post
                    session.webExtensionController.setMessageDelegate(extension, readinessDelegate(session), NATIVE_APP)
                    session.open(runtime)
                    web.setSession(session)
                    session.loadUri(dashboardUrl().toString())
                }
                null
            },
            {
                web.post {
                    if (activeSession === session) status.text = "Couldn’t open muscle recovery."
                }
                null
            }
        )
    }

    private fun dashboardUrl(): Uri {
        val ui = host.repo.uiStateFlow.value
        val user = ui.users.firstOrNull { it.id == lifterId }
        return endpoint.buildUpon()
            .appendQueryParameter("theme", if (palette.isDark) "dark" else "light")
            .appendQueryParameter("accent", user?.accentColor ?: String.format(Locale.ROOT, "#%06x", palette.accentPrimary and 0xffffff))
            .appendQueryParameter("unit", if (Units.isKg(user?.weightUnit ?: ui.activeUnit)) "KG" else "LB")
            .build()
    }

    private fun readinessDelegate(session: GeckoSession) = object : WebExtension.MessageDelegate {
        override fun onMessage(nativeApp: String, message: Any, sender: WebExtension.MessageSender): GeckoResult<Any> {
            val response = GeckoResult<Any>()
            if (nativeApp != NATIVE_APP || message != "readiness" || sender.session !== session ||
                activeSession !== session || !isDashboard(sender.url) || host.repo.uiStateFlow.value.authRequired
            ) {
                response.completeExceptionally(IllegalStateException("Readiness is unavailable"))
                return response
            }
            host.scope.launch {
                try {
                    val data = withContext(Dispatchers.IO) {
                        host.repo.localDb.muscleReadiness(lifterId, System.currentTimeMillis()).toJson().toString()
                    }
                    if (activeSession === session && !host.repo.uiStateFlow.value.authRequired) {
                        response.complete(data)
                    } else {
                        response.completeExceptionally(IllegalStateException("Readiness is unavailable"))
                    }
                } catch (cancelled: CancellationException) {
                    response.completeExceptionally(cancelled)
                    throw cancelled
                } catch (error: Exception) {
                    response.completeExceptionally(error)
                }
            }
            return response
        }
    }

    private fun close() {
        val session = activeSession ?: return
        activeSession = null
        if (session.isOpen) {
            web.releaseSession()
            session.close()
        }
    }

    private companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val EXTENSION_ID = "readiness@swonal.local"
        const val EXTENSION_PATH = "resource://android/assets/readiness-extension/"
        const val NATIVE_APP = "muscleReadiness"
    }
}
