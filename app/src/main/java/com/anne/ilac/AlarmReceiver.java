package com.anne.ilac;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        int id = i.getIntExtra("id", -1), idx = i.getIntExtra("idx", 0);
        String a = i.getAction();
        if ("EVENING".equals(a)) {
            Util.scheduleEvening(c); // yarın akşam
            Util.notifyEvening(c);
            return;
        }
        JSONObject m = Util.med(c, id);
        if (m == null) return;
        if ("DAILY".equals(a)) {
            Util.scheduleDaily(c, id, idx, Util.timeOf(m, idx)); // yarının alarmı
            Util.setPending(c, id, idx, true);
        }
        if (!Util.pending(c, id, idx)) return;
        Util.notifyDose(c, id, idx);
        if (!"REPOST".equals(a)) Util.scheduleRepeat(c, id, idx, m.optInt("repeat", 10));
    }
}
