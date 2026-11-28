package tr.bisiklet.launcher;

import android.content.SharedPreferences;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.os.SystemClock;

/** Hız eşiği aşılınca bip; en fazla 10 sn'de bir. MainActivity ve RideService aynı fix için çağırsa da tek bip çalar. */
class SpeedAlert {
    static final long REPEAT_MS = 10000;
    static long lastBeep;
    static ToneGenerator tg;

    static boolean on(SharedPreferences p) { return p.getBoolean("alertOn", false); }

    static int limit(SharedPreferences p) {
        try { return Math.max(1, Integer.parseInt(p.getString("alertKmh", "35"))); } catch (Exception e) { return 35; }
    }

    static boolean over(SharedPreferences p, float kmh) { return on(p) && kmh > limit(p); }

    /** Ana iş parçacığından çağır. */
    static void check(SharedPreferences p, float kmh, float accuracyM) {
        if (accuracyM > 25 || !over(p, kmh)) return;
        long now = SystemClock.elapsedRealtime();
        if (lastBeep != 0 && now - lastBeep < REPEAT_MS) return;
        lastBeep = now;
        beep(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 700);
    }

    static void beep(int tone, int ms) {
        try {
            if (tg == null) tg = new ToneGenerator(AudioManager.STREAM_ALARM, 90);
            tg.startTone(tone, ms);
        } catch (RuntimeException ignored) { } // ses donanımı meşgul
    }
}
