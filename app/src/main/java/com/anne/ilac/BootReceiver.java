package com.anne.ilac;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import org.json.JSONArray;
import org.json.JSONObject;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Util.scheduleAll(c);
        JSONArray a = Util.meds(c);
        for (int x = 0; x < a.length(); x++) {
            JSONObject m = a.optJSONObject(x);
            if (m == null) continue;
            int id = m.optInt("id");
            for (int k = 0; k < 10; k++) {
                if (Util.pending(c, id, k)) {
                    Util.notifyDose(c, id, k);
                    Util.scheduleRepeat(c, id, k, m.optInt("repeat", 10));
                }
            }
        }
    }
}
