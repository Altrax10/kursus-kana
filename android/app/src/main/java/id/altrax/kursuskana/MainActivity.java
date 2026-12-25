package id.altrax.kursuskana;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.speech.tts.TextToSpeech;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Menampilkan index.html yang sama dengan web. Halaman selalu dibaca dari HP (bawaan APK atau unduhan terbaru), jadi jalan tanpa internet.
 * Halaman berbicara dengan aplikasi lewat window.KK (kelas Jembatan).
 */
public final class MainActivity extends Activity {
    static final String HOST = "altrax10.github.io", URL = "https://" + HOST + "/kursus-kana/";
    private static final int PILIH = 1, SIMPAN = 2;
    private static WeakReference<MainActivity> aktif = new WeakReference<>(null);

    private WebView web;
    private TextToSpeech tts;
    private volatile int suara = -1; // -1 belum siap, 0 tidak ada suara Jepang, 1 siap
    private ValueCallback<Uri[]> pilih;
    private String isiSimpan;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        aktif = new WeakReference<>(this);
        web = new WebView(this);
        web.setBackgroundColor(getColor(R.color.latar));
        setContentView(web);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        web.addJavascriptInterface(new Jembatan(), "KK");
        web.setWebViewClient(new Klien());
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (pilih != null) pilih.onReceiveValue(null);
                pilih = cb;
                Intent i = new Intent(Intent.ACTION_GET_CONTENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                return mulai(i, PILIH);
            }
        });
        tts = new TextToSpeech(this, st -> {
            suara = st == TextToSpeech.SUCCESS && tts.setLanguage(Locale.JAPAN) >= TextToSpeech.LANG_AVAILABLE ? 1 : 0;
            js("window.speechSynthesis&&speechSynthesis.onvoiceschanged&&speechSynthesis.onvoiceschanged()");
        });
        web.loadUrl(URL);
        if (Build.VERSION.SDK_INT >= 33 && !Notif.boleh(this)) requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 0);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
        kabari();
    }

    @Override
    protected void onPause() {
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        tts.shutdown();
        web.destroy();
        web = null;
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int r, String[] p, int[] h) { kabari(); }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript("!!(window.kkBack&&kkBack())", r -> {
            if (!"true".equals(r)) moveTaskToBack(true);
        });
    }

    /** Beri tahu halaman bahwa ada hasil notifikasi atau izin yang berubah. */
    static void kabari() {
        MainActivity a = aktif.get();
        if (a != null) a.js("window.kkSync&&kkSync()");
    }

    private void js(String s) {
        runOnUiThread(() -> {
            if (web != null) web.evaluateJavascript(s, null);
        });
    }

    private boolean mulai(Intent i, int kode) {
        try {
            startActivityForResult(i, kode);
            return true;
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Tidak ada aplikasi untuk membuka ini", Toast.LENGTH_LONG).show();
            if (kode == PILIH) pilih = null;
            return false;
        }
    }

    @Override
    protected void onActivityResult(int kode, int hasil, Intent d) {
        Uri u = hasil == RESULT_OK && d != null ? d.getData() : null;
        if (kode == PILIH && pilih != null) {
            pilih.onReceiveValue(u == null ? null : new Uri[] {u});
            pilih = null;
        } else if (kode == SIMPAN && u != null && isiSimpan != null) {
            String pesan = "Cadangan tersimpan";
            try (OutputStream o = getContentResolver().openOutputStream(u, "wt")) {
                o.write(isiSimpan.getBytes(StandardCharsets.UTF_8));
            } catch (IOException | RuntimeException e) {
                pesan = "Cadangan gagal disimpan";
            }
            isiSimpan = null;
            Toast.makeText(this, pesan, Toast.LENGTH_LONG).show();
        }
    }

    private File unduhan() { return new File(getFilesDir(), "index.html"); }

    private byte[] bawaan() throws IOException {
        try (InputStream in = getAssets().open("index.html")) {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toByteArray();
        }
    }

    /** Versi tertinggi antara unduhan dan bawaan. Unduhan yang dua kali gagal jalan dibuang. */
    private synchronized byte[] halaman() throws IOException {
        Simpan s = new Simpan(this);
        File f = unduhan();
        byte[] asli = bawaan();
        if (!f.exists()) return asli;
        int gagal = s.objek("web").optInt("coba");
        byte[] baru = Files.readAllBytes(f.toPath());
        if (gagal >= 2 || nomor(baru) <= nomor(asli)) {
            f.delete();
            s.hapus("web");
            return asli;
        }
        try {
            s.tulis("web", new JSONObject().put("coba", gagal + 1));
        } catch (JSONException e) {
            throw new IOException(e);
        }
        return baru;
    }

    private static int nomor(byte[] h) { return Rencana.nomor(Rencana.versi(new String(h, StandardCharsets.UTF_8))); }

    private final class Klien extends WebViewClient {
        @Override
        public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (!r.isForMainFrame() || !HOST.equals(u.getHost())) return null;
            try {
                return new WebResourceResponse("text/html", "UTF-8", new ByteArrayInputStream(halaman()));
            } catch (IOException e) {
                return null;
            }
        }

        @Override
        public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
            Uri u = r.getUrl();
            if (HOST.equals(u.getHost()) && String.valueOf(u.getPath()).startsWith("/kursus-kana")) return false;
            mulai(new Intent(Intent.ACTION_VIEW, u), 0);
            return true;
        }
    }

    /** window.KK di halaman. Dipanggil dari utas JavaScript. */
    private final class Jembatan {
        /** Simpan data notifikasi: k = set | st | pool | th. */
        @JavascriptInterface
        public void put(String k, String json) {
            if (!"set st pool th".contains(k)) return;
            Simpan s = new Simpan(MainActivity.this);
            if (k.equals("st")) hidup(s.objek("st"), json);
            s.tulis(k, json);
            if (k.equals("set")) Jadwal.pasang(MainActivity.this);
            if (k.equals("th")) runOnUiThread(() -> batang(s.objek("th")));
        }

        /** Belajar di dalam aplikasi juga membuat Tama senang dan api streak aman. */
        private void hidup(JSONObject lama, String json) {
            try {
                JSONObject st = new JSONObject(json);
                boolean sama = lama.optString("day").equals(st.optString("day"));
                if (st.optInt("xp") > (sama ? lama.optInt("xp") : 0)) new Simpan(MainActivity.this).tulis("tama", new JSONObject().put("cuek", 0));
                if (st.optBoolean("hot")) Sekarat.padam(MainActivity.this);
            } catch (JSONException e) {
                // data halaman rusak: abaikan, tidak memengaruhi progres
            }
        }

        @JavascriptInterface
        public String take() { return new Simpan(MainActivity.this).daftar("hasil").toString(); }

        @JavascriptInterface
        public void ack(int n) { Simpan.terima(MainActivity.this, n); }

        @JavascriptInterface
        public void test() { Notif.mulai(MainActivity.this, true); }

        /** Coba pengingat malam. Panggilan datang beberapa detik kemudian supaya HP sempat dikunci. */
        @JavascriptInterface
        public void tes(String apa) {
            if (apa.equals("telepon")) Jadwal.tunda(MainActivity.this, "telepon-coba", 8000);
            else if (apa.equals("sekarat")) Sekarat.mulai(MainActivity.this, true);
            else if (apa.equals("uji")) Jadwal.tunda(MainActivity.this, "uji", 60_000L);
        }

        @JavascriptInterface
        public void layar() {
            if (Build.VERSION.SDK_INT >= 34)
                runOnUiThread(() -> mulai(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())), 0));
        }

        /** Halaman "Mulai otomatis" di HP Xiaomi/POCO/Redmi; kalau tidak ada, buka Info aplikasi. */
        @JavascriptInterface
        public void otomatis() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent().setClassName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"));
                } catch (ActivityNotFoundException | SecurityException e) {
                    info();
                }
            });
        }

        /** Halaman "Izin lainnya" di HP Xiaomi/POCO/Redmi; kalau tidak ada, buka Info aplikasi. */
        @JavascriptInterface
        public void izin() {
            runOnUiThread(() -> {
                try {
                    startActivity(new Intent("miui.intent.action.APP_PERM_EDITOR").putExtra("extra_pkgname", getPackageName()));
                } catch (ActivityNotFoundException | SecurityException e) {
                    info();
                }
            });
        }

        @JavascriptInterface
        public String status() {
            try {
                Simpan s = new Simpan(MainActivity.this);
                Jadwal.periksa(MainActivity.this);
                return new JSONObject().put("lolos", s.objek("lolos")).put("notif", Notif.boleh(MainActivity.this))
                        .put("bat", getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName()))
                        .put("layar", Build.VERSION.SDK_INT < 34 || getSystemService(NotificationManager.class).canUseFullScreenIntent())
                        .put("mi", Build.MANUFACTURER.toLowerCase(Locale.ROOT).contains("xiaomi"))
                        .put("next", Rencana.berikutnya(s.objek("set"), System.currentTimeMillis())).toString();
            } catch (JSONException e) {
                return "{}";
            }
        }

        @JavascriptInterface
        public void ask() {
            runOnUiThread(() -> {
                if (Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
                    requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 0);
                else mulai(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()), 0);
            });
        }

        @SuppressLint("BatteryLife")
        @JavascriptInterface
        public void battery() {
            runOnUiThread(() -> mulai(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())), 0));
        }

        @JavascriptInterface
        public void info() {
            runOnUiThread(() -> mulai(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())), 0));
        }

        @JavascriptInterface
        public int voice() { return suara; }

        @JavascriptInterface
        public void say(String t, float rate) {
            tts.setSpeechRate(rate);
            tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "kk");
        }

        @JavascriptInterface
        public void hush() { tts.stop(); }

        @JavascriptInterface
        public void save(String nama, String isi) {
            isiSimpan = isi;
            runOnUiThread(() -> mulai(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE, nama), SIMPAN));
        }

        /** Halaman berhasil jalan: unduhan terbaru dianggap baik. */
        @JavascriptInterface
        public void ready() { new Simpan(MainActivity.this).hapus("web"); }

        /** Simpan versi web yang lebih baru; dipakai saat halaman dimuat ulang. */
        @JavascriptInterface
        public boolean page(String html) {
            try {
                if (!html.trim().endsWith("</html>") || !html.contains("window.kkSync")) return false;
                int n = Rencana.nomor(Rencana.versi(html));
                File f = unduhan();
                synchronized (MainActivity.this) {
                    if (n <= nomor(bawaan()) || f.exists() && n <= nomor(Files.readAllBytes(f.toPath()))) return false;
                    File t = new File(getFilesDir(), "index.tmp");
                    try (FileOutputStream o = new FileOutputStream(t)) {
                        o.write(html.getBytes(StandardCharsets.UTF_8));
                    }
                    new Simpan(MainActivity.this).hapus("web");
                    return t.renameTo(f);
                }
            } catch (IOException e) {
                return false;
            }
        }
    }

    /** Warna bilah status mengikuti tema halaman. */
    private void batang(JSONObject th) {
        try {
            int bg = Color.parseColor(th.optString("bg")), nav = Color.parseColor(th.optString("card"));
            boolean terang = Color.luminance(bg) > .4;
            getWindow().setStatusBarColor(bg);
            getWindow().setNavigationBarColor(nav);
            getWindow().getDecorView().setSystemUiVisibility(terang ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR : 0);
        } catch (IllegalArgumentException e) {
            // tema tanpa warna yang bisa dibaca: biarkan warna bawaan
        }
    }
}
