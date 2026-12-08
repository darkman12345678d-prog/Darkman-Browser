package com.darkman.browser

import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.net.URLEncoder

class MainActivity : Activity() {
    private val tabs = mutableListOf<WebView>()
    private var active = 0
    private lateinit var root: LinearLayout
    private lateinit var address: EditText
    private lateinit var webHolder: LinearLayout
    private lateinit var tabLabel: TextView
    private val history = mutableListOf<String>()
    private val bookmarks = linkedSetOf<String>()

    private val current: WebView?
        get() = if (tabs.isNotEmpty()) tabs.getOrNull(active) else null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CookieManager.getInstance().setAcceptCookie(true)
        buildUi()
        newTab("https://www.google.com")
    }

    private fun buildUi() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFF101010.toInt())
            setPadding(8, 8, 8, 8)
        }

        val brand = TextView(this).apply {
            text = "DARKMAN  •  BROWSER"
            textSize = 19f
            setTextColor(0xFFFF4545.toInt())
            gravity = Gravity.CENTER_VERTICAL
            setPadding(8, 8, 8, 8)
        }
        root.addView(brand, LinearLayout.LayoutParams(-1, 44))

        address = EditText(this).apply {
            hint = "جست‌وجو یا وارد کردن آدرس"
            textSize = 15f
            singleLine = true
            setTextColor(0xFFFFFFFF.toInt())
            setHintTextColor(0xFFAAAAAA.toInt())
            setBackgroundColor(0xFF292929.toInt())
            setPadding(14, 4, 14, 4)
            imeOptions = EditorInfo.IME_ACTION_GO
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_GO || action == EditorInfo.IME_ACTION_DONE) {
                    navigate(address.text.toString())
                    true
                } else false
            }
        }
        root.addView(address, LinearLayout.LayoutParams(-1, 48))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        addButton(controls, "‹") { if (current?.canGoBack() == true) current?.goBack() }
        addButton(controls, "›") { if (current?.canGoForward() == true) current?.goForward() }
        addButton(controls, "↻") { current?.reload() }
        addButton(controls, "+ تب") { newTab("https://www.google.com") }
        addButton(controls, "تب‌ها") { cycleTabs() }
        root.addView(controls, LinearLayout.LayoutParams(-1, 46))

        val extras = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        tabLabel = TextView(this).apply {
            text = "تب ۱"
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }
        extras.addView(tabLabel, LinearLayout.LayoutParams(0, 38, 1f))
        addButton(extras, "★") { current?.url?.let {
            bookmarks.add(it)
            Toast.makeText(this, "به نشانک‌ها اضافه شد", Toast.LENGTH_SHORT).show()
        } }
        addButton(extras, "تاریخچه") {
            val items = history.takeLast(8).asReversed()
            if (items.isNotEmpty()) navigate(items.first())
            else Toast.makeText(this, "تاریخچه خالی است", Toast.LENGTH_SHORT).show()
        }
        root.addView(extras, LinearLayout.LayoutParams(-1, 38))

        webHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        root.addView(webHolder, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun addButton(parent: LinearLayout, label: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF303030.toInt())
            setOnClickListener { action() }
        }
        parent.addView(button, LinearLayout.LayoutParams(0, -1, 1f).apply {
            setMargins(2, 2, 2, 2)
        })
    }

    private fun newTab(url: String) {
        val web = WebView(this)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true
        web.settings.javaScriptCanOpenWindowsAutomatically = false
        web.settings.setSupportMultipleWindows(false)
        web.settings.userAgentString = web.settings.userAgentString
        web.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, pageUrl: String) {
                if (view == current) {
                    address.setText(pageUrl)
                    tabLabel.text = "تب ${active + 1} از ${tabs.size}"
                }
                if (pageUrl.startsWith("http")) history.add(pageUrl)
            }
        }
        web.webChromeClient = WebChromeClient()
        web.setDownloadListener(DownloadListener { downloadUrl, userAgent, contentDisposition, mimeType, _ ->
            try {
                val request = DownloadManager.Request(Uri.parse(downloadUrl))
                request.setMimeType(mimeType)
                request.addRequestHeader("User-Agent", userAgent)
                val cookies = CookieManager.getInstance().getCookie(downloadUrl)
                if (cookies != null) request.addRequestHeader("cookie", cookies)
                request.setTitle("Darkman download")
                request.setDescription("در حال دانلود فایل")
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "darkman_download")
                val manager = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                manager.enqueue(request)
                Toast.makeText(this, "دانلود شروع شد", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this, "شروع دانلود ناموفق بود", Toast.LENGTH_SHORT).show()
            }
        })
        tabs.add(web)
        active = tabs.lastIndex
        webHolder.removeAllViews()
        webHolder.addView(web, ViewGroup.LayoutParams(-1, -1))
        web.loadUrl(url)
        tabLabel.text = "تب ${active + 1} از ${tabs.size}"
    }

    private fun cycleTabs() {
        if (tabs.size < 2) {
            Toast.makeText(this, "فعلاً فقط یک تب باز است", Toast.LENGTH_SHORT).show()
            return
        }
        active = (active + 1) % tabs.size
        webHolder.removeAllViews()
        webHolder.addView(current, ViewGroup.LayoutParams(-1, -1))
        address.setText(current?.url ?: "")
        tabLabel.text = "تب ${active + 1} از ${tabs.size}"
    }

    private fun navigate(input: String) {
        val value = input.trim()
        if (value.isEmpty()) return
        val target = when {
            value.startsWith("https://") || value.startsWith("http://") -> value
            value.contains(".") && !value.contains(" ") -> "https://$value"
            else -> "https://www.google.com/search?q=" + URLEncoder.encode(value, "UTF-8")
        }
        if (current == null) newTab(target) else current?.loadUrl(target)
    }

    override fun onBackPressed() {
        if (current?.canGoBack() == true) current?.goBack()
        else if (tabs.size > 1) {
            current?.let { webHolder.removeView(it); it.destroy() }
            tabs.removeAt(active)
            active = (active - 1).coerceAtLeast(0)
            webHolder.removeAllViews()
            webHolder.addView(current, ViewGroup.LayoutParams(-1, -1))
            tabLabel.text = "تب ${active + 1} از ${tabs.size}"
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        tabs.forEach { it.destroy() }
        tabs.clear()
        super.onDestroy()
    }
}
