package id.altrax.kursuskana;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.app.*;
import android.content.Context;
import android.graphics.*;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;
import java.io.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowAlarmManager;

/** Mengetuk tombol notifikasi seperti pengguna. Gambar tiap keadaan disimpan kalau KK_GAMBAR diisi nama folder. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "w393dp-h852dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NotifTest {
    private final Context c = RuntimeEnvironment.getApplication();
    private final Simpan s = new Simpan(c);
    private View v;

    @Before public void siap() throws Exception {
        String h = Rencana.hari(System.currentTimeMillis());
        s.tulis("st", new JSONObject().put("day", h).put("xp", 20).put("goal", 30).put("hot", false).put("s", 12));
    }

    private Notification notif() { return shadowOf(c.getSystemService(NotificationManager.class)).getNotification(7); }

    private void pool(String json, String kinds) throws Exception {
        s.tulis("pool", new JSONArray(json));
        s.tulis("set", new JSONObject("{\"t\":[[\"07:00\",1]],\"d\":[1,1,1,1,1,1,1],\"k\":" + kinds + "}"));
    }

    private void lihat(String nama) throws Exception {
        shadowOf(Looper.getMainLooper()).idle();
        assertNotNull(notif());
        v = notif().bigContentView.apply(c, new FrameLayout(c));
        float d = c.getResources().getDisplayMetrics().density;
        v.measure(View.MeasureSpec.makeMeasureSpec((int) (345 * d), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
        assertTrue(nama + " setinggi " + v.getHeight() / d + "dp", v.getHeight() / d <= (nama.matches("kuis2?|kartu|kalimat|baru|cuek.*") ? 222 : 180));
        String dir = System.getenv("KK_GAMBAR");
        if (dir == null) return;
        Bitmap b = Bitmap.createBitmap(v.getWidth(), v.getHeight(), Bitmap.Config.ARGB_8888);
        v.draw(new Canvas(b));
        try (OutputStream o = new FileOutputStream(new File(dir, nama + ".png"))) { b.compress(Bitmap.CompressFormat.PNG, 100, o); }
    }

    private String isi(int id) { return ((TextView) v.findViewById(id)).getText().toString(); }

    private static TextView cari(View v, String t) {
        if (v.getVisibility() != View.VISIBLE) return null;
        if (v instanceof TextView && ((TextView) v).getText().toString().equals(t)) return (TextView) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) {
            TextView x = cari(((ViewGroup) v).getChildAt(i), t);
            if (x != null) return x;
        }
        return null;
    }

    private void ketuk(String t) {
        TextView x = cari(v, t);
        assertNotNull("tombol " + t, x);
        ((View) x.getParent()).performClick();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void kuisBenarDanSalah() throws Exception {
        pool("[{\"id\":\"q1\",\"k\":\"q\",\"w\":\"がっこう\",\"r\":\"gakkō\",\"a\":\"sekolah\",\"t\":\"Apa artinya?\",\"x\":\"がっこう = sekolah\",\"o\":[\"stasiun\",\"sekolah\",\"bank\"]},"
                + "{\"id\":\"q2\",\"k\":\"q\",\"w\":\"えき\",\"r\":\"eki\",\"a\":\"stasiun\",\"t\":\"Apa artinya?\",\"x\":\"えき = stasiun\",\"o\":[\"stasiun\",\"sebelah situ (sopan)\",\"bank\"]}]", "[1,0,0,0,0]");
        Notif.mulai(c, false);
        lihat("kuis");
        assertEquals("Ingatkan 1 jam lagi", notif().actions[0].title.toString());
        boolean pertama = isi(R.id.jp).equals("がっこう");
        View lama = v;
        ketuk(pertama ? "sekolah" : "stasiun");
        lihat("kuis-benar");
        assertEquals("Benar! +1 XP", isi(R.id.hasil));
        assertNull(notif().actions);
        v = lama;
        ketuk("bank"); // ketukan basi diabaikan
        assertEquals(1, s.daftar("hasil").length());
        lihat("kuis-benar");
        ketuk("Lanjut");
        lihat("kuis2");
        ketuk("bank");
        lihat("kuis-salah");
        assertEquals("Jawabannya: " + (pertama ? "stasiun" : "sekolah"), isi(R.id.hasil));
        ketuk("Selesai");
        lihat("selesai");
        assertEquals("1 dari 2 ingat. Tinggal 9 XP lagi untuk target hari ini.", isi(R.id.sub));
        assertEquals("[1,0]", new JSONArray().put(s.daftar("hasil").getJSONObject(0).getInt("xp")).put(s.daftar("hasil").getJSONObject(1).getInt("xp")).toString());
        Simpan.terima(c, 1);
        assertEquals(1, s.daftar("hasil").length());
    }

    @Test public void kartuKalimatKataBaruAjakan() throws Exception {
        pool("[{\"id\":\"c1\",\"k\":\"c\",\"w\":\"あした\",\"r\":\"ashita\",\"a\":\"besok\",\"x\":\"Cerita pengingat yang cukup panjang supaya dua baris terpakai semuanya di kartu.\"}]", "[0,1,0,0,0]");
        Notif.mulai(c, false);
        lihat("kartu");
        ketuk("Lihat arti");
        lihat("kartu-buka");
        ketuk("Ingat");
        assertEquals(1, s.daftar("hasil").getJSONObject(0).getInt("ok"));
        pool("[{\"id\":\"s1\",\"k\":\"s\",\"b\":5,\"w\":\"がっこう ＿＿ いきます。\",\"r\":\"gakkō e ikimasu\",\"a\":\"へ\",\"t\":\"Pergi ke sekolah.\",\"x\":\"Pergi ke sekolah.\",\"o\":[\"を\",\"へ\",\"が\"]}]", "[0,0,1,0,0]");
        Notif.mulai(c, false);
        lihat("kalimat");
        ketuk("へ");
        lihat("kalimat-benar");
        assertEquals("がっこう へ いきます。", isi(R.id.jp));
        pool("[{\"id\":\"n1\",\"k\":\"n\",\"w\":\"くうこう\",\"r\":\"kuukou\",\"a\":\"bandara\",\"x\":\"Merpati “kuu… koo…” di landasan bandara.\"}]", "[0,0,0,1,1]");
        Notif.mulai(c, false);
        lihat("baru");
        ketuk("Masukkan hafalan");
        lihat("ajakan");
        assertEquals("n", s.daftar("hasil").getJSONObject(2).getString("k"));
        ketuk("Mulai belajar");
        assertNotNull(shadowOf((Application) c).getNextStartedActivity());
    }

    @Test public void diamKalauTargetTercapaiDanTunda() throws Exception {
        pool("[]", "[1,1,1,1,1]");
        s.tulis("st", s.objek("st").put("hot", true));
        s.tulis("set", s.objek("set").put("h", 0));
        Notif.mulai(c, false);
        assertNull(notif());
        Notif.mulai(c, true); // tombol Coba tetap tampil
        assertNotNull(notif());
        s.tulis("st", s.objek("st").put("hot", false));
        ShadowAlarmManager am = shadowOf(c.getSystemService(AlarmManager.class));
        ShadowAlarmManager.setCanScheduleExactAlarms(true);
        notif().actions[0].actionIntent.send();
        shadowOf(Looper.getMainLooper()).idle();
        assertNull(notif());
        assertEquals(3600_000, am.peekNextScheduledAlarm().getTriggerAtMs() - System.currentTimeMillis(), 5000);
        Notif.ulang(c);
        assertNotNull(notif());
        Jadwal.pasang(c); // ingat + tunda; set di uji ini tanpa acara malam
        assertEquals(2, am.getScheduledAlarms().size());
    }

    /** Alarm sungguhan lewat AlarmManager, bukan tombol coba, padahal target hari itu sudah tercapai. */
    @Test public void terjadwalTetapMunculSetelahTargetTercapai() throws Exception {
        pool("[]", "[1,1,1,1,1]");
        s.tulis("st", s.objek("st").put("hot", true));
        Jadwal.pasang(c);
        kirimAlarm();
        lihat("target-tercapai");
        assertEquals("Target hari ini tercapai", isi(R.id.jp));
        assertTrue("alarm berikutnya terpasang", s.objek("alarm").getLong("ingat") > System.currentTimeMillis());
    }

    private void kirimAlarm() throws Exception {
        shadowOf(c.getSystemService(AlarmManager.class)).peekNextScheduledAlarm().operation.send();
        shadowOf(Looper.getMainLooper()).idle();
    }

    @Test public void alarmYangTidakSampaiKetahuan() throws Exception {
        pool("[]", "[1,1,1,1,1]");
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofDays(2)); // HP sudah lama menyala
        long now = System.currentTimeMillis(), t = now - 10 * 60_000L;
        s.tulis("alarm", new JSONObject().put("ingat", now - 60_000L));
        Jadwal.periksa(c);
        assertEquals("terlambat sebentar masih wajar", 0, s.objek("lolos").length());
        s.tulis("alarm", new JSONObject().put("ingat", t).put("telepon", now + 60_000L));
        Jadwal.pasang(c);
        assertEquals("ingat", s.objek("lolos").getString("a"));
        assertEquals(t, s.objek("lolos").getLong("t"));
        kirimAlarm();
        assertEquals("alarm sampai: peringatan hilang", 0, s.objek("lolos").length());
        s.tulis("alarm", new JSONObject().put("ingat", now - android.os.SystemClock.elapsedRealtime() - 1000));
        Jadwal.periksa(c);
        assertEquals("HP sedang mati: bukan ditahan", 0, s.objek("lolos").length());
    }

    @Test public void tamaMerajuk() throws Exception {
        pool("[{\"id\":\"q1\",\"k\":\"q\",\"w\":\"がっこう\",\"r\":\"gakkō\",\"a\":\"sekolah\",\"t\":\"Apa artinya?\",\"o\":[\"stasiun\",\"sekolah\",\"bank\"]}]", "[1,0,0,0,0]");
        for (int i = 0; i < 4; i++) {
            Notif.mulai(c, false);
            assertEquals(i, s.objek("tama").getInt("cuek"));
            lihat("cuek" + i);
        }
        assertEquals("Streak 12 hari kita mau putus!", isi(R.id.pesan));
        ketuk("sekolah");
        lihat("kuis-benar");
        assertEquals(View.GONE, v.findViewById(R.id.baris).getVisibility());
        Notif.mulai(c, false);
        assertEquals("dijawab: Tama senang lagi", 0, s.objek("tama").getInt("cuek"));
    }
}
