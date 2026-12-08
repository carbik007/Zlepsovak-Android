# Zlepšovák.cz – Android
WebView aplikace, Kotlin, Android 6+, target SDK 36. Celoobrazovkový režim, černý systémový splash, fotografie a animované logo.

## Android Studio
Otevřete kořen projektu. Použijte JDK 17, Android SDK 36 a Gradle 8.13 (lokální distribuce v nastavení Gradle; wrapper není součástí archivu). Po synchronizaci spusťte sestavení APK nebo `gradle :app:assembleDebug`.
Výstup: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub
Nahrajte obsah kořene projektu do repozitáře včetně `.github`. Workflow Android APK vytvoří debug APK v Actions → Artifacts. Pro distribuci vytvořte podepsané release APK s vlastním klíčem. Klíče neukládejte do repozitáře. Debug APK z různých prostředí mohou mít různé podpisy.

Projekt nebyl v prostředí autora zkompilován. Ověřte sestavení, přihlášení, košík, platby a externí odkazy na telefonu. WebView nepodporuje speciální nativní platební integrace automaticky.

## 1.0.1
- Transparentní ikona s tmavým obrysem; launcher může přidat vlastní pozadí.
- Otočení displeje zachovává instanci WebView; při obnově aktivity se obnovuje historie, pokud je dostupná.

## 1.2.0
- Návrat k čistému WebView bez modulu PrestaShop.
- Černá ikona, název Zlepsovak.cz, versionCode 4.
- Červený indikátor načítání a obrazovka chyby připojení s opakováním.
- Zachováno otočení bez restartu aktivity a původní splash.

## 1.3.0
Menu ⋮: sdílení, oblíbené, EAN, nastavení, aktualizace a odběr oznámení. Obnovení tažením dolů. Stahování HTTPS souborů do aplikační složky Downloads přes systémový DownloadManager. Dlouhý stisk samostatného obrázku nabízí otevření a stažení; blob/data URL nejsou podporovány.

### Firebase
V konzoli Firebase založ Android aplikaci cz.zlepsovak.webapp. Z google-services.json přepiš do res/values/firebase_config.xml hodnoty mobilesdk_app_id, current_key, project_id a project_number. Nejde o serverový privátní klíč; ten nikdy nevkládej do aplikace. Po sestavení zapni odběr v menu Push oznámení. Z Firebase Console nebo důvěryhodného serveru odesílej oznámení na topic novinky. Bez konfigurace je funkce neaktivní. Automatické rozesílání z PrestaShopu není součástí projektu.

### GitHub
V Nastavení > GitHub zadej vlastník/repozitář veřejného repozitáře. Publikuj GitHub Release s tagem v1.3.1 nebo vyšším a přilož podepsané APK. Aplikace kontroluje poslední release při startu a nabízí jeho otevření, neinstaluje aktualizaci automaticky. Používej stejný podpis APK.

### EAN
Vyžaduje Google Play Services a dostupný modul Google Code Scanner. Výsledek předává do standardního vyhledávání PrestaShopu; katalog musí mít EAN indexované. Ověř na skutečném produktu.

## 1.3.1
- Nové červené kulaté tlačítko a tmavé členěné menu.
- Ovládání push oznámení odstraněno z menu; existující Firebase integrace ponechána, nové odběry nelze zapnout z aplikace.

## 1.3.7 – bezpečnostní aktualizace
- Guava 33.7.2-jre a Protobuf 3.25.5 pro sestavovací classpath; zachováno Bouncy Castle 1.85, Netty 4.1.139.Final a JDOM 2.0.6.1.
- Gradle 8.14.3, wrapper je součástí projektu. Použijte `./gradlew` nebo `gradlew.bat`.
- Ověření: `gradlew.bat :app:lintDebug :app:assembleDebug` a `gradlew.bat buildEnvironment`. Zkontrolujte skutečně vybrané verze, zejména bcpg, Guava a Protobuf.
- Po úspěšné kontrole publikujte tag v1.3.7 se stávajícím podpisovým klíčem.

## 1.3.8
- Odstraněn podnadpis Rychlé nástroje z menu ve všech jazycích.
- Bezpečnostní nastavení 1.3.7 zachováno.

## 1.3.9 – Security diagnostics
- Zachovány bezpečnostní verze a funkce 1.3.8.
- Workflow Gradle dependency graph ukládá skutečný build classpath, debug/release runtime a dostupný GitHub SBOM do artefaktu Zlepsovak-security-diagnostics.
- SBOM může být opožděný nebo nedostupný; jeho stažení není podmínkou úspěchu. Dependabot a dependency submission zůstávají aktivní.
- Porovnejte vybrané verze (za šipkou v Gradle reportu) s GitHub SBOM a konkrétními alerty. Diagnostika sama o sobě nezaručuje uzavření alertů.
- Po úspěšném Android APK workflow publikujte tag v1.3.9.

## 1.3.10 – Security & Dependency Graph Fix
- Extends existing build classpath rules to settings buildscript and Android test/lint configurations. No production runtime dependency changes.
- Adds full app configuration dependency report to the existing GitHub diagnostic artifact.
- Keeps Gradle 8.14.3 and dependency submission enabled. GitHub may still report dependencies from its own injected plugin or other snapshots; compare the new reports before dismissing any alerts.
- Validate with lintDebug, assembleDebug and dependency graph workflow before tagging v1.3.10.


## 1.3.11 – Internal Dependencies Security Fix

- versionCode 16; targets the 12 internal UTP configurations and Kotlin Bouncy Castle configuration.
- Fixes lowercase() Gradle script compilation issue from 1.3.10.
- Adds selected-security-versions.txt to diagnostic artifact; reports unresolved dependencies as well.
- No runtime dependency or UI changes. Build and Dependabot results require verification.
