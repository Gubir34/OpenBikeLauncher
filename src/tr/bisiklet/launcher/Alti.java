package tr.bisiklet.launcher;

import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.altitude.AltitudeConverter;
import android.os.Build;
import android.os.Handler;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Yükseklik kaynağı. GPS yüksekliğini Android 14'ün AltitudeConverter'ı ile deniz seviyesine çevirir
 * (olmazsa ham GPS yüksekliği). Barometre varsa ondan gelen yüksekliği GPS'e yavaşça hizalayıp onu kullanır.
 */
class Alti implements SensorEventListener {
    interface Cb { void alt(Location l, double mslM); }

    final Context ctx;
    final SensorManager sm;
    final Sensor baro;
    final ExecutorService ex = Executors.newSingleThreadExecutor();
    volatile float baroAlt = Float.NaN;
    double offset = Double.NaN; // yalnızca ex iş parçacığında
    Object conv;                // AltitudeConverter (API 34+)

    Alti(Context c) {
        ctx = c.getApplicationContext();
        sm = (SensorManager) c.getSystemService(Context.SENSOR_SERVICE);
        baro = sm.getDefaultSensor(Sensor.TYPE_PRESSURE);
    }

    void start() { if (baro != null) sm.registerListener(this, baro, SensorManager.SENSOR_DELAY_NORMAL); }

    void stop() {
        if (baro != null) sm.unregisterListener(this);
        baroAlt = Float.NaN;
    }

    /** l'nin yüksekliğini arka planda bulur, sonucu h'nin iş parçacığında cb'ye verir. */
    void resolve(Location l, Handler h, Cb cb) {
        ex.execute(() -> {
            double gps = Double.NaN;
            if (l.hasAltitude() && (!l.hasVerticalAccuracy() || l.getVerticalAccuracyMeters() < 30)) {
                gps = l.getAltitude();
                if (Build.VERSION.SDK_INT >= 34) {
                    try {
                        if (conv == null) conv = new AltitudeConverter();
                        ((AltitudeConverter) conv).addMslAltitudeToLocation(ctx, l);
                        if (l.hasMslAltitude()) gps = l.getMslAltitudeMeters();
                    } catch (Throwable ignored) { } // ham GPS yüksekliği kalır
                }
            }
            double out = gps;
            float b = baroAlt;
            if (!Float.isNaN(b)) {
                if (!Double.isNaN(gps)) offset = Double.isNaN(offset) ? gps - b : offset + 0.02 * ((gps - b) - offset);
                out = Double.isNaN(offset) ? Double.NaN : b + offset;
            }
            final double r = out;
            h.post(() -> cb.alt(l, r));
        });
    }

    @Override public void onSensorChanged(SensorEvent e) {
        baroAlt = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, e.values[0]);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }
}
