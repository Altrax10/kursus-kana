package id.altrax.kursuskana;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.SystemClock;
import org.json.JSONException;
import org.json.JSONObject;

/** Memasang satu alarm untuk tiap jenis pengingat (biasa, panggilan, streak sekarat); dipasang ulang setelah HP menyala, jam berubah, atau aplikasi diperbarui. */
public final class Jadwal extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        // Jam atau zona waktu digeser: alarm lama yang "lewat" bukan berarti ditahan HP.
        String a = String.valueOf(i.getAction());
        if (a.equals(Intent.ACTION_TIME_CHANGED) || a.equals(Intent.ACTION_TIMEZONE_CHANGED)) new Simpan(c).hapus("alarm");
        pasang(c);
    }

    static void pasang(Context c) {
        periksa(c);
        JSONObject set = new Simpan(c).objek("set");
        long now = System.currentTimeMillis();
        alarm(c, "ingat", Rencana.berikutnya(set, now));
        alarm(c, "telepon", Rencana.berikutnya(set, "c", now));
        alarm(c, "sekarat", Rencana.berikutnya(set, "l", now));
    }

    static void tunda(Context c, String aksi, long ms) { alarm(c, aksi, System.currentTimeMillis() + ms); }

    /** Alarm yang terlambat lebih dari ini dianggap ditahan HP. */
    static final long TOLERANSI = 2 * 60_000L;

    /** Ingat jam tiap alarm supaya ketahuan kalau HP tidak pernah menyampaikannya. */
    private static synchronized void catat(Context c, String aksi, long t) {
        if (aksi.equals("api") || aksi.equals("telepon-coba")) return;
        Simpan s = new Simpan(c);
        JSONObject a = s.objek("alarm");
        try {
            if (t == 0) a.remove(aksi);
            else a.put(aksi, t);
        } catch (JSONException e) {
            return;
        }
        s.tulis("alarm", a);
    }

    /** Alarm sampai: HP tidak menahan aplikasi. */
    static synchronized void tiba(Context c, String aksi) {
        Simpan s = new Simpan(c);
        JSONObject a = s.objek("alarm");
        if (a.remove(aksi) == null) return;
        s.tulis("alarm", a);
        s.hapus("lolos");
    }

    /** Pindahkan alarm yang jamnya sudah lewat tanpa pernah sampai ke "lolos" = {a: aksi, t: jam}. Alarm saat HP mati tidak dihitung. */
    static synchronized void periksa(Context c) {
        Simpan s = new Simpan(c);
        JSONObject a = s.objek("alarm"), lolos = null;
        long now = System.currentTimeMillis(), nyala = now - SystemClock.elapsedRealtime();
        java.util.List<String> lewat = new java.util.ArrayList<>();
        for (java.util.Iterator<String> i = a.keys(); i.hasNext(); ) {
            String k = i.next();
            if (a.optLong(k) < now - TOLERANSI) lewat.add(k);
        }
        if (lewat.isEmpty()) return;
        try {
            for (String k : lewat) {
                long t = a.optLong(k);
                a.remove(k);
                if (t > nyala && (lolos == null || t > lolos.optLong("t"))) lolos = new JSONObject().put("a", k).put("t", t);
            }
        } catch (JSONException e) {
            return;
        }
        s.tulis("alarm", a);
        if (lolos != null) s.tulis("lolos", lolos);
    }

    private static void alarm(Context c, String aksi, long t) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, Penerima.class).setAction(aksi),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        catat(c, aksi, t);
        if (t == 0) return;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
    }
}
