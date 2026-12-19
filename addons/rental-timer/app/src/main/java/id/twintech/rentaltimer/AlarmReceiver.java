package id.twintech.rentaltimer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** The session's two alarms: a minute early, the warning; just after the end, standby if nobody answered. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (RentalTimer.ACTION_TEST.equals(intent.getAction())) {
            // From adb only (the receiver needs WRITE_SECURE_SETTINGS): a session of a few seconds, to try it out.
            int seconds = intent.getIntExtra("seconds", 70);
            RentalTimer.startSeconds(context, seconds, RentalTimer.EVENT_START, Math.max(1, seconds / 60));
            CountdownService.sync(context);
            return;
        }
        long end = RentalTimer.end(context);
        if (end == 0) return;                                   // cancelled, or pushed back since
        if (RentalTimer.ACTION_WARN.equals(intent.getAction())) {
            RentalTimer.announce(context, RentalTimer.EVENT_WARN, 0, end);
            context.startActivity(new Intent(context, WarningActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else if (RentalTimer.ACTION_SLEEP.equals(intent.getAction())
                && System.currentTimeMillis() >= end) {
            RentalTimer.sleepNow(context);
            CountdownService.sync(context);
        }
    }
}
