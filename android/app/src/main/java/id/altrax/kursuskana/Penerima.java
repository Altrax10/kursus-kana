package id.altrax.kursuskana;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menerima alarm pengingat dan ketukan tombol di notifikasi. */
public final class Penerima extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction());
        if (a.equals("ingat")) {
            Jadwal.pasang(c);
            Notif.mulai(c, false);
        } else if (a.equals("tunda")) Notif.ulang(c);
        else if (a.equals("jawab")) Notif.jawab(c, i.getStringExtra("tok"), i.getStringExtra("apa"));
    }
}
