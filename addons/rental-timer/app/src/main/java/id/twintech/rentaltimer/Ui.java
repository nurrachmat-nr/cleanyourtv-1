package id.twintech.rentaltimer;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.format.DateFormat;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Date;

/**
 * The pieces every screen shares. Everything is sized against the operator's scale setting and drawn at
 * their opacity, and the cards sit in the chosen corner rather than the middle: this all appears over a
 * game in progress, so it has to stay out of the way.
 */
final class Ui {
    private Ui() { }

    static TextView text(Context ctx, int sp, int color) {
        TextView view = new TextView(ctx);
        view.setTextColor(color);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * Prefs.size(ctx));
        return view;
    }

    /** A focusable row inside a card, sized to the card rather than a fixed width. */
    static TextView row(LinearLayout parent, String label, int accent) {
        Context ctx = parent.getContext();
        float scale = Prefs.size(ctx);
        TextView row = text(ctx, 15, Color.WHITE);
        row.setText(label);
        row.setGravity(Gravity.CENTER_VERTICAL);
        int padX = Math.round(dp(ctx, 16) * scale);
        int padY = Math.round(dp(ctx, 9) * scale);
        row.setPadding(padX, padY, padX, padY);
        row.setFocusable(true);
        row.setClickable(true);
        StateListDrawable bg = new StateListDrawable();
        bg.addState(new int[]{android.R.attr.state_focused},
                pill(ctx, (accent & 0x00FFFFFF) | 0x80000000, Math.round(16 * scale)));
        bg.addState(new int[]{}, pill(ctx, 0x14FFFFFF, Math.round(16 * scale)));
        row.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(dp(ctx, 6) * scale);
        parent.addView(row, lp);
        return row;
    }

    static GradientDrawable pill(Context ctx, int color) {
        return pill(ctx, color, 22);
    }

    static GradientDrawable pill(Context ctx, int color, int radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(ctx, radiusDp));
        return d;
    }

    /**
     * Sets the activity's content to a compact card parked in the operator's corner, and returns the
     * card for its rows. The rest of the screen stays untouched and the game keeps playing behind it.
     */
    static LinearLayout cornerCard(Activity activity, int widthDp) {
        float scale = Prefs.size(activity);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(pill(activity, 0xF00B0D10, Math.round(20 * scale)));
        card.setAlpha(Prefs.opacity(activity));
        int pad = Math.round(dp(activity, 18) * scale);
        card.setPadding(pad, pad, pad, pad);

        FrameLayout root = new FrameLayout(activity);
        int gravity = Prefs.cornerGravity(activity);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                Math.round(dp(activity, widthDp) * scale), FrameLayout.LayoutParams.WRAP_CONTENT,
                gravity);
        int margin = Math.round(dp(activity, 28) * scale);
        // A top corner would land on the launcher's own Input / Wi-Fi / Settings pills, and these cards
        // are opened from Home as often as from a game: drop below that bar instead of over it.
        int top = (gravity & Gravity.TOP) == Gravity.TOP ? dp(activity, 112) : margin;
        lp.setMargins(margin, top, margin, margin);
        root.addView(card, lp);
        activity.setContentView(root);
        return card;
    }

    /**
     * A solid card in the middle, for a screen the operator reads rather than glances at over a game.
     * It ignores the opacity setting on purpose: settings have to stay legible while that very setting
     * is being changed.
     */
    static LinearLayout centreCard(Activity activity, int widthDp) {
        float scale = Prefs.size(activity);
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(pill(activity, 0xFF0B0D10, Math.round(20 * scale)));
        int pad = Math.round(dp(activity, 20) * scale);
        card.setPadding(pad, pad, pad, pad);

        FrameLayout root = new FrameLayout(activity);
        root.addView(card, new FrameLayout.LayoutParams(
                Math.round(dp(activity, widthDp) * scale), FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER));
        activity.setContentView(root);
        return card;
    }

    /** A thin separator between a card's sections. */
    static void rule(LinearLayout card) {
        Context ctx = card.getContext();
        View line = new View(ctx);
        line.setBackgroundColor(0x1FFFFFFF);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, Math.max(1, dp(ctx, 1) / 2));
        lp.topMargin = dp(ctx, 10);
        lp.bottomMargin = dp(ctx, 4);
        card.addView(line, lp);
    }

    static int dp(Context ctx, int v) {
        return Math.round(v * ctx.getResources().getDisplayMetrics().density);
    }

    /** The end of a session as a clock time, in the TV's own 12- or 24-hour setting. */
    static String clock(Context ctx, long at) {
        return DateFormat.getTimeFormat(ctx).format(new Date(at));
    }

    /** "1 j 45 mnt" / "45 mnt", from a duration in millis. */
    static String spell(Context ctx, long ms) {
        int minutes = (int) ((ms + 59_999) / 60_000);
        int hours = minutes / 60;
        int rest = minutes % 60;
        if (hours > 0 && rest > 0) return ctx.getString(R.string.span_hm, hours, rest);
        if (hours > 0) return ctx.getString(R.string.span_h, hours);
        return ctx.getString(R.string.span_m, minutes);
    }
}
