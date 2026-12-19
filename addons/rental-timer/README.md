# Rental Timer

Five tiles on the home screen: **30 Minutes**, **60 Minutes**, **120 Minutes** and **Custom** each start
a rental session in one press, and **Timer Settings** holds the operator's own options. A small countdown
sits in a corner while a session runs; one minute before it ends a compact card offers **15 more minutes**
and **Turn off now**, and if nobody answers the TV goes to standby. Made for a PlayStation rental counter,
where walking to a laptop dashboard to set a timer is the slow part.

A **PIN** guards starting, extending and cancelling, so a customer holding the remote cannot give
themselves more time or take the automatic standby away. Starting a session also offers the TV's connected
inputs, so the set goes to the console's HDMI port in the same breath.

Package `id.twintech.rentaltimer`. It is translated into Indonesian (`30 Menit`, `Waktu khusus`,
`TV akan dimatikan`), and falls back to English elsewhere.

## Why five tiles and no module card

Each screen is its own `LEANBACK_LAUNCHER` activity with its own label and banner. The launcher keeps one
tile per package **and label**, so five entries become five tiles, and it loads each activity's own
banner. A module card is deliberately **not** declared: a card stands in for every other tile of its
package, which would collapse the five back into one.

The tiles are dials read as a fraction of an hour — a half for 30 minutes, a full circle for 60, a full
circle with an outer ring for 120 (a second lap), an open dial for Custom and a gear for the settings — so
they are still told apart on a dock row, where only the focused tile shows its name.

### Tile order

Put this package in the launcher's `dock_apps` and the row comes out in manifest order - 30, 60, 120,
Custom, Settings - with nothing to do. The launcher's sort compares the dock position first, and five
tiles of one package tie there, so the stable sort leaves them in the order the manifest declares them
(`AppAdapter`, where `favourites` is `dock_apps`).

Leave the package out of `dock_apps` and the sort falls through to the label, which is alphabetical, so
the row reads `120, 30, 60, Custom, Settings`. Either name the package in `dock_apps`, or fix the row
once with the remote: hold **OK** on the 120 tile, choose **Move**, press Right twice, then **OK**. A
hand-made order lives in the launcher's own `order.txt` and is dropped whenever `dock_apps` changes, so
set `dock_apps` first and reorder after.

Checked both ways: a first TV with another package in `dock_apps` needed the manual move, and two later
TVs with this package in `dock_apps` came up in the right order on a fresh install.

## Custom

Left and Right change the length in 15-minute steps, from 15 minutes to 8 hours; OK starts it. Up and Down
are left to move the focus, so **Cancel the session** below is always one press away: using Down to
decrease trapped the focus on the number until it reached the minimum.

This screen is also where a running session is shown (`2 h 15 min left · ends at 21:40`) and where the
session is called off.

## The PIN

Set it in **Timer Settings → PIN**. Four digits, **masked**: a box is empty until something is typed into
it and then shows a dot, and the pink box is the cursor.

The remote's **number keys** are the way in: 0-9 type into the next box and the fourth one submits, so
setting or entering a PIN is four presses. Back deletes the last digit. The D-pad still works for a remote
without numbers, with Up and Down changing the digit under the cursor and Left and Right moving between
them; because a masked digit cannot be picked blind, the one being changed stays readable for about a
second and then joins the rest behind a dot.

Once set, the PIN is asked for before a session starts, before time is added from the warning card, and
before a session is cancelled. Changing or clearing it asks for the current one first.

It is kept as plain text in the app's private preferences. It guards the remote, not the box: anyone with
an adb shell or the TV's own Settings can clear the app's data and with it the PIN. That is the right
strength for a counter PIN, and it is not a credential.

## Staying out of the way of the game

Everything this app draws is sized and placed from **Timer Settings**:

| Setting | Choices | What it changes |
|---|---|---|
| Accent colour | Pink, purple, blue, green, amber, white | The countdown, the cards and the focus highlight |
| Corner | the four corners | Where the countdown and the cards sit |
| Size | Small, medium, large | Text and padding everywhere |
| Opacity | 35% to 100% | How solid the countdown and the cards are |
| Countdown on screen | On, off | The small time-left pill over whatever is playing |

The launcher's own look — the tile labels, the big focused-app title, the wallpaper — is not this app's to
set: it comes from the launcher's theme.

The cards never dim the screen and never sit in the middle of it, and the countdown window takes neither
focus nor touches, so it cannot get between the player and the game. The settings screen itself is the
exception: it is centred and always solid, because a setting has to stay legible while it is being
changed.

The accent colour changes the app's own drawing at once. The **tile artwork** is a drawable inside the
APK, so it follows a colour change only after a rebuild: edit the two colours at the top of the
`banner_*.xml` files and build again.

## Telling the rental client what happened

On every change the app broadcasts `id.twintech.rentaltimer.SESSION`, sent explicitly to
`id.twintech.rentalpsclient` as well as at large, because since Android 8 an implicit broadcast does not
reach a manifest receiver.

| Extra | Type | What it is |
|---|---|---|
| `event` | String | `start`, `extend`, `warn`, `end` or `cancel` |
| `minutes` | int | The length just applied; 0 for `end`, `warn` and `cancel` |
| `end_at` | long | Wall-clock millis the session ends; 0 when none |
| `remaining_ms` | long | Time left at the moment of the broadcast |

A receiver in the rental client:

```xml
<receiver android:name=".TimerReceiver" android:exported="true">
    <intent-filter>
        <action android:name="id.twintech.rentaltimer.SESSION" />
    </intent-filter>
</receiver>
```

```java
public class TimerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent i) {
        String event = i.getStringExtra("event");
        int minutes = i.getIntExtra("minutes", 0);
        long endAt = i.getLongExtra("end_at", 0);
        // forward to the dashboard / Firebase from here
    }
}
```

Nothing leaves the TV on its own: this add-on holds **no `INTERNET` permission**. Whether a session
reaches a server, and how, is the rental client's decision.

## How it turns the TV off

An ordinary app cannot put Android to sleep; there is no permission for it, and a device admin's
`lockNow()` is ignored on boxes without the device-admin feature. What works is the accessibility
"lock screen" global action, which since Android 9 sends the device to sleep, so the app has an
accessibility service that does that one thing and nothing else. This is the same mechanism as
[`addons/sleep-timer`](../sleep-timer/), which is where it is from.

On a box behind HDMI with HDMI-CEC on, sleeping also turns the TV off.

## Install

JDK 17 and Android SDK 34, as for the launcher, and the `tools/venv` from the main README. Android 9 or
later (`minSdk 28`).

```sh
TV_HOST=192.168.1.50 addons/rental-timer/build-and-install.sh
TV_HOST=192.168.1.50 addons/rental-timer/build-and-install.sh --uninstall
```

With no JDK 17 on the computer, build in Docker and install the result:

```sh
tools/docker-build.sh addons/rental-timer assembleRelease
SKIP_BUILD=1 TV_HOST=192.168.1.50 addons/rental-timer/build-and-install.sh
```

To try the ending without waiting (adb only) — a 70-second session, the warning after 10 seconds:

```sh
TV_HOST=192.168.1.50 tools/tv.py 'am broadcast -n id.twintech.rentaltimer/.AlarmReceiver -a id.twintech.rentaltimer.TEST --ei seconds 70'
```

## Permissions

- **Accessibility service** (`SleepService`), switched on by the install script: only for the lock-screen
  global action. It asks for no events (`typeAnnouncement`, which it ignores), cannot retrieve window
  content and reads no keys. The uninstall takes it off the enabled list and leaves other services alone.
- **Display over other apps** (`SYSTEM_ALERT_WINDOW`), granted with `appops`: Android 10 and later only
  let an app open its warning from the background when it holds this, and it is what the small countdown
  window is drawn with. That window is `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCHABLE`: it takes no key and no
  touch.
- **Start at boot** (`RECEIVE_BOOT_COMPLETED`): re-arms a running session's alarms after a restart, an
  app update or a clock change.
- **Exact alarms** (`SCHEDULE_EXACT_ALARM`), granted with `appops` where it exists (Android 12+), so the
  session ends on the minute; without it the alarm may come a few minutes late.
- **No `INTERNET`**, no analytics, no foreground service. `CountdownService` is a plain service holding
  the countdown window and a text update while a session runs; it stops itself when the session ends.

## What it does not do

- **The PIN is off until it is set.** A fresh install has no PIN, and every screen is open until the
  operator sets one in Timer Settings.
- It does not lock the TV itself. The PIN guards this app's screens; the remote's own power button, the
  TV's Settings and any other app are untouched.
- It does not know what the rental client knows. It counts time on the TV and says so over the broadcast
  above; reconciling that with a dashboard is the client's job.

## Tested on

CHiQ "AI PONT" (Changhong `GTVU65` / `dangni`, MediaTek mt5867), Google TV 14 (API 34), firmware
`UKN3.250415.047.A1`, on the reference launcher.

Checked on the TV: the five tiles and their order; a session started from a tile; the Custom picker, its
running-session line and Cancel; the one-minute warning with both answers; and standby (`dumpsys power`
went `Awake` to `Asleep`), with the session cleared afterwards and an empty crash buffer.

Also checked with the PIN set: starting, extending and cancelling each ask for it; a press on **Add 15
minutes** without the PIN left the end time untouched, and entering the PIN moved it exactly 15 minutes.
The PIN was both set and entered with the remote's number keys alone (four presses), and the boxes stayed
masked throughout.
Switching input from the confirmation card put the set on HDMI 2 (`PassthroughPlayerActivity` resumed,
active input `HDMIInputService/HW6`). With the TV on that HDMI input, the countdown was the topmost window
and the warning card appeared over the player **without** dropping the input session.

Not checked: a multi-day run, a session running across a reboot, or behaviour behind an HDMI-CEC box.
