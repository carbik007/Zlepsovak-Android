package cz.zlepsovak.webapp

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.widget.ScrollView
import android.widget.ImageButton
import android.view.WindowManager
import android.app.AlertDialog
import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import android.widget.EditText
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.json.JSONObject
import java.net.URL
import android.os.Bundle
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Button
import android.widget.ProgressBar
import android.content.Intent
import android.net.Uri
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.ViewCompat

class MainActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var splash: FrameLayout
    private lateinit var logo: ImageView
    private lateinit var progress: ProgressBar
    private lateinit var errorPanel: LinearLayout
    private var failedUrl: String? = null
    private var started = 0L
    private var closing = false
    private val prefs by lazy { getSharedPreferences("shop", MODE_PRIVATE) }
    private lateinit var refresh: SwipeRefreshLayout
    private val home = "https://www.zlepsovak.cz"

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        if (FirebaseApp.getApps(this).isEmpty()) {
            val appId = getString(R.string.fcm_app_id)
            if (appId.isNotBlank()) FirebaseApp.initializeApp(this, FirebaseOptions.Builder().setApplicationId(appId).setApiKey(getString(R.string.fcm_api_key)).setProjectId(getString(R.string.fcm_project_id)).setGcmSenderId(getString(R.string.fcm_sender_id)).build())
        }
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        }
        refresh = SwipeRefreshLayout(this).apply {
            addView(web)
            setColorSchemeColors(Color.RED)
            setOnChildScrollUpCallback { _, _ -> web.canScrollVertically(-1) }
            setOnRefreshListener { web.reload() }
        }
        root.addView(refresh, FrameLayout.LayoutParams(-1, -1))
        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(Color.RED)
            visibility = View.GONE
        }
        root.addView(progress, FrameLayout.LayoutParams(-1, (3 * resources.displayMetrics.density).toInt().coerceAtLeast(1), Gravity.TOP))
        errorPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.BLACK)
            visibility = View.GONE
            isClickable = true
            addView(TextView(this@MainActivity).apply {
                text = "Stránku se nepodařilo načíst. Zkontrolujte připojení k internetu."
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(24, 24, 24, 24)
            })
            addView(Button(this@MainActivity).apply {
                text = "Zkusit znovu"
                setOnClickListener { web.loadUrl(failedUrl ?: home) }
            })
        }
        root.addView(errorPanel, FrameLayout.LayoutParams(-1, -1))
        splash = FrameLayout(this).apply { setBackgroundColor(Color.BLACK); isClickable = true }
        splash.addView(ImageView(this).apply {
            setImageResource(R.drawable.splash_full)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }, FrameLayout.LayoutParams(-1, -1))
        logo = ImageView(this).apply {
            setImageResource(R.drawable.logo_zlepsovak)
            alpha = 0f; scaleX = 0.82f; scaleY = 0.82f
        }
        val size = (112 * resources.displayMetrics.density).toInt()
        splash.addView(logo, FrameLayout.LayoutParams(size, size, Gravity.CENTER))
        val menu = ImageButton(this).apply {
            contentDescription = "Menu aplikace"
            setImageResource(R.drawable.ic_menu_modern)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dp(15), dp(15), dp(15), dp(15))
            background = RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), rounded(0xFFD71920.toInt(), 30), null)
            elevation = dp(8).toFloat()
            setOnClickListener { showMenu() }
        }
        root.addView(menu, FrameLayout.LayoutParams(dp(56), dp(56), Gravity.BOTTOM or Gravity.END).apply { setMargins(dp(12),dp(12),dp(16),dp(20)) })
        root.addView(splash, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { v, insets ->
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bars = if (prefs.getBoolean("bars", false)) insets.getInsets(WindowInsetsCompat.Type.systemBars()) else androidx.core.graphics.Insets.NONE
            v.setPadding(maxOf(cutout.left,bars.left), maxOf(cutout.top,bars.top), maxOf(cutout.right,bars.right), maxOf(cutout.bottom, ime.bottom,bars.bottom))
            insets
        }
        hideBars()
        started = SystemClock.uptimeMillis()
        if (prefs.getBoolean("updates", true)) root.postDelayed({ if (!isDestroyed) checkUpdates(false) }, 2000)
        logo.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(650).start()
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress < 100 && errorPanel.visibility != View.VISIBLE) View.VISIBLE else View.GONE
            }
        }
        web.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                val uri = request.url
                if (uri.scheme == "https" || uri.scheme == "http") return false
                if (uri.scheme in listOf("tel", "mailto")) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) {
                        Toast.makeText(this@MainActivity, "Odkaz nelze otevřít", Toast.LENGTH_SHORT).show()
                    }
                }
                return true
            }
            override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                errorPanel.visibility = View.GONE
                failedUrl = null
            }
            override fun onPageFinished(view: WebView, url: String) {
                refresh.isRefreshing = false
                if (failedUrl == null && isShop(url)) prefs.edit().putString("last", url).apply()
                view.postVisualStateCallback(1L, object : WebView.VisualStateCallback() {
                    override fun onComplete(requestId: Long) { finishSplash() }
                })
            }
            override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                if (request.isForMainFrame) {
                    refresh.isRefreshing = false
                    failedUrl = request.url.toString()
                    errorPanel.visibility = View.VISIBLE
                    progress.visibility = View.GONE
                    finishSplash()
                }
            }
        }
        val restored = savedInstanceState?.getBundle("web_state")?.let { web.restoreState(it) }
        web.setDownloadListener { url, agent, disposition, mime, _ -> download(url, agent, disposition, mime) }
        web.setOnLongClickListener {
            val hit = web.hitTestResult
            val url = hit.extra
            if (hit.type == WebView.HitTestResult.IMAGE_TYPE && url != null && url.startsWith("https://")) {
                AlertDialog.Builder(this).setItems(arrayOf("Zobrazit obrázek", "Uložit obrázek")) { _, i ->
                    if (i == 0) web.loadUrl(url) else download(url, web.settings.userAgentString, null, "image/*")
                }.show(); true
            } else false
        }
        if (restored == null) web.loadUrl(if (prefs.getBoolean("resume", true)) prefs.getString("last", home) ?: home else home)
        else {
            closing = true
            splash.visibility = View.GONE
        }
        splash.postDelayed({ finishSplash() }, 15000)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { if (web.canGoBack()) web.goBack() else finish() }
        })
    }
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private fun isShop(url: String): Boolean = Uri.parse(url).let { it.scheme == "https" && it.host in listOf("www.zlepsovak.cz", "zlepsovak.cz") }
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    private fun rounded(color: Int, radius: Int): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun showMenu() {
        val dialog = AlertDialog.Builder(this).create()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF17191D.toInt(), 24)
            setPadding(dp(18), dp(18), dp(18), dp(12))
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(ImageView(this).apply { setImageResource(R.drawable.logo_zlepsovak) }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val heading = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12),0,0,0) }
        heading.addView(TextView(this).apply { text = "Zlepsovak.cz"; textSize = 21f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD) })
        heading.addView(TextView(this).apply { text = "RYCHLÉ NÁSTROJE"; textSize = 11f; setTextColor(0xFFB8BBC3.toInt()) })
        header.addView(heading, LinearLayout.LayoutParams(0,-2,1f))
        header.addView(TextView(this).apply { text = "×"; textSize = 30f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); contentDescription = "Zavřít menu"; setOnClickListener { dialog.dismiss() } }, LinearLayout.LayoutParams(dp(48),dp(48)))
        panel.addView(header)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun section(title: String) {
            list.addView(TextView(this).apply { text = title; textSize = 11f; setTypeface(null, Typeface.BOLD); setTextColor(0xFFFF666B.toInt()); setPadding(dp(4),dp(16),0,dp(8)) })
        }
        fun item(icon: String, title: String, subtitle: String, action: () -> Unit) {
            val row = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL; setPadding(dp(10),dp(9),dp(10),dp(9))
                background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(0xFF262930.toInt(), 14), null)
                isFocusable = true; setOnClickListener { dialog.dismiss(); action() }
            }
            row.addView(TextView(this).apply { text = icon; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); background = rounded(0xFFB91820.toInt(), 11); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }, LinearLayout.LayoutParams(dp(40),dp(40)))
            val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12),0,dp(6),0) }
            words.addView(TextView(this).apply { text = title; textSize = 16f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD) })
            words.addView(TextView(this).apply { text = subtitle; textSize = 12f; setTextColor(0xFFB8BBC3.toInt()) })
            row.addView(words, LinearLayout.LayoutParams(0,-2,1f))
            row.addView(TextView(this).apply { text = "›"; textSize = 24f; setTextColor(0xFFB8BBC3.toInt()) })
            list.addView(row, LinearLayout.LayoutParams(-1,-2).apply { bottomMargin = dp(6) })
        }
        section("PROHLÍŽENÍ")
        item("⌂", "Domů", "Úvodní stránka e-shopu") { web.loadUrl(home) }
        item("↻", "Obnovit", "Načíst stránku znovu") { web.reload() }
        item("↗", "Sdílet stránku", "Odeslat aktuální odkaz") { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, web.url ?: home) }, "Sdílet")) }
        section("NAKUPOVÁNÍ")
        item("♡", "Přidat do oblíbených", "Uložit aktuální stránku") { val url = web.url ?: home; if (isShop(url)) { val f = favorites(); f.put(url, web.title ?: url); prefs.edit().putString("favorites", f.toString()).apply(); toast("Uloženo") } }
        item("♥", "Oblíbené", "Zobrazit uložené stránky") { showFavorites() }
        item("▥", "Skenovat EAN", "Vyhledat produkt fotoaparátem") { scan() }
        section("APLIKACE")
        item("↓", "Zkontrolovat aktualizace", "Nová verze na GitHubu") { checkUpdates(true) }
        item("⚙", "Nastavení", "Přizpůsobit aplikaci") { settingsDialog() }
        val scroll = ScrollView(this).apply { isFillViewport = false; addView(list) }
        panel.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        panel.addView(TextView(this).apply { text = "Zlepsovak.cz  •  1.3.1"; textSize = 11f; gravity = Gravity.CENTER; setTextColor(0xFFB8BBC3.toInt()); setPadding(0,dp(10),0,0) })
        dialog.setView(panel,0,0,0,0)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(minOf(resources.displayMetrics.widthPixels - dp(24), dp(460)), minOf((resources.displayMetrics.heightPixels * 0.88f).toInt(), dp(790)))
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            attributes = attributes.apply { y = dp(8) }
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.65f)
        }
    }
    private fun favorites() = JSONObject(prefs.getString("favorites", "{}") ?: "{}")
    private fun showFavorites() {
        val f = favorites(); val urls = f.keys().asSequence().toList()
        if (urls.isEmpty()) { toast("Žádné oblíbené stránky"); return }
        AlertDialog.Builder(this).setTitle("Oblíbené").setItems(urls.map { f.optString(it) }.toTypedArray()) { _, i ->
            AlertDialog.Builder(this).setTitle(f.optString(urls[i])).setPositiveButton("Otevřít") { _, _ -> web.loadUrl(urls[i]) }.setNegativeButton("Odstranit") { _, _ -> f.remove(urls[i]); prefs.edit().putString("favorites", f.toString()).apply() }.show()
        }.show()
    }
    private fun scan() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A).build()
        GmsBarcodeScanning.getClient(this, options).startScan().addOnSuccessListener { code ->
            code.rawValue?.let { web.loadUrl("$home/cs/vyhledavani?controller=search&s=" + Uri.encode(it)) }
        }.addOnFailureListener { toast("Skenování není dostupné") }
    }
    private fun download(url: String, agent: String?, disposition: String?, mime: String?) {
        if (!url.startsWith("https://")) { toast("Tento soubor nelze stáhnout"); return }
        try {
            val name = URLUtil.guessFileName(url, disposition, mime).replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val req = DownloadManager.Request(Uri.parse(url)).setTitle(name).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            agent?.let { req.addRequestHeader("User-Agent", it) }
            CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("Cookie", it) }
            mime?.let { req.setMimeType(it) }
            req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, name)
            (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req); toast("Stahování zahájeno")
        } catch (_: Exception) { toast("Soubor nelze stáhnout") }
    }
    private fun settingsDialog() {
        val labels = arrayOf("Zobrazovat systémové lišty", "Zapamatovat poslední stránku", "Automaticky kontrolovat aktualizace")
        val keys = arrayOf("bars", "resume", "updates")
        val values = BooleanArray(3) { prefs.getBoolean(keys[it], it != 0) }
        AlertDialog.Builder(this).setTitle("Nastavení").setMultiChoiceItems(labels, values) { _, i, checked -> values[i] = checked }
            .setPositiveButton("Uložit") { _, _ -> keys.forEachIndexed { i,k -> prefs.edit().putBoolean(k,values[i]).apply() }; hideBars(); ViewCompat.requestApplyInsets(web.rootView) }
            .setNeutralButton("GitHub") { _, _ -> val input = EditText(this).apply { hint = "vlastník/repozitář"; setText(prefs.getString("repo", "")) }; AlertDialog.Builder(this).setTitle("GitHub repozitář").setView(input).setPositiveButton("Uložit") { _, _ -> prefs.edit().putString("repo", input.text.toString().trim()).apply() }.show() }
            .setNegativeButton("Zrušit", null).show()
    }
    private fun checkUpdates(manual: Boolean) {
        val repo = prefs.getString("repo", "") ?: ""
        if (!repo.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"))) { if(manual) toast("Nejdříve nastav GitHub repozitář"); return }
        Thread {
            try {
                val connection = URL("https://api.github.com/repos/$repo/releases/latest").openConnection().apply { connectTimeout = 8000; readTimeout = 8000 }
                val data = JSONObject(connection.getInputStream().bufferedReader().use { it.readText() })
                val tag = data.getString("tag_name").removePrefix("v")
                val parts = tag.split('.').map { it.toIntOrNull() ?: 0 }
                val newer = (parts.getOrElse(0){0} * 1000000 + parts.getOrElse(1){0} * 1000 + parts.getOrElse(2){0}) > 1003001
                runOnUiThread { if (!isFinishing && !isDestroyed) { if(newer) AlertDialog.Builder(this).setTitle("Nová verze $tag").setPositiveButton("GitHub") { _, _ -> startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/releases/latest"))) }.setNegativeButton("Později", null).show() else if(manual) toast("Aplikace je aktuální") } }
            } catch (_: Exception) { if(manual) runOnUiThread { toast("Aktualizaci nelze ověřit") } }
        }.start()
    }
    private fun hideBars() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (prefs.getBoolean("bars", false)) show(WindowInsetsCompat.Type.systemBars()) else hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    private fun finishSplash() {
        if (closing || isFinishing || isDestroyed) return
        closing = true
        splash.postDelayed({
            if (!isDestroyed && !isFinishing) {
                logo.animate().alpha(0f).scaleX(1.08f).scaleY(1.08f).setDuration(250).start()
                splash.animate().alpha(0f).setStartDelay(120).setDuration(450)
                    .withEndAction { splash.visibility = View.GONE }.start()
            }
        }, maxOf(0L, 900L - (SystemClock.uptimeMillis() - started)))
    }
    override fun onSaveInstanceState(outState: Bundle) {
        if (::web.isInitialized) {
            val state = Bundle()
            web.saveState(state)
            outState.putBundle("web_state", state)
        }
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        if (::web.isInitialized) { (web.parent as? android.view.ViewGroup)?.removeView(web); web.destroy() }
        super.onDestroy()
    }
}
