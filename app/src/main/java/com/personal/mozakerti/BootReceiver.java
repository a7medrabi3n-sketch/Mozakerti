package com.personal.mozakerti;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** بعد إعادة تشغيل الهاتف أو تحديث التطبيق، الإنذارات بتتمسح، فبنرجّعها */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Reminder.ensureChannel(c);
            Reminder.rescheduleAll(c);
        }
    }
}
