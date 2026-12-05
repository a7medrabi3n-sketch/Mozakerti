package com.personal.mozakerti;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** أزرار الإشعار: تم، أو تأجيل */
public class ActionReceiver extends BroadcastReceiver {

    static final String ACTION_DONE = "com.personal.mozakerti.action.DONE";
    static final String ACTION_SNOOZE = "com.personal.mozakerti.action.SNOOZE";

    @Override
    public void onReceive(Context c, Intent intent) {
        long id = intent.getLongExtra("id", -1L);
        String action = intent.getAction();

        Reminder.dismiss(c, id);
        Task t = DB.instance(c).find(id);
        if (t == null) return;

        if (ACTION_DONE.equals(action)) {
            DB.instance(c).setDone(id, true);
            Reminder.cancelAlarm(c, id);
        } else if (ACTION_SNOOZE.equals(action) && !t.done) {
            int minutes = intent.getIntExtra("minutes", 10);
            Reminder.scheduleAt(c, id, System.currentTimeMillis() + minutes * 60_000L);
        }
    }
}
