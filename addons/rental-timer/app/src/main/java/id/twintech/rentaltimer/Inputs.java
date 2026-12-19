package id.twintech.rentaltimer;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.media.tv.TvContract;
import android.media.tv.TvInputInfo;
import android.media.tv.TvInputManager;
import android.net.Uri;

import java.util.ArrayList;
import java.util.List;

/**
 * The TV's own inputs, so the operator can send the set to the console's HDMI port straight from the
 * card that confirms a session, instead of going back to the Inputs pill.
 *
 * The switch is the same route the launcher uses: ACTION_VIEW on the passthrough channel URI.
 */
final class Inputs {
    private Inputs() { }

    static final class Source {
        final String id;
        final String label;
        /** TvInputManager.INPUT_STATE_*, or -1 when the input reports none. */
        final int state;

        Source(String id, String label, int state) {
            this.id = id;
            this.label = label;
            this.state = state;
        }

        boolean disconnected() {
            return state == TvInputManager.INPUT_STATE_DISCONNECTED;
        }
    }

    /**
     * The passthrough inputs (HDMI, AV), skipping the ones hidden in the TV's own Settings and the ones
     * reporting nothing plugged in, so the card lists what is actually usable.
     */
    static List<Source> list(Context ctx, boolean connectedOnly) {
        List<Source> out = new ArrayList<>();
        TvInputManager tim = (TvInputManager) ctx.getSystemService(Context.TV_INPUT_SERVICE);
        if (tim == null) return out;
        for (TvInputInfo info : tim.getTvInputList()) {
            if (!info.isPassthroughInput() || info.isHidden(ctx)) continue;
            int state;
            try {
                state = tim.getInputState(info.getId());
            } catch (IllegalArgumentException e) {
                state = -1;
            }
            Source source = new Source(info.getId(), label(ctx, info), state);
            if (connectedOnly && source.disconnected()) continue;
            out.add(source);
        }
        return out;
    }

    private static String label(Context ctx, TvInputInfo info) {
        CharSequence custom = info.loadCustomLabel(ctx);
        if (custom != null && custom.length() > 0) return custom.toString();
        CharSequence label = info.loadLabel(ctx);
        if (label != null && label.length() > 0) return label.toString();
        return info.getId();
    }

    /** Sends the TV to that input. False when nothing on the set would take it. */
    static boolean open(Context ctx, String inputId) {
        Uri uri = TvContract.buildChannelUriForPassthroughInput(inputId);
        Intent view = new Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "vnd.android.cursor.item/channel")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            ctx.startActivity(view);
            return true;
        } catch (ActivityNotFoundException | SecurityException e) {
            return false;
        }
    }
}
