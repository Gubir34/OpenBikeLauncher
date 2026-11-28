package tr.bisiklet.launcher;

import android.content.SharedPreferences;
import android.location.Location;
import android.os.SystemClock;

import java.util.ArrayList;

/**
 * Sürüş sayaçları (Yol/Süre/Maks/Tırmanış) ve yükseklik süzgeci (rakım, eğim).
 * MainActivity sürüş yokken, RideService sürüş sırasında kullanır; sayaçlar ortak SharedPreferences'ta durur.
 */
class Track {
    static final float CLIMB_STEP = 3f;   // bundan küçük yükselişler GPS gürültüsü sayılır
    static final double SLOPE_MIN_M = 40; // eğim en az bu kadar yolda hesaplanır

    // sayaçlar
    float tripM, maxKmh, climbM, rideMaxKmh;
    long movingMs;

    // son konum
    Location last;
    long lastFixAt;

    // yükseklik: kayan ortalama, eğim penceresi, histerezisli tırmanış
    final float[] altBuf = new float[10];
    int altN, altI;
    double alt = Double.NaN, climbRef = Double.NaN, distAll;
    float slope = Float.NaN;
    final ArrayList<double[]> win = new ArrayList<>(); // {toplam mesafe, yükseklik}

    void load(SharedPreferences p) {
        tripM = p.getFloat("trip", 0);
        maxKmh = p.getFloat("max", 0);
        movingMs = p.getLong("moving", 0);
        climbM = p.getFloat("climb", 0);
        rideMaxKmh = p.getFloat("rideMax", 0);
    }

    void save(SharedPreferences p) {
        p.edit().putFloat("trip", tripM).putFloat("max", maxKmh).putLong("moving", movingMs)
                .putFloat("climb", climbM).putFloat("rideMax", rideMaxKmh).apply();
    }

    void reset() {
        tripM = 0; maxKmh = 0; movingMs = 0; climbM = 0; rideMaxKmh = 0;
    }

    float avgKmh() { return movingMs > 0 ? tripM / (movingMs / 1000f) * 3.6f : 0; }

    /** altM: deniz seviyesine göre yükseklik, yoksa NaN. count: sayaçlar artsın mı. */
    void onLocation(Location l, double altM, boolean count) {
        long now = SystemClock.elapsedRealtime();
        float moved = 0;
        if (last != null && l.getAccuracy() < 25 && last.getAccuracy() < 25) {
            float d = last.distanceTo(l);
            if (l.hasSpeed() && l.getSpeed() > 0.8f && d < 200) { // durunca GPS kaymasını sayma
                moved = d;
                if (count) {
                    tripM += d;
                    long dt = now - lastFixAt;
                    if (dt < 5000) movingMs += dt;
                }
            }
        }
        last = l;
        lastFixAt = now;
        float kmh = l.hasSpeed() ? l.getSpeed() * 3.6f : 0;
        if (count && l.getAccuracy() < 25 && kmh < 120) {
            if (kmh > maxKmh) maxKmh = kmh;
            if (kmh > rideMaxKmh) rideMaxKmh = kmh;
        }
        onAltitude(altM, moved, count);
    }

    void onAltitude(double a, float moved, boolean count) {
        if (Double.isNaN(a)) return;
        altBuf[altI] = (float) a;
        altI = (altI + 1) % altBuf.length;
        if (altN < altBuf.length) altN++;
        double sum = 0;
        for (int i = 0; i < altN; i++) sum += altBuf[i];
        alt = sum / altN;
        if (altN < 5) return; // ortalama oturana kadar eğim/tırmanış yok

        if (moved > 0) {
            distAll += moved;
            win.add(new double[]{distAll, alt});
            // en eski nokta, SLOPE_MIN_M kadar geride kalan en yeni nokta olsun
            while (win.size() > 2 && distAll - win.get(1)[0] >= SLOPE_MIN_M) win.remove(0);
            double[] o = win.get(0);
            double span = distAll - o[0];
            if (span >= SLOPE_MIN_M) slope = (float) ((alt - o[1]) / span * 100);
        }

        if (Double.isNaN(climbRef)) climbRef = alt;
        if (alt > climbRef + CLIMB_STEP) {
            if (count && moved > 0) climbM += alt - climbRef;
            climbRef = alt;
        } else if (alt < climbRef - CLIMB_STEP) {
            climbRef = alt;
        }
    }
}
