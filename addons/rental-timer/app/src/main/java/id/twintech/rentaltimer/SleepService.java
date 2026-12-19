package id.twintech.rentaltimer;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/**
 * Puts the TV to standby when a rental session ends. The "lock screen" global action (Android 9 and later)
 * sends the device to sleep, which an ordinary app cannot do otherwise; there is no permission for it, and a
 * device admin's lockNow() is ignored on boxes without the device-admin feature.
 *
 * The service asks for no events and cannot read window content: it exists for this one action.
 */
public class SleepService extends AccessibilityService {
    private static SleepService instance;

    static boolean running() {
        return instance != null;
    }

    static boolean sleep() {
        SleepService service = instance;
        return service != null && service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
    }

    @Override
    protected void onServiceConnected() {
        instance = this;
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
    }

    @Override
    public void onInterrupt() {
    }

    @Override
    public void onDestroy() {
        instance = null;
        super.onDestroy();
    }
}
