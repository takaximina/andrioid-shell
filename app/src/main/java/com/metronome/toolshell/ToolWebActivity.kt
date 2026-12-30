package com.metronome.toolshell

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager as AndroidPackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.webkit.WebViewAssetLoader
import java.io.File
import java.util.concurrent.Executors

/** 点击工具标签时才执行：请求最新 hash -> 与本地目录比对 -> 必要时下载校验解压 -> WebView 加载本地包。 */
class ToolWebActivity : Activity() {
    private val io = Executors.newSingleThreadExecutor()
    private lateinit var webView: WebView
    private lateinit var loading: LinearLayout
    private lateinit var loadingText: TextView
    private lateinit var progress: ProgressBar

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val code = intent.getStringExtra("code").orEmpty()
        val name = intent.getStringExtra("name").orEmpty()
        title = name

        webView = WebView(this).apply {
            visibility = View.GONE
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                allowFileAccess = false
                allowContentAccess = false
                cacheMode = WebSettings.LOAD_DEFAULT
            }
        }
        loadingText = TextView(this).apply {
            text = "正在检查 $name 工具包…"
            textSize = 16f
            setTextColor(Color.rgb(55, 65, 81))
            gravity = Gravity.CENTER
        }
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleSmall)
        loading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            addView(loadingText)
            addView(progress, LinearLayout.LayoutParams(80, 80).apply { topMargin = 24 })
        }
        setContentView(FrameLayout(this).apply {
            addView(webView, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
            addView(loading, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT))
        })

        openTool(code)
    }

    private fun openTool(code: String) {
        io.execute {
            try {
                val data = ApiClient.getJson("/client/tools/$code/latest-hash")
                val hash = data.optString("hash")
                if (hash.isEmpty()) throw IllegalStateException("服务端未返回工具包 hash")

                // 命中本地目录则直接使用，不下载
                val dir = PackageManager.ensurePackage(filesDir, code, hash)

                runOnUiThread {
                    val loader = WebViewAssetLoader.Builder()
                        .addPathHandler(
                            "/tools/",
                            WebViewAssetLoader.InternalStoragePathHandler(this, File(filesDir, "tools"))
                        )
                        .build()
                    webView.webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ) = request?.url?.let { loader.shouldInterceptRequest(it) }
                    }
                    webView.webChromeClient = object : WebChromeClient() {
                        override fun onPermissionRequest(request: PermissionRequest) {
                            val audioGranted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                                AndroidPackageManager.PERMISSION_GRANTED
                            val toGrant = request.resources.filter {
                                audioGranted && it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                            }.toTypedArray()
                            if (toGrant.isNotEmpty()) request.grant(toGrant) else request.deny()
                        }
                    }
                    loading.visibility = View.GONE
                    webView.visibility = View.VISIBLE
                    webView.loadUrl("https://appassets.androidplatform.net/tools/$code/$hash/index.html")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    progress.visibility = View.GONE
                    loadingText.text = "加载工具失败：${e.message}"
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        super.onDestroy()
        webView.destroy()
        io.shutdownNow()
    }
}
