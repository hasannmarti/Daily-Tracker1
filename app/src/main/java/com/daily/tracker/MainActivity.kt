package com.daily.tracker

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.room.Room
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var webView: WebView
    private lateinit var db: Db

    override fun attachBaseContext(base: Context) {
        val config = Configuration(base.resources.configuration).apply { setLocale(Locale("ar")) }
        super.attachBaseContext(base.createConfigurationContext(config))
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(15, 23, 42)
        window.navigationBarColor = android.graphics.Color.rgb(15, 23, 42)

        db = Room.databaseBuilder(applicationContext, Db::class.java, "tracker.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = true
            settings.allowContentAccess = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            addJavascriptInterface(object {
                @JavascriptInterface fun load(): String = runBlocking(Dispatchers.IO) {
                    db.webState().load() ?: ""
                }
                @JavascriptInterface fun save(payload: String) {
                    runBlocking(Dispatchers.IO) { db.webState().save(WebState(payload = payload)) }
                }
            }, "AndroidStorage")
            webChromeClient = WebChromeClient()
            webViewClient = WebViewClient()
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            setBackgroundColor(android.graphics.Color.rgb(15, 23, 42))
        }
        setContentView(webView)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                webView.evaluateJavascript(
                    "(function(){" +
                    "const visible=[...document.querySelectorAll('.fixed:not(.hidden),[role=dialog]:not(.hidden)')];" +
                    "if(visible.length){visible[visible.length-1].classList.add('hidden');return 'handled';}" +
                    "if(typeof activeEntryKey!=='undefined' && activeEntryKey){
                    document.getElementById('view-day-entry')?.classList.add('hidden');
                    document.getElementById('tab-'+activeTab)?.classList.remove('hidden');
                    activeEntryKey=null;return 'handled';
                    }" +
                    "return 'exit';})()"
                ) { result -> if (result == "\\\"exit\\\"") finish() }
            }
        })

        if (savedInstanceState != null) webView.restoreState(savedInstanceState)
        else webView.loadUrl("file:///android_asset/index.html")
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
