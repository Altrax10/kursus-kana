package id.altrax.kursuskana;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Data yang dibutuhkan notifikasi saat halaman tidak terbuka. Progres aslinya tetap di halaman (objek P). */
final class Simpan {
    private final SharedPreferences p;

    Simpan(Context c) { p = c.getSharedPreferences("kk", Context.MODE_PRIVATE); }

    JSONObject objek(String k) {
        try { return new JSONObject(p.getString(k, "{}")); } catch (JSONException e) { return new JSONObject(); }
    }

    JSONArray daftar(String k) {
        try { return new JSONArray(p.getString(k, "[]")); } catch (JSONException e) { return new JSONArray(); }
    }

    void tulis(String k, Object v) { p.edit().putString(k, v.toString()).commit(); }

    void hapus(String k) { p.edit().remove(k).commit(); }

    static synchronized void catat(Context c, JSONObject hasil) {
        Simpan s = new Simpan(c);
        s.tulis("hasil", s.daftar("hasil").put(hasil));
    }

    /** Buang n hasil pertama setelah halaman selesai menyimpannya. */
    static synchronized void terima(Context c, int n) {
        Simpan s = new Simpan(c);
        JSONArray a = s.daftar("hasil"), b = new JSONArray();
        for (int i = n; i < a.length(); i++) b.put(a.opt(i));
        s.tulis("hasil", b);
    }

    List<String> pakai() {
        List<String> o = new ArrayList<>();
        JSONArray a = daftar("pakai");
        for (int i = 0; i < a.length(); i++) o.add(a.optString(i));
        return o;
    }
}
