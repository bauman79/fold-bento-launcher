package com.personal.foldbento.widget

import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.view.ViewGroup

class WidgetHostManager(private val context: Context) {

    companion object {
        const val APPWIDGET_HOST_ID = 202608
    }

    val appWidgetManager: AppWidgetManager = AppWidgetManager.getInstance(context)
    val appWidgetHost: AppWidgetHost = AppWidgetHost(context, APPWIDGET_HOST_ID)

    private var listening = false

    fun startListening() {
        if (!listening) {
            runCatching {
                appWidgetHost.startListening()
                listening = true
            }
        }
    }

    fun stopListening() {
        if (listening) {
            runCatching {
                appWidgetHost.stopListening()
                listening = false
            }
        }
    }

    fun getInstalledWidgets(): List<AppWidgetProviderInfo> {
        return runCatching {
            appWidgetManager.installedProviders
                .sortedBy { it.loadLabel(context.packageManager).lowercase() }
        }.getOrDefault(emptyList())
    }

    fun allocateWidgetId(): Int = appWidgetHost.allocateAppWidgetId()

    fun deleteWidgetId(appWidgetId: Int) {
        if (appWidgetId >= 0) {
            runCatching { appWidgetHost.deleteAppWidgetId(appWidgetId) }
        }
    }

    fun bindIfAllowed(appWidgetId: Int, info: AppWidgetProviderInfo): Boolean {
        return runCatching {
            appWidgetManager.bindAppWidgetIdIfAllowed(appWidgetId, info.provider)
        }.getOrDefault(false)
    }

    fun createBindIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent {
        return Intent(AppWidgetManager.ACTION_APPWIDGET_BIND).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_OPTIONS, Bundle())
        }
    }

    fun createConfigureIntent(appWidgetId: Int, info: AppWidgetProviderInfo): Intent? {
        val configure = info.configure ?: return null
        return Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE).apply {
            component = configure
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
        }
    }

    fun createWidgetView(appWidgetId: Int, widthDp: Int, heightDp: Int): AppWidgetHostView? {
        if (appWidgetId < 0) return null
        val info = appWidgetManager.getAppWidgetInfo(appWidgetId) ?: return null
        return runCatching {
            appWidgetHost.createView(context, appWidgetId, info).apply {
                (parent as? ViewGroup)?.removeView(this)
                setAppWidget(appWidgetId, info)
                applySize(this, widthDp, heightDp)
            }
        }.getOrNull()
    }

    @Suppress("DEPRECATION")
    fun applySize(hostView: AppWidgetHostView, widthDp: Int, heightDp: Int) {
        val w = widthDp.coerceAtLeast(100)
        val h = heightDp.coerceAtLeast(80)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                hostView.updateAppWidgetSize(Bundle(), listOf(SizeF(w.toFloat(), h.toFloat())))
            } else {
                hostView.updateAppWidgetSize(Bundle(), w, h, w, h)
            }
        }
    }
}
