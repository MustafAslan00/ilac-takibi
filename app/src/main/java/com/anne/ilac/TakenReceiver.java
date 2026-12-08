package com.anne.ilac;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Bildirim butonları: "5 dk sonra" ve akşam kontrolündeki "Evet, hepsini içtim". */
public class TakenReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        if ("EVENING_OK".equals(i.getAction())) {
            ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(Util.EVENING_ID);
            return;
        }
        Util.snooze(c, i.getIntExtra("id", -1), i.getIntExtra("idx", 0));
    }
}
