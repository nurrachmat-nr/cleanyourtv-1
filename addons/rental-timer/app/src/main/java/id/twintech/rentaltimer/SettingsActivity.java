package id.twintech.rentaltimer;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The operator's own screen: the PIN, the accent colour, and where, how big and how solid the
 * countdown and the pop-up cards are drawn.
 *
 * Every change applies at once and the screen redraws itself at the new size and opacity, so the
 * setting is judged against the thing it changes rather than a number.
 */
public class SettingsActivity extends Activity {
    private LinearLayout card;
    private int focusRow;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        build();
    }

    private void rebuild() {
        CountdownService.sync(this);
        build();
    }

    private void build() {
        int accent = Prefs.accent(this);
        card = Ui.centreCard(this, 360);

        TextView title = Ui.text(this, 18, Color.WHITE);
        title.setText(R.string.settings_title);
        card.addView(title);

        TextView hint = Ui.text(this, 11, 0xFF9AA4AE);
        hint.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 6));
        hint.setText(R.string.settings_hint);
        card.addView(hint);

        int row = 0;
        final View[] rows = new View[7];

        // PIN
        rows[row++] = choice(getString(R.string.set_pin),
                Prefs.locked(this) ? getString(R.string.pin_on) : getString(R.string.pin_off),
                accent, null, null, this::changePin);

        if (Prefs.locked(this)) {
            rows[row++] = choice(getString(R.string.clear_pin), "", accent, null, null, this::clearPin);
        }

        // Accent colour
        rows[row++] = choice(getString(R.string.accent), colourName(Prefs.accentIndex(this)), accent,
                () -> cycleAccent(-1), () -> cycleAccent(1), () -> cycleAccent(1));

        // Corner
        rows[row++] = choice(getString(R.string.corner), cornerName(Prefs.corner(this)), accent,
                () -> cycleCorner(-1), () -> cycleCorner(1), () -> cycleCorner(1));

        // Size
        rows[row++] = choice(getString(R.string.size),
                getString(new int[]{R.string.size_small, R.string.size_medium, R.string.size_large}
                        [Prefs.sizeIndex(this)]), accent,
                () -> cycleSize(-1), () -> cycleSize(1), () -> cycleSize(1));

        // Opacity
        rows[row++] = choice(getString(R.string.opacity),
                Math.round(Prefs.opacity(this) * 100) + "%", accent,
                () -> cycleOpacity(-1), () -> cycleOpacity(1), () -> cycleOpacity(1));

        // Countdown on/off
        rows[row++] = choice(getString(R.string.countdown),
                getString(Prefs.showCountdown(this) ? R.string.on : R.string.off), accent,
                this::toggleCountdown, this::toggleCountdown, this::toggleCountdown);

        int at = Math.min(focusRow, row - 1);
        if (at >= 0 && rows[at] != null) rows[at].requestFocus();
    }

    /** A row showing "Label    value", with Left and Right stepping through its choices. */
    private View choice(String label, String value, int accent,
                        Runnable left, Runnable right, Runnable centre) {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);

        TextView name = Ui.text(this, 14, Color.WHITE);
        name.setText(label);
        LinearLayout.LayoutParams nameLp = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        line.addView(name, nameLp);

        TextView shown = Ui.text(this, 14, accent);
        shown.setText(value);
        line.addView(shown);

        float scale = Prefs.size(this);
        int padX = Math.round(Ui.dp(this, 14) * scale);
        int padY = Math.round(Ui.dp(this, 9) * scale);
        line.setPadding(padX, padY, padX, padY);
        line.setFocusable(true);
        line.setBackground(Ui.pill(this, 0x14FFFFFF, Math.round(16 * scale)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Math.round(Ui.dp(this, 6) * scale);
        card.addView(line, lp);

        line.setOnFocusChangeListener((v, has) -> {
            v.setBackground(Ui.pill(this, has ? (accent & 0x00FFFFFF) | 0x80000000 : 0x14FFFFFF,
                    Math.round(16 * Prefs.size(this))));
            if (has) focusRow = card.indexOfChild(v) - 2;   // title and hint sit above the rows
        });
        line.setOnKeyListener((v, keyCode, event) -> {
            if (event.getAction() != KeyEvent.ACTION_DOWN) return false;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT && left != null) {
                left.run();
                return true;
            }
            if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT && right != null) {
                right.run();
                return true;
            }
            if ((keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER)
                    && centre != null) {
                centre.run();
                return true;
            }
            return false;
        });
        return line;
    }

    private void cycleAccent(int by) {
        int i = (Prefs.accentIndex(this) + by + Prefs.ACCENTS.length) % Prefs.ACCENTS.length;
        Prefs.setAccent(this, Prefs.ACCENTS[i]);
        rebuild();
    }

    private void cycleCorner(int by) {
        Prefs.setCorner(this, (Prefs.corner(this) + by + 4) % 4);
        rebuild();
    }

    private void cycleSize(int by) {
        Prefs.setSizeIndex(this, Prefs.sizeIndex(this) + by);
        rebuild();
    }

    private void cycleOpacity(int by) {
        Prefs.setOpacityIndex(this, Prefs.opacityIndex(this) + by);
        rebuild();
    }

    private void toggleCountdown() {
        Prefs.setShowCountdown(this, !Prefs.showCountdown(this));
        rebuild();
    }

    /** Setting a PIN asks for the old one first when there is one, so the remote alone cannot change it. */
    private void changePin() {
        if (Prefs.locked(this)) {
            PinPrompt.ask(this, card, Prefs.accent(this), getString(R.string.pin_current),
                    entered -> {
                        if (!Prefs.pinMatches(this, entered)) return false;
                        askNewPin();
                        return true;
                    }, this::build);
        } else {
            askNewPin();
        }
    }

    private void askNewPin() {
        PinPrompt.ask(this, card, Prefs.accent(this), getString(R.string.pin_new), entered -> {
            Prefs.setPin(this, entered);
            build();
            return true;
        }, this::build);
    }

    private void clearPin() {
        PinPrompt.ask(this, card, Prefs.accent(this), getString(R.string.pin_current), entered -> {
            if (!Prefs.pinMatches(this, entered)) return false;
            Prefs.setPin(this, "");
            build();
            return true;
        }, this::build);
    }

    private String colourName(int i) {
        int[] names = {R.string.colour_pink, R.string.colour_purple, R.string.colour_blue,
                R.string.colour_green, R.string.colour_amber, R.string.colour_white};
        return getString(names[i]);
    }

    private String cornerName(int corner) {
        int[] names = {R.string.corner_tr, R.string.corner_tl, R.string.corner_br, R.string.corner_bl};
        return getString(names[corner]);
    }
}
