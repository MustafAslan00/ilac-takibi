package com.anne.ilac;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;

/**
 * GitHub Releases'tan yeni sürümü bulur; indirmeyi tarayıcıya bırakır.
 * Uygulamanın kendisi APK kurmaz: REQUEST_INSTALL_PACKAGES izni Play Protect'te
 * "zararlı uygulama" engeline yol açıyor (emülatörde test edildi).
 */
public class Updater {
    static final String API = "https://api.github.com/repos/MustafAslan00/ilac-takibi/releases/latest";

    public interface Found { void onFound(int code, String apkUrl); }

    static int currentCode(Context c) {
        try { return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode; }
        catch (Exception e) { return 0; }
    }

    /** Arka planda kontrol eder; yeni sürüm varsa ana thread'de onFound çağırır. */
    static void check(Context c, Found cb) {
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(API).openConnection();
                con.setConnectTimeout(8000);
                con.setReadTimeout(8000);
                con.setRequestProperty("Accept", "application/vnd.github+json");
                if (con.getResponseCode() != 200) return;
                String body;
                try (Scanner s = new Scanner(con.getInputStream(), "UTF-8").useDelimiter("\\A")) {
                    body = s.hasNext() ? s.next() : "";
                }
                JSONObject j = new JSONObject(body);
                int code = Integer.parseInt(j.optString("tag_name", "v0").replaceAll("[^0-9]", ""));
                JSONArray assets = j.optJSONArray("assets");
                String url = null;
                for (int i = 0; assets != null && i < assets.length(); i++) {
                    String u = assets.getJSONObject(i).optString("browser_download_url");
                    if (u.endsWith(".apk")) { url = u; break; }
                }
                if (url != null && code > currentCode(c)) {
                    final String fu = url;
                    new Handler(Looper.getMainLooper()).post(() -> cb.onFound(code, fu));
                }
            } catch (Exception ignored) { }
        }).start();
    }

    static void install(Activity a, String apkUrl) {
        Toast.makeText(a, "⬇️ İndiriliyor... Bitince bildirimdeki dosyaya dokun ve \"Yükle\"ye bas",
                Toast.LENGTH_LONG).show();
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)));
        } catch (Exception e) {
            Toast.makeText(a, "Tarayıcı açılamadı", Toast.LENGTH_LONG).show();
        }
    }
}
