package id.twintech.rentaltimer;

import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

/**
 * The small countdown in a corner, drawn over whatever is playing.
 *
 * It is a plain overlay window, not a focusable one: it never takes a key or a touch, so it cannot get
 * between the player and the game. It holds no wake lock and does no work beyond a text update - every
 * ten seconds while there is more than a minute left, every second after that.
 */
public class CountdownService extends Service {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private WindowManager windows;
    private TextView view;

    /** Brings the countdown into line with the session and the settings: shows, hides or restyles it. */
    static void sync(Context ctx) {
        Intent intent = new Intent(ctx, CountdownService.class);
        boolean wanted = Prefs.showCountdown(ctx) && RentalTimer.end(ctx) != 0;
        try {
            if (wanted) ctx.startService(intent);
            else ctx.stopService(intent);
        } catch (IllegalStateException | SecurityException ignored) {
            // Android refuses a background service start outside an activity; the next screen syncs it.
        }
    }

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            long left = RentalTimer.remaining(CountdownService.this);
            if (left <= 0) {
                stopSelf();
                return;
            }
            if (left > 60_000) {
                view.setText(Ui.spell(CountdownService.this, left));
                handler.postDelayed(this, 10_000);
            } else {
                view.setText(getString(R.string.countdown_seconds, (left + 999) / 1000));
                handler.postDelayed(this, 1_000);
            }
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        windows = (WindowManager) getSystemService(WINDOW_SERVICE);
        view = new TextView(this);
        view.setIncludeFontPadding(false);
        addToWindow();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        style();
        handler.removeCallbacks(tick);
        handler.post(tick);
        return START_NOT_STICKY;
    }

    private void addToWindow() {
        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Prefs.cornerGravity(this);
        int margin = Ui.dp(this, 28);
        lp.x = margin;
        lp.y = margin;
        try {
            windows.addView(view, lp);
        } catch (WindowManager.BadTokenException | SecurityException e) {
            // No "display over other apps" right: nothing to draw on. The session itself is unaffected.
            view = null;
            stopSelf();
        }
    }

    private void style() {
        if (view == null) return;
        float scale = Prefs.size(this);
        int accent = Prefs.accent(this);
        view.setTextColor(accent);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15 * scale);
        int padX = Math.round(Ui.dp(this, 14) * scale);
        int padY = Math.round(Ui.dp(this, 7) * scale);
        view.setPadding(padX, padY, padX, padY);
        view.setBackground(Ui.pill(this, 0xCC0B0D10, Math.round(18 * scale)));
        view.setAlpha(Prefs.opacity(this));
        view.setGravity(Gravity.CENTER);
        view.setVisibility(View.VISIBLE);

        WindowManager.LayoutParams lp = (WindowManager.LayoutParams) view.getLayoutParams();
        if (lp != null) {
            lp.gravity = Prefs.cornerGravity(this);
            try {
                windows.updateViewLayout(view, lp);
            } catch (IllegalArgumentException ignored) {
            }
        }
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(tick);
        if (view != null) {
            try {
                windows.removeView(view);
            } catch (IllegalArgumentException ignored) {
            }
            view = null;
        }
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
