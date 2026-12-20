package com.codex.youtubelive

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.codex.youtubelive.ui.YoutubeLiveApp
import com.codex.youtubelive.ui.YoutubeLiveTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if ((applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
            WebView.setWebContentsDebuggingEnabled(true)
        }
        setContent {
            YoutubeLiveTheme {
                YoutubeLiveApp()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        CookieManager.getInstance().flush()
    }

    override fun onStop() {
        super.onStop()
        CookieManager.getInstance().flush()
    }
}

class WebFullscreenHost(private val activity: Activity) {
    private val content = activity.findViewById<ViewGroup>(android.R.id.content)
    private var callback: WebChromeClient.CustomViewCallback? = null
    private var customView: View? = null
    private var previousOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED

    var isActive by mutableStateOf(false)
        private set

    fun show(view: View, customViewCallback: WebChromeClient.CustomViewCallback) {
        if (isActive) hide()
        previousOrientation = activity.requestedOrientation
        callback = customViewCallback
        customView = view
        view.setBackgroundColor(Color.BLACK)
        content.addView(
            view,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        isActive = true
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        setSystemBarsVisible(activity, false)
    }

    fun hide() {
        if (!isActive) return
        isActive = false
        customView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        customView = null
        activity.requestedOrientation = previousOrientation
        setSystemBarsVisible(activity, true)
        val pendingCallback = callback
        callback = null
        pendingCallback?.onCustomViewHidden()
    }

    fun dispose() {
        if (isActive) hide()
    }
}

internal fun setSystemBarsVisible(activity: Activity, visible: Boolean) {
    val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
    if (visible) {
        controller.show(WindowInsetsCompat.Type.systemBars())
    } else {
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }
}

