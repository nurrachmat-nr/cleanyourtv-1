package id.twintech.rentaltimer;

import android.app.Activity;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Four digits, masked.
 *
 * The remote's number keys are the way in: 0-9 type straight into the next box, and Back deletes the last
 * one. The D-pad still works for a remote without numbers - Up and Down change the digit under the
 * cursor, Left and Right move - and because a masked digit cannot be picked blind, the one being changed
 * shows for a moment and then joins the rest behind a dot.
 *
 * It is a view, not an activity, so the screen that needs it keeps its own place in the task: the card
 * swaps its contents for the prompt and swaps them back on a wrong PIN or Back.
 */
final class PinPrompt {
    /** How long a digit stays readable after the D-pad changes it. */
    private static final long REVEAL_MS = 900;
    private static final String DOT = "●";

    interface Done {
        void ok();
    }

    private PinPrompt() { }

    /**
     * Runs {@code then} once the right PIN is entered, or straight away when no PIN is set.
     * {@code onCancel} runs on Back.
     */
    static void guard(Activity activity, LinearLayout card, int accent, String title,
                      Done then, Runnable onCancel) {
        if (!Prefs.locked(activity)) {
            then.ok();
            return;
        }
        ask(activity, card, accent, title, entered -> {
            if (Prefs.pinMatches(activity, entered)) {
                then.ok();
                return true;
            }
            return false;
        }, onCancel);
    }

    interface Check {
        /** true when the digits are accepted; false clears the prompt and asks again. */
        boolean accept(String digits);
    }

    /** The raw prompt, also used by Settings to set a new PIN. */
    static void ask(Activity activity, LinearLayout card, int accent, String title,
                    Check check, Runnable onCancel) {
        card.removeAllViews();
        card.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView heading = Ui.text(activity, 20, Color.WHITE);
        heading.setText(title);
        card.addView(heading);

        TextView hint = Ui.text(activity, 13, 0xFF9AA4AE);
        hint.setPadding(0, Ui.dp(activity, 4), 0, Ui.dp(activity, 10));
        hint.setText(R.string.pin_hint);
        card.addView(hint);

        LinearLayout digits = new LinearLayout(activity);
        digits.setOrientation(LinearLayout.HORIZONTAL);
        digits.setGravity(Gravity.CENTER);
        // The row itself takes the focus and the keys. A zero-sized sink view cannot be focused, so the
        // prompt sat there ignoring the remote.
        digits.setFocusable(true);
        digits.setFocusableInTouchMode(true);
        digits.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        card.addView(digits);

        final int[] value = {0, 0, 0, 0};
        final boolean[] filled = {false, false, false, false};
        final int[] at = {0};
        final int[] reveal = {-1};
        final TextView[] boxes = new TextView[4];
        for (int i = 0; i < 4; i++) {
            TextView box = Ui.text(activity, 26, Color.WHITE);
            box.setGravity(Gravity.CENTER);
            box.setPadding(Ui.dp(activity, 14), Ui.dp(activity, 6), Ui.dp(activity, 14), Ui.dp(activity, 6));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    Ui.dp(activity, 46), LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.leftMargin = i == 0 ? 0 : Ui.dp(activity, 8);
            digits.addView(box, lp);
            boxes[i] = box;
        }

        TextView error = Ui.text(activity, 14, 0xFFFF7B72);
        error.setPadding(0, Ui.dp(activity, 10), 0, 0);
        error.setVisibility(View.GONE);
        card.addView(error);

        Handler handler = new Handler(Looper.getMainLooper());
        Runnable[] draw = new Runnable[1];
        draw[0] = () -> {
            for (int i = 0; i < 4; i++) {
                // A box is empty until something is typed into it - the pink background is what marks the
                // cursor, so an empty box under the cursor must not already read as a digit. Only the one
                // the D-pad is still choosing shows its number, and only for a moment.
                boxes[i].setText(i == reveal[0] ? String.valueOf(value[i]) : (filled[i] ? DOT : ""));
                boxes[i].setBackground(Ui.pill(activity,
                        i == at[0] ? (accent & 0x00FFFFFF) | 0x60000000 : 0x18FFFFFF, 14));
            }
        };
        Runnable hide = () -> {
            reveal[0] = -1;
            draw[0].run();
        };
        draw[0].run();

        digits.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;

            // The remote's number keys: type the digit and move on.
            int typed = digitOf(keyCode);
            if (typed >= 0) {
                value[at[0]] = typed;
                filled[at[0]] = true;
                handler.removeCallbacks(hide);
                reveal[0] = -1;
                if (at[0] < 3) {
                    at[0]++;
                    draw[0].run();
                } else {
                    draw[0].run();
                    if (!submit(value, filled, check)) {
                        error.setText(R.string.pin_wrong);
                        error.setVisibility(View.VISIBLE);
                        clear(value, filled, at);
                        draw[0].run();
                    }
                }
                return true;
            }

            switch (keyCode) {
                case KeyEvent.KEYCODE_DPAD_UP:
                case KeyEvent.KEYCODE_DPAD_DOWN:
                    value[at[0]] = (value[at[0]] + (keyCode == KeyEvent.KEYCODE_DPAD_UP ? 1 : 9)) % 10;
                    filled[at[0]] = true;
                    reveal[0] = at[0];
                    draw[0].run();
                    handler.removeCallbacks(hide);
                    handler.postDelayed(hide, REVEAL_MS);
                    return true;
                case KeyEvent.KEYCODE_DPAD_LEFT:
                    if (at[0] > 0) at[0]--;
                    handler.removeCallbacks(hide);
                    reveal[0] = -1;
                    draw[0].run();
                    return true;
                case KeyEvent.KEYCODE_DPAD_RIGHT:
                    if (at[0] < 3) at[0]++;
                    handler.removeCallbacks(hide);
                    reveal[0] = -1;
                    draw[0].run();
                    return true;
                case KeyEvent.KEYCODE_DEL:
                case KeyEvent.KEYCODE_FORWARD_DEL:
                    // Rub out the last digit rather than leaving Back as the only way out of a typo.
                    if (!filled[at[0]] && at[0] > 0) at[0]--;
                    value[at[0]] = 0;
                    filled[at[0]] = false;
                    handler.removeCallbacks(hide);
                    reveal[0] = -1;
                    draw[0].run();
                    return true;
                case KeyEvent.KEYCODE_DPAD_CENTER:
                case KeyEvent.KEYCODE_ENTER:
                    if (at[0] < 3 && filled[at[0]]) {
                        at[0]++;
                        handler.removeCallbacks(hide);
                        reveal[0] = -1;
                        draw[0].run();
                        return true;
                    }
                    if (!submit(value, filled, check)) {
                        error.setText(R.string.pin_wrong);
                        error.setVisibility(View.VISIBLE);
                        clear(value, filled, at);
                        handler.removeCallbacks(hide);
                        reveal[0] = -1;
                        draw[0].run();
                    }
                    return true;
                case KeyEvent.KEYCODE_BACK:
                    handler.removeCallbacks(hide);
                    onCancel.run();
                    return true;
                default:
                    return false;
            }
        });
        digits.requestFocus();
    }

    /** The digit a key stands for, or -1 when it is not a number key. */
    private static int digitOf(int keyCode) {
        if (keyCode >= KeyEvent.KEYCODE_0 && keyCode <= KeyEvent.KEYCODE_9) {
            return keyCode - KeyEvent.KEYCODE_0;
        }
        if (keyCode >= KeyEvent.KEYCODE_NUMPAD_0 && keyCode <= KeyEvent.KEYCODE_NUMPAD_9) {
            return keyCode - KeyEvent.KEYCODE_NUMPAD_0;
        }
        return -1;
    }

    private static boolean submit(int[] value, boolean[] filled, Check check) {
        for (boolean f : filled) {
            if (!f) return false;      // not four digits yet: treat as a wrong PIN rather than a short one
        }
        StringBuilder entered = new StringBuilder();
        for (int d : value) entered.append(d);
        return check.accept(entered.toString());
    }

    private static void clear(int[] value, boolean[] filled, int[] at) {
        for (int i = 0; i < 4; i++) {
            value[i] = 0;
            filled[i] = false;
        }
        at[0] = 0;
    }
}
