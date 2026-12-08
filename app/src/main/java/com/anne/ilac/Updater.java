package com.anne.ilac;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInstaller;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;

/** GitHub Releases'tan yeni sürümü bulur, indirir ve kurar. */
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
        if (Build.VERSION.SDK_INT >= 26 && !a.getPackageManager().canRequestPackageInstalls()) {
            Toast.makeText(a, "Bu uygulamaya \"bilinmeyen uygulama yükleme\" izni ver, sonra tekrar Güncelle'ye bas",
                    Toast.LENGTH_LONG).show();
            a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + a.getPackageName())));
            return;
        }
        Toast.makeText(a, "⬇️ Güncelleme indiriliyor...", Toast.LENGTH_LONG).show();
        Context c = a.getApplicationContext();
        new Thread(() -> {
            try {
                HttpURLConnection con = (HttpURLConnection) new URL(apkUrl).openConnection();
                con.setInstanceFollowRedirects(true); // GitHub indirmeleri başka hosta yönlenir
                con.setConnectTimeout(15000);
                con.setReadTimeout(30000);
                PackageInstaller pi = c.getPackageManager().getPackageInstaller();
                PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(
                        PackageInstaller.SessionParams.MODE_FULL_INSTALL);
                int sid = pi.createSession(p);
                try (PackageInstaller.Session s = pi.openSession(sid);
                     InputStream in = con.getInputStream();
                     OutputStream out = s.openWrite("app.apk", 0, -1)) {
                    byte[] buf = new byte[65536];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                    s.fsync(out);
                    out.close();
                    int flags = PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0);
                    PendingIntent done = PendingIntent.getBroadcast(c, 7,
                            new Intent(c, InstallReceiver.class), flags);
                    s.commit(done.getIntentSender());
                }
            } catch (Exception e) {
                new Handler(Looper.getMainLooper()).post(() ->
                        Toast.makeText(c, "Güncelleme indirilemedi: " + e.getMessage(), Toast.LENGTH_LONG).show());
            }
        }).start();
    }

    /** Kurulum sonucu: sistem onay ekranı isterse onu açar. */
    public static class InstallReceiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            int st = i.getIntExtra(PackageInstaller.EXTRA_STATUS, -999);
            if (st == PackageInstaller.STATUS_PENDING_USER_ACTION) {
                Intent confirm = i.getParcelableExtra(Intent.EXTRA_INTENT);
                if (confirm != null) {
                    confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    c.startActivity(confirm);
                }
            } else if (st != PackageInstaller.STATUS_SUCCESS) {
                Toast.makeText(c, "Güncelleme kurulamadı: "
                        + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE), Toast.LENGTH_LONG).show();
            }
        }
    }
}
