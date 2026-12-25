package id.altrax.kursuskana;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.net.Uri;
import android.util.TypedValue;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Notifikasi yang bisa dijawab tanpa membuka aplikasi. Satu sesi = beberapa butir; tiap ketukan memperbarui notifikasi yang sama.
 * Butir: {id, k: q kuis | c kartu | s kalimat | n kata baru | a ajakan, w: teks Jepang, r: romaji, a: jawaban, o: pilihan, t: pertanyaan, x: catatan}
 */
final class Notif {
    private static final int ID = 7;
    private static final String KANAL = "tama";
    private static final int[] B = {R.id.b0, R.id.b1, R.id.b2}, G = {R.id.g0, R.id.g1, R.id.g2}, T = {R.id.t0, R.id.t1, R.id.t2};

    private Notif() {}

    /** Bunyi kanal tidak bisa diganti setelah dibuat, jadi bunyi baru = id kanal baru. */
    static AudioAttributes audio(int usage) {
        return new AudioAttributes.Builder().setUsage(usage).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    }

    static Uri bunyi(Context c, String nama) { return Uri.parse("android.resource://" + c.getPackageName() + "/raw/" + nama); }

    private static NotificationManager nm(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.deleteNotificationChannel("belajar");
        NotificationChannel k = new NotificationChannel(KANAL, "Pengingat belajar", NotificationManager.IMPORTANCE_HIGH);
        k.setDescription("Kuis, kartu hafalan, dan kalimat pada jam yang kamu atur");
        k.setSound(bunyi(c, "stasiun"), audio(AudioAttributes.USAGE_NOTIFICATION));
        k.enableVibration(true);
        k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        n.createNotificationChannel(k);
        return n;
    }

    static boolean boleh(Context c) {
        NotificationManager n = nm(c);
        return n.areNotificationsEnabled() && n.getNotificationChannel(KANAL).getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static int sisa(Context c) {
        Simpan s = new Simpan(c);
        return Rencana.sisaXp(s.objek("st"), s.daftar("hasil"), Rencana.hari(System.currentTimeMillis()));
    }

    /** Target hari ini tercapai dan pengguna memilih pengingat ikut berhenti (set.h = 0). Bawaannya tetap mengingatkan. */
    static boolean diam(Context c) { return sisa(c) == 0 && new Simpan(c).objek("set").optInt("h", 1) == 0; }

    /** Sesi baru. */
    static void mulai(Context c, boolean coba) {
        if (!coba && diam(c)) return;
        try {
            Simpan s = new Simpan(c);
            List<String> pakai = s.pakai();
            JSONArray it = Rencana.sesi(s.daftar("pool"), s.objek("set").optJSONArray("k"), pakai, new Random());
            s.tulis("pakai", new JSONArray(pakai));
            // Tama merajuk kalau sesi sebelumnya sama sekali tidak disentuh
            JSONObject lama = s.objek("ses");
            boolean dicuekin = lama.has("it") && lama.optInt("i") == 0 && lama.optString("pick").isEmpty() && !lama.has("tunda");
            int cuek = dicuekin && !coba ? s.objek("tama").optInt("cuek") + 1 : coba ? s.objek("tama").optInt("cuek") : 0;
            s.tulis("tama", new JSONObject().put("cuek", cuek));
            JSONObject ses = new JSONObject().put("cuek", cuek).put("pesan", Rencana.pesan(cuek, sisa(c) == 0 ? 0 : s.objek("st").optInt("s"), new Random())).put("id", System.currentTimeMillis()).put("it", it).put("i", 0).put("pick", "").put("ok", 0).put("n", 0);
            s.tulis("ses", ses);
            nm(c).cancel(ID);
            tampil(c, ses);
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    static void ulang(Context c) {
        JSONObject ses = new Simpan(c).objek("ses");
        if (!ses.has("it") || diam(c)) return;
        nm(c).cancel(ID);
        tampil(c, ses);
    }

    /** Dipanggil saat sebuah tombol diketuk. tok mengunci ketukan ke keadaan yang sedang tampil, jadi ketukan ganda diabaikan. */
    static synchronized void jawab(Context c, String tok, String apa) {
        Simpan s = new Simpan(c);
        JSONObject ses = s.objek("ses");
        if (!ses.has("it") || !token(ses).equals(tok)) return;
        try {
            if (apa.equals("!tunda")) {
                nm(c).cancel(ID);
                s.tulis("ses", ses.put("tunda", 1));
                Jadwal.tunda(c, "tunda", 3600_000L);
                return;
            }
            JSONObject x = ses.getJSONArray("it").getJSONObject(ses.getInt("i"));
            String k = x.getString("k");
            boolean kuis = k.equals("q") || k.equals("s");
            if (kuis && ses.getString("pick").isEmpty()) {
                boolean ok = apa.equals(x.getString("a"));
                ses.put("pick", apa).put("n", ses.getInt("n") + 1);
                if (ok) ses.put("ok", ses.getInt("ok") + 1);
                hasil(c, x, ok, ok ? 1 : 0);
            } else if (apa.equals("!lihat")) {
                ses.put("pick", apa);
            } else {
                if (k.equals("c")) {
                    boolean ok = apa.equals("!ingat");
                    ses.put("n", ses.getInt("n") + 1);
                    if (ok) ses.put("ok", ses.getInt("ok") + 1);
                    hasil(c, x, ok, ok ? 1 : 0);
                } else if (apa.equals("!simpan")) hasil(c, x, true, 0);
                ses.put("i", ses.getInt("i") + 1).put("pick", "");
            }
            s.tulis("ses", ses);
            tampil(c, ses);
        } catch (JSONException e) {
            nm(c).cancel(ID);
        }
    }

    static void hasil(Context c, JSONObject x, boolean ok, int xp) throws JSONException {
        Simpan.catat(c, new JSONObject().put("k", x.getString("k")).put("w", x.optString("w")).put("r", x.optString("r")).put("a", x.optString("a"))
                .put("ok", ok ? 1 : 0).put("xp", xp).put("d", Rencana.hari(System.currentTimeMillis())));
        if (sisa(c) == 0) Sekarat.padam(c);
        MainActivity.kabari();
    }

    private static String token(JSONObject ses) {
        return ses.optLong("id") + "." + ses.optInt("i") + (ses.optString("pick").isEmpty() ? "a" : "b");
    }

    static int warna(JSONObject th, String k, String def) {
        try {
            return Color.parseColor(th.optString(k, def));
        } catch (IllegalArgumentException e) {
            return Color.parseColor(def);
        }
    }

    private static void tampil(Context c, JSONObject ses) {
        Simpan s = new Simpan(c);
        JSONObject th = s.objek("th"), st = s.objek("st");
        JSONArray it = ses.optJSONArray("it");
        int i = ses.optInt("i"), n = it.length();
        JSONObject x = i < n ? it.optJSONObject(i) : new JSONObject();
        String k = i < n ? x.optString("k") : "selesai", pick = ses.optString("pick"), w = x.optString("w"), a = x.optString("a");
        boolean sudah = !pick.isEmpty();
        int tx = warna(th, "tx", "#24302d"), mu = warna(th, "mu", "#56655f"), ac = warna(th, "ac", "#2d4a77");
        int sisa = sisa(c), warnaHasil = tx, streak = st.optInt("s");
        String jenis = "Kursus Kana", sub = "", hasil = "", ket = "";
        String[] tb = {}, aksi = {};
        int utama = -1;
        float besar = 34;

        switch (k) {
            case "q":
            case "s":
                jenis = k.equals("q") ? "Kuis kata" : "Kalimat Minna Bab " + x.optInt("b");
                if (k.equals("s")) besar = sudah || w.length() > 18 ? 18 : 23;
                if (!sudah) {
                    sub = x.optString("t");
                    JSONArray o = x.optJSONArray("o");
                    tb = new String[Math.min(3, o.length())];
                    for (int j = 0; j < tb.length; j++) tb[j] = o.optString(j);
                    aksi = tb;
                } else {
                    boolean ok = pick.equals(a);
                    if (k.equals("s")) w = w.replace("＿＿", a);
                    sub = x.optString("r");
                    hasil = ok ? "Benar! +1 XP" : "Jawabannya: " + a;
                    warnaHasil = warna(th, ok ? "ok" : "no", ok ? "#2a7148" : "#ad3b2b");
                    if (k.equals("s")) ket = x.optString("x"); // arti kalimat; di kuis kata artinya sudah ada di pilihan
                    tb = new String[] {i + 1 < n ? "Lanjut" : "Selesai"};
                    aksi = new String[] {"!lanjut"};
                    utama = 0;
                }
                break;
            case "c":
                jenis = "Kartu hafalan";
                if (!sudah) {
                    sub = "Ingat-ingat dulu artinya.";
                    tb = new String[] {"Lihat arti"};
                    aksi = new String[] {"!lihat"};
                    utama = 0;
                } else {
                    hasil = a + " · " + x.optString("r");
                    ket = x.optString("x");
                    tb = new String[] {"Lupa", "Ingat"};
                    aksi = new String[] {"!lupa", "!ingat"};
                    utama = 1;
                }
                break;
            case "n":
                jenis = "Kata baru";
                hasil = a + " · " + x.optString("r");
                ket = x.optString("x");
                tb = new String[] {i + 1 < n ? "Lanjut" : "Selesai", "Masukkan hafalan"};
                aksi = new String[] {"!lanjut", "!simpan"};
                utama = 1;
                break;
            case "a":
                jenis = "Ajakan belajar";
                besar = 21;
                w = sisa > 0 ? "Tinggal " + sisa + " XP lagi hari ini" : "Target hari ini tercapai";
                sub = sisa == 0 ? "Streak kamu aman. Mau lanjut sebentar?" : streak > 0 ? "Streak kamu " + streak + " hari. Jangan sampai putus." : "Belajar sebentar untuk memulai streak.";
                tb = new String[] {"Mulai belajar"};
                aksi = new String[] {"!buka"};
                utama = 0;
                break;
            default:
                besar = 21;
                w = "Selesai!";
                sub = (ses.optInt("n") > 0 ? ses.optInt("ok") + " dari " + ses.optInt("n") + " ingat. " : "")
                        + (sisa > 0 ? "Tinggal " + sisa + " XP lagi untuk target hari ini." : "Target hari ini tercapai.");
                tb = new String[] {"Buka aplikasi"};
                aksi = new String[] {"!buka"};
                utama = 0;
        }

        PendingIntent buka = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.notif_besar);
        v.setInt(R.id.latar, "setColorFilter", warna(th, "card", "#f8faf6"));
        teks(v, R.id.jenis, jenis, mu);
        teks(v, R.id.hitung, i < n && n > 1 ? (i + 1) + " dari " + n : "", mu);
        String pesan = i == 0 && !sudah ? ses.optString("pesan") : "";
        int muka = new int[] {R.drawable.tama_1, R.drawable.tama_2, R.drawable.tama_3}[Math.min(2, ses.optInt("cuek"))];
        teks(v, R.id.pesan, pesan, tx);
        v.setViewVisibility(R.id.baris, pesan.isEmpty() ? View.GONE : View.VISIBLE);
        v.setImageViewResource(R.id.tama, muka);
        teks(v, R.id.jp, w, tx);
        v.setTextViewTextSize(R.id.jp, TypedValue.COMPLEX_UNIT_SP, besar > 30 && (w.length() > 9 || !hasil.isEmpty()) ? 24 : besar);
        teks(v, R.id.sub, sub, mu);
        teks(v, R.id.hasil, hasil, warnaHasil);
        teks(v, R.id.catatan, ket, tx);
        String tok = token(ses);
        for (int j = 0; j < 3; j++) {
            if (j >= tb.length) {
                v.setViewVisibility(B[j], View.GONE);
                continue;
            }
            v.setInt(G[j], "setColorFilter", j == utama ? ac : warna(th, "ac2", "#dbe4ec"));
            teks(v, T[j], tb[j], j == utama ? warna(th, "onac", "#ffffff") : tx);
            v.setOnClickPendingIntent(B[j], aksi[j].equals("!buka") ? buka : ketuk(c, tok, aksi[j]));
        }
        String j1 = k.equals("a") || i >= n ? w : jenis + ": " + w, j2 = hasil.isEmpty() || k.equals("n") ? (k.equals("n") ? a : sub) : hasil;
        if (!pesan.isEmpty()) {
            j2 = j1;
            j1 = "Tama: " + pesan;
        }
        RemoteViews kecil = new RemoteViews(c.getPackageName(), R.layout.notif_kecil);
        kecil.setTextViewText(R.id.k1, j1);
        kecil.setTextViewText(R.id.k2, j2);

        Notification.Builder b = new Notification.Builder(c, KANAL)
                .setSmallIcon(R.drawable.ic_notif).setColor(ac)
                .setContentTitle(j1).setContentText(j2)
                .setStyle(new Notification.DecoratedCustomViewStyle())
                .setCustomContentView(kecil).setCustomBigContentView(v)
                .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(buka).setAutoCancel(true).setOnlyAlertOnce(true);
        if (!pesan.isEmpty()) b.setLargeIcon(Icon.createWithResource(c, muka));
        if (i == 0 && !sudah) b.addAction(new Notification.Action.Builder(null, "Ingatkan 1 jam lagi", ketuk(c, tok, "!tunda")).build());
        if (i >= n) b.setTimeoutAfter(60_000);
        nm(c).notify(ID, b.build());
    }

    static void teks(RemoteViews v, int id, String t, int warna) {
        v.setTextViewText(id, t);
        v.setTextColor(id, warna);
        v.setViewVisibility(id, t.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private static PendingIntent ketuk(Context c, String tok, String apa) {
        Intent i = new Intent(c, Penerima.class).setAction("jawab").setData(Uri.fromParts("kk", tok, apa)).putExtra("tok", tok).putExtra("apa", apa);
        return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }
}
