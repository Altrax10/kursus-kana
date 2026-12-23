package id.altrax.kursuskana;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import org.json.JSONArray;
import org.json.JSONObject;

/** Logika murni (tanpa Android): kapan pengingat berikutnya dan apa isinya. */
final class Rencana {
    /** Urutan sama dengan daftar "Isi notifikasi" di halaman Pengingat. */
    static final String[] JENIS = {"q", "c", "s", "n", "a"};

    private Rencana() {}

    static String hari(long ms) {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(ms));
    }

    /** Waktu pengingat berikutnya sesudah {@code now}, atau 0 kalau semua mati. set = {t:[["07:00",1],...], d:[Sen..Min]} */
    static long berikutnya(JSONObject set, long now) {
        JSONArray t = set.optJSONArray("t"), d = set.optJSONArray("d");
        long best = 0;
        if (t == null || d == null) return 0;
        for (int i = 0; i < t.length(); i++) {
            JSONArray r = t.optJSONArray(i);
            if (r == null || r.optInt(1) == 0) continue;
            String[] hm = r.optString(0).split(":");
            if (hm.length < 2) continue;
            for (int k = 0; k <= 7; k++) {
                Calendar c = Calendar.getInstance();
                c.setTimeInMillis(now);
                c.add(Calendar.DATE, k);
                c.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
                c.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
                c.set(Calendar.SECOND, 0);
                c.set(Calendar.MILLISECOND, 0);
                if (d.optInt((c.get(Calendar.DAY_OF_WEEK) + 5) % 7) == 0 || c.getTimeInMillis() <= now) continue;
                if (best == 0 || c.getTimeInMillis() < best) best = c.getTimeInMillis();
                break;
            }
        }
        return best;
    }

    /** Sisa XP hari ini, termasuk jawaban benar di notifikasi yang belum diambil halaman. 0 = target tercapai. */
    static int sisaXp(JSONObject st, JSONArray hasil, String hari) {
        int goal = st.optInt("goal", 30), xp = 0;
        if (hari.equals(st.optString("day"))) {
            if (st.optBoolean("hot")) return 0;
            xp = st.optInt("xp");
        }
        for (int i = 0; i < hasil.length(); i++) {
            JSONObject h = hasil.optJSONObject(i);
            if (h != null && h.optInt("xp") > 0 && hari.equals(h.optString("d"))) xp += h.optInt("xp");
        }
        return Math.max(0, goal - xp);
    }

    /** Pilih maksimal 3 butir dari jenis yang dicentang, dicampur. {@code pakai} = id yang baru saja dipakai (ikut diperbarui). */
    static JSONArray sesi(JSONArray pool, JSONArray kinds, List<String> pakai, Random rnd) {
        List<String> on = new ArrayList<>();
        for (int i = 0; i < JENIS.length; i++) if (kinds == null || kinds.optInt(i) == 1) on.add(JENIS[i]);
        boolean ajak = on.remove("a");
        Collections.shuffle(on, rnd);
        int max = ajak ? 2 : 3;
        JSONArray out = new JSONArray();
        for (int putar = 0; putar < max && out.length() < max; putar++)
            for (String k : on) {
                if (out.length() >= max) break;
                JSONObject x = ambil(pool, k, out, pakai, rnd);
                if (x != null) out.put(x);
            }
        if (ajak || out.length() == 0) {
            out.put(new JSONObject(Collections.singletonMap("k", "a")));
        }
        return out;
    }

    private static JSONObject ambil(JSONArray pool, String k, JSONArray sudah, List<String> pakai, Random rnd) {
        List<JSONObject> baru = new ArrayList<>();
        JSONObject lama = null;
        int umur = Integer.MAX_VALUE;
        for (int i = 0; i < pool.length(); i++) {
            JSONObject x = pool.optJSONObject(i);
            if (x == null || !k.equals(x.optString("k"))) continue;
            // satu kata cukup sekali per sesi walau jenisnya berbeda
            boolean sama = false;
            for (int j = 0; j < sudah.length(); j++) sama |= sudah.optJSONObject(j).optString("w").equals(x.optString("w"));
            if (sama) continue;
            int n = pakai.indexOf(x.optString("id"));
            if (n < 0) baru.add(x);
            else if (n < umur) { umur = n; lama = x; }
        }
        // Kartu hafalan sudah diurutkan halaman (jatuh tempo dulu), jenis lain acak.
        JSONObject x = baru.isEmpty() ? lama : baru.get("c".equals(k) ? 0 : rnd.nextInt(baru.size()));
        if (x != null) {
            pakai.remove(x.optString("id"));
            pakai.add(x.optString("id"));
            while (pakai.size() > 60) pakai.remove(0);
        }
        return x;
    }

    /** "2026-12-23.152" menjadi 152. */
    static int nomor(String versi) {
        try {
            return Integer.parseInt(versi.substring(versi.lastIndexOf('.') + 1).trim());
        } catch (RuntimeException e) {
            return 0;
        }
    }

    static String versi(String html) {
        String tag = "name=\"app-version\" content=\"";
        int a = html.indexOf(tag);
        if (a < 0) return "";
        a += tag.length();
        int b = html.indexOf('"', a);
        return b < 0 ? "" : html.substring(a, b);
    }
}
