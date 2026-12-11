package dev.coversaver;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

/**
 * On every screen-off, copies the Boox reader's cached cover of the most recently opened book
 * over the file the built-in screensaver is set to show. The screensaver loads that path
 * ~2s after screen-off, so it always shows the current book.
 */
public class CoverService extends Service {
    static final String TAG = "CoverSaver";
    static final String DB = "content://com.onyx.content.database.ContentProvider/";
    // Must be selected once in Apps > Screensaver > Choose image (local tab).
    static final File OUT = new File("/storage/emulated/0/Screensaver/current_book.jpg");
    static String lastCover;
    static Context app;
    static final Handler main = new Handler(Looper.getMainLooper());
    // ponytail: 15s poll while the screen is on; sleeping within 15s of opening a new book can still show the old cover.
    static final Runnable poll = new Runnable() {
        @Override public void run() { update(app); main.postDelayed(this, 15_000); }
    };

    /**
     * Keeps the cover current for the life of the process. Process-level rather than tied to the service:
     * Boox background-restricts sideloaded apps on every boot, which blocks starting the service from the
     * boot receiver, but the receiver's process keeps running.
     * - DB observer: instant, but Android 11 holds it back while the process is "cached" (no service running).
     * - Poll while the screen is on: covers that case. Stops while asleep, so standby costs nothing.
     * - Screen-off: last-chance update (it can lose the race with the screensaver reading the file).
     */
    static synchronized void watch(Context c) {
        if (app != null) return;
        app = c.getApplicationContext();
        app.getContentResolver().registerContentObserver(Uri.parse(DB), true, new ContentObserver(main) {
            @Override public void onChange(boolean self) { update(app); }
        });
        IntentFilter screen = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        screen.addAction(Intent.ACTION_SCREEN_ON);
        app.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) {
                main.removeCallbacks(poll);
                if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) main.post(poll); else update(app);
            }
        }, screen);
        main.post(poll);
    }

    /** Foreground service only keeps the process from being killed; the work is in watch(). */
    @Override public void onCreate() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("main", "Cover Saver", NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "main")
                .setSmallIcon(android.R.drawable.ic_menu_gallery)
                .setContentTitle("Screensaver follows current book").build());
        watch(this);
    }

    @Override public int onStartCommand(Intent i, int f, int id) { return START_STICKY; }
    @Override public IBinder onBind(Intent i) { return null; }

    static void update(Context c) {
        try {
            // lastAccess is only written when a book is *closed*; updatedAt is bumped on open.
            // ponytail: updatedAt can also move on library rescans/sync; fine in practice, revisit if the wrong cover sticks.
            String book = first(c, "Metadata", "nativeAbsolutePath", "lastAccess IS NOT NULL", null, "updatedAt DESC");
            if (book == null) return;
            String cover = first(c, "Thumbnail", "_data", "originContentPath=? AND thumbnailKind='Original'", new String[]{book}, null);
            if (cover == null || (cover.equals(lastCover) && OUT.exists())) return;
            OUT.getParentFile().mkdirs();
            // write to a temp file then rename, so the screensaver never reads a half-written image
            File tmp = new File(OUT.getParentFile(), ".current_book.tmp");
            Files.copy(new File(cover).toPath(), tmp.toPath(), StandardCopyOption.REPLACE_EXISTING);
            Files.move(tmp.toPath(), OUT.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            lastCover = cover;
            Log.i(TAG, "screensaver <- " + book);
        } catch (Exception e) {
            Log.w(TAG, "update failed", e);
        }
    }

    static String first(Context c, String table, String col, String where, String[] args, String sort) {
        try (Cursor cur = c.getContentResolver().query(Uri.parse(DB + table), new String[]{col}, where, args, sort)) {
            return cur != null && cur.moveToFirst() ? cur.getString(0) : null;
        }
    }

    static void start(Context c) { c.startForegroundService(new Intent(c, CoverService.class)); }

    public static class Boot extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            // ponytail: without the service the process is a plain cached process, so Android may kill it
            // under memory pressure; it comes back on the next boot or when the app is opened.
            watch(c);
            try { start(c); } catch (RuntimeException e) { Log.w(TAG, "service blocked at boot, watching anyway", e); }
        }
    }

    /** Launcher icon: asks for storage access once, then starts the service. */
    public static class Launch extends Activity {
        static final String[] PERMS = {Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE};

        @Override protected void onCreate(Bundle b) {
            super.onCreate(b);
            if (granted()) done(); else requestPermissions(PERMS, 0);
        }

        @Override public void onRequestPermissionsResult(int code, String[] p, int[] r) { done(); }

        boolean granted() { return checkSelfPermission(PERMS[1]) == PackageManager.PERMISSION_GRANTED; }

        void done() {
            if (granted()) {
                start(this);
                Toast.makeText(this, "Cover Saver is running", Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, "Cover Saver needs storage access to work", Toast.LENGTH_LONG).show();
            }
            finish();
        }
    }
}
