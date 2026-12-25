package id.altrax.kursuskana;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.media.AudioAttributes;
import android.media.AudioManager;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Panggilan dari Sensei: berdering seperti telepon masuk, sekali semalam, juga setelah target XP tercapai kecuali set.h = 0. */
final class Telepon {
    static final int ID = 8;
    static final long DERING = 45_000;
    private static final String KANAL = "sensei";

    private Telepon() {}

    private static NotificationManager nm(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        NotificationChannel k = new NotificationChannel(KANAL, "Panggilan dari Sensei", NotificationManager.IMPORTANCE_HIGH);
        k.setDescription("Berdering malam hari untuk 3 soal dengar kata");
        k.setSound(Notif.bunyi(c, "dering"), Notif.audio(AudioAttributes.USAGE_NOTIFICATION_RINGTONE));
        k.enableVibration(true);
        k.setVibrationPattern(new long[] {0, 500, 250, 500, 1200});
        k.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        n.createNotificationChannel(k);
        return n;
    }

    private static boolean adaSoal(Context c) {
        JSONArray p = new Simpan(c).daftar("pool");
        for (int i = 0; i < p.length(); i++) if ("q".equals(p.optJSONObject(i).optString("k"))) return true;
        return false;
    }

    static boolean sudahDiangkat(Context c) {
        return Rencana.hari(System.currentTimeMillis()).equals(new Simpan(c).objek("telp").optString("d"));
    }

    static void masuk(Context c, boolean coba) {
        if (!coba && (Notif.diam(c) || sudahDiangkat(c))) return;
        // Sedang menelepon sungguhan, atau belum ada bahan soal: jangan berdering.
        if (c.getSystemService(AudioManager.class).getMode() != AudioManager.MODE_NORMAL || !adaSoal(c)) {
            Notif.mulai(c, coba);
            return;
        }
        int f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        Intent layar = new Intent(c, TeleponActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("coba", coba);
        PendingIntent buka = PendingIntent.getActivity(c, 1, layar, f);
        PendingIntent angkat = PendingIntent.getActivity(c, 2, new Intent(layar).setAction("angkat"), f);
        PendingIntent nanti = PendingIntent.getBroadcast(c, 0, new Intent(c, Penerima.class).setAction(coba ? "telepon-tutup" : "telepon-nanti"), f);
        Notification n = new Notification.Builder(c, KANAL)
                .setSmallIcon(R.drawable.ic_notif).setColor(Notif.warna(new Simpan(c).objek("th"), "ac", "#2d4a77"))
                .setLargeIcon(Icon.createWithResource(c, R.drawable.sensei))
                .setContentTitle("Sensei menelepon").setContentText("Angkat, cuma 3 soal dengar kata.")
                .setCategory(Notification.CATEGORY_CALL).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(buka).setFullScreenIntent(buka, true)
                .addAction(new Notification.Action.Builder(null, "Nanti", nanti).build())
                .addAction(new Notification.Action.Builder(null, "Angkat", angkat).build())
                .setOngoing(true).setTimeoutAfter(DERING).build();
        n.flags |= Notification.FLAG_INSISTENT; // berdering terus sampai dijawab atau waktunya habis
        nm(c).notify(ID, n);
    }

    static void diam(Context c) { nm(c).cancel(ID); }

    /** Panggilan percobaan tidak ditunda dan tidak dihitung sebagai panggilan malam itu. */
    static void nanti(Context c, boolean coba) {
        diam(c);
        TeleponActivity.tutup();
        if (!coba) Jadwal.tunda(c, "telepon-lagi", 30 * 60_000L);
    }

    static void angkat(Context c, boolean coba) {
        diam(c);
        if (coba) return;
        try {
            new Simpan(c).tulis("telp", new JSONObject().put("d", Rencana.hari(System.currentTimeMillis())));
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }
}
