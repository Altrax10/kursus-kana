package id.altrax.kursuskana;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import org.json.JSONObject;

/** Memasang satu alarm untuk tiap jenis pengingat (biasa, panggilan, streak sekarat); dipasang ulang setelah HP menyala, jam berubah, atau aplikasi diperbarui. */
public final class Jadwal extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) { pasang(c); }

    static void pasang(Context c) {
        JSONObject set = new Simpan(c).objek("set");
        long now = System.currentTimeMillis();
        alarm(c, "ingat", Rencana.berikutnya(set, now));
        alarm(c, "telepon", Rencana.berikutnya(set, "c", now));
        alarm(c, "sekarat", Rencana.berikutnya(set, "l", now));
    }

    static void tunda(Context c, String aksi, long ms) { alarm(c, aksi, System.currentTimeMillis() + ms); }

    private static void alarm(Context c, String aksi, long t) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        PendingIntent pi = PendingIntent.getBroadcast(c, 0, new Intent(c, Penerima.class).setAction(aksi),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
        if (t == 0) return;
        if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi);
    }
}
