package com.anne.ilac;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Bildirimdeki "Sonra hatırlat" butonu. "İçtim" artık onay ekranını açıyor. */
public class TakenReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        Util.snooze(c, i.getIntExtra("id", -1), i.getIntExtra("idx", 0));
    }
}
