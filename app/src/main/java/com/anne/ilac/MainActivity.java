package com.anne.ilac;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends Activity {
    LinearLayout list;
    TextView greet;

    void askName() {
        final android.widget.EditText e = new android.widget.EditText(this);
        e.setTextSize(22);
        e.setText(Util.sp(this).getString("isim", ""));
        new AlertDialog.Builder(this).setTitle("🌸 Adın nedir?").setView(e).setCancelable(false)
            .setPositiveButton("Tamam", (d, w) -> {
                String n = e.getText().toString().trim();
                if (n.isEmpty()) n = "Güzel annem";
                Util.sp(this).edit().putString("isim", n).apply();
                updateGreet();
                if (!Util.sp(this).getBoolean("kurulumGosterildi", false)) {
                    Util.sp(this).edit().putBoolean("kurulumGosterildi", true).apply();
                    showSetup();
                }
            }).show();
    }

    void updateGreet() {
        greet.setText("🌸 Hoş geldin,\n" + Util.sp(this).getString("isim", "") + "! 🌸\n💊 İlaçlarını birlikte takip edelim");
    }

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    TextView tv(String s, int sp, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(Color.BLACK);
        if (bold) t.setTypeface(null, android.graphics.Typeface.BOLD);
        return t;
    }

    Button btn(String s, int color) {
        Button b = new Button(this);
        b.setText(s);
        b.setTextSize(20);
        b.setTextColor(Color.WHITE);
        b.setBackground(Util.shape(color, 18, this));
        b.setAllCaps(false);
        return b;
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(32), dp(16), dp(16));

        root.setBackgroundColor(Color.rgb(255, 248, 240));
        greet = tv("", 26, true);
        greet.setTextColor(Color.WHITE);
        greet.setGravity(Gravity.CENTER);
        greet.setPadding(dp(12), dp(24), dp(12), dp(24));
        greet.setBackground(Util.shape(Color.rgb(233, 100, 140), 28, this));
        greet.setOnClickListener(v -> askName());
        root.addView(greet);

        final Button upd = btn("🔄 Yeni sürüm var — Güncelle", Color.rgb(46, 125, 50));
        upd.setVisibility(View.GONE);
        LinearLayout.LayoutParams ul = new LinearLayout.LayoutParams(-1, dp(60));
        ul.setMargins(0, dp(12), 0, 0);
        root.addView(upd, ul);
        Updater.check(this, (code, url) -> {
            upd.setVisibility(View.VISIBLE);
            upd.setOnClickListener(v -> Updater.install(this, url));
        });

        Button add = btn("➕ İlaç Ekle", Color.rgb(25, 118, 210));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(64));
        lp.setMargins(0, dp(16), 0, dp(8));
        add.setOnClickListener(v -> startActivity(new Intent(this, AddActivity.class)));
        root.addView(add, lp);

        ScrollView sc = new ScrollView(this);
        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        sc.addView(list);
        root.addView(sc, new LinearLayout.LayoutParams(-1, 0, 1f));

        Button bat = btn("⚙️ Bildirim / pil ayarı (önemli)", Color.rgb(96, 125, 139));
        bat.setTextSize(15);
        bat.setOnClickListener(v -> showSetup());

        final Button eve = btn("🌙 Akşam kontrolü: " + Util.eveningTime(this), Color.rgb(94, 53, 177));
        eve.setTextSize(16);
        eve.setOnClickListener(v -> {
            String[] p = Util.eveningTime(this).split(":");
            new android.app.TimePickerDialog(this, (tp, h, mi) -> {
                Util.sp(this).edit().putString("aksam",
                        String.format(java.util.Locale.US, "%02d:%02d", h, mi)).apply();
                Util.scheduleEvening(this);
                eve.setText("🌙 Akşam kontrolü: " + Util.eveningTime(this));
            }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show();
        });
        LinearLayout.LayoutParams el = new LinearLayout.LayoutParams(-1, dp(48));
        el.setMargins(0, 0, 0, dp(8));
        root.addView(eve, el);
        root.addView(bat, new LinearLayout.LayoutParams(-1, dp(48)));

        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 1);
        Util.ensureChannel(this);
        Util.scheduleAll(this);
        if (Util.sp(this).getString("isim", "").isEmpty()) askName();
        else updateGreet();
    }

    void showSetup() {
        new AlertDialog.Builder(this)
                .setTitle("Bildirimlerin kaçmaması için")
                .setMessage("1) Açılan pencerede \"İzin ver\" / \"Kısıtlama yok\" seç.\n\n"
                        + "2) Telefon Ayarları > Pil > Uygulama pil yönetimi > İlaç Takibi: "
                        + "\"Arka planda çalışmaya izin ver\" ve \"Otomatik başlat\" aç.\n\n"
                        + "3) Son uygulamalar ekranında bu uygulamayı kilitle (kartı aşağı çekip kilit simgesi).")
                .setPositiveButton("Ayarı aç", (d, w) -> {
                    try {
                        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
                        if (!pm.isIgnoringBatteryOptimizations(getPackageName())) {
                            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                    Uri.parse("package:" + getPackageName())));
                        } else {
                            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:" + getPackageName())));
                        }
                    } catch (Exception e) {
                        startActivity(new Intent(Settings.ACTION_SETTINGS));
                    }
                })
                .setNegativeButton("Kapat", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    void refresh() {
        list.removeAllViews();
        JSONArray a = Util.meds(this);
        if (a.length() == 0) {
            TextView e = tv("😊 Henüz ilaç yok.\n\"➕ İlaç Ekle\"ye bas.", 20, false);
            e.setPadding(0, dp(24), 0, 0);
            list.addView(e);
        }
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m == null) continue;
            final int id = m.optInt("id");
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(Util.shape(Color.rgb(232, 240, 254), 24, this));
            card.setPadding(dp(12), dp(12), dp(12), dp(12));
            LinearLayout.LayoutParams cl = new LinearLayout.LayoutParams(-1, -2);
            cl.setMargins(0, dp(8), 0, dp(8));

            card.addView(tv("💊 " + m.optString("name"), 24, true));
            card.addView(tv(new String[]{"🥣 ","🍽️ ","😊 "}[m.optInt("meal", 2)] + Util.MEAL[m.optInt("meal", 2)] + " • günde " + m.optJSONArray("times").length()
                    + " kez • tekrar: " + m.optInt("repeat", 10) + " dk", 15, false));

            JSONArray t = m.optJSONArray("times");
            for (int k = 0; k < t.length(); k++) {
                final int idx = k;
                LinearLayout row = new LinearLayout(this);
                row.setOrientation(LinearLayout.HORIZONTAL);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.addView(tv("⏰ " + t.optString(k), 22, false), new LinearLayout.LayoutParams(0, -2, 1f));
                if (Util.pending(this, id, k)) {
                    Button ok = btn("✅ İÇTİM", Color.rgb(211, 47, 47));
                    ok.setOnClickListener(v -> startActivity(Util.confirm(this, id, idx)));
                    row.addView(ok, new LinearLayout.LayoutParams(dp(130), dp(52)));
                }
                LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(-1, -2);
                rl.setMargins(0, dp(6), 0, 0);
                card.addView(row, rl);
            }

            Button del = btn("🗑️ Sil", Color.rgb(120, 120, 120));
            del.setTextSize(14);
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setMessage(m.optString("name") + " silinsin mi?")
                    .setPositiveButton("Sil", (d, w) -> {
                        Util.cancelMed(this, id);
                        JSONArray all = Util.meds(this), n = new JSONArray();
                        for (int x = 0; x < all.length(); x++)
                            if (all.optJSONObject(x).optInt("id") != id) n.put(all.optJSONObject(x));
                        Util.saveMeds(this, n);
                        refresh();
                    })
                    .setNegativeButton("Vazgeç", null).show());
            LinearLayout.LayoutParams dl = new LinearLayout.LayoutParams(dp(90), dp(40));
            dl.setMargins(0, dp(8), 0, 0);
            card.addView(del, dl);

            list.addView(card, cl);
        }
    }
}
