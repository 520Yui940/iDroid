// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.DisplayCutout;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import java.util.Collections;

/**
 * Edge-docked game-assistant style handle bar.
 * - Sits flush on the left/right screen edge (5dp visible pill inside a 22dp touch target)
 *   so it never covers iOS icons.
 * - Registers SystemGestureExclusionRects so swiping inward opens the panel instead of Android Back.
 * - Swipe inward or tap -> open quick panel; long-press -> open Settings directly;
 *   drag vertically -> adjust height along the edge (drag across center -> switch side).
 */
final class QuickButton extends FrameLayout {
    static final String ENABLED = "quick-actions-button";
    private static final String RIGHT = "quick-actions-right", HEIGHT = "quick-actions-height";
    private static final float IDLE_ALPHA = 0.50f;
    private static final long LONG_PRESS_MS = 420;

    private final SharedPreferences prefs;
    private final FrameLayout hitArea;
    private final View pill;
    private final Runnable onOpen, onLongPress;
    private final int hitW, hitH, pillW, pillH, vMargin, tapSlop, swipeTrigger;
    private final Rect exclusionRect = new Rect();

    private boolean right;
    private float height;
    private boolean tracking, dragging, triggered;
    private float downX, downY;
    private int startY, dragY;
    private final Runnable fireLongPress;

    QuickButton(Context context, SharedPreferences prefs, Runnable onOpen, Runnable onLongPress) {
        super(context);
        this.prefs = prefs;
        this.onOpen = onOpen;
        this.onLongPress = onLongPress;
        right = prefs.getBoolean(RIGHT, true);
        height = prefs.getFloat(HEIGHT, 0.42f);

        float d = getResources().getDisplayMetrics().density;
        hitW = Math.round(22 * d);
        hitH = Math.round(72 * d);
        pillW = Math.round(5 * d);
        pillH = Math.round(52 * d);
        vMargin = Math.round(24 * d);
        tapSlop = Math.round(14 * d);
        swipeTrigger = Math.round(18 * d);

        hitArea = new FrameLayout(context);
        hitArea.setContentDescription(context.getString(R.string.nav_title));
        hitArea.setAlpha(IDLE_ALPHA);

        pill = new View(context);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xeeffffff);
        bg.setStroke(Math.max(1, Math.round(0.75f * d)), 0x66000000);
        bg.setCornerRadius(pillW);
        pill.setBackground(bg);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(pillW, pillH);
        lp.gravity = Gravity.CENTER_VERTICAL | (right ? Gravity.END : Gravity.START);
        int edgeInset = Math.round(2 * d);
        lp.leftMargin = right ? 0 : edgeInset;
        lp.rightMargin = right ? edgeInset : 0;
        hitArea.addView(pill, lp);

        fireLongPress = () -> {
            if (!tracking || dragging || triggered) return;
            triggered = true;
            tracking = false;
            hitArea.setAlpha(IDLE_ALPHA);
            hitArea.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            if (onLongPress != null) onLongPress.run();
        };

        hitArea.setOnTouchListener(this::onTouchHandle);
        addView(hitArea, hitW, hitH);
    }

    private void syncPillSide() {
        float d = getResources().getDisplayMetrics().density;
        int edgeInset = Math.round(2 * d);
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) pill.getLayoutParams();
        lp.gravity = Gravity.CENTER_VERTICAL | (right ? Gravity.END : Gravity.START);
        lp.leftMargin = right ? 0 : edgeInset;
        lp.rightMargin = right ? edgeInset : 0;
        pill.setLayoutParams(lp);
    }

    void attach(ViewGroup parent) {
        parent.setMotionEventSplittingEnabled(false);
        setMotionEventSplittingEnabled(false);
        int fill = ViewGroup.LayoutParams.MATCH_PARENT;
        parent.addView(this, fill, fill);
    }

    @SuppressWarnings("deprecation")
    @Override public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        int t = insets.getStableInsetTop(), b = insets.getStableInsetBottom();
        DisplayCutout cut = Build.VERSION.SDK_INT >= 28 ? insets.getDisplayCutout() : null;
        if (cut != null) {
            t = Math.max(t, cut.getSafeInsetTop());
            b = Math.max(b, cut.getSafeInsetBottom());
        }
        // Zero horizontal padding so the bar sits truly flush on the physical screen edge.
        setPadding(0, t + vMargin, 0, b + vMargin);
        return insets;
    }

    private int travelY() {
        return Math.max(0, getHeight() - getPaddingTop() - getPaddingBottom() - hitH);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = getWidth();
        int left = right ? Math.max(0, w - hitW) : 0;
        int top = getPaddingTop() + (dragging ? Math.max(0, Math.min(dragY, travelY()))
                : Math.round(height * travelY()));
        hitArea.layout(left, top, left + hitW, top + hitH);
        if (Build.VERSION.SDK_INT >= 29 && getVisibility() == View.VISIBLE && w > 0) {
            exclusionRect.set(left, top, left + hitW, top + hitH);
            setSystemGestureExclusionRects(Collections.singletonList(exclusionRect));
        }
    }

    @Override public void onVisibilityAggregated(boolean visible) {
        super.onVisibilityAggregated(visible);
        if (visible) {
            requestApplyInsets();
            requestLayout();
        } else {
            removeCallbacks(fireLongPress);
            tracking = dragging = triggered = false;
            hitArea.setAlpha(IDLE_ALPHA);
            if (Build.VERSION.SDK_INT >= 29) setSystemGestureExclusionRects(Collections.emptyList());
        }
    }

    private boolean onTouchHandle(View v, MotionEvent e) {
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            tracking = true;
            dragging = false;
            triggered = false;
            v.setAlpha(0.95f);
            downX = e.getRawX();
            downY = e.getRawY();
            startY = v.getTop() - getPaddingTop();
            dragY = startY;
            removeCallbacks(fireLongPress);
            if (onLongPress != null) postDelayed(fireLongPress, LONG_PRESS_MS);
            return true;
        }
        if (!tracking) return true;
        if (action == MotionEvent.ACTION_MOVE) {
            float dx = e.getRawX() - downX;
            float dy = e.getRawY() - downY;
            float inward = right ? -dx : dx;
            if (!dragging) {
                // Swipe inward from the edge -> immediately open quick panel (game-assistant feel).
                if (inward >= swipeTrigger && Math.abs(dx) > Math.abs(dy) * 1.15f) {
                    removeCallbacks(fireLongPress);
                    triggered = true;
                    tracking = false;
                    v.setAlpha(IDLE_ALPHA);
                    v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    if (onOpen != null) onOpen.run();
                    return true;
                }
                if (Math.abs(dy) >= tapSlop && Math.abs(dy) >= Math.abs(dx)) {
                    dragging = true;
                    removeCallbacks(fireLongPress);
                }
            }
            if (dragging) {
                dragY = Math.max(0, Math.min(travelY(), startY + Math.round(dy)));
                int w = getWidth();
                if (w > 0) {
                    boolean wantRight = e.getRawX() >= w * 0.5f;
                    if (wantRight != right) {
                        right = wantRight;
                        syncPillSide();
                    }
                }
                requestLayout();
            }
            return true;
        }
        removeCallbacks(fireLongPress);
        v.setAlpha(IDLE_ALPHA);
        if (action == MotionEvent.ACTION_UP) {
            if (dragging) {
                int ty = travelY();
                if (ty > 0) height = Math.max(0f, Math.min(1f, (float) dragY / ty));
                prefs.edit().putBoolean(RIGHT, right).putFloat(HEIGHT, height).apply();
            } else if (!triggered) {
                v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                if (onOpen != null) onOpen.run();
            }
        }
        tracking = dragging = triggered = false;
        requestLayout();
        return true;
    }
}
