package com.anne.ilac;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/**
 * "İçtim"e basınca açılır. 20 sn geri sayar; süre dolunca doz içildi sayılır ve bildirim kalkar.
 * Ekrandan süre dolmadan çıkılırsa hiçbir şey olmaz, bildirim kalır.
 */
public class ConfirmActivity extends Activity {
    static final int WAIT_SEC = 20;
    CountDownTimer timer;
    boolean done;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        final int id = getIntent().getIntExtra("id", -1), idx = getIntent().getIntExtra("idx", 0);
        JSONObject m = Util.med(this, id);
        if (m == null || !Util.pending(this, id, idx)) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(20), dp(40), dp(20), dp(20));
        root.setBackgroundColor(Color.rgb(255, 248, 240));

        TextView head = new TextView(this);
        head.setText("💊 " + m.optString("name") + "\n\n🚶 Kalk ve ilacını içip gel!");
        head.setTextSize(26);
        head.setTextColor(Color.BLACK);
        head.setGravity(Gravity.CENTER);
        root.addView(head);

        final TextView count = new TextView(this);
        count.setTextSize(72);
        count.setTextColor(Color.rgb(233, 100, 140));
        count.setGravity(Gravity.CENTER);
        count.setPadding(0, dp(24), 0, dp(24));
        root.addView(count);

        final TextView info = new TextView(this);
        info.setText("⏳ Süre dolana kadar bu ekranda kal.\nSüre dolmadan çıkarsan bildirim silinmez!");
        info.setTextSize(18);
        info.setTextColor(Color.DKGRAY);
        info.setGravity(Gravity.CENTER);
        root.addView(info);

        Button later = new Button(this);
        later.setText("⏰ Henüz içemiyorum, " + Util.SNOOZE_MIN + " dk sonra hatırlat");
        later.setTextSize(18);
        later.setAllCaps(false);
        later.setTextColor(Color.WHITE);
        later.setBackground(Util.shape(Color.rgb(239, 108, 0), 20, this));
        later.setOnClickListener(v -> { done = true; timer.cancel(); Util.snooze(this, id, idx); finish(); });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(64));
        lp.setMargins(0, dp(32), 0, 0);
        root.addView(later, lp);

        setContentView(root);

        timer = new CountDownTimer(WAIT_SEC * 1000L, 250) {
            @Override public void onTick(long ms) { count.setText(String.valueOf(ms / 1000 + 1)); }
            @Override public void onFinish() {
                done = true;
                Util.markTaken(ConfirmActivity.this, id, idx);
                count.setText("✅");
                head.setText("💊 " + m.optString("name") + "\n\nAferin! 🌸\nGeçmiş olsun 💐");
                info.setText("");
                later.setVisibility(android.view.View.GONE);
                count.postDelayed(() -> finish(), 2500);
            }
        }.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        // Süre dolmadan ekrandan çıkıldı: iptal, bildirim kalır
        if (!done && timer != null) {
            timer.cancel();
            Toast.makeText(this, "⏳ Süre dolmadı, bildirim duruyor", Toast.LENGTH_LONG).show();
            finish();
        }
    }
}
