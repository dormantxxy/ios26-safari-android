package com.ios26.safari.ui.browser

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.print.PrintDocumentAdapter
import android.util.AttributeSet
import android.view.MotionEvent
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import kotlin.math.abs

/**
 * 系统默认内核 WebView 封装。
 * - 启用 JavaScript / DOM Storage / 多窗口。
 * - 通过回调把加载进度、标题、滚动位置上报给 Compose 层。
 * - 左边缘右滑前进、右边缘左滑后退（iOS Safari 经典手势）。
 * - 顶部下拉刷新进度与触发回调（基于原生触摸事件，无需第三方库）。
 * - 文本缩放、桌面模式、打印/PDF 适配器、翻译降级提示。
 */
internal class SafariWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : WebView(context, attrs) {

    // ---- 加载回调 ----
    var onPageStartedCallback: ((String) -> Unit)? = null
    var onPageFinishedCallback: ((String, String) -> Unit)? = null
    var onProgressCallback: ((Int) -> Unit)? = null
    var onTitleCallback: ((String) -> Unit)? = null
    var onScrollCallback: ((scrollY: Int, oldScrollY: Int) -> Unit)? = null
    var onNavStateCallback: ((canBack: Boolean, canForward: Boolean) -> Unit)? = null

    // ---- 手势回调 ----
    var onGoBackGesture: (() -> Unit)? = null
    var onGoForwardGesture: (() -> Unit)? = null
    var onPullProgress: ((Float) -> Unit)? = null
    var onPullToRefresh: (() -> Unit)? = null

    // ---- 触摸状态 ----
    private var downX = 0f
    private var downY = 0f
    private var edgeMode = EDGE_NONE
    private var gestureFired = false

    init {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            builtInZoomControls = false
            displayZoomControls = false
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            @Suppress("DEPRECATION")
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
        }

        webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                super.onPageStarted(view, url, favicon)
                onPageStartedCallback?.invoke(url ?: "")
                notifyNavState()
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val finalUrl = url ?: ""
                onPageFinishedCallback?.invoke(finalUrl, title ?: "")
                notifyNavState()
            }

            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val url = request?.url?.toString() ?: return false
                return if (url.startsWith("http://", true) || url.startsWith("https://", true)) {
                    false
                } else {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                    true
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?,
            ) {
                super.onReceivedError(view, request, error)
                notifyNavState()
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                super.onProgressChanged(view, newProgress)
                onProgressCallback?.invoke(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                super.onReceivedTitle(view, title)
                onTitleCallback?.invoke(title ?: "")
            }
        }
    }

    private fun notifyNavState() {
        onNavStateCallback?.invoke(canGoBack(), canGoForward())
    }

    /**
     * 边缘手势 + 下拉刷新的统一触摸监听。
     * 仅观察事件并回调，始终返回 super，不干扰 WebView 自身的点击/滚动。
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                gestureFired = false
                val edge = (EDGE_WIDTH * resources.displayMetrics.density).coerceAtMost(width / 4f)
                edgeMode = when {
                    event.x <= edge -> EDGE_LEFT
                    event.x >= width - edge -> EDGE_RIGHT
                    else -> EDGE_NONE
                }
            }
            MotionEvent.ACTION_MOVE -> {
                if (!gestureFired) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (edgeMode != EDGE_NONE && abs(dx) > SWIPE_THRESHOLD && abs(dx) > abs(dy) * 1.4f) {
                        if (edgeMode == EDGE_RIGHT && dx < 0) {
                            onGoBackGesture?.invoke(); gestureFired = true
                        } else if (edgeMode == EDGE_LEFT && dx > 0) {
                            onGoForwardGesture?.invoke(); gestureFired = true
                        }
                    } else if (edgeMode == EDGE_NONE && scrollY <= 2 && dy > 0 && dy > abs(dx) * 1.2f) {
                        val progress = (dy / (PULL_THRESHOLD * resources.displayMetrics.density)).coerceIn(0f, 1f)
                        onPullProgress?.invoke(progress)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (edgeMode == EDGE_NONE && !gestureFired) {
                    val dy = event.y - downY
                    if (scrollY <= 2 && dy > PULL_THRESHOLD * resources.displayMetrics.density) {
                        onPullToRefresh?.invoke()
                    }
                }
                onPullProgress?.invoke(0f)
                edgeMode = EDGE_NONE
            }
        }
        return super.dispatchTouchEvent(event)
    }

    override fun onScrollChanged(l: Int, t: Int, oldl: Int, oldt: Int) {
        super.onScrollChanged(l, t, oldl, oldt)
        onScrollCallback?.invoke(t, oldt)
    }

    /** 执行 JS 并取回字符串结果（用于页面查找、正文提取等）。 */
    fun evaluateJs(script: String, callback: (String) -> Unit) {
        evaluateJavascript(script) { value -> callback(value ?: "") }
    }

    fun setDesktopMode(enabled: Boolean) {
        settings.userAgentString = if (enabled) DESKTOP_UA else null
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        reload()
    }

    /** 文本缩放档位（百分比，Safari 提供 50%~200%）。 */
    fun setTextZoom(percent: Int) {
        settings.textZoom = percent.coerceIn(50, 200)
        reload()
    }

    /** 系统打印 / 保存为 PDF 所需的适配器。 */
    fun createPrintAdapter(): PrintDocumentAdapter = createPrintDocumentAdapter("Safari 打印")

    /** 网页翻译降级提示：真正的翻译需在线翻译服务，见回传说明。 */
    fun showTranslateHint() {
        evaluateJs(
            "(function(){var d=document.createElement('div');" +
                "d.style.cssText='position:fixed;top:0;left:0;right:0;z-index:2147483647;" +
                "background:rgba(10,132,255,.92);color:#fff;font:14px -apple-system,sans-serif;" +
                "padding:10px;text-align:center';" +
                "d.textContent='网页翻译需在线翻译服务，当前为本地降级模式';" +
                "document.body.appendChild(d);setTimeout(function(){d.remove()},2600)})()",
            {},
        )
    }

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val EDGE_WIDTH = 24f
        private const val SWIPE_THRESHOLD = 56f
        private const val PULL_THRESHOLD = 110f
        private const val EDGE_NONE = 0
        private const val EDGE_LEFT = 1
        private const val EDGE_RIGHT = 2
    }
}
