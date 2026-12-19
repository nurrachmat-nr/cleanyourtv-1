package id.twintech.rentaltimer;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.KeyEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The Custom tile: a length in 15-minute steps, picked with Up and Down and started with OK.
 *
 * It is also the only screen that shows a running session and can call it off, so the timer tiles stay
 * four and the operator still has somewhere to cancel from. Starting and cancelling both pass the PIN:
 * cancelling takes the automatic standby away, which is worth as much to a customer as free time.
 */
public class CustomActivity extends Activity {
    private static final String KEY_MINUTES = "minutes";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int minutes = 45;
    private LinearLayout card;
    private TextView value;
    private TextView state;
    private TextView cancel;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            showState();
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) minutes = savedInstanceState.getInt(KEY_MINUTES, minutes);
        card = Ui.cornerCard(this, 300);
        build();
    }

    private void build() {
        int accent = Prefs.accent(this);
        card.removeAllViews();

        TextView title = Ui.text(this, 18, Color.WHITE);
        title.setText(R.string.custom_title);
        card.addView(title);

        state = Ui.text(this, 12, 0xFF9AA4AE);
        state.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 10));
        card.addView(state);

        value = Ui.text(this, 30, Color.WHITE);
        value.setGravity(Gravity.CENTER);
        value.setFocusable(true);
        value.setClickable(true);
        int padY = Ui.dp(this, 8);
        value.setPadding(0, padY, 0, padY);
        value.setBackground(Ui.pill(this, (accent & 0x00FFFFFF) | 0x33000000, 18));
        value.setOnClickListener(v -> startSession());
        card.addView(value, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        TextView hint = Ui.text(this, 11, 0xFF9AA4AE);
        hint.setPadding(0, Ui.dp(this, 6), 0, 0);
        hint.setText(R.string.custom_hint);
        card.addView(hint);

        cancel = Ui.row(card, getString(R.string.cancel_row), accent);
        cancel.setOnClickListener(v -> PinPrompt.guard(this, card, accent,
                getString(R.string.pin_to_cancel),
                () -> {
                    RentalTimer.cancel(this);
                    CountdownService.sync(this);
                    build();
                },
                this::build));

        showValue();
        showState();
        value.requestFocus();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_MINUTES, minutes);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(tick);
        super.onPause();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        // Left and Right change the length; Up and Down are left to move the focus, so the Cancel row
        // below is always reachable. Using Down to decrease trapped the focus on the number until it hit
        // the minimum, which hid Cancel behind a dozen presses. The Settings screen reads the same way.
        if (value != null && value.hasFocus()) {
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                step(RentalTimer.STEP_MINUTES);
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                step(-RentalTimer.STEP_MINUTES);
                return true;
            }
        }
        return super.onKeyDown(keyCode, event);
    }

    private void step(int by) {
        minutes = Math.max(RentalTimer.MIN_MINUTES, Math.min(RentalTimer.MAX_MINUTES, minutes + by));
        showValue();
    }

    private void startSession() {
        PinPrompt.guard(this, card, Prefs.accent(this), getString(R.string.pin_to_start), () -> {
            RentalTimer.start(this, minutes);
            CountdownService.sync(this);
            finish();
        }, this::build);
    }

    private void showValue() {
        if (value != null) value.setText(Ui.spell(this, minutes * 60_000L));
    }

    private void showState() {
        if (state == null || cancel == null) return;
        long end = RentalTimer.end(this);
        if (end == 0) {
            state.setText(R.string.state_off);
            cancel.setVisibility(android.view.View.GONE);
        } else {
            state.setText(getString(R.string.state_on, Ui.spell(this, RentalTimer.remaining(this)),
                    Ui.clock(this, end)));
            cancel.setVisibility(android.view.View.VISIBLE);
        }
    }
}
