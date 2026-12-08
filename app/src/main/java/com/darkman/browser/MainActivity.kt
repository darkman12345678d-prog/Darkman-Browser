
package com.darkman.browser

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.URLUtil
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

    private var pendingWebPermission: PermissionRequest? = null
    private var pendingDownload: (() -> Unit)? = null

    private val WEB_PERMISSION_CODE = 200
    private val DOWNLOAD_PERMISSION_CODE = 201

    private val current: WebView?
        get() = tabs.getOrNull(active)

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
            textSize = 20f
            setTextColor(0xFFFF4545.toInt())
            gravity = Gravity.CENTER
        }

        root.addView(
            brand,
            LinearLayout.LayoutParams(-1, 45)
        )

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
                if (
                    action == EditorInfo.IME_ACTION_GO ||
                    action == EditorInfo.IME_ACTION_DONE
                ) {
                    navigate(address.text.toString())
                    true
                } else {
                    false
                }
            }
        }

        root.addView(
            address,
            LinearLayout.LayoutParams(-1, 48)
        )

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        addButton(controls, "‹") {
            if (current?.canGoBack() == true) {
                current?.goBack()
            }
        }

        addButton(controls, "›") {
            if (current?.canGoForward() == true) {
                current?.goForward()
            }
        }

        addButton(controls, "↻") {
            current?.reload()
        }

        addButton(controls, "+ تب") {
            newTab("https://www.google.com")
        }

        addButton(controls, "تب‌ها") {
            cycleTabs()
        }

        root.addView(
            controls,
            LinearLayout.LayoutParams(-1, 46)
        )

        val extras = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        tabLabel = TextView(this).apply {
            text = "تب ۱"
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
        }

        extras.addView(
            tabLabel,
            LinearLayout.LayoutParams(0, 40, 1f)
        )

        addButton(extras, "★") {
            current?.url?.let {
                bookmarks.add(it)
                Toast.makeText(
                    this,
                    "به نشانک‌ها اضافه شد",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        addButton(extras, "تاریخچه") {
            val last = history.lastOrNull()

            if (last != null) {
                navigate(last)
            } else {
                Toast.makeText(
                    this,
                    "تاریخچه خالی است",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        root.addView(
            extras,
            LinearLayout.LayoutParams(-1, 40)
        )

        webHolder = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        root.addView(
            webHolder,
            LinearLayout.LayoutParams(-1, 0, 1f)
        )

        setContentView(root)
    }

    private fun addButton(
        parent: LinearLayout,
        label: String,
        action: () -> Unit
    ) {

        val button = Button(this).apply {
            text = label
            textSize = 12f
            isAllCaps = false
            setTextColor(0xFFFFFFFF.toInt())
            setBackgroundColor(0xFF303030.toInt())
            setOnClickListener {
                action()
            }
        }

        parent.addView(
            button,
            LinearLayout.LayoutParams(0, -1, 1f).apply {
                setMargins(2, 2, 2, 2)
            }
        )
    }

    private fun newTab(url: String) {

        val web = WebView(this)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
        }

        web.webViewClient = object : WebViewClient() {

            override fun onPageFinished(
                view: WebView,
                pageUrl: String
            ) {

                if (view == current) {
                    address.setText(pageUrl)
                    tabLabel.text =
                        "تب ${active + 1} از ${tabs.size}"
                }

                if (pageUrl.startsWith("http")) {
                    if (history.lastOrNull() != pageUrl) {
                        history.add(pageUrl)
                    }
                }
            }
        }

        web.webChromeClient = object : WebChromeClient() {

            override fun onPermissionRequest(
                request: PermissionRequest
            ) {

                runOnUiThread {

                    if (request.origin.scheme != "https") {
                        request.deny()
                        return@runOnUiThread
                    }

                    val allowed = request.resources.filter {
                        it == PermissionRequest.RESOURCE_VIDEO_CAPTURE ||
                        it == PermissionRequest.RESOURCE_AUDIO_CAPTURE
                    }

                    if (allowed.isEmpty()) {
                        request.deny()
                        return@runOnUiThread
                    }

                    val needed = mutableListOf<String>()

                    if (
                        PermissionRequest.RESOURCE_VIDEO_CAPTURE in allowed &&
                        checkSelfPermission(Manifest.permission.CAMERA) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        needed.add(Manifest.permission.CAMERA)
                    }

                    if (
                        PermissionRequest.RESOURCE_AUDIO_CAPTURE in allowed &&
                        checkSelfPermission(Manifest.permission.RECORD_AUDIO) !=
                        PackageManager.PERMISSION_GRANTED
                    ) {
                        needed.add(Manifest.permission.RECORD_AUDIO)
                    }

                    if (needed.isEmpty()) {
                        request.grant(allowed.toTypedArray())
                    } else {
                        pendingWebPermission = request

                        requestPermissions(
                            needed.toTypedArray(),
                            WEB_PERMISSION_CODE
                        )
                    }
                }
            }

            override fun onPermissionRequestCanceled(
                request: PermissionRequest
            ) {
                if (pendingWebPermission == request) {
                    pendingWebPermission = null
                }
            }
        }

        web.setDownloadListener(
            DownloadListener {
                downloadUrl,
                userAgent,
                contentDisposition,
                mimeType,
                _ ->

                startDownload(
                    downloadUrl,
                    userAgent,
                    contentDisposition,
                    mimeType
                )
            }
        )

        tabs.add(web)
        active = tabs.lastIndex

        showCurrentTab()

        web.loadUrl(url)
    }

    private fun showCurrentTab() {

        webHolder.removeAllViews()

        current?.let {
            webHolder.addView(
                it,
                ViewGroup.LayoutParams(-1, -1)
            )

            address.setText(it.url ?: "")
        }

        tabLabel.text = "تب ${active + 1} از ${tabs.size}"
    }

    private fun cycleTabs() {

        if (tabs.size < 2) {
            Toast.makeText(
                this,
                "فقط یک تب باز است",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        active = (active + 1) % tabs.size

        showCurrentTab()
    }

    private fun navigate(input: String) {

        val value = input.trim()

        if (value.isEmpty()) return

        val target = when {

            value.startsWith("https://") ||
            value.startsWith("http://") -> value

            value.contains(".") &&
            !value.contains(" ") -> "https://$value"

            else -> {
                "https://www.google.com/search?q=" +
                    URLEncoder.encode(value, "UTF-8")
            }
        }

        if (current == null) {
            newTab(target)
        } else {
            current?.loadUrl(target)
        }
    }

    private fun startDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ) {

        if (
            android.os.Build.VERSION.SDK_INT >= 23 &&
            android.os.Build.VERSION.SDK_INT <= 28 &&
            checkSelfPermission(
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) != PackageManager.PERMISSION_GRANTED
        ) {

            pendingDownload = {
                enqueueDownload(
                    url,
                    userAgent,
                    contentDisposition,
                    mimeType
                )
            }

            requestPermissions(
                arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),
                DOWNLOAD_PERMISSION_CODE
            )

            return
        }

        enqueueDownload(
            url,
            userAgent,
            contentDisposition,
            mimeType
        )
    }

    private fun enqueueDownload(
        url: String,
        userAgent: String,
        contentDisposition: String?,
        mimeType: String?
    ) {

        try {

            val filename = URLUtil.guessFileName(
                url,
                contentDisposition,
                mimeType
            )

            val request = DownloadManager.Request(Uri.parse(url))

            request.setMimeType(mimeType)
            request.addRequestHeader("User-Agent", userAgent)

            CookieManager.getInstance()
                .getCookie(url)?.let {
                    request.addRequestHeader("Cookie", it)
                }

            request.setTitle(filename)
            request.setDescription("Darkman Browser Download")

            request.setNotificationVisibility(
                DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
            )

            request.setDestinationInExternalPublicDir(
                Environment.DIRECTORY_DOWNLOADS,
                filename
            )

            val manager = getSystemService(
                Context.DOWNLOAD_SERVICE
            ) as DownloadManager

            manager.enqueue(request)

            Toast.makeText(
                this,
                "دانلود شروع شد",
                Toast.LENGTH_SHORT
            ).show()

        } catch (e: Exception) {

            Toast.makeText(
                this,
                "خطا در دانلود فایل",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {

        super.onRequestPermissionsResult(
            requestCode,
            permissions,
            grantResults
        )

        if (requestCode == WEB_PERMISSION_CODE) {

            val request = pendingWebPermission
            pendingWebPermission = null

            if (request != null) {

                val granted = request.resources.filter {

                    when (it) {

                        PermissionRequest.RESOURCE_VIDEO_CAPTURE ->
                            checkSelfPermission(
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED

                        PermissionRequest.RESOURCE_AUDIO_CAPTURE ->
                            checkSelfPermission(
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED

                        else -> false
                    }
                }

                if (granted.isNotEmpty()) {
                    request.grant(granted.toTypedArray())
                } else {
                    request.deny()
                }
            }
        }

        if (requestCode == DOWNLOAD_PERMISSION_CODE) {

            val callback = pendingDownload
            pendingDownload = null

            if (
                grantResults.isNotEmpty() &&
                grantResults[0] == PackageManager.PERMISSION_GRANTED
            ) {
                callback?.invoke()
            } else {
                Toast.makeText(
                    this,
                    "مجوز دانلود داده نشد",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onBackPressed() {

        if (current?.canGoBack() == true) {

            current?.goBack()

        } else if (tabs.size > 1) {

            val removed = tabs.removeAt(active)
            removed.stopLoading()
            removed.destroy()

            active = (active - 1).coerceAtLeast(0)

            showCurrentTab()

        } else {

            super.onBackPressed()
        }
    }

    override fun onDestroy() {

        pendingWebPermission?.deny()
        pendingWebPermission = null

        tabs.forEach {
            it.stopLoading()
            it.destroy()
        }

        tabs.clear()

        super.onDestroy()
    }
}
