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

    final BroadcastReceiver screenOff = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { update(c); }
    };

    @Override public void onCreate() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("main", "Cover Saver", NotificationManager.IMPORTANCE_MIN));
        startForeground(1, new Notification.Builder(this, "main")
                .setSmallIcon(android.R.drawable.ic_menu_gallery)
                .setContentTitle("Screensaver follows current book").build());
        // Screen-off alone races the screensaver (it reads the file before our broadcast lands),
        // so primarily update the moment the reader touches its DB, i.e. when a book is opened.
        getContentResolver().registerContentObserver(Uri.parse(DB), true, dbChanged);
        registerReceiver(screenOff, new IntentFilter(Intent.ACTION_SCREEN_OFF));
        update(this);
    }

    final ContentObserver dbChanged = new ContentObserver(new Handler(Looper.getMainLooper())) {
        @Override public void onChange(boolean self) { update(CoverService.this); }
    };

    @Override public void onDestroy() {
        unregisterReceiver(screenOff);
        getContentResolver().unregisterContentObserver(dbChanged);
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
        @Override public void onReceive(Context c, Intent i) { start(c); }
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
