// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

/** The phone's logical size and the pixels drawn per point, fixed for one boot. */
final class PhoneDisplay {
    static final String PREFS = "phone-display", WIDTH = "points", SCALE = "scale";
    static final int AUTO = -1;
    static final int[] WIDTHS = {320, 346, 390, 460, 520};
    final int points, quality, scale, width, height;

    PhoneDisplay(int requested, int quality) {
        this(requested, quality, false);
    }

    PhoneDisplay(int requested, int quality, boolean saving) {
        int valid = 390;
        for (int w : WIDTHS) if (w == requested) valid = w;
        points = valid;
        this.quality = quality == AUTO || quality == 2 ? quality : 3;
        scale = this.quality == AUTO ? (saving ? 2 : 3) : this.quality;
        width = points * scale;
        // Round in points first so both backing scales have the same layout and even pixels.
        height = 2 * Math.round(points * 422f / 390f) * scale;
    }

    String spec() { return mode() + "@" + scale; }

    PhoneDisplay effective(java.util.List<String> args) {
        int i = args.lastIndexOf("--phone-display");
        if (i < 0 && quality == AUTO && args.contains("--panel")) return null;
        if (i < 0) return standard() ? null : this;
        if (i + 1 < args.size()) {
            for (int w : WIDTHS) for (int s = 2; s <= 3; s++) {
                PhoneDisplay candidate = new PhoneDisplay(w, s);
                if (candidate.spec().equals(args.get(i + 1))) return candidate;
            }
        }
        throw new IllegalArgumentException("Invalid --phone-display");
    }

    /**
     * Little-endian ScreenDimensions payload (1170x2532, 460 dpi, 3.0f scale) inside
     * com.apple.MobileGestalt.plist when iOS built its cache at native 3x.
     */
    private static final byte[] HEALTHY_3X_SIG = {
        (byte) 0x92, 0x04, 0x00, 0x00,
        (byte) 0xe4, 0x09, 0x00, 0x00,
        (byte) 0xcc, 0x01, 0x00, 0x00,
        0x00, 0x00, 0x40, 0x40
    };

    static java.io.File gestaltCache(java.io.File root) {
        return new java.io.File(root, "private/var/containers/Shared/SystemGroup/"
                + "systemgroup.com.apple.mobilegestaltcache/Library/Caches/com.apple.MobileGestalt.plist");
    }

    /** True when MobileGestalt's cache already holds native 1170x2532@3.0 screen dimensions. */
    static boolean hasHealthy3xCache(java.io.File root) {
        java.io.File cache = gestaltCache(root);
        if (!cache.isFile() || cache.length() < HEALTHY_3X_SIG.length || cache.length() > 1024 * 1024)
            return false;
        byte[] buf = new byte[(int) cache.length()];
        try (java.io.InputStream in = new java.io.FileInputStream(cache)) {
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n < 0) break;
                off += n;
            }
            for (int i = 0; i <= off - HEALTHY_3X_SIG.length; i++) {
                boolean match = true;
                for (int j = 0; j < HEALTHY_3X_SIG.length; j++) {
                    if (buf[i + j] != HEALTHY_3X_SIG[j]) { match = false; break; }
                }
                if (match) return true;
            }
        } catch (java.io.IOException e) {
            return false;
        }
        return false;
    }

    static boolean clearGestaltCache(java.io.File root) {
        java.io.File cache = gestaltCache(root);
        return cache.delete() || !cache.exists();
    }

    // Keep the 3x MobileGestalt scale cache when switching down to 2x (v0.6-mt6993-wp8 behavior)
    // so 2x uses a smaller framebuffer without shrinking/crowding the UI. Still refresh the cache
    // when booting at 3x after a non-3x boot so stale 2x caches never get stuck.
    static boolean refreshScale(java.io.File root, int previous, int scale) {
        if (previous == scale || scale != 3) return true;
        return clearGestaltCache(root);
    }

    boolean standard() { return points == 390 && scale == 3; }
    String mode() { return width + "x" + height; }
}
