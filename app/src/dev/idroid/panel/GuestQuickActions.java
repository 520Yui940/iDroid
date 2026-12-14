// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.Window;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/** Guest actions shared by the settings entry and the optional panel button. */
final class GuestQuickActions {
    static final String ACTION = "dev.idroid.panel.GUEST_QUICK_ACTIONS";
    private final MainActivity activity;
    private final Ui ui;
    private final SharedPreferences prefs;
    private final SharedPreferences.OnSharedPreferenceChangeListener changed = (p, key) -> {
        if (QuickButton.ENABLED.equals(key)) updateButton();
    };
    private QuickButton floating;
    private boolean active;
    private Dialog dialog;
    private boolean restarting;

    GuestQuickActions(MainActivity activity) {
        this.activity = activity;
        ui = new Ui(activity);
        prefs = activity.getSharedPreferences("panel", Context.MODE_PRIVATE);
    }

    void setActive(boolean active) {
        this.active = active;
        if (active) prefs.registerOnSharedPreferenceChangeListener(changed);
        else {
            prefs.unregisterOnSharedPreferenceChangeListener(changed);
            close();
        }
        updateButton();
    }

    private void updateButton() {
        boolean show = active && !restarting && dialog == null && prefs.getBoolean(QuickButton.ENABLED, false);
        if (show && floating == null) {
            floating = new QuickButton(activity, prefs, this::show, this::openSettings);
            floating.attach(activity.findViewById(android.R.id.content));
        }
        if (floating != null) floating.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    private void openSettings() {
        close();
        activity.startActivity(new Intent(activity, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    private void close() {
        if (dialog != null) dialog.dismiss();
        dialog = null;
    }

    private int dp(int size) {
        return ui.dp(size);
    }

    private GradientDrawable background(int radius, int top, int bottom) {
        GradientDrawable g = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{top, bottom});
        g.setCornerRadius(dp(radius));
        g.setStroke(dp(1), 0x88ffffff);
        return g;
    }

    private LinearLayout.LayoutParams cell() {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(118), dp(52));
        lp.setMargins(dp(5), dp(5), dp(5), dp(5));
        return lp;
    }

    private LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER);
        parent.addView(row);
        return row;
    }

    private void styleTile(TextView b, int label, boolean activeTint) {
        b.setText(label);
        b.setGravity(Gravity.CENTER);
        b.setTextSize(13);
        b.setTextColor(activeTint ? 0xff9dffb8 : ui.textPrimary);
        b.setPadding(dp(8), dp(6), dp(8), dp(6));
        b.setMaxLines(1);
        int top = activeTint ? 0x772a7d4f : 0x558f99a8;
        int bottom = activeTint ? 0x661a4f32 : 0x50293442;
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x66ffffff),
                background(14, top, bottom), null));
    }

    private TextView labeledButton(LinearLayout row, int label, boolean activeTint, boolean closeAfter, Runnable action) {
        TextView b = new TextView(activity);
        styleTile(b, label, activeTint);
        b.setOnClickListener(v -> {
            if (closeAfter) close();
            action.run();
        });
        row.addView(b, cell());
        return b;
    }

    private void unavailable() {
        Toast.makeText(activity, R.string.nav_unavailable, Toast.LENGTH_SHORT).show();
    }

    private void guest(char command) {
        if (!Installer.quickAction(activity, (byte)command)) unavailable();
    }

    private String network() {
        ConnectivityManager cm = activity.getSystemService(ConnectivityManager.class);
        NetworkCapabilities n = cm.getNetworkCapabilities(cm.getActiveNetwork());
        if (n == null) return activity.getString(R.string.nav_offline);
        String transport = n.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ? "Wi-Fi"
                : n.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ? activity.getString(R.string.nav_mobile)
                : n.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ? activity.getString(R.string.nav_ethernet) : activity.getString(R.string.nav_network);
        if (n.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) transport += " · VPN";
        return transport + " · " + activity.getString(n.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                ? R.string.nav_online : R.string.nav_limited);
    }

    void show() {
        if (restarting || (dialog != null && dialog.isShowing())) return;
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(12), dp(12), dp(12));
        TextView net = new TextView(activity);
        net.setGravity(Gravity.CENTER);
        net.setTextSize(12);
        net.setTextColor(ui.textSecondary);
        net.setPadding(0, 0, 0, dp(6));
        box.addView(net);
        Runnable refresh = new Runnable() {
            public void run() {
                net.setText("Android · " + network());
                net.postDelayed(this, 2000);
            }
        };
        refresh.run();
        dialog.setOnDismissListener(d -> {
            net.removeCallbacks(refresh);
            if (d == dialog) dialog = null;
            updateButton();
        });
        LinearLayout top = row(box);
        labeledButton(top, R.string.settings_title, false, true, this::openSettings);
        TextView hudBtn = new TextView(activity);
        boolean[] hudState = { PerfHud.enabled(activity) };
        styleTile(hudBtn, hudState[0] ? R.string.nav_hud_on : R.string.nav_hud_off, hudState[0]);
        hudBtn.setOnClickListener(v -> {
            hudState[0] = !hudState[0];
            PerfHud.setEnabled(activity, hudState[0]);
            styleTile(hudBtn, hudState[0] ? R.string.nav_hud_on : R.string.nav_hud_off, hudState[0]);
        });
        top.addView(hudBtn, cell());
        LinearLayout middle = row(box);
        TextView control = labeledButton(middle, R.string.nav_control, false, true, () -> guest('C'));
        control.setContentDescription(activity.getString(R.string.nav_control_hint));
        control.setOnLongClickListener(v -> { close(); guest('N'); return true; });
        labeledButton(middle, R.string.clip_title, false, true, () -> GuestClipboard.menu(activity));
        LinearLayout bottom = row(box);
        labeledButton(bottom, R.string.nav_assist_short, false, true, () -> guest('E'));
        bottom.addView(new HoldPower(), cell());
        dialog.setContentView(box);
        Window w = dialog.getWindow();
        w.setBackgroundDrawable(ui.sheet(dp(22)));
        if (Build.VERSION.SDK_INT >= 31) w.setBackgroundBlurRadius(dp(20));
        w.setLayout(dp(280), android.view.ViewGroup.LayoutParams.WRAP_CONTENT);
        dialog.show();
        updateButton();
    }

    private void restart() {
        if (restarting) return;
        restarting = true;
        close();
        Context app = activity.getApplicationContext();
        new Thread(() -> {
            Kernel.restartPhone(app);
            activity.runOnUiThread(() -> {
                if (!activity.isFinishing() && !activity.isDestroyed()) activity.recreate();
            });
        }, "restart guest").start();
    }

    /** Release, leaving the tile, a second pointer or closing the dialog cancels the hold. */
    private final class HoldPower extends TextView {
        private static final long HOLD_MS = 1500;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private long since;
        private final Runnable fire = () -> {
            if (since == 0 || !isShown()) return;
            cancel();
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            restart();
        };

        HoldPower() {
            super(activity);
            setText(R.string.nav_restart);
            setGravity(Gravity.CENTER);
            setTextSize(13);
            setTextColor(0xffff9b96);
            setPadding(dp(8), dp(6), dp(8), dp(6));
            setMaxLines(1);
            setBackground(background(14, 0x666f4248, 0x60382026));
            // Keyboard and accessibility users confirm in a dialog instead of holding the screen.
            setOnClickListener(v -> new android.app.AlertDialog.Builder(activity)
                    .setMessage(R.string.nav_confirm_restart)
                    .setNegativeButton(android.R.string.cancel, null)
                    .setPositiveButton(android.R.string.ok, (d, which) -> restart()).show());
        }

        private void cancel() {
            since = 0;
            removeCallbacks(fire);
            invalidate();
        }

        @Override protected void onDetachedFromWindow() { cancel(); super.onDetachedFromWindow(); }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    since = SystemClock.uptimeMillis();
                    postDelayed(fire, HOLD_MS);
                    invalidate();
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (e.getX() < 0 || e.getY() < 0 || e.getX() >= getWidth() || e.getY() >= getHeight()) cancel();
                    break;
                default: cancel();
            }
            return true;
        }

        @Override protected void onDraw(Canvas c) {
            if (since != 0) {
                float p = Math.min(1f, (SystemClock.uptimeMillis() - since) / (float) HOLD_MS);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0x55ff5c54);
                c.drawRoundRect(0, 0, getWidth() * p, getHeight(), dp(14), dp(14), paint);
                postInvalidateOnAnimation();
            }
            super.onDraw(c);
        }
    }
}
