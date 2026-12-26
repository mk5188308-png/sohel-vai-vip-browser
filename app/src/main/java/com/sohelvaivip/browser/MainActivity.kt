package com.sohelvaivip.browser

import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.ViewOutlineProvider
import android.view.animation.Animation
import android.view.animation.LinearInterpolator
import android.view.animation.RotateAnimation
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class MainActivity : Activity() {
    private data class BrowserTab(
        var title: String = "New tab",
        var url: String = "",
        val isIncognito: Boolean = false
    )

    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var progress: ProgressBar
    private lateinit var home: ScrollView
    private lateinit var tabsBtn: TextView

    private val tabs = mutableListOf(BrowserTab(title = "Home", url = ""))
    private var activeTabIndex = 0

    private val historyList = mutableListOf<String>()
    private val bookmarksList = mutableListOf(
        "HGZY" to "https://hgzy36.com",
        "DKWIN" to "https://dkwin9.com",
        "BDWIN24" to "https://bdwin24.one"
    )

    private val panelLogoUrl = "https://i.ibb.co.com/ksMF6DH3/IMG-20261226-130832-047.jpg"
    private val hgzyLogoUrl = "https://i.ibb.co.com/4R8BW9DZ/861d5edd-acc2-47a3-a680-9f1cf33e2365.png"
    private val dkwinLogoUrl = "https://i.ibb.co.com/8gwRwSVq/fd74a2cf-b8d9-4311-b8d0-54fa15f01f7a.png"
    private val bdwinLogoUrl = "https://i.ibb.co.com/212RV0W4/df581621-6b76-4580-b532-ccaf8c53d59b.png"

    // আপনার আপডেটেড server.js / Worker-এর HTTPS bootstrap endpoint
    private val panelBootstrapUrl = "https://sohel-vai-vip-api.sohel018jj.workers.dev/v1/panel/bootstrap"

    // server.js-এর ALLOWED_HOSTS-এর সাথে মিলিয়ে রাখা allowlist
    private val supportedHosts = setOf(
        "hgzy36.com", "www.hgzy36.com",
        "dkwin0.com", "www.dkwin0.com",
        "dkwin9.com", "www.dkwin9.com",
        "17bdwin24.com", "www.17bdwin24.com",
        "18bdwin24.com", "www.18bdwin24.com",
        "bdwin24.one", "www.bdwin24.one"
    )

    private val activeAnimators = mutableListOf<ValueAnimator>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        address = findViewById(R.id.addressBar)
        progress = findViewById(R.id.progress)
        web = findViewById(R.id.webView)
        home = findViewById(R.id.homeView)
        tabsBtn = findViewById(R.id.tabsButton)

        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            allowFileAccess = false
            allowContentAccess = false
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val scheme = request.url.scheme?.lowercase()
                return scheme != "http" && scheme != "https"
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                progress.visibility = View.VISIBLE
                if (url != null) {
                    address.setText(url)
                    tabs[activeTabIndex].url = url
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progress.visibility = View.GONE
                if (url != null) {
                    address.setText(url)
                    val tab = tabs[activeTabIndex]
                    tab.url = url
                    tab.title = view?.title?.takeIf { it.isNotBlank() } ?: url
                    if (!tab.isIncognito && !historyList.contains(url)) {
                        historyList.add(0, url)
                    }
                    val host = Uri.parse(url).host?.lowercase()
                    if (host != null && host in supportedHosts) {
                        attachSpaRouteWatcherAndBootstrap(url, host)
                    }
                }
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                if (request?.isForMainFrame == true) {
                    progress.visibility = View.GONE
                    Toast.makeText(this@MainActivity, "Page could not be loaded. Check connection.", Toast.LENGTH_LONG).show()
                }
            }
        }

        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, value: Int) {
                progress.progress = value
                progress.visibility = if (value in 1..99) View.VISIBLE else View.GONE
            }

            override fun onCreateWindow(view: WebView?, isDialog: Boolean, isUserGesture: Boolean, resultMsg: android.os.Message?): Boolean = false
        }

        findViewById<TextView>(R.id.goButton).setOnClickListener { navigate() }
        address.setOnEditorActionListener { _, action, event ->
            if (action == EditorInfo.IME_ACTION_GO || (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)) {
                navigate()
                true
            } else {
                false
            }
        }

        findViewById<TextView>(R.id.backButton).setOnClickListener { if (web.canGoBack()) web.goBack() }
        findViewById<TextView>(R.id.forwardButton).setOnClickListener { if (web.canGoForward()) web.goForward() }
        findViewById<TextView>(R.id.reloadButton).setOnClickListener { web.reload() }
        findViewById<TextView>(R.id.homeButton).setOnClickListener { showHome() }
        tabsBtn.setOnClickListener { openTabSwitcherDialog() }

        // নতুন Chrome-স্টাইল কন্ট্রোলগুলো
        findViewById<TextView>(R.id.menuButton).setOnClickListener { showChromeMenu() }
        findViewById<Button>(R.id.newTabButton).setOnClickListener { createNewTab(false) }
        findViewById<Button>(R.id.incognitoButton).setOnClickListener { createNewTab(true) }

        // শর্টকাট বাটনগুলো
        findViewById<Button>(R.id.scHgzy).setOnClickListener { openUrlInCurrentTab("https://hgzy36.com") }
        findViewById<Button>(R.id.scDkwin).setOnClickListener { openUrlInCurrentTab("https://dkwin9.com") }
        findViewById<Button>(R.id.scBdwin).setOnClickListener { openUrlInCurrentTab("https://bdwin24.one") }
        findViewById<Button>(R.id.scTg).setOnClickListener { openUrlInCurrentTab("https://t.me/HGZY_DK_BD24_Game_Prediction") }

        loadRemoteLogo(panelLogoUrl)
        setupBrandAnimationsAndLogos()
        updateTabsBadge()
        showHome()
    }

    private fun loadRemoteLogo(logoUrl: String) {
        val topId = resources.getIdentifier("topLogo", "id", packageName)
        val homeId = resources.getIdentifier("homeLogo", "id", packageName)
        val topLogo = if (topId != 0) findViewById<ImageView?>(topId) else null
        val homeLogo = if (homeId != 0) findViewById<ImageView?>(homeId) else null
        if (topLogo == null && homeLogo == null) return

        topLogo?.let { makeCircularView(it) }
        homeLogo?.let { makeCircularView(it) }

        Thread {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(logoUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    doInput = true
                }
                conn.connect()
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val bmp = conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                    if (bmp != null) {
                        runOnUiThread {
                            topLogo?.setImageBitmap(bmp)
                            homeLogo?.setImageBitmap(bmp)
                        }
                    }
                }
            } catch (_: Exception) {
                // নেটওয়ার্ক না থাকলে বা লিংক ফেল করলে অ্যাপ ক্র্যাশ করবে না
            } finally {
                conn?.disconnect()
            }
        }.start()
    }

    private fun makeCircularView(view: View) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setOval(0, 0, v.width, v.height)
            }
        }
    }

    private fun startSpinAnimation(view: View, durationMs: Long = 3200L) {
        view.post {
            makeCircularView(view)
            val anim = RotateAnimation(
                0f, 360f,
                Animation.RELATIVE_TO_SELF, 0.5f,
                Animation.RELATIVE_TO_SELF, 0.5f
            ).apply {
                duration = durationMs
                repeatCount = Animation.INFINITE
                interpolator = LinearInterpolator()
            }
            view.startAnimation(anim)
        }
    }

    private fun startEnglishColorSpin(textView: TextView?) {
        textView ?: return
        val colors = intArrayOf(
            Color.parseColor("#00E5FF"),
            Color.parseColor("#FF2A85"),
            Color.parseColor("#FFD400"),
            Color.parseColor("#00E676"),
            Color.parseColor("#7C4DFF")
        )
        val animator = ValueAnimator.ofArgb(*colors).apply {
            duration = 2600L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.RESTART
            addUpdateListener { anim ->
                textView.setTextColor(anim.animatedValue as Int)
            }
        }
        activeAnimators.add(animator)
        animator.start()
    }

    private fun loadImageToView(urlStr: String, target: ImageView?) {
        target ?: return
        makeCircularView(target)
        Thread {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    doInput = true
                }
                conn.connect()
                if (conn.responseCode == HttpURLConnection.HTTP_OK) {
                    val bmp = conn.inputStream.use { stream -> BitmapFactory.decodeStream(stream) }
                    if (bmp != null) {
                        runOnUiThread { target.setImageBitmap(bmp) }
                    }
                }
            } catch (_: Exception) {
            } finally {
                conn?.disconnect()
            }
        }.start()
    }

    private fun setupBrandAnimationsAndLogos() {
        val topLogo = resources.getIdentifier("topLogo", "id", packageName).let { if (it != 0) findViewById<ImageView?>(it) else null }
        val homeLogo = resources.getIdentifier("homeLogo", "id", packageName).let { if (it != 0) findViewById<ImageView?>(it) else null }

        val logoHgzy = resources.getIdentifier("logoHgzy", "id", packageName).let { if (it != 0) findViewById<ImageView?>(it) else null }
        val logoDkwin = resources.getIdentifier("logoDkwin", "id", packageName).let { if (it != 0) findViewById<ImageView?>(it) else null }
        val logoBdwin = resources.getIdentifier("logoBdwin", "id", packageName).let { if (it != 0) findViewById<ImageView?>(it) else null }

        topLogo?.let { startSpinAnimation(it, 4200L) }
        homeLogo?.let { startSpinAnimation(it, 3400L) }

        loadImageToView(hgzyLogoUrl, logoHgzy)
        loadImageToView(dkwinLogoUrl, logoDkwin)
        loadImageToView(bdwinLogoUrl, logoBdwin)

        logoHgzy?.let { startSpinAnimation(it, 3000L) }
        logoDkwin?.let { startSpinAnimation(it, 3200L) }
        logoBdwin?.let { startSpinAnimation(it, 3400L) }

        // বাংলা লেখা একদম সাদা
        resources.getIdentifier("welcomeBn", "id", packageName).takeIf { it != 0 }?.let {
            findViewById<TextView?>(it)?.setTextColor(Color.WHITE)
        }
        resources.getIdentifier("descBn", "id", packageName).takeIf { it != 0 }?.let {
            findViewById<TextView?>(it)?.setTextColor(Color.WHITE)
        }

        // English টেক্সটে রঙ-পরিবর্তন অ্যানিমেশন
        resources.getIdentifier("communityEn", "id", packageName).takeIf { it != 0 }?.let {
            startEnglishColorSpin(findViewById<TextView?>(it))
        }
        resources.getIdentifier("subTitleEn", "id", packageName).takeIf { it != 0 }?.let {
            startEnglishColorSpin(findViewById<TextView?>(it))
        }

        // কার্ড ক্লিক করলে সংশ্লিষ্ট সাইট খোলা
        resources.getIdentifier("cardHgzy", "id", packageName).takeIf { it != 0 }?.let {
            findViewById<View?>(it)?.setOnClickListener { openUrlInCurrentTab("https://hgzy36.com") }
        }
        resources.getIdentifier("cardDkwin", "id", packageName).takeIf { it != 0 }?.let {
            findViewById<View?>(it)?.setOnClickListener { openUrlInCurrentTab("https://dkwin9.com") }
        }
        resources.getIdentifier("cardBdwin", "id", packageName).takeIf { it != 0 }?.let {
            findViewById<View?>(it)?.setOnClickListener { openUrlInCurrentTab("https://bdwin24.one") }
        }
    }

    private fun updateTabsBadge() {
        val cur = tabs[activeTabIndex]
        val prefix = if (cur.isIncognito) "🕵 " else "▢ "
        tabsBtn.text = "$prefix${tabs.size}"
    }

    private fun createNewTab(incognito: Boolean) {
        tabs.add(BrowserTab(title = if (incognito) "Incognito tab" else "New tab", url = "", isIncognito = incognito))
        activeTabIndex = tabs.lastIndex
        updateTabsBadge()
        showHome()
        Toast.makeText(
            this,
            if (incognito) "New Incognito tab opened" else "New tab opened",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun openTabSwitcherDialog() {
        val labels = tabs.mapIndexed { idx, tab ->
            val mark = if (idx == activeTabIndex) "● " else ""
            val mode = if (tab.isIncognito) "[Incognito] " else ""
            val subtitle = if (tab.url.isBlank()) "Home" else tab.url
            "$mark$mode${tab.title} — $subtitle"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("Tabs (${tabs.size})")
            .setItems(labels) { _, which ->
                activeTabIndex = which
                val target = tabs[activeTabIndex]
                updateTabsBadge()
                if (target.url.isBlank()) {
                    showHome()
                } else {
                    home.visibility = View.GONE
                    web.visibility = View.VISIBLE
                    address.setText(target.url)
                    web.loadUrl(target.url)
                }
            }
            .setPositiveButton("+ New Tab") { _, _ -> createNewTab(false) }
            .setNeutralButton("Incognito") { _, _ -> createNewTab(true) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showChromeMenu() {
        val items = arrayOf(
            "New tab",
            "New Incognito tab",
            "Bookmark current page",
            "Bookmarks",
            "History",
            "Delete browsing data",
            "Reload"
        )
        AlertDialog.Builder(this)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> createNewTab(false)
                    1 -> createNewTab(true)
                    2 -> bookmarkCurrentPage()
                    3 -> openBookmarksDialog()
                    4 -> openHistoryDialog()
                    5 -> clearBrowserData()
                    6 -> web.reload()
                }
            }
            .show()
    }

    private fun bookmarkCurrentPage() {
        val curUrl = web.url?.takeIf { it.isNotBlank() } ?: tabs[activeTabIndex].url
        if (curUrl.isBlank()) {
            Toast.makeText(this, "No page to bookmark", Toast.LENGTH_SHORT).show()
            return
        }
        val title = web.title?.takeIf { it.isNotBlank() } ?: curUrl
        bookmarksList.add(0, title to curUrl)
        Toast.makeText(this, "Bookmarked", Toast.LENGTH_SHORT).show()
    }

    private fun openBookmarksDialog() {
        val titles = bookmarksList.map { "${it.first}\n${it.second}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Bookmarks")
            .setItems(titles) { _, which -> openUrlInCurrentTab(bookmarksList[which].second) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun openHistoryDialog() {
        if (historyList.isEmpty()) {
            Toast.makeText(this, "History is empty", Toast.LENGTH_SHORT).show()
            return
        }
        val items = historyList.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("History")
            .setItems(items) { _, which -> openUrlInCurrentTab(items[which]) }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun clearBrowserData() {
        web.clearHistory()
        web.clearCache(true)
        historyList.clear()
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        Toast.makeText(this, "Browser data cleared", Toast.LENGTH_SHORT).show()
    }

    private fun openUrlInCurrentTab(url: String) {
        address.setText(url)
        navigate()
    }

    private fun navigate() {
        val raw = address.text.toString().trim()
        if (raw.isEmpty()) return
        val url = when {
            raw.startsWith("https://", true) || raw.startsWith("http://", true) -> raw
            raw.contains(".") && !raw.contains(" ") -> "https://$raw"
            else -> "https://www.google.com/search?q=" + URLEncoder.encode(raw, "UTF-8")
        }
        val uri = Uri.parse(url)
        if (uri.scheme != "https" && uri.scheme != "http") {
            Toast.makeText(this, "Only HTTP/HTTPS addresses are supported.", Toast.LENGTH_SHORT).show()
            return
        }
        tabs[activeTabIndex].url = url
        updateTabsBadge()
        home.visibility = View.GONE
        web.visibility = View.VISIBLE
        web.loadUrl(url)
    }

    private fun showHome() {
        web.stopLoading()
        web.visibility = View.GONE
        home.visibility = View.VISIBLE
        address.setText("")
        progress.visibility = View.GONE
    }

    private fun attachSpaRouteWatcherAndBootstrap(pageUrl: String, host: String) {
        val endpoint = JSONObject.quote(panelBootstrapUrl)
        val hostJson = JSONObject.quote(host)
        val initialUrlJson = JSONObject.quote(pageUrl)

        val js = """
          (function(){
            if (window.__SOHELVIP_SPA_HOOKED__) {
              window.dispatchEvent(new Event('sohelvip:route-check'));
              return;
            }
            window.__SOHELVIP_SPA_HOOKED__ = true;
            window.__SOHELVIP_LAST_BOOT_KEY__ = '';

            function triggerBootstrap() {
              const curUrl = location.href || $initialUrlJson;
              const curHost = (location.hostname || $hostJson).toLowerCase();
              const key = curHost + '|' + curUrl.split('#')[0];
              if (window.__SOHELVIP_BOOTSTRAP_INFLIGHT__) return;
              if (window.__SOHELVIP_LAST_BOOT_KEY__ === key && window.__SOHELVIP_VIP_PANEL_MOUNTED__) return;

              window.__SOHELVIP_BOOTSTRAP_INFLIGHT__ = true;
              fetch($endpoint, {
                method: 'POST',
                headers: { 'Content-Type': 'application/json' },
                credentials: 'omit',
                body: JSON.stringify({ host: curHost, pageUrl: curUrl })
              })
              .then(r => {
                if (!r.ok) throw new Error('Panel service unavailable');
                return r.json();
              })
              .then(d => {
                if (d && d.allowed === true && typeof d.bootstrapJs === 'string' && d.bootstrapJs.trim()) {
                  window.__SOHELVIP_LAST_BOOT_KEY__ = key;
                  (0, eval)(d.bootstrapJs);
                }
              })
              .catch(e => {
                console.warn('VIP panel bootstrap:', e);
              })
              .finally(() => {
                window.__SOHELVIP_BOOTSTRAP_INFLIGHT__ = false;
              });
            }

            const origPush = history.pushState;
            const origReplace = history.replaceState;
            history.pushState = function() {
              const ret = origPush.apply(this, arguments);
              setTimeout(triggerBootstrap, 120);
              return ret;
            };
            history.replaceState = function() {
              const ret = origReplace.apply(this, arguments);
              setTimeout(triggerBootstrap, 120);
              return ret;
            };
            window.addEventListener('hashchange', () => setTimeout(triggerBootstrap, 120));
            window.addEventListener('popstate', () => setTimeout(triggerBootstrap, 120));
            window.addEventListener('sohelvip:route-check', () => setTimeout(triggerBootstrap, 120));

            triggerBootstrap();
          })();
        """.trimIndent()

        web.evaluateJavascript(js, null)
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() {
        if (::web.isInitialized && web.visibility == View.VISIBLE && web.canGoBack()) {
            web.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        activeAnimators.forEach { it.cancel() }
        activeAnimators.clear()
        if (::web.isInitialized) {
            web.stopLoading()
            web.loadUrl("about:blank")
            web.destroy()
        }
        super.onDestroy()
    }
}
