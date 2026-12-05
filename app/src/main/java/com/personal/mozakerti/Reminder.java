package com.personal.mozakerti;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** جدولة التنبيهات وإلغاؤها */
final class Reminder {

    static final String CHANNEL_ID = "mozakerti_tasks";
    /** التنبيه بيتكرر كل 10 دقايق لحد ما المهمة تتعلّم مكتملة */
    static final long REPEAT_MS = 10L * 60_000L;
    /** لو الموعد فات والمهمة لسه مش مكتملة، ننبّه بعد دقيقة */
    static final long OVERDUE_DELAY_MS = 60_000L;

    private static final int FLAGS = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;

    private Reminder() {
    }

    static void ensureChannel(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID, "تذكيرات مذكرتي", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("تنبيهات المهام والمواعيد");
        ch.enableVibration(true);
        nm.createNotificationChannel(ch);
    }

    static boolean canScheduleExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        return alarms(c).canScheduleExactAlarms();
    }

    static void scheduleAt(Context c, long id, long when) {
        AlarmManager am = alarms(c);
        PendingIntent pi = alarmIntent(c, id);
        if (canScheduleExact(c)) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    /** يلغي التنبيه القديم ويجدول واحد جديد حسب حالة المهمة */
    static void reschedule(Context c, Task t) {
        cancelAlarm(c, t.id);
        if (t.done || !t.hasDue()) return;
        long now = System.currentTimeMillis();
        scheduleAt(c, t.id, t.due > now ? t.due : now + OVERDUE_DELAY_MS);
    }

    static void rescheduleAll(Context c) {
        for (Task t : DB.instance(c).all()) reschedule(c, t);
    }

    static void cancelAlarm(Context c, long id) {
        alarms(c).cancel(alarmIntent(c, id));
    }

    /** يشيل الإشعار من الشريط */
    static void dismiss(Context c, long id) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.cancel((int) id);
    }

    static PendingIntent alarmIntent(Context c, long id) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.putExtra("id", id);
        return PendingIntent.getBroadcast(c, (int) id, i, FLAGS);
    }

    static PendingIntent actionIntent(Context c, long id, String action, int minutes, int code) {
        Intent i = new Intent(c, ActionReceiver.class);
        i.setAction(action);
        i.putExtra("id", id);
        i.putExtra("minutes", minutes);
        return PendingIntent.getBroadcast(c, (int) (id * 10 + code), i, FLAGS);
    }

    static PendingIntent openAppIntent(Context c, long id) {
        Intent i = new Intent(c, MainActivity.class);
        return PendingIntent.getActivity(c, (int) id, i, FLAGS);
    }

    private static AlarmManager alarms(Context c) {
        return (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    }
                   }
