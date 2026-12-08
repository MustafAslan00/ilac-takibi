package com.anne.ilac;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.Gravity;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

/** "İçtim"e basınca açılır: yanlışlıkla/erken basmayı önlemek için onay ister. */
public class ConfirmActivity extends Activity {
    static final int WAIT_SEC = 5;
    CountDownTimer timer;

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        final int id = getIntent().getIntExtra("id", -1), idx = getIntent().getIntExtra("idx", 0);
        JSONObject m = Util.med(this, id);
        if (m == null || !Util.pending(this, id, idx)) { finish(); return; }

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(20), dp(40), dp(20), dp(20));
        root.setBackgroundColor(Color.rgb(255, 248, 240));

        TextView q = new TextView(this);
        q.setText("💊 " + m.optString("name") + "\n\nİlacını ŞU AN içtin mi?\n\n"
                + "🙏 Lütfen önce ilacını iç, sonra \"Evet\"e bas.");
        q.setTextSize(24);
        q.setTextColor(Color.BLACK);
        q.setGravity(Gravity.CENTER);
        root.addView(q);

        final Button yes = new Button(this);
        yes.setTextSize(22);
        yes.setAllCaps(false);
        yes.setTextColor(Color.WHITE);
        yes.setEnabled(false);
        yes.setBackground(Util.shape(Color.rgb(160, 160, 160), 20, this));
        yes.setOnClickListener(v -> {
            Util.cancelDose(this, id, idx);
            Toast.makeText(this, "Aferin! 🌸 Geçmiş olsun", Toast.LENGTH_LONG).show();
            finish();
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(72));
        lp.setMargins(0, dp(32), 0, dp(12));
        root.addView(yes, lp);

        Button later = new Button(this);
        later.setText("⏰ Henüz içmedim, " + Util.SNOOZE_MIN + " dk sonra hatırlat");
        later.setTextSize(18);
        later.setAllCaps(false);
        later.setTextColor(Color.WHITE);
        later.setBackground(Util.shape(Color.rgb(239, 108, 0), 20, this));
        later.setOnClickListener(v -> { Util.snooze(this, id, idx); finish(); });
        root.addView(later, new LinearLayout.LayoutParams(-1, dp(64)));

        setContentView(root);

        // Refleksle basılmasın diye "Evet" birkaç saniye kilitli kalır
        timer = new CountDownTimer(WAIT_SEC * 1000L, 250) {
            @Override public void onTick(long ms) {
                yes.setText("✅ Evet, içtim (" + (ms / 1000 + 1) + ")");
            }
            @Override public void onFinish() {
                yes.setText("✅ Evet, içtim");
                yes.setEnabled(true);
                yes.setBackground(Util.shape(Color.rgb(46, 125, 50), 20, ConfirmActivity.this));
            }
        }.start();
    }

    @Override
    protected void onDestroy() {
        if (timer != null) timer.cancel();
        super.onDestroy();
    }
}
