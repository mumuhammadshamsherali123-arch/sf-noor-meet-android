package com.shamsheeraslam.noormeet

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var web: WebView
    private var pending: PermissionRequest? = null
    private var errorShown = false

    private val home = "https://mumuhammadshamsherali123-arch.github.io/sf-noor-meet/"
    private val allowed = setOf(
        "mumuhammadshamsherali123-arch.github.io",
        "8x8.vc",
        "meet.jit.si",
        "sf-noor-meet-api.onrender.com"
    )

    private fun hostOk(h: String?): Boolean {
        if (h == null) return false
        return allowed.any { h == it || h.endsWith(".$it") }
    }

    private fun has(p: String) =
        ContextCompat.checkSelfPermission(this, p) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web = WebView(this)
        setContentView(web)

        val s = web.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.mediaPlaybackRequiresUserGesture = false
        s.javaScriptCanOpenWindowsAutomatically = false
        s.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
        s.userAgentString = s.userAgentString.replace("; wv", "")
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                runOnUiThread {
                    if (!hostOk(request.origin?.host)) { request.deny(); return@runOnUiThread }
                    if (canGrant(request)) {
                        request.grant(grantable(request))
                    } else {
                        pending = request
                        ActivityCompat.requestPermissions(
                            this@MainActivity,
                            arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO),
                            77
                        )
                    }
                }
            }

            override fun onJsAlert(v: WebView?, url: String?, msg: String?, r: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity).setMessage(msg)
                    .setPositiveButton("ٹھیک ہے") { _, _ -> r.confirm() }
                    .setOnCancelListener { r.cancel() }.show()
                return true
            }

            override fun onJsConfirm(v: WebView?, url: String?, msg: String?, r: JsResult): Boolean {
                AlertDialog.Builder(this@MainActivity).setMessage(msg)
                    .setPositiveButton("جی ہاں") { _, _ -> r.confirm() }
                    .setNegativeButton("نہیں") { _, _ -> r.cancel() }
                    .setOnCancelListener { r.cancel() }.show()
                return true
            }

            override fun onJsPrompt(v: WebView?, url: String?, msg: String?, def: String?, r: JsPromptResult): Boolean {
                val input = EditText(this@MainActivity)
                input.setText(def ?: "")
                AlertDialog.Builder(this@MainActivity).setMessage(msg).setView(input)
                    .setPositiveButton("ٹھیک ہے") { _, _ -> r.confirm(input.text.toString()) }
                    .setNegativeButton("منسوخ") { _, _ -> r.cancel() }
                    .setOnCancelListener { r.cancel() }.show()
                return true
            }
        }

        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val u = request.url
                if (hostOk(u.host)) return false
                try { startActivity(Intent(Intent.ACTION_VIEW, u)) } catch (e: Exception) { }
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) { errorShown = false }

            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame && !errorShown) {
                    errorShown = true
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("انٹرنیٹ نہیں مل رہا۔ کنکشن دیکھ کر دوبارہ کوشش کریں۔")
                        .setPositiveButton("دوبارہ کوشش") { _, _ -> errorShown = false; web.loadUrl(home) }
                        .setNegativeButton("بند کریں") { _, _ -> finish() }
                        .setCancelable(false).show()
                }
            }
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                web.evaluateJavascript(
                    "(function(){var r=document.getElementById('room');return !!r&&r.style.display==='flex'})()"
                ) { v ->
                    if (v == "true") {
                        AlertDialog.Builder(this@MainActivity)
                            .setMessage("مجلس سے باہر نکلنا ہے؟")
                            .setPositiveButton("جی ہاں") { _, _ -> web.evaluateJavascript("leave()", null) }
                            .setNegativeButton("نہیں", null).show()
                    } else finish()
                }
            }
        })

        val need = listOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO).filter { !has(it) }
        if (need.isNotEmpty()) ActivityCompat.requestPermissions(this, need.toTypedArray(), 76)

        web.loadUrl(startUrl(intent))
    }

    private fun startUrl(i: Intent?): String {
        val d = i?.data
        return if (d != null && d.host == "mumuhammadshamsherali123-arch.github.io" &&
            (d.path ?: "").startsWith("/sf-noor-meet")) d.toString() else home
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.data != null) web.loadUrl(startUrl(intent))
    }

    private fun canGrant(r: PermissionRequest): Boolean = grantable(r).size == r.resources.size

    private fun grantable(r: PermissionRequest): Array<String> = r.resources.filter {
        when (it) {
            PermissionRequest.RESOURCE_VIDEO_CAPTURE -> has(Manifest.permission.CAMERA)
            PermissionRequest.RESOURCE_AUDIO_CAPTURE -> has(Manifest.permission.RECORD_AUDIO)
            else -> false
        }
    }.toTypedArray()

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, res: IntArray) {
        super.onRequestPermissionsResult(code, perms, res)
        val p = pending ?: return
        pending = null
        val g = grantable(p)
        if (g.isNotEmpty()) p.grant(g) else p.deny()
    }

    override fun onDestroy() {
        web.destroy()
        super.onDestroy()
    }
}
