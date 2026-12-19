package id.twintech.rentaltimer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** A reboot, an app update or a clock change loses the alarms: arm them again for a running session. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        RentalTimer.restore(context);
        CountdownService.sync(context);
    }
}
