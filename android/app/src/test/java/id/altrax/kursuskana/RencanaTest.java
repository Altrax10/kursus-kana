package id.altrax.kursuskana;

import static org.junit.Assert.*;

import java.util.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class RencanaTest {
    private static long ms(int d, int h, int m) { return new GregorianCalendar(2026, Calendar.DECEMBER, d, h, m).getTimeInMillis(); }

    private static JSONObject set(String t, String d) throws JSONException { return new JSONObject("{\"t\":" + t + ",\"d\":" + d + "}"); }

    @Test public void jamBerikutnya() throws Exception { // 23 Desember 2026 = Rabu
        String t = "[[\"07:00\",1],[\"12:30\",0],[\"19:00\",1]]", semua = "[1,1,1,1,1,1,1]";
        assertEquals(ms(23, 19, 0), Rencana.berikutnya(set(t, semua), ms(23, 8, 0)));
        assertEquals(ms(24, 7, 0), Rencana.berikutnya(set(t, semua), ms(23, 19, 0)));
        assertEquals(ms(28, 7, 0), Rencana.berikutnya(set(t, "[1,0,0,0,0,0,0]"), ms(23, 8, 0)));
        assertEquals(ms(30, 7, 0), Rencana.berikutnya(set("[[\"07:00\",1]]", "[0,0,1,0,0,0,0]"), ms(23, 7, 0)));
        assertEquals(0, Rencana.berikutnya(set(t, "[0,0,0,0,0,0,0]"), ms(23, 8, 0)));
        assertEquals(0, Rencana.berikutnya(set("[[\"07:00\",0]]", semua), ms(23, 8, 0)));
        assertEquals(0, Rencana.berikutnya(new JSONObject(), ms(23, 8, 0)));
    }

    @Test public void acaraMalam() throws Exception {
        JSONObject x = set("[[\"07:00\",1]]", "[1,1,1,1,1,1,0]").put("c", new JSONArray("[\"20:00\",1]")).put("l", new JSONArray("[\"22:00\",0]"));
        assertEquals(ms(23, 20, 0), Rencana.berikutnya(x, "c", ms(23, 8, 0)));
        assertEquals(ms(28, 20, 0), Rencana.berikutnya(x, "c", ms(26, 20, 0)));
        assertEquals(0, Rencana.berikutnya(x, "l", ms(23, 8, 0)));
        assertEquals(0, Rencana.berikutnya(new JSONObject(), "c", ms(23, 8, 0)));
        assertEquals(ms(24, 0, 0), Rencana.tengahMalam(ms(23, 22, 0)));
    }

    @Test public void sisaXp() throws Exception {
        JSONObject st = new JSONObject("{\"day\":\"2026-12-23\",\"xp\":25,\"goal\":30,\"hot\":false}");
        JSONArray h = new JSONArray("[{\"d\":\"2026-12-23\",\"xp\":1},{\"d\":\"2026-12-22\",\"xp\":1},{\"d\":\"2026-12-23\",\"xp\":0}]");
        assertEquals(4, Rencana.sisaXp(st, h, "2026-12-23"));
        assertEquals(30, Rencana.sisaXp(st, h, "2026-12-24"));
        assertEquals(0, Rencana.sisaXp(st.put("hot", true), h, "2026-12-23"));
    }

    @Test public void campuran() throws Exception {
        JSONArray pool = new JSONArray();
        for (String k : new String[] {"q", "c", "s", "n"}) for (int i = 0; i < 5; i++) pool.put(new JSONObject().put("k", k).put("id", k + i).put("w", "w" + i));
        List<String> pakai = new ArrayList<>();
        Set<String> semua = new HashSet<>();
        Random acak = new Random(5);
        for (int r = 0; r < 50; r++) {
            JSONArray s = Rencana.sesi(pool, new JSONArray("[1,1,1,1,1]"), pakai, acak);
            assertEquals(3, s.length());
            assertEquals("a", s.getJSONObject(2).getString("k"));
            assertNotEquals(s.getJSONObject(0).getString("k"), s.getJSONObject(1).getString("k"));
            assertNotEquals(s.getJSONObject(0).getString("w"), s.getJSONObject(1).getString("w"));
            for (int i = 0; i < 2; i++) semua.add(s.getJSONObject(i).getString("k"));
        }
        assertEquals(new HashSet<>(Arrays.asList("q", "c", "s", "n")), semua);
        JSONArray satu = Rencana.sesi(pool, new JSONArray("[1,0,0,0,0]"), new ArrayList<>(), new Random(1));
        Set<String> id = new HashSet<>();
        for (int i = 0; i < 3; i++) { assertEquals("q", satu.getJSONObject(i).getString("k")); id.add(satu.getJSONObject(i).getString("id")); }
        assertEquals(3, id.size());
        assertEquals("a", Rencana.sesi(new JSONArray(), null, new ArrayList<>(), new Random(1)).getJSONObject(0).getString("k"));
    }

    @Test public void versi() throws Exception {
        assertEquals(152, Rencana.nomor(Rencana.versi("<meta name=\"app-version\" content=\"2026-12-23.152\">")));
        assertEquals(0, Rencana.nomor(Rencana.versi("<html>")));
    }
}
