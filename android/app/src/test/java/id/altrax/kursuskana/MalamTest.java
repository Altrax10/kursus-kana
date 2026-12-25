package id.altrax.kursuskana;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.graphics.*;
import android.media.AudioManager;
import android.os.Looper;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.time.Duration;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** Panggilan dari Sensei dan streak sekarat. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class MalamTest {
    private final Context c = RuntimeEnvironment.getApplication();
    private final Simpan s = new Simpan(c);

    @Before public void siap() throws Exception {
        s.tulis("st", new JSONObject().put("day", Rencana.hari(System.currentTimeMillis())).put("xp", 20).put("goal", 30).put("s", 12).put("fz", 1));
        s.tulis("pool", new JSONArray("[{\"id\":\"q1\",\"k\":\"q\",\"w\":\"がっこう\",\"r\":\"gakkō\",\"a\":\"sekolah\",\"o\":[\"stasiun\",\"sekolah\",\"bank\"]},{\"id\":\"q2\",\"k\":\"q\",\"w\":\"えき\",\"r\":\"eki\",\"a\":\"stasiun\",\"o\":[\"stasiun\",\"sekolah\",\"bank\"]}]"));
    }

    private Notification notif(int id) {
        shadowOf(Looper.getMainLooper()).idle();
        return shadowOf(c.getSystemService(NotificationManager.class)).getNotification(id);
    }

    private void gambar(View v, String nama) throws Exception {
        String dir = System.getenv("KK_GAMBAR");
        if (dir == null) return;
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        try (OutputStream o = new FileOutputStream(new File(dir, nama + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    private static TextView cari(View v, String t) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView && ((TextView) v).getText().toString().equals(t)) return (TextView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            TextView x = cari(((ViewGroup) v).getChildAt(i), t);
            if (x != null) return x;
        }
        return null;
    }

    private static void tekan(View akar, String t) {
        View x = cari(akar, t);
        assertNotNull("tombol " + t, x);
        x.performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void panggilan() throws Exception {
        Telepon.masuk(c, false);
        Notification n = notif(Telepon.ID);
        assertNotNull(n.fullScreenIntent);
        assertNull("menunggu habis waktu tidak menelepon ulang", n.deleteIntent);
        assertTrue((n.flags & Notification.FLAG_INSISTENT) != 0);
        assertEquals(2, n.actions.length);

        TeleponActivity a = Robolectric.buildActivity(TeleponActivity.class).setup().get();
        View akar = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        shadowOf(Looper.getMainLooper()).idle();
        gambar(akar, "telp1");
        tekan(akar, "Angkat");
        assertNull("dering berhenti", notif(Telepon.ID));
        assertTrue(Telepon.sudahDiangkat(c));
        gambar(akar, "telp2");
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(5));
        gambar(akar, "telp3");
        boolean satu = cari(akar, "がっこう") != null || cari(akar, "えき") == null;
        tekan(akar, satu ? "sekolah" : "stasiun");
        assertNotNull(cari(akar, "Benar! +1 XP"));
        gambar(akar, "telp4");
        tekan(akar, "Lanjut");
        tekan(akar, "bank");
        tekan(akar, "Selesai");
        assertNotNull(cari(akar, "1 dari 2 benar. Tinggal 9 XP lagi untuk target hari ini."));
        gambar(akar, "telp5");
        assertEquals(2, s.daftar("hasil").length());
        tekan(akar, "Tutup");
        assertTrue(a.isFinishing());

        Telepon.masuk(c, false);
        assertNull("sekali semalam", notif(Telepon.ID));
        Sekarat.mulai(c, false);
        assertNull("sudah diangkat, tidak perlu streak sekarat", notif(Sekarat.ID));
    }

    @Test public void percobaanTidakDihitung() throws Exception {
        for (String t : new String[] {"Angkat", "Nanti"}) {
            TeleponActivity a = Robolectric.buildActivity(TeleponActivity.class, new Intent().putExtra("coba", true)).setup().get();
            tekan(((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0), t);
        }
        assertFalse(Telepon.sudahDiangkat(c));
        assertNull(shadowOf(c.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
        Telepon.masuk(c, false);
        assertNotNull("malamnya tetap menelepon", notif(Telepon.ID));
    }

    @Test public void nantiDanTidakDiangkat() throws Exception {
        TeleponActivity a = Robolectric.buildActivity(TeleponActivity.class).setup().get();
        View akar = ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        tekan(akar, "Nanti");
        assertTrue(a.isFinishing());
        assertEquals(30 * 60_000, shadowOf(c.getSystemService(AlarmManager.class)).peekNextScheduledAlarm().getTriggerAtMs() - System.currentTimeMillis(), 5000);
        TeleponActivity b = Robolectric.buildActivity(TeleponActivity.class).setup().get();
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(46));
        assertTrue("menutup sendiri", b.isFinishing());
        assertFalse(Telepon.sudahDiangkat(c));
    }

    @Test public void sedangMeneleponAtauTargetTercapai() throws Exception {
        c.getSystemService(AudioManager.class).setMode(AudioManager.MODE_IN_CALL);
        Telepon.masuk(c, false);
        assertNull(notif(Telepon.ID));
        assertNotNull("diganti notifikasi biasa", notif(7));
        c.getSystemService(AudioManager.class).setMode(AudioManager.MODE_NORMAL);
        s.tulis("st", s.objek("st").put("hot", true));
        s.tulis("set", new JSONObject().put("h", 0));
        Telepon.masuk(c, false);
        Sekarat.mulai(c, false);
        assertNull(notif(Telepon.ID));
        assertNull(notif(Sekarat.ID));
        s.hapus("set");
        Telepon.masuk(c, false);
        Sekarat.mulai(c, false);
        assertNotNull("bawaan: Sensei tetap menelepon", notif(Telepon.ID));
        assertNull("streak sudah aman", notif(Sekarat.ID));
    }

    @Test public void streakSekarat() throws Exception {
        Sekarat.mulai(c, false);
        Notification n = notif(Sekarat.ID);
        View v = n.bigContentView.apply(c, new FrameLayout(c));
        float d = c.getResources().getDisplayMetrics().density;
        v.measure(View.MeasureSpec.makeMeasureSpec((int) (345 * d), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        gambar(v, "sekarat");
        assertTrue(v.getHeight() / d <= 180);
        assertNotNull(cari(v, "Tinggal 10 XP lagi. Kalau lewat, 1 dari 1 pembeku streak terpakai."));
        ((View) cari(v, "Jawab 3 soal").getParent()).performClick();
        assertNotNull(notif(7));
        assertNull(notif(Sekarat.ID));
        Sekarat.kecilkan(c);
        assertNull("tidak muncul lagi setelah ditutup", notif(Sekarat.ID));
    }
}
