// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lightweight in-app performance HUD (no overlay permission needed, touch-transparent)
 * showing live FPS, median frame latency, backboardd GPU load, available RAM, and
 * battery temperature. Polls once per second while resumed and stops completely when
 * paused so it adds zero background overhead.
 */
final class PerfHud {
    static final String PREF = "perf_hud";

    private static final Pattern P_DISPLAY = Pattern.compile("the display: (\\d+) frames to the app in ([0-9.]+) s");
    private static final Pattern P_HINT = Pattern.compile("the frame hint: (\\d+) frames in [0-9.]+ s took ([0-9.]+) ms");
    private static final Pattern P_GPU = Pattern.compile("the GPU: \\d+ backboardd: \\d+ command buffers in ([0-9.]+) s, ([0-9.]+) ms");

    private final Activity activity;
    private final TextView view;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean active;

    private final Runnable tick = new Runnable() {
        @Override
        public void run() {
            if (!active) return;
            update();
            handler.postDelayed(this, 1000);
        }
    };

    static boolean enabled(Context c) {
        return c.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean(PREF, true);
    }

    static void setEnabled(Context c, boolean on) {
        c.getSharedPreferences("panel", Context.MODE_PRIVATE).edit().putBoolean(PREF, on).apply();
    }

    PerfHud(Activity activity) {
        this.activity = activity;
        float d = activity.getResources().getDisplayMetrics().density;
        view = new TextView(activity);
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        view.setTextColor(0xFF6EE7B7);
        int ph = Math.round(7 * d), pv = Math.round(4 * d);
        view.setPadding(ph, pv, ph, pv);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xAA000000);
        bg.setCornerRadius(6 * d);
        view.setBackground(bg);
        view.setClickable(false);
        view.setFocusable(false);
        view.setVisibility(View.GONE);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START);
        lp.leftMargin = Math.round(10 * d);
        lp.topMargin = Math.round(44 * d);
        ViewGroup content = activity.findViewById(android.R.id.content);
        if (content != null) content.addView(view, lp);
    }

    void setActive(boolean on) {
        boolean show = on && enabled(activity);
        active = show;
        handler.removeCallbacks(tick);
        view.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            update();
            handler.postDelayed(tick, 1000);
        }
    }

    private void update() {
        int fps = -1;
        float latMs = -1f;
        int gpuPct = -1;

        File log = new File(Kernel.home(activity), "gpu-host.log");
        String tail = readTail(log, 12288);
        if (tail != null) {
            Matcher md = P_DISPLAY.matcher(tail);
            while (md.find()) {
                try {
                    int f = Integer.parseInt(md.group(1));
                    float sec = Float.parseFloat(md.group(2));
                    if (sec > 0.05f) fps = Math.round(f / sec);
                } catch (NumberFormatException ignored) {}
            }
            Matcher mh = P_HINT.matcher(tail);
            while (mh.find()) {
                try {
                    latMs = Float.parseFloat(mh.group(2));
                } catch (NumberFormatException ignored) {}
            }
            Matcher mg = P_GPU.matcher(tail);
            while (mg.find()) {
                try {
                    float sec = Float.parseFloat(mg.group(1));
                    float ms = Float.parseFloat(mg.group(2));
                    if (sec > 0.05f) gpuPct = Math.min(100, Math.round(ms / (sec * 10f)));
                } catch (NumberFormatException ignored) {}
            }
        }

        ActivityManager am = activity.getSystemService(ActivityManager.class);
        float availGb = -1f;
        if (am != null) {
            ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
            am.getMemoryInfo(mi);
            availGb = mi.availMem / (1024f * 1024f * 1024f);
        }

        float batC = -1f;
        Intent bat = activity.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (bat != null) {
            int t = bat.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1);
            if (t > 0) batC = t / 10f;
        }

        String line1 = String.format(Locale.US, "FPS %s  Lat %s  GPU %s",
                fps >= 0 ? String.valueOf(fps) : "--",
                latMs >= 0 ? String.format(Locale.US, "%.1fms", latMs) : "--",
                gpuPct >= 0 ? (gpuPct + "%") : "--");
        String line2 = String.format(Locale.US, "RAM %s  Bat %s",
                availGb >= 0 ? String.format(Locale.US, "%.1fG", availGb) : "--",
                batC >= 0 ? String.format(Locale.US, "%.1f°C", batC) : "--");
        view.setText(line1 + "\n" + line2);

        int color = 0xFF6EE7B7; // green
        if ((fps >= 0 && fps < 35) || latMs > 20f || (availGb >= 0 && availGb < 1.0f)) {
            color = 0xFFFCA5A5; // red
        } else if ((fps >= 0 && fps < 55) || latMs > 12f || (gpuPct >= 75)) {
            color = 0xFFFCD34D; // amber
        }
        view.setTextColor(color);
    }

    private static String readTail(File file, int maxBytes) {
        if (!file.isFile()) return null;
        try (RandomAccessFile raf = new RandomAccessFile(file, "r")) {
            long len = raf.length();
            if (len <= 0) return null;
            long start = Math.max(0, len - maxBytes);
            raf.seek(start);
            byte[] buf = new byte[(int) (len - start)];
            raf.readFully(buf);
            return new String(buf, StandardCharsets.ISO_8859_1);
        } catch (IOException e) {
            return null;
        }
    }
}
