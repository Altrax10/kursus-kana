package id.altrax.kursuskana;

import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

import android.net.Uri;
import android.view.ViewGroup;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Halaman bawaan, pembaruan dari web, dan penolakan versi lama atau rusak. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class MainActivityTest {
    private MainActivity a;
    private WebView w;
    private Object kk;

    private String muat(String url, boolean utama) throws Exception {
        InvocationHandler h = (o, m, x) -> m.getName().equals("getUrl") ? Uri.parse(url) : m.getName().equals("isForMainFrame") ? utama : null;
        WebResourceRequest r = (WebResourceRequest) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {WebResourceRequest.class}, h);
        WebResourceResponse p = shadowOf(w).getWebViewClient().shouldInterceptRequest(w, r);
        if (p == null) return null;
        InputStream in = p.getData();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        for (int b; (b = in.read()) >= 0; ) o.write(b);
        return o.toString("UTF-8");
    }

    private boolean page(String html) throws Exception { return (boolean) panggil("page", html); }

    private Object panggil(String nama, Object... x) throws Exception {
        for (Method m : kk.getClass().getMethods()) if (m.getName().equals(nama)) { m.setAccessible(true); return m.invoke(kk, x); }
        throw new AssertionError(nama);
    }

    private static String web(int n) { return "<!doctype html><meta name=\"app-version\" content=\"2027-01-01." + n + "\"><script>window.kkSync=1</script></html>\n"; }

    @Test public void halamanDanPembaruan() throws Exception {
        a = Robolectric.buildActivity(MainActivity.class).setup().get();
        w = (WebView) ((ViewGroup) a.findViewById(android.R.id.content)).getChildAt(0);
        kk = shadowOf(w).getJavascriptInterface("KK");
        assertEquals(MainActivity.URL, shadowOf(w).getLastLoadedUrl());
        String asli = muat(MainActivity.URL, true);
        assertTrue(asli.contains("window.kkSync="));
        assertTrue(asli.trim().endsWith("</html>"));
        assertNull("cek versi baru harus lewat internet", muat(MainActivity.URL, false));
        assertNull(muat("https://fonts.googleapis.com/css2", false));

        assertFalse("versi lama", page(web(3)));
        assertFalse("terpotong", page(web(9000).replace("</html>", "")));
        assertFalse("tanpa penghubung aplikasi", page(web(9000).replace("kkSync", "x")));
        assertTrue(page(web(9000)));
        assertFalse("sudah ada", page(web(9000)));
        assertEquals(web(9000), muat(MainActivity.URL, true));
        panggil("ready");
        for (int i = 0; i < 2; i++) assertEquals(web(9000), muat(MainActivity.URL, true));
        assertEquals("dua kali tidak siap: kembali ke bawaan", asli, muat(MainActivity.URL, true));
    }
}
