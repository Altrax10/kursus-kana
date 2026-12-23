package id.altrax.kursuskana;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Layar panggilan Sensei: berdering, lalu 3 soal dengar kata. Warnanya mengikuti tema halaman. */
public final class TeleponActivity extends Activity {
    private static WeakReference<TeleponActivity> aktif = new WeakReference<>(null);

    private final Handler h = new Handler(Looper.getMainLooper());
    private JSONObject th;
    private LinearLayout isi;
    private TextToSpeech tts;
    private boolean suara, diangkat;
    private String antre;
    private JSONArray soal = new JSONArray();
    private int i, benar;
    private int tx, mu, ac, ac2, onac;

    static void tutup() {
        TeleponActivity a = aktif.get();
        if (a != null) a.finish();
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        aktif = new WeakReference<>(this);
        if (Build.VERSION.SDK_INT < 27) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        th = new Simpan(this).objek("th");
        int bg = Notif.warna(th, "bg", "#e8eee8");
        tx = Notif.warna(th, "tx", "#24302d");
        mu = Notif.warna(th, "mu", "#56655f");
        ac = Notif.warna(th, "ac", "#2d4a77");
        ac2 = Notif.warna(th, "ac2", "#dbe4ec");
        onac = Notif.warna(th, "onac", "#ffffff");
        getWindow().setStatusBarColor(bg);
        getWindow().getDecorView().setSystemUiVisibility(Color.luminance(bg) > .4 ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        FrameLayout akar = new FrameLayout(this);
        akar.setBackgroundColor(bg);
        akar.addView(new Pemandangan(this, bg, ac, Notif.warna(th, "no", "#ad3b2b")), new FrameLayout.LayoutParams(-1, -1));
        isi = new LinearLayout(this);
        isi.setOrientation(LinearLayout.VERTICAL);
        isi.setGravity(Gravity.CENTER_HORIZONTAL);
        isi.setPadding(dp(16), dp(24), dp(16), dp(28));
        akar.addView(isi, new FrameLayout.LayoutParams(-1, -1));
        setContentView(akar);
        tts = new TextToSpeech(this, st -> {
            suara = st == TextToSpeech.SUCCESS && tts.setLanguage(Locale.JAPAN) >= TextToSpeech.LANG_AVAILABLE
                    && getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_MUSIC) > 0;
            tts.setSpeechRate(.8f);
            if (suara && antre != null) ucap(antre);
        });
        if ("angkat".equals(getIntent().getAction())) angkat();
        else dering();
    }

    @Override
    protected void onNewIntent(Intent n) {
        super.onNewIntent(n);
        setIntent(n);
        if ("angkat".equals(n.getAction()) && !diangkat) angkat();
    }

    @Override
    protected void onDestroy() {
        h.removeCallbacksAndMessages(null);
        if (tts != null) tts.shutdown();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (diangkat) finish();
        else Telepon.nanti(this, coba());
    }

    private void ucap(String t) {
        antre = t; // kalau mesin suara belum siap, diucapkan begitu siap
        if (suara) tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, "s");
    }

    private boolean coba() { return getIntent().getBooleanExtra("coba", false); }

    private void dering() {
        isi.removeAllViews();
        teks("Panggilan masuk", 15, mu, false);
        teks("Sensei", 34, tx, true);
        ImageView a = avatar(132);
        ((LinearLayout.LayoutParams) a.getLayoutParams()).topMargin = dp(28);
        ObjectAnimator an = ObjectAnimator.ofPropertyValuesHolder(a, PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.07f), PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.07f));
        an.setDuration(620);
        an.setRepeatCount(ObjectAnimator.INFINITE);
        an.setRepeatMode(ObjectAnimator.REVERSE);
        an.start();
        TextView k = teks("べんきょうの じかんです", 20, tx, true);
        ((LinearLayout.LayoutParams) k.getLayoutParams()).topMargin = dp(26);
        teks("Waktunya belajar. Cuma 3 soal.", 15, mu, false);
        pegas();
        LinearLayout r = baris();
        tombol(r, "Nanti", false, v -> Telepon.nanti(this, coba()));
        tombol(r, "Angkat", true, v -> angkat());
        h.postDelayed(this::finish, Telepon.DERING);
    }

    private void angkat() {
        diangkat = true;
        h.removeCallbacksAndMessages(null);
        Telepon.angkat(this, coba());
        Simpan s = new Simpan(this);
        List<String> pakai = s.pakai();
        soal = new JSONArray();
        JSONArray a = Rencana.sesi(s.daftar("pool"), new JSONArray(java.util.Arrays.asList(1, 0, 0, 0, 0)), pakai, new Random());
        for (int k = 0; k < a.length(); k++) if ("q".equals(a.optJSONObject(k).optString("k"))) soal.put(a.optJSONObject(k));
        s.tulis("pakai", new JSONArray(pakai));
        int j = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String[] sapa = j < 4 || j >= 18 ? new String[] {"こんばんは！", "Selamat malam!"} : j < 11 ? new String[] {"おはようございます！", "Selamat pagi!"} : new String[] {"こんにちは！", "Selamat siang!"};
        isi.removeAllViews();
        kepala("Tersambung");
        TextView k = teks(sapa[0], 30, tx, true);
        ((LinearLayout.LayoutParams) k.getLayoutParams()).topMargin = dp(40);
        teks(sapa[1] + " Dengarkan, lalu pilih artinya.", 16, mu, false);
        ucap(sapa[0] + "べんきょうの じかんです。");
        h.postDelayed(this::tanya, 4500);
    }

    private void tanya() {
        if (i >= soal.length()) {
            selesai();
            return;
        }
        JSONObject x = soal.optJSONObject(i);
        String w = x.optString("w");
        isi.removeAllViews();
        kepala("Soal " + (i + 1) + " dari " + soal.length());
        LinearLayout kartu = kartu();
        if (suara) {
            teks(kartu, "Sensei mengucapkan satu kata", 15, mu, false);
            LinearLayout r = baris(kartu);
            tombol(r, "Dengar lagi", false, v -> ucap(w));
            tombol(r, "Lihat tulisan", false, v -> {
                ((ViewGroup) v.getParent()).setVisibility(View.GONE);
                teks(kartu, w, 38, tx, true);
            });
        } else teks(kartu, w, 38, tx, true);
        teks(kartu, "Apa artinya?", 17, tx, true);
        JSONArray o = x.optJSONArray("o");
        for (int k = 0; k < o.length(); k++) {
            String p = o.optString(k);
            tombol(kartu, p, false, v -> jawab(x, p));
        }
        ucap(w);
    }

    private void jawab(JSONObject x, String p) {
        boolean ok = p.equals(x.optString("a"));
        if (ok) benar++;
        try {
            Notif.hasil(this, x, ok, ok ? 1 : 0);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        isi.removeAllViews();
        kepala("Soal " + (i + 1) + " dari " + soal.length());
        LinearLayout k = kartu();
        teks(k, x.optString("w"), 38, tx, true);
        teks(k, x.optString("r"), 16, mu, false);
        teks(k, ok ? "Benar! +1 XP" : "Jawabannya: " + x.optString("a"), 20, Notif.warna(th, ok ? "ok" : "no", ok ? "#2a7148" : "#ad3b2b"), true);
        i++;
        tombol(k, i < soal.length() ? "Lanjut" : "Selesai", true, v -> tanya());
        ucap(ok ? "せいかい！" : x.optString("w"));
    }

    private void selesai() {
        int sisa = Notif.sisa(this);
        isi.removeAllViews();
        kepala("Panggilan selesai");
        LinearLayout k = kartu();
        teks(k, "またね！", 32, tx, true);
        teks(k, benar + " dari " + soal.length() + " benar. " + (sisa > 0 ? "Tinggal " + sisa + " XP lagi untuk target hari ini." : "Target hari ini tercapai."), 16, mu, false);
        LinearLayout r = baris(k);
        tombol(r, "Tutup", sisa == 0, v -> finish());
        tombol(r, "Buka aplikasi", sisa > 0, v -> {
            KeyguardManager g = getSystemService(KeyguardManager.class);
            g.requestDismissKeyguard(this, null);
            startActivity(new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
        });
        ucap("またね！");
    }

    private int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private ImageView avatar(int d) {
        ImageView a = new ImageView(this);
        a.setImageResource(R.drawable.sensei);
        isi.addView(a, new LinearLayout.LayoutParams(dp(d), dp(d)));
        return a;
    }

    private void kepala(String ket) {
        avatar(64);
        teks("Sensei", 20, tx, true);
        teks(ket, 14, mu, false);
    }

    private void pegas() { isi.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1)); }

    private LinearLayout kartu() {
        LinearLayout k = new LinearLayout(this);
        k.setOrientation(LinearLayout.VERTICAL);
        k.setGravity(Gravity.CENTER_HORIZONTAL);
        k.setPadding(dp(16), dp(18), dp(16), dp(16));
        GradientDrawable g = new GradientDrawable();
        g.setColor(Notif.warna(th, "card", "#f8faf6"));
        g.setCornerRadius(dp(20));
        g.setStroke(dp(1), ac2);
        k.setBackground(g);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(20);
        isi.addView(k, p);
        return k;
    }

    private TextView teks(String t, int sp, int warna, boolean tebal) { return teks(isi, t, sp, warna, tebal); }

    private TextView teks(LinearLayout di, String t, int sp, int warna, boolean tebal) {
        TextView v = new TextView(this);
        v.setText(t);
        v.setTextSize(sp);
        v.setTextColor(warna);
        v.setGravity(Gravity.CENTER);
        if (tebal) v.setTypeface(Typeface.DEFAULT_BOLD);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(6);
        di.addView(v, p);
        return v;
    }

    private LinearLayout baris() { return baris(isi); }

    private LinearLayout baris(LinearLayout di) {
        LinearLayout r = new LinearLayout(this);
        di.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    private void tombol(LinearLayout di, String t, boolean utama, View.OnClickListener f) {
        Button b = new Button(this, null, 0);
        b.setText(t);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setClickable(true);
        b.setFocusable(true);
        b.setTextColor(utama ? onac : tx);
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        GradientDrawable g = new GradientDrawable();
        g.setColor(utama ? ac : ac2);
        g.setCornerRadius(dp(13));
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33888888), g, null));
        b.setMinHeight(dp(54));
        b.setOnClickListener(f);
        boolean datar = di.getOrientation() == LinearLayout.HORIZONTAL;
        LinearLayout.LayoutParams p = datar ? new LinearLayout.LayoutParams(0, -2, 1) : new LinearLayout.LayoutParams(-1, -2);
        p.topMargin = dp(10);
        if (datar && di.getChildCount() > 0) p.leftMargin = dp(10);
        di.addView(b, p);
    }

    /** Gunung, bukit, dan torii seperti gambar contoh, memakai warna tema. */
    private static final class Pemandangan extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final int bg, ac, merah;

        Pemandangan(Context c, int bg, int ac, int merah) {
            super(c);
            this.bg = bg;
            this.ac = ac;
            this.merah = merah;
        }

        private int campur(float t) {
            return Color.rgb(Math.round(Color.red(bg) + (Color.red(ac) - Color.red(bg)) * t), Math.round(Color.green(bg) + (Color.green(ac) - Color.green(bg)) * t),
                    Math.round(Color.blue(bg) + (Color.blue(ac) - Color.blue(bg)) * t));
        }

        private void isi(Canvas c, int warna, float... q) {
            float w = getWidth() / 390f, h = getHeight();
            path.reset();
            path.moveTo(q[0] * w, h - q[1] * w);
            for (int i = 2; i < q.length; i += 4) path.quadTo(q[i] * w, h - q[i + 1] * w, q[i + 2] * w, h - q[i + 3] * w);
            path.lineTo(getWidth(), h);
            path.lineTo(0, h);
            path.close();
            p.setStyle(Paint.Style.FILL);
            p.setColor(warna);
            c.drawPath(path, p);
        }

        private void garis(Canvas c, float tebal, float x1, float y1, float x2, float y2) {
            float w = getWidth() / 390f, h = getHeight();
            p.setStrokeWidth(tebal * w);
            c.drawLine(x1 * w, h - y1 * w, x2 * w, h - y2 * w, p);
        }

        @Override
        protected void onDraw(Canvas c) {
            isi(c, campur(.13f), 0, 190, 60, 250, 112, 316, 132, 334, 152, 316, 230, 220, 390, 150);
            isi(c, campur(.24f), 0, 168, 100, 208, 200, 176, 300, 150, 390, 186);
            p.setColor(merah);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setAlpha(150);
            garis(c, 9, 262, 214, 348, 214);
            garis(c, 6, 272, 194, 338, 194);
            garis(c, 8, 284, 210, 284, 110);
            garis(c, 8, 326, 210, 326, 110);
            p.setAlpha(255);
            isi(c, campur(.36f), 0, 104, 130, 134, 390, 100);
        }
    }
}
