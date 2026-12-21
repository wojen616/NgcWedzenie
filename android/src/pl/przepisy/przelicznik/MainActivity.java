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
import android.util.Base64;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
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
    private static final int MAX_IMAGE_BYTES = 5 * 1024 * 1024;
    private volatile boolean imagesBusy;

    private WebView web;
    // Treść pliku czekająca, aż użytkownik wybierze, gdzie go zapisać.
    private String pendingExport;
    // Adres pobierania ustala wyłącznie Java (na podstawie odpowiedzi GitHuba), nie strona.
    private volatile String updateUrl;
    private volatile long updateSize;
    private volatile String updateSha256;   // z pola "digest" w API GitHuba (sha256:…), może być null
    private volatile String installToken;   // jednorazowy znacznik naszego wyniku instalacji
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
                // Tylko strony z zasobów aplikacji – nie inne pliki z telefonu.
                if ("file".equals(scheme)) return !url.toString().startsWith("file:///android_asset/");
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

        /** Nie wygaszaj ekranu (włączane przez stronę, gdy otwarty jest przepis). */
        @JavascriptInterface
        public void keepScreenOn(boolean on) {
            runOnUiThread(() -> {
                if (on) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            });
        }

        /** Zdjęcie zapisane w pamięci telefonu jako adres data:, albo "" gdy go nie ma. */
        @JavascriptInterface
        public String cachedImage(String url) {
            try {
                File f = imageFile(url);
                if (f == null || !f.isFile()) return "";
                byte[] b = Files.readAllBytes(f.toPath());
                return "data:" + imageMime(b) + ";base64," + Base64.encodeToString(b, Base64.NO_WRAP);
            } catch (Exception e) {
                return "";
            }
        }

        /** Ile zdjęć jest zapisanych z podanej listy adresów i ile zajmują: {"have":n,"bytes":n}. */
        @JavascriptInterface
        public String imageCacheInfo(String urlsJson) {
            JSONObject o = new JSONObject();
            try {
                JSONArray a = new JSONArray(urlsJson);
                int have = 0;
                long bytes = 0;
                for (int i = 0; i < a.length(); i++) {
                    File f = imageFile(a.optString(i));
                    if (f != null && f.isFile()) { have++; bytes += f.length(); }
                }
                o.put("have", have);
                o.put("bytes", bytes);
            } catch (Exception ignored) { }
            return o.toString();
        }

        /** Pobiera brakujące zdjęcia (tylko https) w tle. Postęp: onImagesProgress, koniec: onImagesDone. */
        @JavascriptInterface
        public void downloadImages(String urlsJson) {
            if (imagesBusy) return;
            imagesBusy = true;
            new Thread(() -> {
                int ok = 0, failed = 0, done = 0;
                try {
                    JSONArray a = new JSONArray(urlsJson);
                    for (int i = 0; i < a.length(); i++) {
                        String url = a.optString(i);
                        File f = imageFile(url);
                        if (f != null && !f.isFile()) {
                            if (fetchImage(url, f)) ok++; else failed++;
                        }
                        done++;
                        callJs("onImagesProgress", done + "/" + a.length());
                    }
                } catch (Exception ignored) { }
                imagesBusy = false;
                callJs("onImagesDone", "{\"ok\":" + ok + ",\"failed\":" + failed + "}");
            }).start();
        }

        /** Usuwa wszystkie zapisane zdjęcia. */
        @JavascriptInterface
        public void clearImages() {
            File[] fs = imageDir().listFiles();
            if (fs != null) for (File f : fs) //noinspection ResultOfMethodCallIgnored
                f.delete();
        }
    }

    /* ---------------- Zdjęcia zapisane w pamięci telefonu ---------------- */

    private File imageDir() {
        File d = new File(getFilesDir(), "zdjecia");
        //noinspection ResultOfMethodCallIgnored
        d.mkdirs();
        return d;
    }

    // Plik o nazwie z skrótu SHA-256 adresu; null dla adresu innego niż https.
    private File imageFile(String url) {
        if (url == null || !url.startsWith("https://") || url.length() > 1000) return null;
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(url.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte x : h) sb.append(String.format("%02x", x));
            return new File(imageDir(), sb + ".img");
        } catch (Exception e) {
            return null;
        }
    }

    private boolean fetchImage(String url, File dest) {
        File tmp = new File(dest.getPath() + ".tmp");
        try {
            HttpURLConnection c = open(url);
            if (c.getResponseCode() != 200) { c.disconnect(); return false; }
            try (InputStream in = c.getInputStream(); OutputStream out = new FileOutputStream(tmp)) {
                byte[] buf = new byte[32 * 1024];
                long total = 0;
                int n;
                while ((n = in.read(buf)) > 0) {
                    total += n;
                    if (total > MAX_IMAGE_BYTES) throw new IOException("za duże");
                    out.write(buf, 0, n);
                }
            }
            c.disconnect();
            byte[] head = new byte[12];
            try (InputStream in = new java.io.FileInputStream(tmp)) { //noinspection ResultOfMethodCallIgnored
                in.read(head);
            }
            if (imageMime(head) == null) throw new IOException("to nie obraz");
            return tmp.renameTo(dest);
        } catch (Exception e) {
            //noinspection ResultOfMethodCallIgnored
            tmp.delete();
            return false;
        }
    }

    // Rozpoznaje format po pierwszych bajtach (webp, jpeg, png, gif); null gdy to nie obraz.
    private static String imageMime(byte[] b) {
        if (b.length >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F' && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') return "image/webp";
        if (b.length >= 3 && (b[0] & 0xff) == 0xFF && (b[1] & 0xff) == 0xD8 && (b[2] & 0xff) == 0xFF) return "image/jpeg";
        if (b.length >= 4 && (b[0] & 0xff) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') return "image/png";
        if (b.length >= 4 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8') return "image/gif";
        return null;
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
        String url = null, sha = null;
        long size = 0;
        JSONArray assets = rel.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject a = assets.getJSONObject(i);
                String u = a.optString("browser_download_url", "");
                if (APK_NAME.equals(a.optString("name")) && u.startsWith(DOWNLOAD_PREFIX)) {
                    url = u;
                    size = a.optLong("size", 0);
                    String d = a.optString("digest", "");
                    sha = d.matches("(?i)sha256:[0-9a-f]{64}") ? d.substring(7).toLowerCase(java.util.Locale.ROOT) : null;
                }
            }
        }
        String current = currentVersion();
        boolean available = url != null && compareVersions(latest, current) > 0;
        updateUrl = available ? url : null;
        updateSize = available ? size : 0;
        updateSha256 = available ? sha : null;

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
            String url = updateUrl, expectedSha = updateSha256;
            long expectedSize = updateSize;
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
                    MessageDigest md = MessageDigest.getInstance("SHA-256");
                    byte[] buf = new byte[64 * 1024];
                    long done = 0;
                    int n, lastPct = -1;
                    while ((n = in.read(buf)) > 0) {
                        done += n;
                        if (expectedSize > 0 && done > expectedSize) throw new BadUpdateException();
                        md.update(buf, 0, n);
                        out.write(buf, 0, n);
                        if (total > 0) {
                            int pct = (int) Math.min(100, done * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct;
                                callJs("onUpdateProgress", String.valueOf(pct));
                            }
                        }
                    }
                    // Plik musi być dokładnie tym z wydania: zgodny rozmiar i skrót SHA-256 z GitHuba.
                    // (Android dodatkowo sprawdza, czy APK jest podpisany tym samym kluczem.)
                    if (expectedSize > 0 && done != expectedSize) throw new BadUpdateException();
                    if (expectedSha != null && !expectedSha.equals(toHex(md.digest()))) throw new BadUpdateException();
                    session.fsync(out);
                }
                c.disconnect();

                installToken = java.util.UUID.randomUUID().toString();
                Intent status = new Intent(this, MainActivity.class).setAction(ACTION_INSTALL_STATUS)
                    .putExtra("token", installToken);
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
            callJs("onUpdateError", e instanceof BadUpdateException
                ? "Pobrany plik nie zgadza się z wydaniem na GitHubie (rozmiar lub suma kontrolna) – nie został zainstalowany. Spróbuj ponownie."
                : "Nie udało się pobrać aktualizacji. Sprawdź połączenie z internetem i spróbuj ponownie.");
        }
    }

    /** Pobrany plik różni się od opisanego w wydaniu. */
    private static final class BadUpdateException extends IOException { }

    private static String toHex(byte[] b) {
        StringBuilder sb = new StringBuilder(b.length * 2);
        for (byte x : b) sb.append(String.format(java.util.Locale.ROOT, "%02x", x));
        return sb.toString();
    }

    // Wynik instalacji przychodzi z systemu jako Intent do tej aktywności.
    @SuppressWarnings("deprecation")
    private void handleInstallStatus(Intent intent) {
        if (intent == null || !ACTION_INSTALL_STATUS.equals(intent.getAction())) return;
        // Aktywność jest eksportowana (ikona w launcherze), więc inna aplikacja mogłaby podesłać
        // taki Intent z własnym EXTRA_INTENT. Przyjmujemy tylko wynik naszej sesji instalacji.
        String token = intent.getStringExtra("token");
        if (token == null || !token.equals(installToken)) { setIntent(new Intent()); return; }
        int status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirm = intent.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirm != null) startActivity(confirm);
            callJs("onUpdateStatus", "Potwierdź instalację w oknie systemu.");
        } else if (status == PackageInstaller.STATUS_SUCCESS) {
            busy = false;
            installToken = null;
            callJs("onUpdateStatus", "Zainstalowano nową wersję.");
        } else {
            busy = false;
            installToken = null;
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
