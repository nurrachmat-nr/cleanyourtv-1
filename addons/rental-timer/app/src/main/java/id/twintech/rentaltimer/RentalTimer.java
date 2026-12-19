package id.twintech.rentaltimer;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * The one rental session: when it ends, the two alarms behind it, and the broadcast that tells the rental
 * client what happened.
 *
 * The warning alarm fires a minute early and opens WarningActivity; the sleep alarm, a moment after the end,
 * is the backstop that puts the TV to standby even if the warning never showed. The same shape as
 * addons/sleep-timer, which is where the standby mechanism is from.
 */
final class RentalTimer {
    private RentalTimer() { }

    /** The preset tiles. CustomActivity steps in STEP_MINUTES instead. */
    static final int STEP_MINUTES = 15;
    static final int MIN_MINUTES = 15;
    static final int MAX_MINUTES = 480;
    static final long WARN_MS = 60_000;

    static final String ACTION_WARN = "id.twintech.rentaltimer.WARN";
    static final String ACTION_SLEEP = "id.twintech.rentaltimer.SLEEP";
    static final String ACTION_TEST = "id.twintech.rentaltimer.TEST";

    /**
     * Sent on every change of session state, so the rental client can keep the dashboard (and later Firebase)
     * in step. Delivered explicitly to {@link #CLIENT_PACKAGE} as well as broadcast at large, because since
     * Android 8 an implicit broadcast does not reach a manifest receiver.
     *
     * Extras: event (start|extend|warn|end|cancel), minutes (int, the length just applied, 0 for end/cancel),
     * end_at (long, wall-clock millis the session ends, 0 when none), remaining_ms (long).
     * Nothing leaves the TV: this add-on holds no INTERNET permission.
     */
    static final String ACTION_SESSION = "id.twintech.rentaltimer.SESSION";
    static final String CLIENT_PACKAGE = "id.twintech.rentalpsclient";

    static final String EVENT_START = "start";
    static final String EVENT_EXTEND = "extend";
    static final String EVENT_WARN = "warn";
    static final String EVENT_END = "end";
    static final String EVENT_CANCEL = "cancel";

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("rental", Context.MODE_PRIVATE);
    }

    /** When the session ends, in wall-clock millis, or 0 when none is running. */
    static long end(Context ctx) {
        long end = prefs(ctx).getLong("end", 0);
        return end > System.currentTimeMillis() - 5_000 ? end : 0;
    }

    static long remaining(Context ctx) {
        long end = end(ctx);
        return end == 0 ? 0 : Math.max(0, end - System.currentTimeMillis());
    }

    static void start(Context ctx, int minutes) {
        startSeconds(ctx, minutes * 60, EVENT_START, minutes);
    }

    /** Adds to a running session, or starts one when nothing is running. */
    static void extend(Context ctx, int minutes) {
        long end = end(ctx);
        long base = end == 0 ? System.currentTimeMillis() : end;
        long newEnd = base + minutes * 60_000L;
        arm(ctx, newEnd);
        announce(ctx, end == 0 ? EVENT_START : EVENT_EXTEND, minutes, newEnd);
    }

    static void startSeconds(Context ctx, int seconds, String event, int minutes) {
        long end = System.currentTimeMillis() + seconds * 1000L;
        arm(ctx, end);
        announce(ctx, event, minutes, end);
    }

    private static void arm(Context ctx, long end) {
        prefs(ctx).edit().putLong("end", end).apply();
        schedule(ctx, ACTION_WARN, Math.max(System.currentTimeMillis(), end - WARN_MS));
        schedule(ctx, ACTION_SLEEP, end + 2_000);
    }

    static void cancel(Context ctx) {
        boolean had = end(ctx) != 0;
        clear(ctx);
        if (had) announce(ctx, EVENT_CANCEL, 0, 0);
    }

    private static void clear(Context ctx) {
        prefs(ctx).edit().remove("end").apply();
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        am.cancel(pending(ctx, ACTION_WARN));
        am.cancel(pending(ctx, ACTION_SLEEP));
    }

    /** After a reboot the alarms are gone: arm them again for a session that has not ended. */
    static void restore(Context ctx) {
        long end = prefs(ctx).getLong("end", 0);
        if (end <= System.currentTimeMillis()) return;
        schedule(ctx, ACTION_WARN, Math.max(System.currentTimeMillis(), end - WARN_MS));
        schedule(ctx, ACTION_SLEEP, end + 2_000);
    }

    /** Ends the session and puts the TV to standby. False when the accessibility service is off. */
    static boolean sleepNow(Context ctx) {
        clear(ctx);
        announce(ctx, EVENT_END, 0, 0);
        return SleepService.sleep();
    }

    static boolean canSleep() {
        return SleepService.running();
    }

    static void announce(Context ctx, String event, int minutes, long end) {
        Intent base = new Intent(ACTION_SESSION)
                .putExtra("event", event)
                .putExtra("minutes", minutes)
                .putExtra("end_at", end)
                .putExtra("remaining_ms", end == 0 ? 0L : Math.max(0, end - System.currentTimeMillis()));
        ctx.sendBroadcast(new Intent(base).setPackage(CLIENT_PACKAGE));
        ctx.sendBroadcast(base);
    }

    private static void schedule(Context ctx, String action, long at) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        PendingIntent pi = pending(ctx, action);
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static PendingIntent pending(Context ctx, String action) {
        Intent intent = new Intent(ctx, AlarmReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
