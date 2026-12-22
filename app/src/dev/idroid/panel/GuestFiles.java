// SPDX-License-Identifier: GPL-3.0-or-later

package dev.idroid.panel;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * This project's own files for iOS's side that the package carries as assets and puts into
 * the root at every boot, so that they are always of the package's build: the speaker's
 * driver (guest/audio, scripts/build-audio.sh), which scripts/install-audio.sh puts there
 * from a computer, the installer and DNS daemons, and the optional camera provider.
 * The app also installs the managed preference for an 8-bit framebuffer.
 */
final class GuestFiles {
    private static final String TAG = "iDroid";

    private GuestFiles() { }

    static final String LOW_MEMORY = "low-memory-mode";
    /**
     * Legacy labels from earlier experiments — always healed out of disabled.plist so upgrading
     * never leaves stale entries behind.
     */
    private static final String[] ALWAYS_KEEP_DAEMONS = {
        "com.apple.chronod", "com.apple.assistantd", "com.apple.assistant_service",
        "com.apple.assistant_cdmd", "com.apple.siriinferenced", "com.apple.photoanalysisd",
        "com.apple.cloudphotod", "com.apple.mediaanalysisd.service",
        "com.apple.GenerativeFunctions.agentstored", "com.apple.aeroml.intentrecommend.intentrecommendd",
        "com.apple.Archetype.textcontextd", "com.apple.knowledgeconstructiond",
        "com.apple.biomesyncd", "com.apple.hybridsearchd", "com.apple.searchtoold",
        "com.apple.bird", "com.apple.CloudSettingsSyncAgent", "com.apple.SafariBookmarksSyncAgent",
        "com.apple.SecureBackupDaemon", "com.apple.EscrowSecurityAlert",
        "com.apple.appleaccounttransparencyd", "com.apple.ckdiscretionaryd",
        "com.apple.cksharingmanagementd", "com.apple.cloudos.meshnetd", "com.apple.SyncAgent",
        "com.apple.AppSSODaemon", "com.apple.appstorecomponentsd", "com.apple.applicensedeliveryd",
        "com.apple.appplaceholdersyncd", "com.apple.Maps.mapssyncd", "com.apple.Maps.pushdaemon",
        "com.apple.bookdatastored", "com.apple.Safari.SafeBrowsing.Service",
        "com.apple.Safari.passwordbreachd", "com.apple.CarPlayApp", "com.apple.airplayd",
        "com.apple.cmio.ContinuityCaptureAgent", "com.apple.continuitycaptured",
        "com.apple.companiond", "com.apple.companion_proxy", "com.apple.arkitd",
        "com.apple.biometrickitd.pearl", "com.apple.avatarsd", "com.apple.alwaysonexclavesd",
        "com.apple.aned", "com.apple.GameController.gamecontrollerd",
        "com.apple.CallHistorySyncHelper", "com.apple.callhistoryd", "com.apple.callintelligenced",
        "com.apple.avconferenced", "com.apple.carrierutilitiesd", "com.apple.cellularcertd",
        "com.apple.ap.promotedcontentd", "com.apple.attributionkitd",
        "com.apple.appinstallationmetricsd", "com.apple.OTATaskingAgent", "com.apple.betaenrollmentd",
        "com.apple.PerformanceTrace.ptpassivecollectiond", "com.apple.aggregated.addaily",
        "com.apple.ProxiedCrashCopier.ProxyingDevice", "com.apple.crash_mover",
        "com.apple.ReportMemoryException", "com.apple.ReportSystemMemory",
        "com.apple.IOAccelMemoryInfoCollector", "com.apple.SiriTTSTrainingAgent",
        "com.apple.ciphermld", "com.apple.anomalydetectiond",
    };

    /**
     * Actually-resident, unused iOS daemons measured via /proc RSS (~1.19 GB combined)
     * that are not in fwprep's core or re-enabled lists.
     */
    private static final String[] LOW_MEMORY_DAEMONS = {
        "com.apple.geod",
        "com.apple.replayd",
        "com.apple.mobilerepaird",
        "com.apple.safetyalertsd",
        "com.apple.sleepd",
        "com.apple.momentsd",
        "com.apple.tipsd",
    };

    static boolean lowMemory(Context c) {
        return c.getSharedPreferences("panel", Context.MODE_PRIVATE).getBoolean(LOW_MEMORY, false);
    }

    static void setLowMemory(Context c, boolean on) {
        c.getSharedPreferences("panel", Context.MODE_PRIVATE).edit().putBoolean(LOW_MEMORY, on).apply();
    }

    static void install(Context c, File root, boolean enableCamera) {
        Device device = Device.current(c);
        if (device == Device.MAC) {
            copy(c, "assets/audio-mac/iDroidAudio.driver/", new File(root, "Library/Audio/Plug-Ins/HAL/iDroidAudio.driver"));
            copy(c, "assets/daemons-mac/", new File(root, "usr/libexec"));
            daemonJobs(c, root);
            timeZone(root, device);
            registry(c, root);
            return;
        }
        if (!device.ios()) {  // the daemons and the driver are built for iOS
            // fwprep's part of an update all the same: its daemon lists and the cache's code
            // patches for a root an older build prepared (iDroid's own jobs it leaves out there).
            daemonJobs(c, root);
            registry(c, root);
            return;
        }
        copy(c, "assets/audio/iDroidAudio.driver/", new File(root, "Library/Audio/Plug-Ins/HAL/iDroidAudio.driver"));
        copy(c, "assets/daemons/", new File(root, "usr/libexec"));
        daemonJobs(c, root);
        applyLowMemoryDaemons(root, lowMemory(c));
        installWallpaperPngOverlay(root);
        pruneZeroWallpaperSnapshots(root);
        shallowFramebuffer(root);
        timeZone(root, device);
        registry(c, root);
        if (enableCamera) camera(c, root);
    }

    /**
     * Write the private shared-cache overlay (#2806 + #1815) so:
     * - saving a custom photo wallpaper uses PNG/JPEG instead of failing on missing HEVC (-12782),
     * - _FBSSnapshot (0x1a88b49dc) requests standard 8-bit gamut instead of P3 2-plane 'b3a8'
     *   which leaves all-zero ASTC wallpaper snapshots (decoded as solid magenta #FF00FF on Mali).
     * loader.cpp validates the exact iOS 27.2.1 phone dyld cache UUID before applying.
     */
    private static void installWallpaperPngOverlay(File root) {
        final String payload =
                "uuid 2031cc2ca338374fac86d04d7e4b2b5c\n"
                + "1a88b49dc 52800002\n"
                + "1c60b3dc0 b00d5948\n"
                + "1c60b3dc4 91338108\n"
                + "1b41a920c f0165188\n"
                + "1b41a9210 91338108\n"
                + "1b41b2820 911e8108\n"
                + "1b41b2640 911e8108\n"
                + "end\n";
        final String[] dirs = {
                "System/Cryptexes/OS/System/Library/Caches/com.apple.dyld",
                "System/Library/Caches/com.apple.dyld",
        };
        for (String rel : dirs) {
            File dir = new File(root, rel);
            if (!new File(dir, "dyld_shared_cache_arm64e").isFile()) continue;
            File out = new File(dir, "idroid-always");
            try (OutputStream os = new FileOutputStream(out)) {
                os.write(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            } catch (IOException e) {
                Log.w(TAG, "cannot write " + out, e);
            }
            return;
        }
    }

    /**
     * Remove previously cached all-zero RuntimeSnapshot-*.atx files written before #1815 so
     * PosterBoard regenerates valid home/lock wallpaper snapshots on next boot instead of
     * displaying Mali's solid-magenta ASTC error blocks.
     */
    private static void pruneZeroWallpaperSnapshots(File root) {
        File configs = new File(root, "private/var/mobile/Library/Application Support/"
                + "PRBPosterExtensionDataStore/61/Extensions/"
                + "com.apple.PhotosUIPrivate.PhotosPosterProvider/configurations");
        File[] items = configs.listFiles();
        if (items == null) return;
        for (File item : items) {
            File[] versions = new File(item, "versions").listFiles();
            if (versions == null) continue;
            for (File ver : versions) {
                File[] files = ver.listFiles();
                if (files == null) continue;
                for (File f : files) {
                    if (!f.isFile() || !f.getName().endsWith(".atx")) continue;
                    if (isZeroAtx(f)) {
                        if (f.delete()) Log.i(TAG, "Pruned zero ATX wallpaper snapshot: " + f.getName());
                    }
                }
            }
        }
    }

    private static boolean isZeroAtx(File f) {
        if (f.length() < 512) return false;
        byte[] buf = new byte[512];
        try (InputStream in = new FileInputStream(f)) {
            int n = 0;
            while (n < buf.length) {
                int r = in.read(buf, n, buf.length - n);
                if (r < 0) return false;
                n += r;
            }
        } catch (IOException e) {
            return false;
        }
        if (buf[0] != 'A' || buf[1] != 'A' || buf[2] != 'P' || buf[3] != 'L') return false;
        for (int i = 256; i < 512; i++) {
            if (buf[i] != 0) return false;
        }
        return true;
    }

    private static void camera(Context c, File root) {
        File staging = new File(c.getFilesDir(), "camera-provider");
        if (copy(c, "assets/camera/", staging) == 0) return;
        try {
            // With a "Back Ultra Wide Camera": the back camera at its widest zoom (0.6x on a Galaxy S24 Ultra).
            org.json.JSONObject lenses = CameraLink.capabilities(c);
            File inventory = new File(c.getFilesDir(), "camera-capabilities.json");
            android.util.AtomicFile file = new android.util.AtomicFile(inventory);
            FileOutputStream out = file.startWrite();
            try {
                out.write(lenses.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                file.finishWrite(out);
            } catch (IOException e) {
                file.failWrite(out);
                throw e;
            }
            if (lenses.length() == 0) return;
            File fwprep = new File(c.getApplicationInfo().nativeLibraryDir, "libfwprep.so");
            Process p = new ProcessBuilder(fwprep.getPath(), "camera", root.getPath(),
                    new File(staging, "ISP.mediacapture").getPath(), inventory.getPath())
                    .redirectErrorStream(true)
                    .redirectOutput(new File(c.getFilesDir(), "fwprep-camera.log")).start();
            if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) {
                p.destroyForcibly();
                Log.w(TAG, "Camera preparation timed out");
            } else if (p.exitValue() != 0) Log.w(TAG, "Camera preparation failed (files/fwprep-camera.log)");
        } catch (IOException | android.hardware.camera2.CameraAccessException | org.json.JSONException | SecurityException e) {
            Log.w(TAG, "Cannot prepare camera", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Follow Android's time zone. /var/db/timezone/localtime names the zone, as the firmware's
     * own Settings writes it (a link into /var/db/timezone/zoneinfo, which tzinit points at the
     * system's zone data). `fwprep data` makes a Data volume with UTC there; without this the
     * status bar's clock is the phone's less its offset from UTC. Set at every boot, so that a
     * zone Android changed to while the guest was off holds at the next. A zone the firmware's data
     * does not have leaves the link as it is.
     */
    private static void timeZone(File root, Device device) {
        String zone = java.util.TimeZone.getDefault().getID();
        if (!zone.matches("[A-Za-z0-9_+-]+(/[A-Za-z0-9_+-]+)*")) return;
        if (!new File(root, "usr/share/zoneinfo.default/" + zone).isFile()) {
            Log.w(TAG, "Guest zone data has no " + zone + ": its time zone stays as it is");
            return;
        }
        String target = "/var/db/timezone/zoneinfo/" + zone;
        setTimeZoneLink(new File(root, "private/var/db/timezone/localtime"), target);
        // macOS seeds /etc/localtime as a separate link directly to US/Pacific.
        // The menu bar and date read that link even when the one above is current.
        if (device == Device.MAC) setTimeZoneLink(new File(root, "private/etc/localtime"), target);
    }

    private static void setTimeZoneLink(File link, String target) {
        try {
            if (target.equals(android.system.Os.readlink(link.getPath()))) return;
        } catch (android.system.ErrnoException e) {
            // No link yet, or not a link: made below.
        }
        try {
            File fresh = new File(link.getPath() + ".new");
            fresh.delete();
            link.getParentFile().mkdirs();
            android.system.Os.symlink(target, fresh.getPath());
            android.system.Os.rename(fresh.getPath(), link.getPath());
        } catch (android.system.ErrnoException e) {
            Log.w(TAG, "cannot set guest time zone at " + link, e);
        }
    }

    /**
     * The IOKit registry of this build's fwprep: `fwprep registry -root` makes it again when an
     * older one made it, from the device tree the root keeps, or, in a root installed before
     * it kept one, from the download's or by updating the existing registry in place.
     */
    private static void registry(Context c, File root) {
        File fwprep = new File(c.getApplicationInfo().nativeLibraryDir, "libfwprep.so");
        if (!fwprep.exists()) return;
        File tree = new File(FirmwareDownload.dir(c), Device.current(c).deviceTree());
        java.util.List<String> cmd = new java.util.ArrayList<>(
                Arrays.asList(fwprep.getPath(), "registry", "-root", root.getPath()));
        if (tree.exists()) cmd.add(tree.getPath());
        try {
            Process p = new ProcessBuilder(cmd)
                    .redirectErrorStream(true)
                    .redirectOutput(new File(root.getParentFile(), "fwprep-registry.log"))
                    .start();
            if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) p.destroy();
            else if (p.exitValue() != 0) Log.w(TAG, "fwprep registry failed (files/fwprep-registry.log)");
        } catch (IOException e) {
            Log.w(TAG, "cannot make the registry again", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Core Animation composites into an 8-bit framebuffer: a managed preference of the user,
     * CAEnableDeepFramebuffer false, which `fwprep data` writes into a Data volume it makes, and
     * this into one made before. Without it the firmware's display (extended colour) gets a
     * deep framebuffer, RGB10A8_2P_XR10 with its alpha in a plane of its own, whose pipelines
     * read that plane in place, which a GPU without VK_EXT_attachment_feedback_loop_layout
     * cannot (backboardd aborts), and whose 10-bit words the display shows as 8-bit ones.
     * A file there with the key is left as it is.
     */
    private static void shallowFramebuffer(File root) {
        File f = new File(root, "private/var/Managed Preferences/mobile/.GlobalPreferences.plist");
        String key = "CAEnableDeepFramebuffer";
        try {
            if (f.exists() && new String(readAll(f), java.nio.charset.StandardCharsets.ISO_8859_1).contains(key)) return;
            if (!f.getParentFile().isDirectory() && !f.getParentFile().mkdirs()) throw new IOException("no " + f.getParent());
            String plist = "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                    + "<!DOCTYPE plist PUBLIC \"-//Apple//DTD PLIST 1.0//EN\" \"http://www.apple.com/DTDs/PropertyList-1.0.dtd\">\n"
                    + "<plist version=\"1.0\">\n<dict>\n\t<key>" + key + "</key>\n\t<false/>\n</dict>\n</plist>\n";
            File fresh = new File(f.getPath() + ".new");
            try (OutputStream out = new FileOutputStream(fresh)) {
                out.write(plist.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            fresh.setReadable(true, false);
            if (!fresh.renameTo(f)) throw new IOException("cannot put " + f + " in place");
        } catch (IOException e) {
            Log.w(TAG, "cannot set the framebuffer's depth", e);
        }
    }

    /**
     * fwprep owns the job cache, which a firmware install replaces: `fwprep job` decides what
     * a root needs (an older prune version, a missing stamp, iDroid's jobs, the guest daemons
     * present) and changes nothing where it is current, so it runs before every boot.
     */
    /**
     * Toggles non-essential memory-heavy iOS daemons (Today View / Widget host chronod, photo/media
     * background analyzers, Siri inference, search indexers) in launchd's XML disabled.plist.
     * Turning the mode off cleanly removes only these entries.
     */
    private static void applyLowMemoryDaemons(File root, boolean enabled) {
        File f = new File(root, "private/var/db/com.apple.xpc.launchd/disabled.plist");
        if (!f.isFile()) return;
        try {
            String xml = new String(readAll(f), java.nio.charset.StandardCharsets.UTF_8);
            int closeDict = xml.lastIndexOf("</dict>");
            if (closeDict < 0) return;
            String updated = xml;
            // Always heal required daemons (chronod, assistantd, photoanalysisd) so Today View never hangs.
            for (String keep : ALWAYS_KEEP_DAEMONS) {
                String regex = "(?m)^[ \\t]*<key>" + java.util.regex.Pattern.quote(keep)
                        + "</key>\\r?\\n[ \\t]*<true/>\\r?\\n?";
                updated = updated.replaceAll(regex, "");
            }
            if (enabled) {
                int insertAt = updated.lastIndexOf("</dict>");
                if (insertAt < 0) return;
                StringBuilder add = new StringBuilder();
                for (String key : LOW_MEMORY_DAEMONS) {
                    String tag = "<key>" + key + "</key>";
                    if (!updated.contains(tag)) {
                        add.append("\t\t").append(tag).append("\n\t\t<true/>\n");
                    }
                }
                if (add.length() > 0) {
                    updated = updated.substring(0, insertAt) + add + updated.substring(insertAt);
                }
                if (updated.equals(xml)) return;
            } else {
                for (String key : LOW_MEMORY_DAEMONS) {
                    String regex = "(?m)^[ \\t]*<key>" + java.util.regex.Pattern.quote(key)
                            + "</key>\\r?\\n[ \\t]*<true/>\\r?\\n?";
                    updated = updated.replaceAll(regex, "");
                }
                if (updated.equals(xml)) return;
            }
            File fresh = new File(f.getPath() + ".new");
            try (OutputStream out = new FileOutputStream(fresh)) {
                out.write(updated.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            fresh.setReadable(true, false);
            if (!fresh.renameTo(f)) throw new IOException("cannot update " + f);
            Log.i(TAG, "Low-memory daemons " + (enabled ? "disabled" : "restored") + " in disabled.plist");
        } catch (IOException e) {
            Log.w(TAG, "cannot update launchd disabled.plist for low-memory mode", e);
        }
    }

    private static void daemonJobs(Context c, File root) {
        if (!new File(root, "System/Library/xpc/launchd.plist").exists()
                && !new File(root, "System/Library/xpc/launchd.plist.orig").exists()) return;
        try {
            File fwprep = new File(c.getApplicationInfo().nativeLibraryDir, "libfwprep.so");
            if (!fwprep.exists()) {
                Log.w(TAG, "no fwprep in this build: cannot register guest daemons");
                return;
            }
            Process p = new ProcessBuilder(fwprep.getPath(), "job", "-root", root.getPath())
                    .redirectErrorStream(true)
                    .redirectOutput(new File(root.getParentFile(), "fwprep-job.log"))
                    .start();
            if (!p.waitFor(30, java.util.concurrent.TimeUnit.SECONDS)) p.destroy();
            else if (p.exitValue() != 0) Log.w(TAG, "fwprep job failed (files/fwprep-job.log)");
        } catch (IOException e) {
            Log.w(TAG, "cannot register guest daemons", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Applies exact POSIX permissions (e.g. 0755 or 0644), propagating errors as IOException. */
    static void chmod(File f, int mode) throws IOException {
        try {
            android.system.Os.chmod(f.getPath(), mode);
        } catch (android.system.ErrnoException e) {
            throw new IOException("chmod " + Integer.toOctalString(mode) + " " + f, e);
        }
    }

    /**
     * The package's files under `prefix` into `to`, where they differ; none: nothing.
     * Returns how many files the package has there (0 also when it cannot be read).
     */
    static int copy(Context c, String prefix, File to) {
        try {
            return BundleAssets.install(
                    new File(c.getApplicationInfo().sourceDir), prefix, to, true, GuestFiles::chmod);
        } catch (IOException e) {
            Log.w(TAG, "cannot install " + prefix, e);
            return 0;
        }
    }

    // An APK built without the iOS SDK has no bundled files to update.
    static boolean differs(Context c, String prefix, File installed) throws IOException {
        try (ZipFile apk = new ZipFile(c.getApplicationInfo().sourceDir)) {
            for (Enumeration<? extends ZipEntry> all = apk.entries(); all.hasMoreElements(); ) {
                ZipEntry e = all.nextElement();
                if (e.isDirectory() || !e.getName().startsWith(prefix)) continue;
                File file = new File(installed, e.getName().substring(prefix.length()));
                if (!file.isFile() || file.length() != e.getSize()) return true;
                try (InputStream in = apk.getInputStream(e)) {
                    if (!Arrays.equals(readAll(in), readAll(file))) return true;
                }
            }
        }
        return false;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream all = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        for (int n; (n = in.read(buf)) > 0; ) all.write(buf, 0, n);
        return all.toByteArray();
    }

    private static byte[] readAll(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in);
        }
    }
}
