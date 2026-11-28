package tr.bisiklet.launcher;

import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Open-Meteo'dan (API anahtarı gerekmez) anlık sıcaklık, rüzgar ve önümüzdeki saatin yağış olasılığı.
 * Sonuç SharedPreferences'ta saklanır; çevrimdışıyken de yaşıyla birlikte gösterilir.
 */
class Weather {
    static final long REFRESH_MS = 20 * 60000L, RETRY_MS = 5 * 60000L;

    float tempC = Float.NaN, windKmh, windFromDeg;
    int rainPct = -1;
    long at; // epoch ms, 0 = hiç alınmadı

    void load(SharedPreferences p) {
        at = p.getLong("wAt", 0);
        tempC = p.getFloat("wT", Float.NaN);
        rainPct = p.getInt("wR", -1);
        windKmh = p.getFloat("wWs", 0);
        windFromDeg = p.getFloat("wWd", 0);
    }

    void save(SharedPreferences p) {
        p.edit().putLong("wAt", at).putFloat("wT", tempC).putInt("wR", rainPct)
                .putFloat("wWs", windKmh).putFloat("wWd", windFromDeg).apply();
    }

    boolean has() { return at > 0; }

    /** Ağ isteği; ana iş parçacığında çağırma. Konum ~1 km'ye yuvarlanarak gönderilir. */
    static Weather fetch(double lat, double lon) throws Exception {
        URL u = new URL(String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?latitude=%.2f&longitude=%.2f"
                + "&current=temperature_2m,wind_speed_10m,wind_direction_10m&hourly=precipitation_probability"
                + "&forecast_hours=2&wind_speed_unit=kmh&timezone=auto", lat, lon));
        HttpURLConnection c = (HttpURLConnection) u.openConnection();
        c.setConnectTimeout(10000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", "OpenBikeLauncher");
        try {
            if (c.getResponseCode() != 200) throw new Exception("HTTP " + c.getResponseCode());
            InputStream in = c.getInputStream();
            ByteArrayOutputStream bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            for (int n; (n = in.read(buf)) > 0; ) bo.write(buf, 0, n);
            JSONObject j = new JSONObject(bo.toString("UTF-8"));
            JSONObject cur = j.getJSONObject("current");
            Weather w = new Weather();
            w.tempC = (float) cur.getDouble("temperature_2m");
            w.windKmh = (float) cur.getDouble("wind_speed_10m");
            w.windFromDeg = (float) cur.getDouble("wind_direction_10m");
            JSONArray pp = j.getJSONObject("hourly").getJSONArray("precipitation_probability");
            int r = -1;
            for (int i = 0; i < pp.length(); i++) if (!pp.isNull(i)) r = Math.max(r, pp.getInt(i)); // bu saat + sonraki saat
            w.rainPct = r;
            w.at = System.currentTimeMillis();
            return w;
        } finally {
            c.disconnect();
        }
    }

    static final String[] COMPASS = {"K", "KD", "D", "GD", "G", "GB", "B", "KB"};

    static String compass(float deg) { return COMPASS[Math.round(((deg % 360) + 360) % 360 / 45f) % 8]; }

    /** Rüzgarın sürüş yönüne göre nereden estiği; bearing NaN ise pusula yönü. */
    static String relative(float windFrom, float bearing) {
        if (Float.isNaN(bearing)) return compass(windFrom) + "'DEN";
        float rel = ((windFrom - bearing) % 360 + 540) % 360 - 180; // -180..180, 0 = tam karşıdan
        float a = Math.abs(rel);
        if (a <= 45) return "KARŞIDAN";
        if (a >= 135) return "ARKADAN";
        return rel < 0 ? "SOLDAN" : "SAĞDAN";
    }
}
