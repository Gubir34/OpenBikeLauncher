package tr.bisiklet.launcher;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;

/**
 * Sürüş sürerken (ekran kapalı ya da başka uygulama açıkken de) Yol/Süre/Ort/Maks sayaçlarını tutan ön plan servisi.
 * Değerleri MainActivity ile ortak SharedPreferences'a ("p") yazar; MainActivity bunları saniyede bir okur.
 */
public class RideService extends Service implements LocationListener {
    static final String CH = "ride", RESET = "tr.bisiklet.launcher.RESET";
    static final int NID = 1;
    static volatile boolean running;

    SharedPreferences prefs;
    LocationManager lm;
    NotificationManager nm;
    Location last;
    long lastFixAt, movingMs;
    float tripM, maxKmh;
    String shown;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        prefs = getSharedPreferences("p", MODE_PRIVATE);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CH, "Sürüş", NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Sürüş sırasında yol ve süre");
        ch.setShowBadge(false);
        nm.createNotificationChannel(ch);
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        if (!running) load();
        if (i != null && RESET.equals(i.getAction())) {
            tripM = 0; maxKmh = 0; movingMs = 0;
            save();
        }
        try {
            startForeground(NID, note(text()), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
        } catch (Exception e) { // izin yok ya da arka plandan yeniden başlatıldı: ekran açılınca MainActivity tekrar dener
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!prefs.getBoolean("ride", false)
                || checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            stopSelf();
            return START_NOT_STICKY;
        }
        if (!running) {
            try {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
                running = true;
            } catch (Exception e) {
                stopSelf();
                return START_NOT_STICKY;
            }
        }
        return START_STICKY;
    }

    @Override public void onDestroy() {
        if (running) {
            lm.removeUpdates(this);
            save();
        }
        running = false;
        stopForeground(STOP_FOREGROUND_REMOVE);
        super.onDestroy();
    }

    void load() {
        tripM = prefs.getFloat("trip", 0);
        maxKmh = prefs.getFloat("max", 0);
        movingMs = prefs.getLong("moving", 0);
    }

    void save() {
        prefs.edit().putFloat("trip", tripM).putFloat("max", maxKmh).putLong("moving", movingMs).apply();
    }

    String text() {
        long min = movingMs / 60000;
        return String.format(MainActivity.TR, "Sürüş: %.1f km · %d:%02d", tripM / 1000f, min / 60, min % 60);
    }

    Notification note(String t) {
        PendingIntent pi = PendingIntent.getActivity(this, 0,
                new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE);
        shown = t;
        return new Notification.Builder(this, CH)
                .setSmallIcon(android.R.drawable.ic_menu_mylocation)
                .setContentTitle(t)
                .setContentText("Bisiklet · sayaç arka planda çalışıyor")
                .setContentIntent(pi)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                .build();
    }

    // Sayma kuralları MainActivity.onLocationChanged ile aynı.
    @Override public void onLocationChanged(Location l) {
        long now = SystemClock.elapsedRealtime();
        if (last != null && l.getAccuracy() < 25 && last.getAccuracy() < 25) {
            float d = last.distanceTo(l);
            if (l.hasSpeed() && l.getSpeed() > 0.8f && d < 200) { // durunca GPS kaymasını sayma
                tripM += d;
                long dt = now - lastFixAt;
                if (dt < 5000) movingMs += dt;
            }
        }
        last = l;
        lastFixAt = now;
        float kmh = l.hasSpeed() ? l.getSpeed() * 3.6f : 0;
        if (l.getAccuracy() < 25 && kmh > maxKmh && kmh < 120) maxKmh = kmh;
        save();
        String t = text();
        if (!t.equals(shown)) nm.notify(NID, note(t));
    }

    @Override public void onStatusChanged(String s, int st, Bundle e) { }
    @Override public void onProviderEnabled(String s) { }
    @Override public void onProviderDisabled(String s) { }
}
