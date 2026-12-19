package id.twintech.rentaltimer;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/**
 * One press starts a session: the preset tiles subclass this.
 *
 * With a PIN set, the PIN comes first - the whole point is that a customer holding the remote cannot
 * give themselves another two hours. Afterwards the card offers the TV's inputs, because starting a
 * session and sending the set to the console's HDMI port is one job at the counter, not two.
 */
abstract class StartActivity extends Activity {
    private static final long IDLE_CLOSE_MS = 20_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable close = this::finish;
    private LinearLayout card;
    private boolean started;

    /** Minutes this tile starts. */
    abstract int minutes();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        card = Ui.cornerCard(this, 300);
        PinPrompt.guard(this, card, Prefs.accent(this), getString(R.string.pin_to_start),
                this::begin, this::finish);
    }

    private void begin() {
        boolean replaced = RentalTimer.end(this) != 0;
        RentalTimer.start(this, minutes());
        started = true;
        CountdownService.sync(this);
        showConfirmation(replaced);
    }

    private void showConfirmation(boolean replaced) {
        long end = RentalTimer.end(this);
        int accent = Prefs.accent(this);
        card.removeAllViews();

        TextView title = Ui.text(this, 19, Color.WHITE);
        title.setText(replaced ? R.string.started_replaced : R.string.started);
        card.addView(title);

        TextView detail = Ui.text(this, 14, accent);
        detail.setPadding(0, Ui.dp(this, 4), 0, 0);
        detail.setText(getString(R.string.started_detail,
                Ui.spell(this, minutes() * 60_000L), Ui.clock(this, end)));
        card.addView(detail);

        if (!RentalTimer.canSleep()) {
            TextView warn = Ui.text(this, 12, 0xFFFFC46B);
            warn.setPadding(0, Ui.dp(this, 8), 0, 0);
            warn.setText(R.string.no_service);
            card.addView(warn);
        }

        List<Inputs.Source> sources = Inputs.list(this, true);
        if (!sources.isEmpty()) {
            Ui.rule(card);
            TextView heading = Ui.text(this, 12, 0xFF9AA4AE);
            heading.setText(R.string.switch_input);
            card.addView(heading);
            boolean first = true;
            for (Inputs.Source source : sources) {
                TextView row = Ui.row(card, source.label, accent);
                row.setOnClickListener(v -> {
                    if (!Inputs.open(this, source.id)) {
                        row.setText(getString(R.string.input_failed, source.label));
                        return;
                    }
                    finish();
                });
                if (first) {
                    row.requestFocus();
                    first = false;
                }
            }
        }

        TextView dismiss = Ui.row(card, getString(R.string.close), accent);
        dismiss.setOnClickListener(v -> finish());
        if (sources.isEmpty()) dismiss.requestFocus();

        handler.removeCallbacks(close);
        handler.postDelayed(close, IDLE_CLOSE_MS);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(close);
        super.onPause();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        // Touching the remote means the operator is using the card: stop it closing under them. This has
        // to be dispatchKeyEvent, not onKeyDown: a D-pad press that moves the focus is consumed by the
        // view tree and never reaches onKeyDown, so the card used to close while it was being navigated.
        if (event.getAction() == KeyEvent.ACTION_DOWN) handler.removeCallbacks(close);
        return super.dispatchKeyEvent(event);
    }
}
