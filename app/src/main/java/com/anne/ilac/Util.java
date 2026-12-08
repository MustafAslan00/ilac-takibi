package com.anne.ilac;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Calendar;

public class Util {
    static final String CH = "ilac_kanal_v1";
    static final String[] MEAL = {"Aç karnına", "Tok karnına", "Fark etmez"};

    static SharedPreferences sp(Context c) { return c.getSharedPreferences("ilac", 0); }

    static JSONArray meds(Context c) {
        try { return new JSONArray(sp(c).getString("meds", "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    static void saveMeds(Context c, JSONArray a) { sp(c).edit().putString("meds", a.toString()).apply(); }

    static JSONObject med(Context c, int id) {
        JSONArray a = meds(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m != null && m.optInt("id") == id) return m;
        }
        return null;
    }

    static int newId(Context c) {
        int n = sp(c).getInt("next", 1);
        sp(c).edit().putInt("next", n + 1).apply();
        return n;
    }

    static android.graphics.drawable.GradientDrawable shape(int color, int radiusDp, Context c) {
        android.graphics.drawable.GradientDrawable g = new android.graphics.drawable.GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * c.getResources().getDisplayMetrics().density);
        return g;
    }

    static int code(int id, int idx) { return id * 10 + idx; }

    static final int SNOOZE_MIN = 5;

    /** İçtim onay ekranını açan intent (bildirimden ve ana ekrandan). */
    static Intent confirm(Context c, int id, int idx) {
        return new Intent(c, ConfirmActivity.class).putExtra("id", id).putExtra("idx", idx)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
    }

    static PendingIntent confirmIntent(Context c, int id, int idx) {
        return PendingIntent.getActivity(c, code(id, idx) + 4000000, confirm(c, id, idx),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    /** Bildirimi geçici kaldırır, doz bekliyor olarak kalır ve SNOOZE_MIN sonra tekrar çalar. */
    static void snooze(Context c, int id, int idx) {
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(code(id, idx));
        if (pending(c, id, idx)) scheduleRepeat(c, id, idx, SNOOZE_MIN);
    }

    static boolean pending(Context c, int id, int idx) { return sp(c).getBoolean("p" + code(id, idx), false); }

    static void setPending(Context c, int id, int idx, boolean v) {
        sp(c).edit().putBoolean("p" + code(id, idx), v).apply();
    }

    static String timeOf(JSONObject m, int idx) {
        try { return m.getJSONArray("times").getString(idx); } catch (Exception e) { return null; }
    }

    static PendingIntent pi(Context c, int id, int idx, boolean rep) {
        Intent i = new Intent(c, AlarmReceiver.class).setAction(rep ? "REPEAT" : "DAILY")
                .putExtra("id", id).putExtra("idx", idx);
        return PendingIntent.getBroadcast(c, code(id, idx) + (rep ? 1000000 : 0), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void setAlarm(Context c, long at, PendingIntent op) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent show = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        // setAlarmClock: Doze ve Oppo pil kısıtlamalarına en dayanıklı yöntem, ekstra izin istemez
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(at, show), op);
        } catch (SecurityException e) {
            // Kesin alarm izni yoksa çökme; biraz gecikebilen alarmla devam et
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, op);
        }
    }

    static void scheduleDaily(Context c, int id, int idx, String hhmm) {
        if (hhmm == null) return;
        String[] p = hhmm.split(":");
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
        cal.set(Calendar.MINUTE, Integer.parseInt(p[1]));
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis() + 1000) cal.add(Calendar.DAY_OF_YEAR, 1);
        setAlarm(c, cal.getTimeInMillis(), pi(c, id, idx, false));
    }

    static void scheduleRepeat(Context c, int id, int idx, int minutes) {
        setAlarm(c, System.currentTimeMillis() + minutes * 60000L, pi(c, id, idx, true));
    }

    static void scheduleAll(Context c) {
        scheduleEvening(c);
        JSONArray a = meds(c);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            if (m == null) continue;
            JSONArray t = m.optJSONArray("times");
            for (int k = 0; t != null && k < t.length(); k++)
                scheduleDaily(c, m.optInt("id"), k, t.optString(k));
        }
    }

    /** Doz içildi: bildirimi/tekrarı kaldır ve içilme zamanını akşam kontrolü için kaydet. */
    static void markTaken(Context c, int id, int idx) {
        cancelDose(c, id, idx);
        sp(c).edit().putLong("t" + code(id, idx), System.currentTimeMillis()).apply();
    }

    static boolean takenToday(Context c, int id, int idx) {
        long t = sp(c).getLong("t" + code(id, idx), 0);
        Calendar a = Calendar.getInstance(), b = Calendar.getInstance();
        b.setTimeInMillis(t);
        return t > 0 && a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    // ---- Akşam kontrolü: içtim'e basılsa bile her akşam "içmiş miydin?" diye sorar ----
    static final int EVENING_ID = 999999;

    static String eveningTime(Context c) { return sp(c).getString("aksam", "21:00"); }

    static void scheduleEvening(Context c) {
        PendingIntent op = PendingIntent.getBroadcast(c, EVENING_ID,
                new Intent(c, AlarmReceiver.class).setAction("EVENING"),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        String[] p = eveningTime(c).split(":");
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(p[0]));
        cal.set(Calendar.MINUTE, Integer.parseInt(p[1]));
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis() + 1000) cal.add(Calendar.DAY_OF_YEAR, 1);
        setAlarm(c, cal.getTimeInMillis(), op);
    }

    static void notifyEvening(Context c) {
        JSONArray a = meds(c);
        if (a.length() == 0) return;
        ensureChannel(c);
        StringBuilder sb = new StringBuilder();
        java.text.SimpleDateFormat f = new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US);
        for (int i = 0; i < a.length(); i++) {
            JSONObject m = a.optJSONObject(i);
            JSONArray t = m == null ? null : m.optJSONArray("times");
            for (int k = 0; t != null && k < t.length(); k++) {
                int id = m.optInt("id");
                sb.append(m.optString("name")).append(" ").append(t.optString(k)).append(": ");
                if (takenToday(c, id, k))
                    sb.append("✅ içildi (").append(f.format(sp(c).getLong("t" + code(id, k), 0))).append(")");
                else if (pending(c, id, k)) sb.append("❌ İÇİLMEDİ");
                else sb.append("⏳ saati gelmedi");
                sb.append("\n");
            }
        }
        String text = sb.toString().trim();
        PendingIntent open = PendingIntent.getActivity(c, EVENING_ID, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent ok = PendingIntent.getBroadcast(c, EVENING_ID + 1,
                new Intent(c, TakenReceiver.class).setAction("EVENING_OK"),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("🌙 Bugünkü ilaçlarını içmiş miydin?")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setOngoing(true)
                .setAutoCancel(false)
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open)
                .addAction(new Notification.Action.Builder(null, "✅ Evet, hepsini içtim", ok).build());
        if (Build.VERSION.SDK_INT < 26) b.setDefaults(Notification.DEFAULT_ALL);
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(EVENING_ID, b.build());
    }

    static void cancelDose(Context c, int id, int idx) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        am.cancel(pi(c, id, idx, true));
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(code(id, idx));
        setPending(c, id, idx, false);
    }

    static void cancelMed(Context c, int id) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        for (int k = 0; k < 10; k++) {
            am.cancel(pi(c, id, k, false));
            cancelDose(c, id, k);
        }
    }

    static void ensureChannel(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm.getNotificationChannel(CH) != null) return;
        NotificationChannel ch = new NotificationChannel(CH, "İlaç hatırlatma", NotificationManager.IMPORTANCE_HIGH);
        Uri snd = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        ch.setSound(snd, new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 600, 300, 600, 300, 600});
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    static void notifyDose(Context c, int id, int idx) {
        JSONObject m = med(c, id);
        if (m == null) return;
        ensureChannel(c);
        int code = code(id, idx);
        String text = m.optString("name") + " - " + timeOf(m, idx) + " (" + MEAL[m.optInt("meal", 2)] + ")";

        PendingIntent open = PendingIntent.getActivity(c, code, new Intent(c, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent taken = confirmIntent(c, id, idx);
        PendingIntent later = PendingIntent.getBroadcast(c, code + 2000000,
                new Intent(c, TakenReceiver.class).setAction("SNOOZE").putExtra("id", id).putExtra("idx", idx),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent dismissed = PendingIntent.getBroadcast(c, code + 3000000,
                new Intent(c, AlarmReceiver.class).setAction("REPOST").putExtra("id", id).putExtra("idx", idx),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder b = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c, CH) : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("💊 İlacını içmeyi unutma! 💊")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setOngoing(true)
                .setAutoCancel(false)
                .setCategory(Notification.CATEGORY_ALARM)
                .setPriority(Notification.PRIORITY_MAX)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(open)
                .setDeleteIntent(dismissed)
                .addAction(new Notification.Action.Builder(null, "⏰ " + SNOOZE_MIN + " dk sonra", later).build())
                .addAction(new Notification.Action.Builder(null, "✅ İÇTİM (20 sn)", taken).build());
        if (Build.VERSION.SDK_INT < 26) {
            b.setDefaults(Notification.DEFAULT_ALL);
        }
        Notification n = b.build();
        n.flags |= Notification.FLAG_NO_CLEAR | Notification.FLAG_ONGOING_EVENT;
        ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(code, n);
    }
}
