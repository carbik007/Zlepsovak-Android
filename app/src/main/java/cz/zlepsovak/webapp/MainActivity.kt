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
import android.webkit.CookieManager
import android.webkit.URLUtil
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.util.concurrent.atomic.AtomicBoolean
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
    private val updateRepo = "carbik007/Zlepsovak-Android"
    private val checkingUpdate = AtomicBoolean(false)
    private val currentVersion: String by lazy { packageManager.getPackageInfo(packageName, 0).versionName ?: "1.3.6" }
    private val base = "https://www.zlepsovak.cz"
    private val lang get() = prefs.getString("language", "cs") ?: "cs"
    private val home get() = "$base/$lang/"

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val root = FrameLayout(this).apply { setBackgroundColor(Color.BLACK) }
        web = WebView(this).apply {
            setBackgroundColor(Color.BLACK)
            settings.javaScriptEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            WebView.setWebContentsDebuggingEnabled(false)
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
                text = tr("Stránku se nepodařilo načíst. Zkontrolujte připojení k internetu.")
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(24, 24, 24, 24)
            })
            addView(Button(this@MainActivity).apply {
                text = tr("Zkusit znovu")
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
            contentDescription = tr("Menu aplikace")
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
                if (uri.scheme == "https") return false
                if (uri.scheme in listOf("tel", "mailto")) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) {
                        Toast.makeText(this@MainActivity, tr("Odkaz nelze otevřít"), Toast.LENGTH_SHORT).show()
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
                AlertDialog.Builder(this).setItems(arrayOf(tr("Zobrazit obrázek"), tr("Uložit obrázek"))) { _, i ->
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
    private val translations = mapOf(
        "Jazyk" to listOf("Jazyk", "Język", "Sprache", "Language"),
        "Nastavení" to listOf("Nastavenia", "Ustawienia", "Einstellungen", "Settings"),
        "Oblíbené" to listOf("Obľúbené", "Ulubione", "Favoriten", "Favorites"),
        "Domů" to listOf("Domov", "Strona główna", "Startseite", "Home"),
        "Obnovit" to listOf("Obnoviť", "Odśwież", "Neu laden", "Refresh"),
        "Sdílet stránku" to listOf("Zdieľať stránku", "Udostępnij stronę", "Seite teilen", "Share page"),
        "Sdílet" to listOf("Zdieľať", "Udostępnij", "Teilen", "Share"),
        "Přidat do oblíbených" to listOf("Pridať do obľúbených", "Dodaj do ulubionych", "Zu Favoriten hinzufügen", "Add to favorites"),
        "Skenovat EAN" to listOf("Skenovať EAN", "Skanuj EAN", "EAN scannen", "Scan EAN"),
        "Zkontrolovat aktualizace" to listOf("Skontrolovať aktualizácie", "Sprawdź aktualizacje", "Updates prüfen", "Check for updates"),
        "RYCHLÉ NÁSTROJE" to listOf("RÝCHLE NÁSTROJE", "SZYBKIE NARZĘDZIA", "SCHNELLZUGRIFF", "QUICK TOOLS"),
        "PROHLÍŽENÍ" to listOf("PREHLIADANIE", "PRZEGLĄDANIE", "SURFEN", "BROWSING"),
        "NAKUPOVÁNÍ" to listOf("NAKUPOVANIE", "ZAKUPY", "EINKAUFEN", "SHOPPING"),
        "APLIKACE" to listOf("APLIKÁCIA", "APLIKACJA", "APP", "APP"),
        "Úvodní stránka e-shopu" to listOf("Úvodná stránka e-shopu", "Strona sklepu", "Shop-Startseite", "Shop homepage"),
        "Načíst stránku znovu" to listOf("Načítať stránku znova", "Wczytaj ponownie", "Seite neu laden", "Reload page"),
        "Odeslat aktuální odkaz" to listOf("Odoslať aktuálny odkaz", "Wyślij aktualny link", "Aktuellen Link senden", "Send current link"),
        "Uložit aktuální stránku" to listOf("Uložiť aktuálnu stránku", "Zapisz stronę", "Aktuelle Seite speichern", "Save current page"),
        "Zobrazit uložené stránky" to listOf("Zobraziť uložené stránky", "Pokaż zapisane strony", "Gespeicherte Seiten anzeigen", "Show saved pages"),
        "Vyhledat produkt fotoaparátem" to listOf("Vyhľadať produkt fotoaparátom", "Znajdź produkt aparatem", "Produkt per Kamera suchen", "Find product with camera"),
        "Nová verze na GitHubu" to listOf("Nová verzia na GitHube", "Nowa wersja na GitHubie", "Neue Version auf GitHub", "New version on GitHub"),
        "Přizpůsobit aplikaci" to listOf("Prispôsobiť aplikáciu", "Dostosuj aplikację", "App anpassen", "Customize app"),
        "Zobrazovat systémové lišty" to listOf("Zobrazovať systémové lišty", "Pokaż paski systemowe", "Systemleisten anzeigen", "Show system bars"),
        "Zapamatovat poslední stránku" to listOf("Zapamätať poslednú stránku", "Zapamiętaj ostatnią stronę", "Letzte Seite merken", "Remember last page"),
        "Automaticky kontrolovat aktualizace" to listOf("Automaticky kontrolovať aktualizácie", "Automatycznie sprawdzaj aktualizacje", "Automatisch nach Updates suchen", "Automatically check updates"),
        "Aktuální verze" to listOf("Aktuálna verzia", "Aktualna wersja", "Aktuelle Version", "Current version"),
        "Poslední úspěšná kontrola" to listOf("Posledná úspešná kontrola", "Ostatnie udane sprawdzenie", "Letzte erfolgreiche Prüfung", "Last successful check"),
        "Zatím neproběhla" to listOf("Zatiaľ neprebehla", "Jeszcze nie sprawdzono", "Noch nicht geprüft", "Not checked yet"),
        "Uložit" to listOf("Uložiť", "Zapisz", "Speichern", "Save"),
        "Uloženo" to listOf("Uložené", "Zapisano", "Gespeichert", "Saved"),
        "Zrušit" to listOf("Zrušiť", "Anuluj", "Abbrechen", "Cancel"),
        "Zavřít" to listOf("Zavrieť", "Zamknij", "Schließen", "Close"),
        "Otevřít" to listOf("Otvoriť", "Otwórz", "Öffnen", "Open"),
        "Odstranit" to listOf("Odstrániť", "Usuń", "Entfernen", "Remove"),
        "Odstranit stránku?" to listOf("Odstrániť stránku?", "Usunąć stronę?", "Seite entfernen?", "Remove page?"),
        "Žádné oblíbené stránky" to listOf("Žiadne obľúbené stránky", "Brak ulubionych stron", "Keine Favoriten", "No favorites"),
        "Dostupná aktualizace" to listOf("Dostupná aktualizácia", "Dostępna aktualizacja", "Update verfügbar", "Update available"),
        "Co je nového" to listOf("Čo je nové", "Co nowego", "Was ist neu", "What's new"),
        "Stáhnout aktualizaci" to listOf("Stiahnuť aktualizáciu", "Pobierz aktualizację", "Update herunterladen", "Download update"),
        "Později" to listOf("Neskôr", "Później", "Später", "Later"),
        "Stáhněte nové APK a potvrďte instalaci v Androidu." to listOf("Stiahnite nové APK a potvrďte inštaláciu.", "Pobierz APK i potwierdź instalację.", "APK herunterladen und Installation bestätigen.", "Download the APK and confirm installation."),
        "Zkusit znovu" to listOf("Skúsiť znova", "Spróbuj ponownie", "Erneut versuchen", "Try again"),
        "Stránku se nepodařilo načíst. Zkontrolujte připojení k internetu." to listOf("Stránku sa nepodarilo načítať. Skontrolujte internet.", "Nie udało się wczytać strony. Sprawdź internet.", "Seite konnte nicht geladen werden. Internet prüfen.", "Could not load page. Check internet connection."),
        "Skenování není dostupné" to listOf("Skenovanie nie je dostupné", "Skanowanie niedostępne", "Scannen nicht verfügbar", "Scanning unavailable"),
        "Odkaz nelze otevřít" to listOf("Odkaz nemožno otvoriť", "Nie można otworzyć linku", "Link kann nicht geöffnet werden", "Cannot open link"),
        "Zobrazit obrázek" to listOf("Zobraziť obrázok", "Pokaż obraz", "Bild anzeigen", "View image"),
        "Uložit obrázek" to listOf("Uložiť obrázok", "Zapisz obraz", "Bild speichern", "Save image"),
        "Stahování zahájeno" to listOf("Sťahovanie začalo", "Rozpoczęto pobieranie", "Download gestartet", "Download started"),
        "Soubor nelze stáhnout" to listOf("Súbor nemožno stiahnuť", "Nie można pobrać pliku", "Datei kann nicht geladen werden", "Cannot download file"),
        "Tento soubor nelze stáhnout" to listOf("Tento súbor nemožno stiahnuť", "Nie można pobrać tego pliku", "Diese Datei kann nicht geladen werden", "Cannot download this file"),
        "Aktualizaci nelze ověřit" to listOf("Aktualizáciu nemožno overiť", "Nie można sprawdzić aktualizacji", "Updateprüfung fehlgeschlagen", "Cannot check update"),
        "Kontrola aktualizací již probíhá" to listOf("Kontrola aktualizácií už prebieha", "Trwa sprawdzanie aktualizacji", "Updateprüfung läuft", "Checking for updates"),
        "Nová verze zatím nemá instalační APK" to listOf("Nová verzia zatiaľ nemá APK", "Nowa wersja nie ma jeszcze APK", "Neue Version hat noch keine APK", "New version has no APK yet"),
        "Používáte nejnovější verzi" to listOf("Používate najnovšiu verziu", "Używasz najnowszej wersji", "Sie verwenden die neueste Version", "You have the latest version"),
        "Nainstalovaná verze" to listOf("Nainštalovaná verzia", "Zainstalowana wersja", "Installierte Version", "Installed version"),
        "Nová verze" to listOf("Nová verzia", "Nowa wersja", "Neue Version", "New version"),
        "Menu aplikace" to listOf("Menu aplikácie", "Menu aplikacji", "App-Menü", "App menu"),
        "Zavřít menu" to listOf("Zavrieť menu", "Zamknij menu", "Menü schließen", "Close menu"),
    )
    private fun tr(value: String): String = translations[value]?.getOrNull(listOf("sk","pl","de","en").indexOf(lang)) ?: value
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
        heading.addView(TextView(this).apply { text = tr("RYCHLÉ NÁSTROJE"); textSize = 11f; setTextColor(0xFFB8BBC3.toInt()) })
        header.addView(heading, LinearLayout.LayoutParams(0,-2,1f))
        header.addView(TextView(this).apply { text = "×"; textSize = 30f; gravity = Gravity.CENTER; setTextColor(Color.WHITE); contentDescription = tr("Zavřít menu"); setOnClickListener { dialog.dismiss() } }, LinearLayout.LayoutParams(dp(48),dp(48)))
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
        section(tr("PROHLÍŽENÍ"))
        item("⌂", tr("Domů"), tr("Úvodní stránka e-shopu")) { web.loadUrl(home) }
        item("↻", tr("Obnovit"), tr("Načíst stránku znovu")) { web.reload() }
        item("↗", tr("Sdílet stránku"), tr("Odeslat aktuální odkaz")) { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, web.url ?: home) }, tr("Sdílet"))) }
        section(tr("NAKUPOVÁNÍ"))
        item("♡", tr("Přidat do oblíbených"), tr("Uložit aktuální stránku")) { val url = web.url ?: home; if (isShop(url)) { val f = favorites(); f.put(url, web.title ?: url); prefs.edit().putString("favorites", f.toString()).apply(); toast(tr("Uloženo")) } }
        item("♥", tr("Oblíbené"), tr("Zobrazit uložené stránky")) { showFavorites() }
        item("▥", tr("Skenovat EAN"), tr("Vyhledat produkt fotoaparátem")) { scan() }
        section(tr("APLIKACE"))
        item("↓", tr("Zkontrolovat aktualizace"), tr("Nová verze na GitHubu")) { checkUpdates(true) }
        item("◎", tr("Jazyk"), "Language / Sprache") { languageDialog() }
        item("⚙", tr("Nastavení"), tr("Přizpůsobit aplikaci")) { settingsDialog() }
        val scroll = ScrollView(this).apply { isFillViewport = false; addView(list) }
        panel.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        panel.addView(TextView(this).apply { text = "Zlepsovak.cz  •  $currentVersion"; textSize = 11f; gravity = Gravity.CENTER; setTextColor(0xFFB8BBC3.toInt()); setPadding(0,dp(10),0,0) })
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
    private fun panelDialog(title: String, content: (LinearLayout, AlertDialog) -> Unit) {
        val dialog = AlertDialog.Builder(this).create()
        val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(0xFF17191D.toInt(),24); setPadding(dp(20),dp(20),dp(20),dp(20)) }
        panel.addView(label(title,22f,true))
        content(panel,dialog)
        dialog.setView(ScrollView(this).apply { addView(panel) },0,0,0,0)
        dialog.show()
        dialog.window?.apply { setBackgroundDrawableResource(android.R.color.transparent); setLayout(minOf(resources.displayMetrics.widthPixels-dp(24),dp(460)),-2); setDimAmount(0.65f) }
    }
    private fun label(value: String, size: Float = 16f, bold: Boolean = false) = TextView(this).apply { text = value; textSize = size; setTextColor(Color.WHITE); if (bold) setTypeface(null,Typeface.BOLD); setPadding(dp(12),dp(12),dp(12),dp(12)) }
    private fun action(panel: LinearLayout, title: String, red: Boolean = false, callback: () -> Unit) {
        panel.addView(label(title,16f,true).apply { background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF),rounded(if(red) 0xFFD71920.toInt() else 0xFF262930.toInt(),14),null); minimumHeight = dp(48); isFocusable = true; setOnClickListener { callback() } }, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(8) })
    }
    private fun languageDialog() = panelDialog(tr("Jazyk")) { panel, dialog ->
        listOf("cs" to "🇨🇿 Čeština", "sk" to "🇸🇰 Slovenčina", "pl" to "🇵🇱 Polski", "de" to "🇩🇪 Deutsch", "en" to "🇬🇧 English").forEach { (code,name) ->
            action(panel, name + if(code == lang) "  ✓" else "", code == lang) {
                prefs.edit().putString("language",code).remove("last").apply(); dialog.dismiss(); web.loadUrl(home)
            }
        }
        action(panel,tr("Zrušit")) { dialog.dismiss() }
    }
    private fun showFavorites(): Unit = panelDialog(tr("Oblíbené")) { panel, dialog ->
        val f = favorites(); val urls = f.keys().asSequence().filter { isShop(it) }.toList()
        if(urls.isEmpty()) panel.addView(label(tr("Žádné oblíbené stránky")))
        urls.forEach { url ->
            action(panel,"♥  " + f.optString(url)) { dialog.dismiss(); panelDialog(f.optString(url)) { p,d ->
                action(p,tr("Otevřít"),true) { d.dismiss(); web.loadUrl(url) }
                action(p,tr("Sdílet stránku")) { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,url) },tr("Sdílet"))) }
                action(p,tr("Odstranit")) { d.dismiss(); panelDialog(tr("Odstranit stránku?")) { q,e ->
                    action(q,tr("Odstranit"),true) { f.remove(url); prefs.edit().putString("favorites",f.toString()).apply(); e.dismiss(); showFavorites() }
                    action(q,tr("Zrušit")) { e.dismiss(); showFavorites() }
                } }
                action(p,tr("Zrušit")) { d.dismiss(); showFavorites() }
            } }
        }
        action(panel,tr("Zavřít")) { dialog.dismiss() }
    }
    private fun scan() {
        val options = GmsBarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A).build()
        GmsBarcodeScanning.getClient(this, options).startScan().addOnSuccessListener { code ->
            code.rawValue?.let { web.loadUrl("$base/$lang/index.php?controller=search&s=" + Uri.encode(it)) }
        }.addOnFailureListener { toast(tr("Skenování není dostupné")) }
    }
    private fun download(url: String, agent: String?, disposition: String?, mime: String?) {
        if (!url.startsWith("https://")) { toast(tr("Tento soubor nelze stáhnout")); return }
        try {
            val name = URLUtil.guessFileName(url, disposition, mime).replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val req = DownloadManager.Request(Uri.parse(url)).setTitle(name).setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            agent?.let { req.addRequestHeader("User-Agent", it) }
            CookieManager.getInstance().getCookie(url)?.let { req.addRequestHeader("Cookie", it) }
            mime?.let { req.setMimeType(it) }
            req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, name)
            (getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req); toast(tr("Stahování zahájeno"))
        } catch (_: Exception) { toast(tr("Soubor nelze stáhnout")) }
    }
    private fun settingsDialog() = panelDialog(tr("Nastavení")) { panel, dialog ->
        val labels = arrayOf(tr("Zobrazovat systémové lišty"), tr("Zapamatovat poslední stránku"), tr("Automaticky kontrolovat aktualizace"))
        val keys = arrayOf("bars", "resume", "updates")
        val values = BooleanArray(3) { prefs.getBoolean(keys[it], it != 0) }
        labels.forEachIndexed { i,title ->
            panel.addView(android.widget.Switch(this).apply { text=tr(title); textSize=16f; setTextColor(Color.WHITE); isChecked=values[i]; setPadding(dp(12),dp(14),dp(12),dp(14)); background=rounded(0xFF262930.toInt(),14); thumbTintList=ColorStateList.valueOf(Color.WHITE); trackTintList=ColorStateList(arrayOf(intArrayOf(android.R.attr.state_checked),intArrayOf()),intArrayOf(0xFFD71920.toInt(),0xFF555555.toInt())); setOnCheckedChangeListener { _,v -> values[i]=v } },LinearLayout.LayoutParams(-1,-2).apply { topMargin=dp(8) })
        }
        val last=prefs.getLong("lastUpdateCheck",0L)
        val date=if(last==0L) tr("Zatím neproběhla") else java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM,java.text.DateFormat.SHORT,java.util.Locale.forLanguageTag(lang)).format(java.util.Date(last))
        panel.addView(label(tr("Aktuální verze")+": $currentVersion\n"+tr("Poslední úspěšná kontrola")+":\n$date"))
        action(panel,tr("Uložit"),true) { keys.forEachIndexed { i,k -> prefs.edit().putBoolean(k,values[i]).apply() }; hideBars(); ViewCompat.requestApplyInsets(web.rootView); dialog.dismiss() }
        action(panel,tr("Zrušit")) { dialog.dismiss() }
    }
    private fun showUpdateDialog(latest: String, url: String, notes: String) {
        val dialog = AlertDialog.Builder(this).create()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(0xFF17191D.toInt(), 24)
            setPadding(dp(20), dp(20), dp(20), dp(20))
        }
        fun label(value: String, size: Float, color: Int, bold: Boolean = false) = TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }
        val header = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("↓", 28f, Color.WHITE, true).apply { gravity = Gravity.CENTER; background = rounded(0xFFD71920.toInt(), 12) }, LinearLayout.LayoutParams(dp(48), dp(48)))
        header.addView(label(tr("Dostupná aktualizace"), 21f, Color.WHITE, true).apply { setPadding(dp(12),0,0,0) }, LinearLayout.LayoutParams(0,-2,1f))
        panel.addView(header)
        val versions = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; background = rounded(0xFF262930.toInt(), 14); setPadding(dp(16),dp(14),dp(16),dp(14)) }
        versions.addView(label(tr("Nainstalovaná verze") + ": $currentVersion", 16f, 0xFFB8BBC3.toInt()))
        versions.addView(label(tr("Nová verze") + ": $latest", 21f, 0xFF65D990.toInt(), true))
        panel.addView(versions, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(18); bottomMargin = dp(14) })
        panel.addView(label(tr("Stáhněte nové APK a potvrďte instalaci v Androidu."), 15f, Color.WHITE))
        if (notes.isNotBlank()) {
            panel.addView(label(tr("Co je nového"), 17f, Color.WHITE, true).apply { setPadding(0, dp(14), 0, dp(6)) })
            panel.addView(label(notes.take(4000), 14f, 0xFFB8BBC3.toInt()))
        }
        fun action(title: String, color: Int, callback: () -> Unit) {
            panel.addView(label(title, 16f, Color.WHITE, true).apply {
                gravity = Gravity.CENTER; minimumHeight = dp(52); setPadding(dp(8),dp(8),dp(8),dp(8))
                background = RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), rounded(color, 14), null)
                isFocusable = true; setOnClickListener { callback() }
            }, LinearLayout.LayoutParams(-1,-2).apply { topMargin = dp(10) })
        }
        action(tr("Stáhnout aktualizaci"), 0xFFD71920.toInt()) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); dialog.dismiss() }
            catch (_: Exception) { toast(tr("Odkaz nelze otevřít")) }
        }
        action(tr("Později"), 0xFF262930.toInt()) { dialog.dismiss() }
        dialog.setView(ScrollView(this).apply { addView(panel) },0,0,0,0)
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(minOf(resources.displayMetrics.widthPixels - dp(24), dp(460)), -2)
            setDimAmount(0.65f)
        }
    }
    private fun versionParts(value: String): List<Int>? {
        val match = Regex("""^v?(\d+)\.(\d+)\.(\d+)$""").matchEntire(value.trim()) ?: return null
        return match.groupValues.drop(1).map { it.toIntOrNull() ?: return null }
    }
    private fun checkUpdates(manual: Boolean) {
        if (!checkingUpdate.compareAndSet(false, true)) {
            if (manual) toast(tr("Kontrola aktualizací již probíhá"))
            return
        }
        Thread {
            try {
                val connection = URL("https://api.github.com/repos/$updateRepo/releases/latest").openConnection() as HttpURLConnection
                val data = try {
                    connection.connectTimeout = 8000
                    connection.readTimeout = 8000
                    connection.setRequestProperty("Accept", "application/vnd.github+json")
                    connection.setRequestProperty("User-Agent", "Zlepsovak-Android/$currentVersion")
                    check(connection.responseCode == 200)
                    JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                } finally { connection.disconnect() }
                val tag = data.getString("tag_name")
                val latest = versionParts(tag) ?: error("Invalid release version")
                val current = versionParts(currentVersion) ?: error("Invalid app version")
                val comparison = latest.indices.firstOrNull { latest[it] != current[it] }
                val newer = comparison != null && latest[comparison] > current[comparison]
                val assets = data.optJSONArray("assets")
                val expected = "https://github.com/$updateRepo/releases/download/$tag/Zlepsovak.apk"
                val hasApk = assets != null && (0 until assets.length()).any { i ->
                    val asset = assets.optJSONObject(i)
                    asset?.optString("name") == "Zlepsovak.apk" && asset?.optString("browser_download_url") == expected
                }
                val notes = data.optString("body", "").takeUnless { it == "null" } ?: ""
                prefs.edit().putLong("lastUpdateCheck", System.currentTimeMillis()).apply()
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        if (newer && hasApk) {
                            showUpdateDialog(tag.removePrefix("v"), expected, notes)
                        } else if (manual) toast(if (newer) tr("Nová verze zatím nemá instalační APK") else tr("Používáte nejnovější verzi") + " ($currentVersion)")
                    }
                }
            } catch (_: Exception) {
                if (manual) runOnUiThread { if (!isFinishing && !isDestroyed) toast(tr("Aktualizaci nelze ověřit")) }
            } finally { checkingUpdate.set(false) }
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
