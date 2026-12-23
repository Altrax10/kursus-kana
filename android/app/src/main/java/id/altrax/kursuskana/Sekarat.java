package id.altrax.kursuskana;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;
import android.view.View;
import android.widget.RemoteViews;
import org.json.JSONObject;

/** Pengingat terakhir hari itu: api streak mengecil dengan hitung mundur ke tengah malam. Muncul kalau Sensei tidak diangkat. */
final class Sekarat {
    static final int ID = 9;
    private static final String KANAL = "sekarat";

    private Sekarat() {}

    private static NotificationManager nm(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        NotificationChannel k = new NotificationChannel(KANAL, "Streak sekarat", NotificationManager.IMPORTANCE_HIGH);
        k.setDescription("Hitung mundur terakhir sebelum streak putus");
        k.setSound(Notif.bunyi(c, "stasiun"), Notif.audio(android.media.AudioAttributes.USAGE_NOTIFICATION));
        k.enableVibration(true);
        k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        n.createNotificationChannel(k);
        return n;
    }

    static void mulai(Context c, boolean coba) {
        if (!coba && (Notif.sisa(c) == 0 || Telepon.sudahDiangkat(c))) return;
        nm(c).cancel(ID);
        tampil(c);
    }

    static void padam(Context c) { nm(c).cancel(ID); }

    /** Tiap 30 menit apinya mengecil tanpa bunyi. Kalau sudah digeser pengguna, tidak dimunculkan lagi. */
    static void kecilkan(Context c) {
        for (StatusBarNotification s : nm(c).getActiveNotifications()) if (s.getId() == ID) tampil(c);
    }

    private static void tampil(Context c) {
        Simpan s = new Simpan(c);
        JSONObject th = s.objek("th"), st = s.objek("st");
        long now = System.currentTimeMillis(), sisaMs = Rencana.tengahMalam(now) - now;
        int streak = st.optInt("s"), beku = st.optInt("fz"), xp = Notif.sisa(c);
        int tx = Notif.warna(th, "tx", "#24302d"), mu = Notif.warna(th, "mu", "#56655f"), ac = Notif.warna(th, "ac", "#2d4a77"), no = Notif.warna(th, "no", "#ad3b2b");
        String judul = streak > 0 ? "Api streak " + streak + " hari hampir padam" : "Nyalakan streak sebelum tengah malam";
        String ket = xp == 0 ? "Target hari ini sudah tercapai. Ini cuma contoh." : "Tinggal " + xp + " XP lagi."
                + (streak == 0 ? "" : beku > 0 ? " Kalau lewat, 1 dari " + beku + " pembeku streak terpakai." : " Kalau lewat, mulai lagi dari nol.");
        int f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent buka = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class), f);
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.notif_api);
        v.setInt(R.id.latar, "setColorFilter", Notif.warna(th, "card", "#f8faf6"));
        int api = sisaMs > 80 * 60_000L ? R.drawable.api_1 : sisaMs > 40 * 60_000L ? R.drawable.api_2 : R.drawable.api_3;
        v.setImageViewResource(R.id.api, api);
        Notif.teks(v, R.id.jp, judul, tx);
        Notif.teks(v, R.id.sub, ket, mu);
        v.setTextColor(R.id.jam, no);
        v.setChronometerCountDown(R.id.jam, true);
        v.setChronometer(R.id.jam, SystemClock.elapsedRealtime() + sisaMs, null, true);
        v.setInt(R.id.g0, "setColorFilter", Notif.warna(th, "ac2", "#dbe4ec"));
        Notif.teks(v, R.id.t0, "Buka aplikasi", tx);
        v.setOnClickPendingIntent(R.id.b0, buka);
        v.setInt(R.id.g1, "setColorFilter", ac);
        Notif.teks(v, R.id.t1, "Jawab 3 soal", Notif.warna(th, "onac", "#ffffff"));
        v.setOnClickPendingIntent(R.id.b1, PendingIntent.getBroadcast(c, 0, new Intent(c, Penerima.class).setAction("selamat"), f));
        v.setViewVisibility(R.id.b1, View.VISIBLE);
        RemoteViews kecil = new RemoteViews(c.getPackageName(), R.layout.notif_kecil);
        kecil.setTextViewText(R.id.k1, judul);
        kecil.setTextViewText(R.id.k2, ket);
        nm(c).notify(ID, new Notification.Builder(c, KANAL)
                .setSmallIcon(R.drawable.ic_notif).setColor(no).setLargeIcon(android.graphics.drawable.Icon.createWithResource(c, api))
                .setContentTitle(judul).setContentText(ket)
                .setStyle(new Notification.DecoratedCustomViewStyle()).setCustomContentView(kecil).setCustomBigContentView(v)
                .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(buka).setAutoCancel(true).setOnlyAlertOnce(true).setTimeoutAfter(sisaMs).build());
        if (sisaMs > 31 * 60_000L) Jadwal.tunda(c, "api", 30 * 60_000L);
    }
}
