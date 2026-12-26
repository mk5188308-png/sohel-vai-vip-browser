package com.sohelvaivip.browser

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.webkit.*
import android.widget.*
import org.json.JSONObject
import java.net.URLEncoder

class MainActivity : Activity() {
    private lateinit var web: WebView
    private lateinit var address: EditText
    private lateinit var progress: ProgressBar
    private lateinit var home: TextView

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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        address = findViewById(R.id.addressBar)
        progress = findViewById(R.id.progress)
        web = findViewById(R.id.webView)
        home = findViewById(R.id.homeView)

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
                if (url != null) address.setText(url)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                progress.visibility = View.GONE
                if (url != null) {
                    address.setText(url)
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
        findViewById<TextView>(R.id.tabsButton).setOnClickListener {
            Toast.makeText(this, "This starter has one tab; multi-tab support is a separate module.", Toast.LENGTH_SHORT).show()
        }
        showHome()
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
        if (::web.isInitialized && web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::web.isInitialized) {
            web.stopLoading()
            web.loadUrl("about:blank")
            web.destroy()
        }
        super.onDestroy()
    }
}
