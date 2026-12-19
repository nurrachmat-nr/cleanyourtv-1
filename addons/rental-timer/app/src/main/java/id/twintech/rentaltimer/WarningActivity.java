package id.twintech.rentaltimer;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The last minute: a small card in the operator's corner, at their opacity, over whatever is playing.
 * It does not dim the screen and does not sit in the middle of the game.
 *
 * Nobody answering means standby at zero. Back leaves the card but not the session. Adding time asks
 * for the PIN, like starting one.
 */
public class WarningActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LinearLayout card;
    private TextView seconds;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long end = RentalTimer.end(WarningActivity.this);
            if (end == 0) {                                    // cancelled elsewhere
                finish();
                return;
            }
            long left = (end - System.currentTimeMillis() + 999) / 1000;
            if (left * 1000 > RentalTimer.WARN_MS + 5_000) {   // extended since the card opened
                finish();
                return;
            }
            if (left <= 0) {
                RentalTimer.sleepNow(WarningActivity.this);
                finish();
                return;
            }
            if (seconds != null) seconds.setText(getString(R.string.warning_seconds, left));
            handler.postDelayed(this, 1000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        card = Ui.cornerCard(this, 270);
        build();
    }

    private void build() {
        int accent = Prefs.accent(this);
        card.removeAllViews();

        TextView title = Ui.text(this, 17, Color.WHITE);
        title.setText(R.string.warning_title);
        card.addView(title);

        seconds = Ui.text(this, 13, accent);
        seconds.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 6));
        card.addView(seconds);

        TextView more = Ui.row(card, getString(R.string.warning_more, RentalTimer.STEP_MINUTES), accent);
        more.setOnClickListener(v -> PinPrompt.guard(this, card, accent,
                getString(R.string.pin_to_extend),
                () -> {
                    RentalTimer.extend(this, RentalTimer.STEP_MINUTES);
                    CountdownService.sync(this);
                    finish();
                },
                this::build));

        TextView now = Ui.row(card, getString(R.string.warning_now), accent);
        now.setOnClickListener(v -> {
            RentalTimer.sleepNow(this);
            finish();
        });

        more.requestFocus();
        handler.removeCallbacks(tick);
        handler.post(tick);
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.post(tick);
    }

    @Override
    protected void onPause() {
        // Back or Home leaves the card, not the session: the standby alarm still fires at the end.
        handler.removeCallbacks(tick);
        super.onPause();
    }
}
