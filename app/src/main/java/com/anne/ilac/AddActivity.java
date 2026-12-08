package com.anne.ilac;

import android.app.Activity;
import android.app.TimePickerDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Locale;

public class AddActivity extends Activity {
    EditText name;
    RadioGroup meal;
    Spinner count, repeat;
    LinearLayout timesBox;
    String[] times = new String[8];
    static final int[] REPEATS = {1, 5, 10, 15, 30, 60};

    int dp(int v) { return (int) (v * getResources().getDisplayMetrics().density); }

    TextView label(String s) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(18);
        t.setTextColor(Color.DKGRAY);
        t.setPadding(0, dp(16), 0, dp(4));
        return t;
    }

    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(32), dp(16), dp(16));
        ScrollView sc = new ScrollView(this);
        sc.addView(root);
        sc.setBackgroundColor(Color.rgb(255, 248, 240));

        TextView title = new TextView(this);
        title.setText("💊 İlaç Ekle");
        title.setTextSize(30);
        title.setTextColor(Color.BLACK);
        root.addView(title);

        root.addView(label("📝 İlacın adı"));
        name = new EditText(this);
        name.setTextSize(22);
        name.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        root.addView(name);

        root.addView(label("🍽️ Aç / tok"));
        meal = new RadioGroup(this);
        String[] opts = Util.MEAL;
        for (int i = 0; i < opts.length; i++) {
            RadioButton r = new RadioButton(this);
            r.setText(opts[i]);
            r.setTextSize(20);
            r.setId(100 + i);
            meal.addView(r);
        }
        meal.check(100 + 1);
        root.addView(meal);

        root.addView(label("🔢 Günde kaç kere"));
        count = new Spinner(this);
        String[] cs = {"1", "2", "3", "4", "5", "6"};
        count.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, cs));
        root.addView(count);

        root.addView(label("⏰ Saatler (dokunup seç)"));
        timesBox = new LinearLayout(this);
        timesBox.setOrientation(LinearLayout.VERTICAL);
        root.addView(timesBox);

        root.addView(label("🔔 İçilmezse kaç dakikada bir hatırlatsın"));
        repeat = new Spinner(this);
        String[] rs = new String[REPEATS.length];
        for (int i = 0; i < rs.length; i++) rs[i] = REPEATS[i] + " dakika";
        repeat.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, rs));
        repeat.setSelection(2);
        root.addView(repeat);

        Button save = new Button(this);
        save.setText("✅ KAYDET");
        save.setTextSize(22);
        save.setTextColor(Color.WHITE);
        save.setBackground(Util.shape(Color.rgb(46, 125, 50), 20, this));
        save.setOnClickListener(v -> save());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(64));
        lp.setMargins(0, dp(24), 0, dp(24));
        root.addView(save, lp);

        count.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { buildTimes(pos + 1); }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
        setContentView(sc);
    }

    void buildTimes(int n) {
        timesBox.removeAllViews();
        for (int i = 0; i < n; i++) {
            if (times[i] == null) {
                int h = n == 1 ? 9 : 8 + (int) (i * (13.0 / (n - 1)));
                times[i] = String.format(Locale.US, "%02d:00", Math.min(h, 22));
            }
            final int idx = i;
            final Button b = new Button(this);
            b.setTextSize(22);
            b.setAllCaps(false);
            b.setText("⏰ " + (i + 1) + ". doz:  " + times[i]);
            b.setOnClickListener(v -> {
                String[] p = times[idx].split(":");
                new TimePickerDialog(this, (tp, h, m) -> {
                    times[idx] = String.format(Locale.US, "%02d:%02d", h, m);
                    b.setText("⏰ " + (idx + 1) + ". doz:  " + times[idx]);
                }, Integer.parseInt(p[0]), Integer.parseInt(p[1]), true).show();
            });
            b.setBackground(Util.shape(Color.rgb(255, 224, 178), 16, this));
            LinearLayout.LayoutParams bl = new LinearLayout.LayoutParams(-1, dp(56));
            bl.setMargins(0, dp(4), 0, dp(4));
            timesBox.addView(b, bl);
        }
    }

    void save() {
        String n = name.getText().toString().trim();
        if (n.isEmpty()) {
            Toast.makeText(this, "İlacın adını yaz", Toast.LENGTH_SHORT).show();
            return;
        }
        int cnt = count.getSelectedItemPosition() + 1;
        try {
            JSONObject m = new JSONObject();
            int id = Util.newId(this);
            m.put("id", id);
            m.put("name", n);
            m.put("meal", meal.getCheckedRadioButtonId() - 100);
            m.put("repeat", REPEATS[repeat.getSelectedItemPosition()]);
            JSONArray t = new JSONArray();
            for (int i = 0; i < cnt; i++) t.put(times[i]);
            m.put("times", t);
            JSONArray all = Util.meds(this);
            all.put(m);
            Util.saveMeds(this, all);
            for (int i = 0; i < cnt; i++) Util.scheduleDaily(this, id, i, times[i]);
            Toast.makeText(this, "Kaydedildi", Toast.LENGTH_SHORT).show();
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "Hata: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }
}
