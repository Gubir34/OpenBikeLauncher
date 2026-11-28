package tr.bisiklet.launcher;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/** Sürüş geçmişi: her Başlat–Durdur bir kayıt; filesDir/rides.json içinde, eskiden yeniye. */
class History {
    static class Ride {
        long start, end, movingMs;
        float m, maxKmh, climbM;

        float avgKmh() { return movingMs > 0 ? m / (movingMs / 1000f) * 3.6f : 0; }
    }

    static File file(Context c) { return new File(c.getFilesDir(), "rides.json"); }

    static List<Ride> load(Context c) {
        List<Ride> out = new ArrayList<>();
        try {
            File f = file(c);
            if (f.exists()) {
                byte[] b = new byte[(int) f.length()];
                try (FileInputStream in = new FileInputStream(f)) {
                    int n = 0;
                    while (n < b.length) { int r = in.read(b, n, b.length - n); if (r < 0) break; n += r; }
                }
                JSONArray a = new JSONArray(new String(b, StandardCharsets.UTF_8));
                for (int i = 0; i < a.length(); i++) {
                    JSONObject o = a.getJSONObject(i);
                    Ride r = new Ride();
                    r.start = o.getLong("start");
                    r.end = o.getLong("end");
                    r.m = (float) o.getDouble("m");
                    r.movingMs = o.getLong("movingMs");
                    r.maxKmh = (float) o.getDouble("maxKmh");
                    r.climbM = (float) o.optDouble("climbM", 0);
                    out.add(r);
                }
            }
        } catch (Exception ignored) { } // bozuk dosya: boş geçmiş
        if (Debug.has(c, "history-demo")) out.addAll(demo());
        return out;
    }

    static boolean save(Context c, List<Ride> rides) {
        try {
            JSONArray a = new JSONArray();
            for (Ride r : rides) {
                if (r.start < 0) continue; // demo kaydı
                JSONObject o = new JSONObject();
                o.put("start", r.start).put("end", r.end).put("m", r.m).put("movingMs", r.movingMs)
                        .put("maxKmh", r.maxKmh).put("climbM", r.climbM);
                a.put(o);
            }
            File tmp = new File(c.getFilesDir(), "rides.json.tmp");
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                out.write(a.toString().getBytes(StandardCharsets.UTF_8));
                out.getFD().sync();
            }
            return tmp.renameTo(file(c));
        } catch (Exception e) {
            return false;
        }
    }

    static boolean add(Context c, Ride r) {
        List<Ride> all = load(c);
        all.add(r);
        return save(c, all);
    }

    /** Son 7 günün (bugün en sonda) günlük km toplamı. */
    static float[] last7Km(List<Ride> rides, long now) {
        float[] km = new float[7];
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0);
        cal.add(Calendar.DAY_OF_YEAR, -6);
        long day0 = cal.getTimeInMillis();
        for (Ride r : rides) {
            long st = Math.abs(r.start);
            if (st < day0) continue;
            Calendar rc = Calendar.getInstance();
            rc.setTimeInMillis(st);
            int d = (int) Math.round((startOfDay(rc) - day0) / 86400000.0); // yaz saati kaymasına dayanıklı
            if (d >= 0 && d < 7) km[d] += r.m / 1000f;
        }
        return km;
    }

    static long startOfDay(Calendar c) {
        Calendar x = (Calendar) c.clone();
        x.set(Calendar.HOUR_OF_DAY, 0); x.set(Calendar.MINUTE, 0); x.set(Calendar.SECOND, 0); x.set(Calendar.MILLISECOND, 0);
        return x.getTimeInMillis();
    }

    /** Test için: debug dosyasında "history-demo" varsa gösterilen, kaydedilmeyen örnek sürüşler (start < 0). */
    static List<Ride> demo() {
        List<Ride> l = new ArrayList<>();
        long now = System.currentTimeMillis();
        float[] km = {12.4f, 0, 31.8f, 8.2f, 0, 22.5f, 5.1f};
        for (int i = 0; i < 7; i++) {
            if (km[i] == 0) continue;
            Ride r = new Ride();
            r.start = -(now - (6 - i) * 86400000L - 3600000L);
            r.end = r.start - 3600000L;
            r.m = km[i] * 1000;
            r.movingMs = (long) (km[i] / 18f * 3600000);
            r.maxKmh = 30 + i * 2;
            r.climbM = km[i] * 9;
            l.add(r);
        }
        return l;
    }

    /** Son 7 günün çubuk grafiği. */
    static class Chart extends View {
        float[] vals = new float[7];
        String[] labels = new String[7];
        final Paint bar = new Paint(Paint.ANTI_ALIAS_FLAG), base = new Paint(Paint.ANTI_ALIAS_FLAG),
                txt = new Paint(Paint.ANTI_ALIAS_FLAG), sub = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float d;

        Chart(Context c, int barColor, int baseColor, int fg, int subColor) {
            super(c);
            d = c.getResources().getDisplayMetrics().density;
            bar.setColor(barColor);
            base.setColor(baseColor);
            txt.setColor(fg);
            txt.setTextAlign(Paint.Align.CENTER);
            txt.setTextSize(13 * d);
            txt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            sub.setColor(subColor);
            sub.setTextAlign(Paint.Align.CENTER);
            sub.setTextSize(12 * d);
            sub.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        }

        @Override protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight();
            float top = 22 * d, bottom = h - 22 * d, slot = w / 7f, bw = Math.min(slot * 0.56f, 34 * d);
            float max = 0;
            for (float v : vals) max = Math.max(max, v);
            if (max <= 0) max = 1;
            for (int i = 0; i < 7; i++) {
                float cx = slot * i + slot / 2f;
                float bh = Math.max((bottom - top) * vals[i] / max, vals[i] > 0 ? 4 * d : 0);
                c.drawRoundRect(new RectF(cx - bw / 2, bottom - Math.max(bh, 3 * d), cx + bw / 2, bottom), 6 * d, 6 * d,
                        vals[i] > 0 ? bar : base);
                if (vals[i] > 0) c.drawText(fmt(vals[i]), cx, bottom - bh - 6 * d, txt);
                if (labels[i] != null) c.drawText(labels[i], cx, h - 4 * d, sub);
            }
        }

        static String fmt(float km) {
            return km >= 10 ? String.valueOf(Math.round(km)) : String.format(MainActivity.TR, "%.1f", km);
        }
    }
}
