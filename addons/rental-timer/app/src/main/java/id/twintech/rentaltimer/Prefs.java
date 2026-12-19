package id.twintech.rentaltimer;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.Gravity;

/**
 * Everything the operator can set: the counter PIN, the accent colour, and where and how big the
 * on-screen pieces are drawn.
 *
 * The PIN is kept as plain text in the app's private preferences. It guards the remote, not the box:
 * anyone with an adb shell or the TV's own Settings can clear app data and with it the PIN. That is the
 * right strength for a counter PIN and it is not a credential.
 */
final class Prefs {
    private Prefs() { }

    static final String PINK = "#FF4D8D";

    /** The palette the Settings screen cycles through. The first is the default. */
    static final int[] ACCENTS = {
            0xFFFF4D8D,   // pink
            0xFFB06BFF,   // purple
            0xFF5AA9FF,   // blue
            0xFF4ADE80,   // green
            0xFFFFA940,   // amber
            0xFFE6EDF3,   // white
    };

    static final int CORNER_TOP_RIGHT = 0;
    static final int CORNER_TOP_LEFT = 1;
    static final int CORNER_BOTTOM_RIGHT = 2;
    static final int CORNER_BOTTOM_LEFT = 3;

    /** Scale steps for the countdown and the pop-ups: small, medium, large. */
    static final float[] SIZES = {0.8f, 1.0f, 1.3f};
    /** Opacity steps, as a fraction. */
    static final float[] OPACITIES = {0.35f, 0.5f, 0.65f, 0.8f, 1.0f};

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences("rental", Context.MODE_PRIVATE);
    }

    // ---- PIN ----

    /** The PIN, or empty when none is set and nothing is locked. */
    static String pin(Context ctx) {
        return prefs(ctx).getString("pin", "");
    }

    static boolean locked(Context ctx) {
        return !pin(ctx).isEmpty();
    }

    static boolean pinMatches(Context ctx, String entered) {
        return pin(ctx).equals(entered);
    }

    static void setPin(Context ctx, String value) {
        prefs(ctx).edit().putString("pin", value == null ? "" : value).apply();
    }

    // ---- Look ----

    static int accent(Context ctx) {
        return prefs(ctx).getInt("accent", ACCENTS[0]);
    }

    static void setAccent(Context ctx, int colour) {
        prefs(ctx).edit().putInt("accent", colour).apply();
    }

    static int accentIndex(Context ctx) {
        int c = accent(ctx);
        for (int i = 0; i < ACCENTS.length; i++) if (ACCENTS[i] == c) return i;
        return 0;
    }

    static int corner(Context ctx) {
        return prefs(ctx).getInt("corner", CORNER_TOP_RIGHT);
    }

    static void setCorner(Context ctx, int corner) {
        prefs(ctx).edit().putInt("corner", corner).apply();
    }

    /** The corner as a Gravity, for both the countdown window and the pop-up cards. */
    static int cornerGravity(Context ctx) {
        switch (corner(ctx)) {
            case CORNER_TOP_LEFT: return Gravity.TOP | Gravity.START;
            case CORNER_BOTTOM_RIGHT: return Gravity.BOTTOM | Gravity.END;
            case CORNER_BOTTOM_LEFT: return Gravity.BOTTOM | Gravity.START;
            default: return Gravity.TOP | Gravity.END;
        }
    }

    static int sizeIndex(Context ctx) {
        return clamp(prefs(ctx).getInt("size", 1), SIZES.length);
    }

    static void setSizeIndex(Context ctx, int i) {
        prefs(ctx).edit().putInt("size", clamp(i, SIZES.length)).apply();
    }

    static float size(Context ctx) {
        return SIZES[sizeIndex(ctx)];
    }

    static int opacityIndex(Context ctx) {
        return clamp(prefs(ctx).getInt("opacity", 1), OPACITIES.length);
    }

    static void setOpacityIndex(Context ctx, int i) {
        prefs(ctx).edit().putInt("opacity", clamp(i, OPACITIES.length)).apply();
    }

    static float opacity(Context ctx) {
        return OPACITIES[opacityIndex(ctx)];
    }

    /** true while the small countdown is drawn over whatever is playing. */
    static boolean showCountdown(Context ctx) {
        return prefs(ctx).getBoolean("countdown", true);
    }

    static void setShowCountdown(Context ctx, boolean on) {
        prefs(ctx).edit().putBoolean("countdown", on).apply();
    }

    private static int clamp(int i, int length) {
        return i < 0 ? 0 : (i >= length ? length - 1 : i);
    }
}
