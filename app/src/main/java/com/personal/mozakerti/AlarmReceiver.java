package com.personal.mozakerti;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** بيتنفذ في الميعاد: يعرض الإشعار ويجدول التكرار الجاي */
public class AlarmReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        long id = intent.getLongExtra("id", -1L);
        Task t = DB.instance(c).find(id);
        if (t == null || t.done) return;

        // التكرار: نفس المهمة بتفضل تتنبه كل 10 دقايق لحد ما تتعلم مكتملة
        Reminder.scheduleAt(c, id, System.currentTimeMillis() + Reminder.REPEAT_MS);

        String body = (t.note == null || t.note.isEmpty()) ? "افتح مذكرتي لمتابعة المهمة" : t.note;

        Notification.Builder b = new Notification.Builder(c, Reminder.CHANNEL_ID);
        b.setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("موعد مهم: " + t.title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setCategory(Notification.CATEGORY_REMINDER)
                .setPriority(Notification.PRIORITY_HIGH)
                .setContentIntent(Reminder.openAppIntent(c, id))
                .setAutoCancel(true);

        b.addAction(0, "✓ تم", Reminder.actionIntent(c, id, ActionReceiver.ACTION_DONE, 0, 1));
        b.addAction(0, "⏰ 10 دقايق", Reminder.actionIntent(c, id, ActionReceiver.ACTION_SNOOZE, 10, 2));
        b.addAction(0, "⏰ 30 دقيقة", Reminder.actionIntent(c, id, ActionReceiver.ACTION_SNOOZE, 30, 3));

        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify((int) id, b.build());
    }
}
