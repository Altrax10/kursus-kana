package id.altrax.kursuskana;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Menerima alarm pengingat dan ketukan tombol di notifikasi. */
public final class Penerima extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = String.valueOf(i.getAction());
        Jadwal.tiba(c, a);
        if (a.equals("uji")) Notif.mulai(c, true);
        else if (a.equals("ingat")) {
            Jadwal.pasang(c);
            Notif.mulai(c, false);
        } else if (a.startsWith("telepon")) {
            if (a.equals("telepon")) Jadwal.pasang(c);
            if (a.equals("telepon-nanti") || a.equals("telepon-tutup")) Telepon.nanti(c, a.equals("telepon-tutup"));
            else Telepon.masuk(c, a.equals("telepon-coba"));
        } else if (a.equals("sekarat")) {
            Jadwal.pasang(c);
            Sekarat.mulai(c, false);
        } else if (a.equals("api")) Sekarat.kecilkan(c);
        else if (a.equals("selamat")) {
            Sekarat.padam(c);
            Notif.mulai(c, true);
        } else if (a.equals("tunda")) Notif.ulang(c);
        else if (a.equals("jawab")) Notif.jawab(c, i.getStringExtra("tok"), i.getStringExtra("apa"));
    }
}
