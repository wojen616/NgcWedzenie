package pl.przepisy.przelicznik;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Cała aplikacja to strona assets/index.html wyświetlana w WebView.
 * Do tego aktualizator: sprawdza najnowsze wydanie na GitHubie, pobiera APK
 * i przekazuje je do systemowego instalatora (użytkownik zawsze potwierdza).
 */
public class MainActivity extends Activity {
    private static final String RELEASES_API =
        "https://api.github.com/repos/wojen616/NgcWedzenie/releases/latest";
    private static final String DOWNLOAD_PREFIX =
        "https://github.com/wojen616/NgcWedzenie/releases/download/";
    private static final String APK_NAME = "NgcWedzenie.apk";
    private static final String ACTION_INSTALL_STATUS = "pl.przepisy.przelicznik.INSTALL_STATUS";
    private static final int REQ_EXPORT = 41;
    private static final int REQ_IMPORT = 42;
    private static final int MAX_IMPORT_BYTES = 4 * 1024 * 1024;

    private WebView web;
    // Treść pliku czekająca, aż użytkownik wybierze, gdzie go zapisać.
    private String pendingExport;
    // Adres pobierania ustala wyłącznie Java (na podstawie odpowiedzi GitHuba), nie strona.
    private volatile String updateUrl;
    private volatile long updateSize;
    private volatile boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);      // localStorage – zapis przepisów na telefonie
        s.setAllowContentAccess(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Strona aplikacji nie przechodzi pod adresy z internetu. Link do źródła
                // przepisu (http/https) otwiera się w zwykłej przeglądarce telefonu.
                Uri url = request.getUrl();
                String scheme = url.getScheme();
                if ("file".equals(scheme)) return false;
                if (("https".equals(scheme) || "http".equals(scheme)) && request.hasGesture()) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, url));
                    } catch (ActivityNotFoundException e) {
                        callJs("onFileError", "Brak przeglądarki do otwarcia linku.");
                    }
                }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient()); // okna potwierdzenia (usuwanie przepisu)
        web.addJavascriptInterface(new Bridge(), "NgcApp");
        setContentView(web);

        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl("file:///android_asset/index.html");
        }
        handleInstallStatus(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleInstallStatus(intent);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        web.saveState(outState);
    }

    // Systemowy przycisk "wstecz" cofa między ekranami aplikacji.
    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }

    /* ---------------- Most do strony (window.NgcApp) ---------------- */

    class Bridge {
        @JavascriptInterface
        public String appVersion() {
            return currentVersion();
        }

        @JavascriptInterface
        public void checkForUpdate() {
            new Thread(() -> {
                try {
                    callJs("onUpdateInfo", checkSync().toString());
                } catch (Exception e) {
                    callJs("onUpdateCheckFailed", "Nie udało się sprawdzić aktualizacji. Sprawdź połączenie z internetem.");
                }
            }).start();
        }

        @JavascriptInterface
        public void installUpdate() {
            if (busy) return;
            if (!getPackageManager().canRequestPackageInstalls()) {
                callJs("onUpdateNeedsPermission", "");
                return;
            }
            busy = true;
            new Thread(MainActivity.this::downloadAndInstall).start();
        }

        @JavascriptInterface
        public void openInstallSettings() {
            runOnUiThread(() -> startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + getPackageName()))));
        }

        /** Kopiuje tekst do schowka. */
        @JavascriptInterface
        public boolean copyText(String text) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm == null || text == null) return false;
            runOnUiThread(() -> cm.setPrimaryClip(ClipData.newPlainText("NgcWedzenie", text)));
            return true;
        }

        /** Zapis pliku: systemowe okno „Zapisz jako”, potem zapis w onActivityResult. */
        @JavascriptInterface
        public void exportFile(String fileName, String mime, String content) {
            runOnUiThread(() -> {
                pendingExport = content;
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(mime == null || mime.isEmpty() ? "application/octet-stream" : mime)
                    .putExtra(Intent.EXTRA_TITLE, fileName);
                try {
                    startActivityForResult(i, REQ_EXPORT);
                } catch (ActivityNotFoundException e) {
                    pendingExport = null;
                    callJs("onFileError", "Na tym telefonie nie ma aplikacji do zapisywania plików.");
                }
            });
        }

        /** Odczyt pliku: systemowe okno wyboru, treść trafia do window.onImportFile. */
        @JavascriptInterface
        public void importFile() {
            runOnUiThread(() -> {
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*");
                try {
                    startActivityForResult(i, REQ_IMPORT);
                } catch (ActivityNotFoundException e) {
                    callJs("onFileError", "Na tym telefonie nie ma aplikacji do wybierania plików.");
                }
            });
        }
    }

    /* ---------------- Pliki (eksport i import przepisów) ---------------- */

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        final Uri uri = resultCode == RESULT_OK && data != null ? data.getData() : null;
        if (requestCode == REQ_EXPORT) {
            final String content = pendingExport;
            pendingExport = null;
            if (uri == null || content == null) { callJs("onFileCancelled", "export"); return; }
            new Thread(() -> {
                try (OutputStream out = getContentResolver().openOutputStream(uri, "w")) {
                    if (out == null) throw new IOException("brak strumienia");
                    out.write(content.getBytes(StandardCharsets.UTF_8));
                    callJs("onExportDone", "");
                } catch (Exception e) {
                    callJs("onFileError", "Nie udało się zapisać pliku.");
                }
            }).start();
        } else if (requestCode == REQ_IMPORT) {
            if (uri == null) { callJs("onFileCancelled", "import"); return; }
            new Thread(() -> {
                try (InputStream in = getContentResolver().openInputStream(uri)) {
                    if (in == null) throw new IOException("brak strumienia");
                    ByteArrayOutputStream bos = new ByteArrayOutputStream();
                    byte[] buf = new byte[16 * 1024];
                    int n;
                    while ((n = in.read(buf)) > 0) {
                        bos.write(buf, 0, n);
                        if (bos.size() > MAX_IMPORT_BYTES) {
                            callJs("onFileError", "Plik jest za duży – to raczej nie jest kopia przepisów.");
                            return;
                        }
                    }
                    callJs("onImportFile", new String(bos.toByteArray(), StandardCharsets.UTF_8));
                } catch (Exception e) {
                    callJs("onFileError", "Nie udało się odczytać pliku.");
                }
            }).start();
        }
    }

    /* ---------------- Sprawdzanie wersji ---------------- */

    private JSONObject checkSync() throws Exception {
        HttpURLConnection c = open(RELEASES_API);
        c.setRequestProperty("Accept", "application/vnd.github+json");
        int code = c.getResponseCode();
        if (code != 200) throw new IOException("HTTP " + code);
        JSONObject rel = new JSONObject(readAll(c.getInputStream()));
        c.disconnect();

        String latest = rel.optString("tag_name", "").replaceFirst("^[vV]", "");
        String url = null;
        long size = 0;
        JSONArray assets = rel.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String u = a.optString("browser_download_url", "");
                if (APK_NAME.equals(a.optString("name")) && u.startsWith(DOWNLOAD_PREFIX)) {
                    url = u;
                    size = a.optLong("size", 0);
                }
            }
        }
        String current = currentVersion();
        boolean available = url != null && compareVersions(latest, current) > 0;
        updateUrl = available ? url : null;
        updateSize = available ? size : 0;

        JSONObject out = new JSONObject();
        out.put("latest", latest);
        out.put("current", current);
        out.put("available", available);
        out.put("notes", rel.optString("body", ""));
        return out;
    }

    private String currentVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    static int compareVersions(String a, String b) {
        String[] pa = a.split("\\."), pb = b.split("\\.");
        for (int i = 0; i < Math.max(pa.length, pb.length); i++) {
            int x = i < pa.length ? parseIntSafe(pa[i]) : 0;
            int y = i < pb.length ? parseIntSafe(pb[i]) : 0;
            if (x != y) return x > y ? 1 : -1;
        }
        return 0;
    }

    private static int parseIntSafe(String s) {
        try { return Integer.parseInt(s.replaceAll("\\D", "")); } catch (Exception e) { return 0; }
    }

    /* ---------------- Pobieranie i instalacja ---------------- */

    private void downloadAndInstall() {
        PackageInstaller installer = getPackageManager().getPackageInstaller();
        int sessionId = -1;
        try {
            if (updateUrl == null) checkSync(); // np. pasek z poprzedniego uruchomienia
            String url = updateUrl;
            if (url == null) {
                busy = false;
                callJs("onUpdateError", "Nie ma nowszej wersji do zainstalowania.");
                return;
            }
            callJs("onUpdateProgress", "0");
            HttpURLConnection c = open(url);
            int code = c.getResponseCode();
            if (code != 200) throw new IOException("HTTP " + code);
            long total = c.getContentLengthLong();
            if (total <= 0) total = updateSize;

            PackageInstaller.SessionParams params =
                new PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            params.setAppPackageName(getPackageName());
            if (total > 0) params.setSize(total);
            sessionId = installer.createSession(params);

            try (PackageInstaller.Session session = installer.openSession(sessionId)) {
                try (InputStream in = c.getInputStream();
                     OutputStream out = session.openWrite(APK_NAME, 0, total > 0 ? total : -1)) {
                    byte[] buf = new byte[64 * 1024];
                    long done = 0;
                    int n, lastPct = -1;
                    while ((n = in.read(buf)) > 0) {
                        out.write(buf, 0, n);
                        done += n;
                        if (total > 0) {
                            int pct = (int) Math.min(100, done * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                callJs("onUpdateProgress", String.valueOf(pct));
                            }
                        }
                    }
                    session.fsync(out);
                }
                c.disconnect();

                Intent status = new Intent(this, MainActivity.class).setAction(ACTION_INSTALL_STATUS);
                int flags = PendingIntent.FLAG_UPDATE_CURRENT
                    | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                PendingIntent pending = PendingIntent.getActivity(this, 0, status, flags);
                session.commit(pending.getIntentSender());
                sessionId = -1;
            }
            callJs("onUpdateStatus", "Pobrano. Za chwilę pojawi się okno instalacji.");
        } catch (Exception e) {
            if (sessionId >= 0) {
                try { installer.abandonSession(sessionId); } catch (Exception ignored) { }
            }
            busy = false;
            callJs("onUpdateError", "Nie udało się pobrać aktualizacji. Sprawdź połączenie z internetem i spróbuj ponownie.");
        }
    }

    // Wynik instalacji przychodzi z systemu jako Intent do tej aktywności.
    @SuppressWarnings("deprecation")
    private void handleInstallStatus(Intent intent) {
        if (intent == null || !ACTION_INSTALL_STATUS.equals(intent.getAction())) return;
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) startActivity(confirm);
            callJs("onUpdateStatus", "Potwierdź instalację w oknie systemu.");
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            busy = false;
            callJs("onUpdateStatus", "Zainstalowano nową wersję.");
        } else {
            busy = false;
            callJs("onUpdateError", status == PackageInstaller.STATUS_FAILURE_ABORTED
                ? "Instalacja została anulowana."
                : "Instalacja nie powiodła się. Spróbuj ponownie albo pobierz plik z GitHuba.");
        }
        setIntent(new Intent()); // nie obsługuj tego samego wyniku drugi raz
    }

    /* ---------------- Pomocnicze ---------------- */

    private static HttpURLConnection open(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(15000);
        c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "NgcWedzenie-Android");
        return c;
    }

    private static String readAll(InputStream in) throws IOException {
        try (InputStream is = in) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[16 * 1024];
            int n;
            while ((n = is.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    // Wywołuje window.<fn>(tekst) na stronie; tekst jest zawsze przekazywany jako bezpieczny literał.
    private void callJs(String fn, String arg) {
        String code = "window." + fn + " && window." + fn + "(" + JSONObject.quote(arg) + ")";
        runOnUiThread(() -> { if (web != null) web.evaluateJavascript(code, null); });
    }
}
