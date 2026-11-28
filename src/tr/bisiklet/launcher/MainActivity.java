package tr.bisiklet.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.location.GnssStatus;
import android.media.AudioManager;
import android.media.ToneGenerator;
import android.media.MediaMetadata;
import android.media.session.MediaController;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.provider.Settings;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;
import android.util.Log;
import android.text.Editable;
import android.text.InputType;
import android.text.SpannableString;
import android.text.TextWatcher;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.BaseAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Bisiklet ana ekranı: saat, pil, GPS hızı, sürüş istatistikleri, büyük kısayollar. Aydınlık/koyu tema, dikey/yatay düzen. */
public class MainActivity extends Activity implements LocationListener {

    // ---------- tema ----------
    static class Pal {
        final boolean dark;
        final int bg, card, line, fg, sub, faint, acc, speed, ok, bad, warn, ripple, stroke;
        Pal(boolean dark, int bg, int card, int line, int fg, int sub, int faint, int acc, int speed,
            int ok, int bad, int warn, int ripple, int stroke) {
            this.dark = dark; this.bg = bg; this.card = card; this.line = line; this.fg = fg; this.sub = sub;
            this.faint = faint; this.acc = acc; this.speed = speed; this.ok = ok; this.bad = bad; this.warn = warn;
            this.ripple = ripple; this.stroke = stroke;
        }
    }

    static final Pal DARK = new Pal(true,
            0xFF0D0F12, 0xFF1A1E24, 0xFF2A3038, 0xFFF4F6F9, 0xFF98A2B0, 0xFF56606C,
            0xFFFFB82E, 0xFFFFC23D, 0xFF3DDC97, 0xFFFF6B6B, 0xFFFFB82E, 0x33FFFFFF, 0);
    static final Pal LIGHT = new Pal(false,
            0xFFEDF0F4, 0xFFFFFFFF, 0xFFE3E7ED, 0xFF0F1724, 0xFF5A6474, 0xFFA3ACB9,
            0xFFE8590C, 0xFF0F1724, 0xFF0A9361, 0xFFD92D2D, 0xFFB45309, 0x22000000, 0xFFDDE2E9);

    static final String FINE = Manifest.permission.ACCESS_FINE_LOCATION;
    static final Locale TR = new Locale("tr", "TR");
    static final String[] THEME_LABEL = {"Oto tema", "Aydınlık", "Koyu"};
    static final String[] ORIENT_LABEL = {"Oto döner", "Dikey", "Yatay"};
    static final String OT = "de.dennisguse.opentracks";
    static final String NOTIF = "android.permission.POST_NOTIFICATIONS";

    static final String[][] APPS = {
            {"Harita", "net.osmand.plus"},
            {"Kayıt", "de.dennisguse.opentracks"},
            {"Hava", "org.breezyweather"},
            {"GPS", "com.android.gpstest.osmdroid"},
            {"Müzik", "org.videolan.vlc"}, // BRouter uygulama çekmecesinde
            {"Kamera", "#camera"},
    };

    final Handler h = new Handler(Looper.getMainLooper());
    final SimpleDateFormat fClock = new SimpleDateFormat("HH:mm", TR);
    final SimpleDateFormat fDate = new SimpleDateFormat("d MMMM EEEE", TR);

    Pal p = DARK;
    SharedPreferences prefs;
    LocationManager lm;

    // görünümler (her buildUi'de yeniden kurulur)
    FrameLayout root;
    LinearLayout drawer;
    ListView drawerList;
    TextView clock, date, battText, speed, gpsText, stYol, stSure, stOrt, stMaks, sunChip, rideText;
    TextView songText;
    String songPkg;
    TextView stAlt, stSlope, stClimb, stWx, stWxLbl, stWind, stWindLbl;
    Ico windIco;
    View gpsDot;
    LinearLayout rideBtn;
    ImageView rideIco;
    Ico battIco;

    // durum
    Location last;
    long lastFixAt, lastRideTap;
    float lastKmh, bestCn0;
    final Track t = new Track(); // sayaçlar + rakım/eğim
    final Weather wx = new Weather();
    boolean posKnown, wxBusy;
    long lastWxTry, headingAt;
    float heading = Float.NaN;
    Alti alti;
    int satUsed, satSeen, battPct = -1, themeMode, orientMode, tickCount;
    boolean charging, resumed, locOn, drawerOpen, ride;
    double sunLat = 41.0, sunLon = 29.0; // konum yoksa İstanbul

    final GnssStatus.Callback gnss = new GnssStatus.Callback() {
        @Override public void onSatelliteStatusChanged(GnssStatus s) {
            int u = 0;
            float best = 0;
            for (int i = 0; i < s.getSatelliteCount(); i++) {
                if (s.usedInFix(i)) u++;
                best = Math.max(best, s.getCn0DbHz(i));
            }
            bestCn0 = best;
            satUsed = u;
            satSeen = s.getSatelliteCount();
            updateGps();
        }
    };

    final Runnable tick = new Runnable() {
        @Override public void run() {
            updateClock();
            updateGps();
            updateSun();
            if (ride) { loadTrip(); updateTrip(); }
            if (tickCount % 30 == 0) maybeFetchWeather();
            updateWeather();
            if (tickCount % 2 == 0) updateSong();
            if (++tickCount % 30 == 0 && themeMode == 0 && wantDark() != p.dark) buildUi();
            if (resumed) h.postDelayed(this, 1000);
        }
    };

    final BroadcastReceiver battRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            int lvl = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int sc = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            battPct = lvl * 100 / Math.max(sc, 1);
            charging = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0;
            refreshBatt();
        }
    };

    // ---------- yardımcılar ----------
    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    static Typeface font(String family, int style) { return Typeface.create(family, style); }

    TextView tv(String s, float sp, int color, Typeface tf) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);
        t.setTypeface(tf);
        t.setIncludeFontPadding(false);
        t.setFontFeatureSettings("tnum");
        return t;
    }

    Drawable bgCard(int color, float radiusDp) { return bgFill(color, radiusDp, p.stroke); }

    Drawable bgFill(int color, float radiusDp, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(radiusDp));
        if (stroke != 0) g.setStroke(dp(1), stroke);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(0xFFFFFFFF);
        mask.setCornerRadius(dp(radiusDp));
        return new RippleDrawable(ColorStateList.valueOf(p.ripple), g, mask);
    }

    void asCard(View v, float radiusDp) {
        v.setBackground(bgCard(p.card, radiusDp));
        if (!p.dark) v.setElevation(dp(1.5f));
    }

    LinearLayout.LayoutParams lp(int w, int hgt, float weight) {
        return new LinearLayout.LayoutParams(w, hgt, weight);
    }

    View space() {
        View v = new View(this);
        v.setLayoutParams(lp(0, 0, 1));
        return v;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void safeStart(Intent i) {
        try {
            startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            toast("Açılamadı");
        }
    }

    boolean hasLoc() { return checkSelfPermission(FINE) == PackageManager.PERMISSION_GRANTED; }

    CharSequence val(String v, String unit) {
        if (unit.isEmpty()) return v;
        SpannableString s = new SpannableString(v + " " + unit);
        s.setSpan(new RelativeSizeSpan(0.55f), v.length(), s.length(), 0);
        s.setSpan(new ForegroundColorSpan(p.sub), v.length(), s.length(), 0);
        return s;
    }

    // ---------- gündüz / gece ----------
    boolean wantDark() {
        if (themeMode == 1) return false;
        if (themeMode == 2) return true;
        return !isDay();
    }

    boolean isDay() {
        long now = System.currentTimeMillis();
        long[] s = sunTimes(now);
        return now >= s[0] && now < s[1];
    }

    /** Konum biliniyorsa onu, yoksa son bilinen GPS konumunu güneş hesabı için sakla. */
    void initSunPos() {
        Location l = last;
        if (l == null && hasLoc()) {
            try { l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER); } catch (Exception ignored) { }
        }
        if (l != null) { sunLat = l.getLatitude(); sunLon = l.getLongitude(); posKnown = true; }
    }

    /**
     * Şu ana en yakın güneş öğlesine göre gün doğumu ve gün batımı (epoch ms, yaklaşık ±5 dk).
     * now bu ikisi arasındaysa gündüzdür. Kutup gününde {-∞, +∞}, kutup gecesinde {öğle, öğle} döner.
     */
    long[] sunTimes(long now) {
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utc.setTimeInMillis(now);
        int n = utc.get(Calendar.DAY_OF_YEAR);
        double decl = Math.toRadians(-23.44 * Math.cos(2 * Math.PI / 365.0 * (n + 10)));
        double b = 2 * Math.PI / 365.0 * (n - 81);
        double eotMin = 9.87 * Math.sin(2 * b) - 7.53 * Math.cos(b) - 1.5 * Math.sin(b); // zaman denklemi
        final long day = 86400000L;
        long noon = now - now % day + Math.round((12 - sunLon / 15.0 - eotMin / 60.0) * 3600000.0);
        while (noon - now > day / 2) noon -= day;
        while (now - noon > day / 2) noon += day;
        double phi = Math.toRadians(sunLat);
        double cosH = (Math.sin(Math.toRadians(-0.83)) - Math.sin(phi) * Math.sin(decl)) / (Math.cos(phi) * Math.cos(decl));
        if (cosH < -1) return new long[]{Long.MIN_VALUE / 2, Long.MAX_VALUE / 2};
        if (cosH > 1) return new long[]{noon, noon};
        long half = Math.round(Math.toDegrees(Math.acos(cosH)) / 15.0 * 3600000.0);
        return new long[]{noon - half, noon + half};
    }

    // ---------- yaşam döngüsü ----------
    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("p", MODE_PRIVATE);
        loadTrip();
        wx.load(prefs);
        themeMode = prefs.getInt("theme", 0);
        orientMode = prefs.getInt("orient", 0);
        ride = prefs.getBoolean("ride", false);
        lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        alti = new Alti(this);
        initSunPos();
        applyOrientation();
        applyScreen();
        buildUi();
        if (!hasLoc()) requestPermissions(new String[]{FINE, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        initSunPos();
        // uygulama güncellendiyse ya da telefon yeniden başladıysa yarım kalan sürüşün sayacını sürdür
        if (ride && !RideService.running && hasLoc()) startRideService();
        if (wantDark() != p.dark) buildUi(); else buildGridInto();
        registerReceiver(battRx, new IntentFilter(Intent.ACTION_BATTERY_CHANGED), Context.RECEIVER_NOT_EXPORTED);
        startLoc();
        h.removeCallbacks(tick);
        h.post(tick);
    }

    @Override protected void onPause() {
        super.onPause();
        resumed = false;
        h.removeCallbacks(tick);
        try { unregisterReceiver(battRx); } catch (Exception ignored) { }
        stopLoc();
        if (!ride) saveTrip(); // sürüşte sayaçları servis yazar
    }

    @Override public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        buildUi();
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        closePanel();
        closeDrawer();
    }

    @Override public void onBackPressed() {
        if (locked) return;
        if (sosView != null) { cancelSos(); return; }
        if (panelKind != 0) closePanel(); else closeDrawer();
    }

    @Override public void onRequestPermissionsResult(int rc, String[] perms, int[] r) {
        initSunPos();
        startLoc();
        updateGps();
    }

    // ---------- arayüz ----------
    LinearLayout grid;

    void buildUi() {
        p = wantDark() ? DARK : LIGHT;
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;

        root = new FrameLayout(this);
        root.setBackgroundColor(p.bg);

        View header = buildHeader(land);
        View card = buildSpeedCard(land);
        grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        buildGridInto();
        View actions = buildActions();
        View rideView = buildRideRow();
        View info = buildInfoRow();
        songText = buildSong();

        LinearLayout content = new LinearLayout(this);
        if (!land) {
            content.setOrientation(LinearLayout.VERTICAL);
            content.setPadding(dp(11), dp(8), dp(11), dp(10));
            content.addView(header);
            LinearLayout.LayoutParams cl = lp(-1, 0, 1);
            cl.setMargins(dp(5), dp(12), dp(5), dp(6));
            content.addView(card, cl);
            LinearLayout.LayoutParams il = lp(-1, -2, 0);
            il.setMargins(dp(5), 0, dp(5), dp(6));
            content.addView(info, il);
            LinearLayout.LayoutParams sl = lp(-1, -2, 0);
            sl.setMargins(dp(9), 0, dp(9), dp(5));
            content.addView(songText, sl);
            LinearLayout.LayoutParams rl = lp(-1, -2, 0);
            rl.setMargins(dp(5), 0, dp(5), dp(5));
            content.addView(rideView, rl);
            content.addView(grid, lp(-1, -2, 0));
            content.addView(actions, lp(-1, -2, 0));
        } else {
            content.setOrientation(LinearLayout.HORIZONTAL);
            content.setPadding(dp(11), dp(6), dp(11), dp(6));
            LinearLayout left = new LinearLayout(this);
            left.setOrientation(LinearLayout.VERTICAL);
            left.addView(header);
            LinearLayout.LayoutParams cl = lp(-1, 0, 1);
            cl.setMargins(dp(5), dp(8), dp(5), dp(5));
            left.addView(card, cl);
            LinearLayout right = new LinearLayout(this);
            right.setOrientation(LinearLayout.VERTICAL);
            right.setPadding(dp(6), 0, 0, 0);
            LinearLayout.LayoutParams il = lp(-1, -2, 0);
            il.setMargins(dp(5), dp(5), dp(5), dp(3));
            right.addView(info, il);
            right.addView(grid, lp(-1, -2, 0));
            right.addView(space());
            LinearLayout.LayoutParams sl = lp(-1, -2, 0);
            sl.setMargins(dp(9), 0, dp(9), 0);
            right.addView(songText, sl);
            LinearLayout.LayoutParams rl = lp(-1, -2, 0);
            rl.setMargins(dp(5), dp(5), dp(5), dp(5));
            right.addView(rideView, rl);
            right.addView(actions, lp(-1, -2, 0));
            content.addView(left, lp(0, -1, 1.1f));
            content.addView(right, lp(0, -1, 1f));
        }
        root.addView(content, new FrameLayout.LayoutParams(-1, -1));

        buildDrawer();
        setContentView(root);
        getWindow().setStatusBarColor(p.bg);
        getWindow().setNavigationBarColor(p.bg);
        if (Build.VERSION.SDK_INT >= 30 && getWindow().getInsetsController() != null) {
            int light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindow().getInsetsController().setSystemBarsAppearance(p.dark ? 0 : light, light);
        } else {
            getWindow().getDecorView().setSystemUiVisibility(p.dark ? 0
                    : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        }

        if (drawerOpen) openDrawer();
        if (panelKind != 0) openPanel(panelKind);
        if (locked) showLock();
        if (sosLeft > 0) showSos();

        refreshBatt();
        updateClock();
        updateGps();
        updateTrip();
        updateSun();
        updateSong();
    }

    View buildHeader(boolean land) {
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(7), 0, dp(7), 0);

        clock = tv("--:--", land ? 46 : 64, p.fg, font("sans-serif-light", Typeface.NORMAL));
        date = tv("", land ? 15 : 17, p.sub, font("sans-serif", Typeface.NORMAL));

        LinearLayout bat = new LinearLayout(this);
        bat.setGravity(Gravity.CENTER_VERTICAL);
        bat.setBackground(bgCard(p.card, 20));
        if (!p.dark) bat.setElevation(dp(1));
        bat.setPadding(dp(12), dp(7), dp(14), dp(7));
        battIco = new Ico(Ico.BATT, p.fg);
        ImageView bi = new ImageView(this);
        bi.setImageDrawable(battIco);
        bat.addView(bi, lp(dp(30), dp(15), 0));
        battText = tv("--", 18, p.fg, font("sans-serif-medium", Typeface.NORMAL));
        battText.setPadding(dp(8), 0, 0, 0);
        bat.addView(battText);

        // sağ sütun: pil + gün batımı uyarısı (gerekmedikçe gizli)
        LinearLayout side = new LinearLayout(this);
        side.setOrientation(LinearLayout.VERTICAL);
        side.setGravity(Gravity.END);
        side.addView(bat);
        sunChip = tv("", 13, p.warn, font("sans-serif-medium", Typeface.BOLD));
        sunChip.setGravity(Gravity.CENTER);
        sunChip.setMaxWidth(dp(land ? 120 : 150));
        sunChip.setLineSpacing(dp(2), 1);
        sunChip.setPadding(dp(11), dp(5), dp(11), dp(5));
        GradientDrawable sg = new GradientDrawable();
        sg.setColor((p.warn & 0x00FFFFFF) | (p.dark ? 0x2E000000 : 0x1F000000));
        sg.setCornerRadius(dp(14));
        sunChip.setBackground(sg);
        sunChip.setVisibility(View.GONE);
        LinearLayout.LayoutParams sl = lp(-2, -2, 0);
        sl.topMargin = dp(6);
        side.addView(sunChip, sl);

        if (land) {
            top.addView(clock);
            date.setPadding(dp(14), dp(6), 0, 0);
            top.addView(date, lp(0, -2, 1));
            top.addView(side);
            return top;
        }
        top.addView(clock, lp(0, -2, 1));
        top.addView(side);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.addView(top);
        date.setPadding(dp(9), dp(2), 0, 0);
        col.addView(date);
        return col;
    }

    View buildSpeedCard(boolean land) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        asCard(card, 24);
        card.setPadding(dp(18), dp(14), dp(18), dp(14));

        // üst satır: etiket + GPS durumu
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView lbl = tv("HIZ", 12, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        lbl.setLetterSpacing(0.18f);
        row.addView(lbl, lp(0, -2, 1));
        gpsDot = new View(this);
        row.addView(gpsDot, lp(dp(9), dp(9), 0));
        gpsText = tv("", 13, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        gpsText.setPadding(dp(7), 0, 0, 0);
        row.addView(gpsText);
        card.addView(row);

        // büyük hız
        speed = tv("0", 120, p.line, font("sans-serif-condensed", Typeface.BOLD));
        speed.setGravity(Gravity.CENTER);
        speed.setMaxLines(1);
        speed.setAutoSizeTextTypeUniformWithConfiguration(36, land ? 140 : 170, 2, TypedValue.COMPLEX_UNIT_SP);
        card.addView(speed, lp(-1, 0, 1));
        TextView unit = tv("km/h", 15, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        unit.setGravity(Gravity.CENTER);
        unit.setLetterSpacing(0.08f);
        card.addView(unit, lp(-1, -2, 0));

        View div = new View(this);
        div.setBackgroundColor(p.line);
        LinearLayout.LayoutParams dl = lp(-1, dp(1), 0);
        dl.setMargins(0, dp(12), 0, dp(12));
        card.addView(div, dl);

        // istatistikler
        LinearLayout stats = new LinearLayout(this);
        stYol = stat(stats, "YOL");
        stSure = stat(stats, "SÜRE");
        stOrt = stat(stats, "ORT");
        stMaks = stat(stats, "MAKS");
        stats.setBackground(bgFill(0x00000000, 12, 0)); // dokununca dalga
        stats.setOnClickListener(v -> openPanel(PANEL_HISTORY));
        stats.setOnLongClickListener(v -> { resetTrip(); return true; });
        card.addView(stats);

        card.setOnClickListener(v -> {
            if (!hasLoc()) requestPermissions(new String[]{FINE, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            else if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER))
                safeStart(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
            else if (last == null || SystemClock.elapsedRealtime() - lastFixAt > 4000)
                toast("GPS konum arıyor. İçerideysen bulamaz: açık havaya çık, ilk seferde 1-5 dk sürebilir.");
            else toast("Sayaçları sıfırlamak için uzun bas");
        });
        card.setOnLongClickListener(v -> { resetTrip(); return true; });
        return card;
    }

    /** Küçük bilgi satırı: rakım, eğim, tırmanış (sonra hava/rüzgar). */
    View buildInfoRow() {
        LinearLayout row = new LinearLayout(this);
        asCard(row, 18);
        row.setPadding(dp(6), dp(9), dp(6), dp(8));
        stAlt = stat(row, "RAKIM", 17);
        stSlope = stat(row, "EĞİM", 17);
        stClimb = stat(row, "TIRMANIŞ", 17);
        stWx = stat(row, "HAVA", 17);
        stWxLbl = (TextView) ((ViewGroup) stWx.getParent()).getChildAt(1);
        // rüzgar: sürüş yönüne göre dönen ok + hız
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        windIco = new Ico(Ico.ARROW, p.fg);
        ImageView wi = new ImageView(this);
        wi.setImageDrawable(windIco);
        top.addView(wi, lp(dp(15), dp(15), 0));
        stWind = tv("–", 17, p.fg, font("sans-serif-medium", Typeface.NORMAL));
        stWind.setMaxLines(1);
        stWind.setPadding(dp(3), 0, 0, 0);
        top.addView(stWind);
        c.addView(top);
        stWindLbl = tv("RÜZGAR", 10, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        stWindLbl.setLetterSpacing(0.05f);
        stWindLbl.setMaxLines(1);
        stWindLbl.setPadding(0, dp(5), 0, 0);
        c.addView(stWindLbl);
        row.addView(c, lp(0, -2, 1.25f));
        updateWeather();
        return row;
    }

    void resetTrip() {
        t.reset();
        saveTrip();
        if (ride) {
            prefs.edit().putFloat("baseTrip", 0).putLong("baseMoving", 0).putFloat("baseClimb", 0).apply();
            if (RideService.running) {
                try { startService(new Intent(this, RideService.class).setAction(RideService.RESET)); } catch (Exception ignored) { }
            }
        }
        updateTrip();
        toast("Sayaçlar sıfırlandı");
    }

    TextView stat(LinearLayout parent, String label) { return stat(parent, label, 21); }

    TextView stat(LinearLayout parent, String label, float sp) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView v = tv("–", sp, p.fg, font("sans-serif-medium", Typeface.NORMAL));
        v.setMaxLines(1);
        boolean small = sp < 20; // bilgi satırı: 5 hücre yan yana
        TextView l = tv(label, small ? 10 : 11, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        l.setLetterSpacing(small ? 0.05f : 0.14f);
        l.setMaxLines(1);
        l.setPadding(0, dp(5), 0, 0);
        c.addView(v);
        c.addView(l);
        parent.addView(c, lp(0, -2, 1));
        return v;
    }

    void buildGridInto() {
        if (grid == null) return;
        grid.removeAllViews();
        final List<View> tiles = new ArrayList<>();
        final PackageManager pm = getPackageManager();
        for (String[] t : APPS) {
            final String label = t[0], key = t[1];
            if (key.equals("#camera")) {
                final Intent ci = new Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA);
                ResolveInfo ri = pm.resolveActivity(ci, 0);
                tiles.add(appTile(label, ri != null ? ri.loadIcon(pm) : null, ri != null, v -> safeStart(ci)));
            } else {
                final Intent li = pm.getLaunchIntentForPackage(key);
                Drawable ic = null;
                try { ic = pm.getApplicationIcon(key); } catch (Exception ignored) { }
                tiles.add(appTile(label, ic, li != null, v -> {
                    if (li != null) safeStart(li);
                    else toast(label + " kurulu değil");
                }));
            }
        }
        LinearLayout row = new LinearLayout(this); // tek satır: hız göstergesine yer kalsın
        for (View v : tiles) row.addView(v);
        grid.addView(row, lp(-1, -2, 0));
    }

    /** Yalnızca ikonlu kısayol; adı uzun basınca görünür. */
    View appTile(String label, Drawable icon, boolean enabled, View.OnClickListener cl) {
        FrameLayout l = new FrameLayout(this);
        asCard(l, 18);
        ImageView iv = new ImageView(this);
        if (icon != null) iv.setImageDrawable(icon);
        l.addView(iv, new FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER));
        l.setContentDescription(label);
        if (!enabled) l.setAlpha(0.4f);
        l.setOnClickListener(cl);
        l.setOnLongClickListener(v -> { toast(label); return true; });
        LinearLayout.LayoutParams gp = lp(0, dp(56), 1);
        gp.setMargins(dp(4), dp(4), dp(4), dp(4));
        l.setLayoutParams(gp);
        return l;
    }

    View buildActions() {
        LinearLayout row = new LinearLayout(this);
        row.addView(action(Ico.LOCK, "Kilit", v -> { locked = true; showLock(); }));
        View sos = action(Ico.SOS, "SOS", v -> toast("SOS için basılı tut"));
        sos.setOnLongClickListener(v -> { startSos(); return true; });
        ((ImageView) ((ViewGroup) sos).getChildAt(0)).setImageDrawable(new Ico(Ico.SOS, p.bad));
        ((TextView) ((ViewGroup) sos).getChildAt(1)).setTextColor(p.bad);
        row.addView(sos);
        row.addView(action(Ico.SLIDERS, "Ayarlar", v -> openPanel(PANEL_SETTINGS)));
        row.addView(action(Ico.APPS, "Uygulamalar", v -> openDrawer()));
        return row;
    }

    View action(int icoKind, String label, View.OnClickListener cl) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(Gravity.CENTER);
        asCard(c, 18);
        c.setPadding(dp(4), dp(8), dp(4), dp(7));
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Ico(icoKind, p.fg));
        c.addView(iv, lp(dp(22), dp(22), 0));
        TextView t = tv(label, 12, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        t.setMaxLines(1);
        t.setGravity(Gravity.CENTER);
        t.setAutoSizeTextTypeUniformWithConfiguration(8, 12, 1, TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams tl = lp(-1, dp(15), 0);
        tl.topMargin = dp(4);
        c.addView(t, tl);
        c.setOnClickListener(cl);
        LinearLayout.LayoutParams l = lp(0, -2, 1);
        l.setMargins(dp(5), dp(5), dp(5), dp(5));
        c.setLayoutParams(l);
        return c;
    }

    // ---------- sürüş ----------
    // ---------- şarkı adı ----------
    TextView buildSong() {
        TextView s = tv("", 15, p.fg, font("sans-serif-medium", Typeface.NORMAL));
        s.setSingleLine(true);
        s.setEllipsize(TextUtils.TruncateAt.END);
        s.setPadding(0, dp(2), 0, dp(2));
        s.setVisibility(View.GONE);
        s.setOnClickListener(v -> {
            if (!songAccess()) safeStart(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            else if (songPkg != null) {
                Intent li = getPackageManager().getLaunchIntentForPackage(songPkg);
                if (li != null) safeStart(li);
            }
        });
        return s;
    }

    boolean songAccess() {
        return getSystemService(NotificationManager.class)
                .isNotificationListenerAccessGranted(new ComponentName(this, MediaListener.class));
    }

    /** Çalan (yoksa duraklatılmış) medya oturumunun parça adı ve sanatçısı. */
    void updateSong() {
        if (songText == null) return;
        CharSequence txt = null;
        int color = p.fg;
        songPkg = null;
        if (!songAccess()) {
            txt = "Şarkı adını göstermek için izin ver ›";
            color = p.sub;
        } else {
            try {
                MediaSessionManager msm = getSystemService(MediaSessionManager.class);
                MediaController best = null;
                for (MediaController mc : msm.getActiveSessions(new ComponentName(this, MediaListener.class))) {
                    if (mc.getMetadata() == null) continue;
                    PlaybackState st = mc.getPlaybackState();
                    boolean playing = st != null && st.getState() == PlaybackState.STATE_PLAYING;
                    if (best == null || playing) best = mc;
                    if (playing) break;
                }
                if (best != null) {
                    MediaMetadata md = best.getMetadata();
                    String title = md.getString(MediaMetadata.METADATA_KEY_TITLE);
                    String artist = md.getString(MediaMetadata.METADATA_KEY_ARTIST);
                    if (TextUtils.isEmpty(artist)) artist = md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST);
                    if (!TextUtils.isEmpty(title)) {
                        txt = TextUtils.isEmpty(artist) ? title : title + "  ·  " + artist;
                        PlaybackState st = best.getPlaybackState();
                        if (st == null || st.getState() != PlaybackState.STATE_PLAYING) color = p.sub;
                        songPkg = best.getPackageName();
                    }
                }
            } catch (Exception ignored) { } // izin yeni geri alındı vb.
        }
        if (txt == null) {
            if (songText.getVisibility() != View.GONE) songText.setVisibility(View.GONE);
            return;
        }
        if (!TextUtils.equals(txt, songText.getText())) songText.setText(txt);
        songText.setTextColor(color);
        if (songText.getVisibility() != View.VISIBLE) songText.setVisibility(View.VISIBLE);
    }

    /** Sürüş düğmesi + ⏮ ⏯ ⏭ aynı satırda: dikey ve yatay düzende ek yükseklik istemez. */
    View buildRideRow() {
        LinearLayout row = new LinearLayout(this);
        row.addView(buildRideBtn(), lp(0, -1, 1));
        row.addView(mediaBtn(Ico.PREV, KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        row.addView(mediaBtn(Ico.PLAY_PAUSE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        row.addView(mediaBtn(Ico.NEXT, KeyEvent.KEYCODE_MEDIA_NEXT));
        return row;
    }

    View mediaBtn(int icoKind, int keyCode) {
        FrameLayout b = new FrameLayout(this);
        asCard(b, 16);
        ImageView iv = new ImageView(this);
        iv.setImageDrawable(new Ico(icoKind, p.fg));
        b.addView(iv, new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
        b.setOnClickListener(v -> mediaKey(keyCode));
        LinearLayout.LayoutParams l = lp(dp(50), -1, 0);
        l.leftMargin = dp(6);
        b.setLayoutParams(l);
        return b;
    }

    /** Medya oturumu olan uygulamaya (VLC, NewPipe…) tuş gönderir; izin gerekmez. */
    void mediaKey(int code) {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, code));
        am.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, code));
    }

    View buildRideBtn() {
        rideBtn = new LinearLayout(this);
        rideBtn.setGravity(Gravity.CENTER);
        rideBtn.setPadding(dp(14), dp(13), dp(10), dp(13));
        rideIco = new ImageView(this);
        rideBtn.addView(rideIco, lp(dp(18), dp(18), 0));
        rideText = tv("", 18, 0, font("sans-serif-medium", Typeface.BOLD));
        rideText.setMaxLines(1);
        rideText.setPadding(dp(8), 0, 0, 0);
        rideText.setAutoSizeTextTypeUniformWithConfiguration(12, 18, 1, TypedValue.COMPLEX_UNIT_SP);
        rideText.setGravity(Gravity.CENTER);
        rideBtn.addView(rideText, lp(0, dp(24), 1)); // sabit genişlik: autosize için gerekli
        rideBtn.setOnClickListener(v -> toggleRide());
        refreshRideBtn();
        return rideBtn;
    }

    void refreshRideBtn() {
        if (rideBtn == null) return;
        int bg = ride ? p.bad : p.acc;
        int fg = p.dark ? 0xFF0D0F12 : 0xFFFFFFFF;
        rideBtn.setBackground(bgFill(bg, 18, 0));
        if (!p.dark) rideBtn.setElevation(dp(1.5f));
        rideIco.setImageDrawable(new Ico(ride ? Ico.STOP : Ico.PLAY, fg));
        rideText.setText(ride ? "Sürüşü durdur" : "Sürüşü başlat");
        rideText.setTextColor(fg);
    }

    AlertDialog.Builder dialog() {
        return new AlertDialog.Builder(this, p.dark ? android.R.style.Theme_DeviceDefault_Dialog_Alert
                : android.R.style.Theme_DeviceDefault_Light_Dialog_Alert);
    }

    void toggleRide() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastRideTap < 1200) return; // sarsıntıda çift dokunmayı yut
        lastRideTap = now;
        if (ride) {
            dialog().setTitle("Sürüş durdurulsun mu?")
                    .setMessage("Sayaç ve OpenTracks kaydı durur.")
                    .setPositiveButton("Durdur", (d, w) -> stopRide())
                    .setNegativeButton("Vazgeç", null)
                    .show();
            return;
        }
        if (!hasLoc()) {
            requestPermissions(new String[]{FINE, Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
            toast("Sürüş için konum izni gerekli");
            return;
        }
        if (t.tripM >= 50 || t.movingMs >= 60000) {
            dialog().setTitle("Yeni sürüş")
                    .setMessage(String.format(TR, "Sayaçlarda %.1f km var. Sıfırlansın mı?", t.tripM / 1000f))
                    .setPositiveButton("Sıfırla", (d, w) -> startRide(true))
                    .setNeutralButton("Üstüne ekle", (d, w) -> startRide(false))
                    .setNegativeButton("Vazgeç", null)
                    .show();
        } else startRide(true);
    }

    void startRide(boolean reset) {
        if (reset) t.reset();
        t.rideMaxKmh = 0;
        saveTrip(); // servis bu değerlerden devam eder
        ride = true;
        prefs.edit().putBoolean("ride", true).putLong("rideStart", System.currentTimeMillis())
                .putFloat("baseTrip", t.tripM).putLong("baseMoving", t.movingMs).putFloat("baseClimb", t.climbM).apply();
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(NOTIF) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{NOTIF}, 2);
        startRideService();
        openTracks(true);
        refreshRideBtn();
        updateTrip();
    }

    void stopRide() {
        ride = false;
        prefs.edit().putBoolean("ride", false).apply();
        stopService(new Intent(this, RideService.class));
        loadTrip(); // servisin son yazdığı değerler
        recordRide();
        openTracks(false);
        refreshRideBtn();
        updateTrip();
    }

    /** Biten sürüşü geçmişe yaz (yalnızca sürüş sırasında biriken kısım). */
    void recordRide() {
        History.Ride r = new History.Ride();
        r.start = prefs.getLong("rideStart", System.currentTimeMillis());
        r.end = System.currentTimeMillis();
        r.m = Math.max(0, t.tripM - prefs.getFloat("baseTrip", 0));
        r.movingMs = Math.max(0, t.movingMs - prefs.getLong("baseMoving", 0));
        r.climbM = Math.max(0, t.climbM - prefs.getFloat("baseClimb", 0));
        r.maxKmh = t.rideMaxKmh;
        if (r.m < 50 && r.movingMs < 30000) { toast("Sürüş çok kısa, geçmişe yazılmadı"); return; }
        if (!History.add(this, r)) toast("Sürüş kaydedilemedi");
    }

    void startRideService() {
        try {
            startForegroundService(new Intent(this, RideService.class));
        } catch (Exception e) {
            toast("Arka plan sayacı başlatılamadı");
        }
    }

    /** OpenTracks Public API: kaydı başlat/durdur. OpenTracks'te Ayarlar › Public API açık olmalı. */
    void openTracks(boolean start) {
        Intent i = new Intent().setClassName(OT, OT + ".publicapi." + (start ? "StartRecording" : "StopRecording"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            if (start) longToast("OpenTracks kurulu değil. Yalnızca launcher sayacı çalışıyor.");
            return;
        } catch (Exception e) {
            if (start) longToast("OpenTracks kaydı başlatılamadı: OpenTracks › Ayarlar › Public API'yi aç. Launcher sayacı yine de çalışıyor.");
            return;
        }
        // OpenTracks, Public API kapalıysa isteği sessizce reddedebilir; bunu buradan anlayamayız. İlk birkaç sürüşte hatırlat.
        int hints = prefs.getInt("otHints", 0);
        if (start && hints < 3) {
            prefs.edit().putInt("otHints", hints + 1).apply();
            longToast("Kayıt başlamazsa: OpenTracks › Ayarlar › Public API'yi aç");
        }
    }

    void longToast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    void applyScreen() {
        if (prefs.getBoolean("keep", true)) getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    void applyOrientation() {
        setRequestedOrientation(orientMode == 1 ? ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                : orientMode == 2 ? ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                : ActivityInfo.SCREEN_ORIENTATION_SENSOR);
    }

    // ---------- SOS ----------
    static final int SOS_SECONDS = 5;
    int sosLeft;
    View sosView;
    TextView sosCount;

    final Runnable sosTick = new Runnable() {
        @Override public void run() {
            if (sosLeft <= 0) return;
            sosLeft--;
            if (sosLeft == 0) {
                cancelSosView();
                sendSos();
                return;
            }
            if (sosCount != null) sosCount.setText(String.valueOf(sosLeft));
            SpeedAlert.beep(ToneGenerator.TONE_PROP_BEEP, 150);
            h.postDelayed(this, 1000);
        }
    };

    boolean sosDryRun() { return Debug.has(this, "sos-dry-run"); }

    String sosNumber() { return prefs.getString("sosNum", "").trim(); }

    /** Uzun basınca: numara, SIM ve izin kontrolü, sonra 5 sn geri sayım. */
    void startSos() {
        if (sosLeft > 0) return;
        if (sosNumber().isEmpty()) {
            toast("Önce Ayarlar'da acil durum numarasını gir");
            openPanel(PANEL_SETTINGS);
            return;
        }
        boolean dry = sosDryRun();
        TelephonyManager tm = getSystemService(TelephonyManager.class);
        int sim = tm == null ? TelephonyManager.SIM_STATE_UNKNOWN : tm.getSimState();
        if (sim != TelephonyManager.SIM_STATE_READY && !dry) {
            dialog().setTitle(sim == TelephonyManager.SIM_STATE_ABSENT ? "SIM kart yok" : "SIM kart hazır değil")
                    .setMessage("SOS SMS'i gönderilemez: telefonda kullanılabilir bir SIM kart yok. "
                            + "Acil aramalar SIM olmadan da çalışır.")
                    .setPositiveButton("112'yi ara", (d, w) -> safeStart(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))))
                    .setNegativeButton("Kapat", null)
                    .show();
            return;
        }
        if (!dry && checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.SEND_SMS}, 3);
            toast("SMS izni gerekli; izin verdikten sonra yeniden basılı tut");
            return;
        }
        sosLeft = SOS_SECONDS;
        showSos();
        SpeedAlert.beep(ToneGenerator.TONE_PROP_BEEP, 150);
        h.removeCallbacks(sosTick);
        h.postDelayed(sosTick, 1000);
    }

    void showSos() {
        if (sosView != null) root.removeView(sosView);
        LinearLayout ov = new LinearLayout(this);
        ov.setOrientation(LinearLayout.VERTICAL);
        ov.setGravity(Gravity.CENTER);
        ov.setBackgroundColor(0xF2B71C1C);
        ov.setClickable(true);
        ov.setPadding(dp(24), dp(24), dp(24), dp(24));
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        TextView t = tv("SOS gönderiliyor", land ? 22 : 26, 0xFFFFFFFF, font("sans-serif-medium", Typeface.BOLD));
        t.setGravity(Gravity.CENTER);
        ov.addView(t);
        sosCount = tv(String.valueOf(sosLeft), land ? 84 : 150, 0xFFFFFFFF, font("sans-serif-condensed", Typeface.BOLD));
        sosCount.setGravity(Gravity.CENTER);
        ov.addView(sosCount, lp(-2, -2, 0));
        TextView n = tv(sosNumber() + (sosDryRun() ? "  (test: gönderilmez)" : ""), 18, 0xE6FFFFFF,
                font("sans-serif", Typeface.NORMAL));
        n.setGravity(Gravity.CENTER);
        n.setPadding(0, 0, 0, dp(land ? 14 : 28));
        ov.addView(n);
        TextView cancel = tv("İPTAL", 30, 0xFFB71C1C, font("sans-serif-medium", Typeface.BOLD));
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(bgFill(0xFFFFFFFF, 28, 0));
        cancel.setOnClickListener(v -> cancelSos());
        LinearLayout.LayoutParams cl = lp(land ? dp(420) : -1, dp(land ? 76 : 96), 0);
        ov.addView(cancel, cl);
        sosView = ov;
        root.addView(ov, new FrameLayout.LayoutParams(-1, -1));
    }

    void cancelSosView() {
        if (sosView != null && root != null) root.removeView(sosView);
        sosView = null;
        sosCount = null;
    }

    void cancelSos() {
        h.removeCallbacks(sosTick);
        sosLeft = 0;
        cancelSosView();
        toast("SOS iptal edildi");
    }

    void sendSos() {
        String num = sosNumber();
        Location l = last;
        if (l == null && hasLoc()) {
            try { l = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER); } catch (Exception ignored) { }
        }
        StringBuilder m = new StringBuilder("SOS! Bisikletteyim, yardıma ihtiyacım var.");
        if (l != null) {
            long ageMin = (System.currentTimeMillis() - l.getTime()) / 60000;
            m.append(String.format(Locale.US, " Konumum: https://www.openstreetmap.org/?mlat=%.5f&mlon=%.5f#map=17/%.5f/%.5f",
                    l.getLatitude(), l.getLongitude(), l.getLatitude(), l.getLongitude()));
            m.append(String.format(TR, " (±%d m%s)", Math.round(l.getAccuracy()), ageMin >= 2 ? ", " + ageMin + " dk önce" : ""));
        } else m.append(" Konumum bilinmiyor.");
        if (sosDryRun()) {
            Log.w("BisikletSOS", "TEST (gönderilmedi) -> " + num + ": " + m);
            toast("Test: SMS gönderilmedi, log'a yazıldı");
            return;
        }
        try {
            SmsManager sm = Build.VERSION.SDK_INT >= 31 ? getSystemService(SmsManager.class) : SmsManager.getDefault();
            sm.sendMultipartTextMessage(num, null, sm.divideMessage(m.toString()), null, null);
            longToast("SOS SMS'i gönderildi: " + num);
        } catch (Exception e) {
            dialog().setTitle("SMS gönderilemedi").setMessage(String.valueOf(e.getMessage()))
                    .setPositiveButton("112'yi ara", (d, w) -> safeStart(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))))
                    .setNegativeButton("Kapat", null).show();
        }
    }

    // ---------- dokunma kilidi ----------
    static final long UNLOCK_MS = 2000;
    boolean locked;
    View lockView;
    final Runnable unlock = () -> {
        locked = false;
        if (lockView != null && root != null) root.removeView(lockView);
        lockView = null;
        toast("Kilit açıldı");
    };

    /** Şeffaf, tüm dokunuşları yutan katman; yalnızca kilit rozetine 2 sn basılı tutmak açar. */
    void showLock() {
        if (lockView != null) root.removeView(lockView);
        FrameLayout ov = new FrameLayout(this);
        ov.setOnTouchListener((v, e) -> true);

        LinearLayout badge = new LinearLayout(this);
        badge.setOrientation(LinearLayout.VERTICAL);
        badge.setGravity(Gravity.CENTER);
        badge.setBackground(bgFill(p.card, 26, p.dark ? p.line : p.stroke));
        badge.setElevation(dp(6));
        badge.setPadding(dp(20), dp(12), dp(20), dp(10));
        FrameLayout ic = new FrameLayout(this);
        final Ring ring = new Ring(this, p.line, p.acc, dp(4));
        ic.addView(ring, new FrameLayout.LayoutParams(dp(64), dp(64)));
        ImageView li = new ImageView(this);
        li.setImageDrawable(new Ico(Ico.LOCK, p.fg));
        ic.addView(li, new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
        badge.addView(ic, lp(dp(64), dp(64), 0));
        TextView hint = tv("Açmak için 2 sn basılı tut", 13, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        hint.setPadding(0, dp(8), 0, 0);
        hint.setSingleLine(true);
        badge.addView(hint, lp(-2, -2, 0));
        badge.setOnTouchListener((v, e) -> {
            int a = e.getActionMasked();
            if (a == MotionEvent.ACTION_DOWN) {
                ring.start(UNLOCK_MS);
                h.postDelayed(unlock, UNLOCK_MS);
            } else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
                h.removeCallbacks(unlock);
                ring.stop();
            }
            return true;
        });
        boolean land = getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
        FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(-2, -2,
                Gravity.BOTTOM | (land ? Gravity.END : Gravity.CENTER_HORIZONTAL));
        bl.setMargins(dp(16), 0, dp(16), dp(16));
        ov.addView(badge, bl);
        lockView = ov;
        root.addView(ov, new FrameLayout.LayoutParams(-1, -1));
    }

    /** Basılı tutarken dolan halka. */
    static class Ring extends View {
        final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        long startAt, dur;

        Ring(Context c, int trackColor, int arcColor, float width) {
            super(c);
            for (Paint pt : new Paint[]{track, arc}) { pt.setStyle(Paint.Style.STROKE); pt.setStrokeWidth(width); }
            arc.setStrokeCap(Paint.Cap.ROUND);
            track.setColor(trackColor);
            arc.setColor(arcColor);
        }

        void start(long ms) { dur = ms; startAt = SystemClock.uptimeMillis(); invalidate(); }

        void stop() { startAt = 0; invalidate(); }

        @Override protected void onDraw(Canvas c) {
            float w = track.getStrokeWidth() / 2 + 1;
            RectF r = new RectF(w, w, getWidth() - w, getHeight() - w);
            c.drawOval(r, track);
            if (startAt == 0) return;
            float f = Math.min(1f, (SystemClock.uptimeMillis() - startAt) / (float) dur);
            c.drawArc(r, -90, 360 * f, false, arc);
            if (f < 1) postInvalidateOnAnimation();
        }
    }

    // ---------- tam ekran paneller (geçmiş, ayarlar) ----------
    static final int PANEL_HISTORY = 1, PANEL_SETTINGS = 2;
    int panelKind;
    View panel;

    void openPanel(int kind) {
        if (panel != null) root.removeView(panel);
        panelKind = kind;
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(p.bg);
        box.setClickable(true); // alttaki ana ekrana dokunma geçmesin
        TextView title = tv("‹  " + (kind == PANEL_HISTORY ? "Sürüş geçmişi" : "Ayarlar"), 24, p.fg,
                font("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(dp(18), dp(20), dp(18), dp(14));
        title.setOnClickListener(v -> closePanel());
        box.addView(title);
        ScrollView sv = new ScrollView(this);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(14), 0, dp(14), dp(20));
        sv.addView(body);
        box.addView(sv, lp(-1, 0, 1));
        if (kind == PANEL_HISTORY) fillHistory(body); else fillSettings(body);
        panel = box;
        root.addView(panel, new FrameLayout.LayoutParams(-1, -1));
    }

    void closePanel() {
        panelKind = 0;
        if (panel != null && root != null) root.removeView(panel);
        panel = null;
    }

    // ---------- ayarlar ----------
    void fillSettings(LinearLayout body) {
        body.addView(section("EKRAN"));
        body.addView(setRow("Tema", THEME_LABEL[themeMode], v -> {
            themeMode = (themeMode + 1) % 3;
            prefs.edit().putInt("theme", themeMode).apply();
            if (themeMode == 0) toast("Gündüz aydınlık, gece koyu");
            buildUi();
        }));
        body.addView(setRow("Ekran yönü", ORIENT_LABEL[orientMode], v -> {
            orientMode = (orientMode + 1) % 3;
            prefs.edit().putInt("orient", orientMode).apply();
            applyOrientation();
            buildUi();
        }));
        body.addView(setRow("Ekranı açık tut", prefs.getBoolean("keep", true) ? "Açık" : "Kapalı", v -> {
            prefs.edit().putBoolean("keep", !prefs.getBoolean("keep", true)).apply();
            applyScreen();
            buildUi();
        }));

        body.addView(section("HIZ UYARISI"));
        body.addView(setRow("Eşiği aşınca bip", SpeedAlert.on(prefs) ? "Açık" : "Kapalı", v -> {
            prefs.edit().putBoolean("alertOn", !SpeedAlert.on(prefs)).apply();
            openPanel(PANEL_SETTINGS);
        }));
        body.addView(editRow("Hız eşiği (km/h)", "35", "alertKmh", "35", InputType.TYPE_CLASS_NUMBER));

        body.addView(section("SOS"));
        body.addView(editRow("Acil durum numarası", "ör. 05xx xxx xx xx", "sosNum", "", InputType.TYPE_CLASS_PHONE));
        TextView sn = tv("SOS düğmesine uzun basınca 5 sn geri sayım başlar; iptal etmezsen bu numaraya konumunla "
                + "SMS gider. SIM kart gerekir.", 13, p.sub, font("sans-serif", Typeface.NORMAL));
        sn.setPadding(dp(6), 0, dp(6), 0);
        sn.setLineSpacing(dp(2), 1);
        body.addView(sn);

        body.addView(section("BİLGİ"));
        body.addView(setRow("Hava durumu (Open-Meteo)", prefs.getBoolean("weather", true) ? "Açık" : "Kapalı", v -> {
            prefs.edit().putBoolean("weather", !prefs.getBoolean("weather", true)).apply();
            maybeFetchWeather();
            buildUi();
        }));
        body.addView(setRow("Şarkı adı", songAccess() ? "İzin var" : "İzin ver ›",
                v -> safeStart(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
    }

    TextView section(String s) {
        TextView t = tv(s, 12, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        t.setLetterSpacing(0.16f);
        t.setPadding(dp(6), dp(18), 0, dp(8));
        return t;
    }

    /** Dokununca değişen ayar satırı: solda ad, sağda değer. */
    View setRow(String label, String value, View.OnClickListener cl) {
        LinearLayout r = new LinearLayout(this);
        r.setGravity(Gravity.CENTER_VERTICAL);
        asCard(r, 16);
        r.setPadding(dp(16), dp(16), dp(16), dp(16));
        r.addView(tv(label, 17, p.fg, font("sans-serif", Typeface.NORMAL)), lp(0, -2, 1));
        r.addView(tv(value, 16, p.acc, font("sans-serif-medium", Typeface.NORMAL)));
        r.setOnClickListener(cl);
        LinearLayout.LayoutParams l = lp(-1, -2, 0);
        l.bottomMargin = dp(8);
        r.setLayoutParams(l);
        return r;
    }

    /** Yazılan değer her harfte prefs'e (string) kaydedilir. */
    View editRow(String label, String note, String key, String def, int inputType) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.VERTICAL);
        asCard(r, 16);
        r.setPadding(dp(16), dp(12), dp(16), dp(6));
        r.addView(tv(label, 14, p.sub, font("sans-serif-medium", Typeface.NORMAL)));
        EditText e = new EditText(this);
        e.setText(prefs.getString(key, def));
        e.setTextSize(19);
        e.setTextColor(p.fg);
        e.setHintTextColor(p.faint);
        e.setHint(note);
        e.setSingleLine(true);
        e.setInputType(inputType);
        e.setBackgroundTintList(ColorStateList.valueOf(p.acc));
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void onTextChanged(CharSequence c, int a, int b, int d) { }
            @Override public void afterTextChanged(Editable ed) { prefs.edit().putString(key, ed.toString().trim()).apply(); }
        });
        r.addView(e, lp(-1, -2, 0));
        LinearLayout.LayoutParams l = lp(-1, -2, 0);
        l.bottomMargin = dp(8);
        r.setLayoutParams(l);
        return r;
    }

    final SimpleDateFormat fRide = new SimpleDateFormat("d MMMM EEE · HH:mm", TR);
    final SimpleDateFormat fDay = new SimpleDateFormat("EEE", TR);

    static String hm(long ms) {
        long min = ms / 60000;
        return String.format(TR, "%d:%02d", min / 60, min % 60);
    }

    void fillHistory(LinearLayout body) {
        final List<History.Ride> rides = History.load(this);
        long now = System.currentTimeMillis();

        // son 7 gün özeti
        float km = 0, climb = 0;
        long mov = 0;
        int n = 0;
        for (History.Ride r : rides) {
            if (Math.abs(r.start) < now - 7 * 86400000L) continue;
            km += r.m / 1000f; climb += r.climbM; mov += r.movingMs; n++;
        }
        LinearLayout sum = new LinearLayout(this);
        sum.setOrientation(LinearLayout.VERTICAL);
        asCard(sum, 22);
        sum.setPadding(dp(18), dp(14), dp(18), dp(10));
        TextView l1 = tv("SON 7 GÜN", 12, p.sub, font("sans-serif-medium", Typeface.NORMAL));
        l1.setLetterSpacing(0.16f);
        sum.addView(l1);
        TextView big = tv("", 40, p.fg, font("sans-serif-condensed", Typeface.BOLD));
        big.setText(val(String.format(TR, "%.1f", km), "km"));
        big.setPadding(0, dp(8), 0, dp(4));
        sum.addView(big);
        sum.addView(tv(String.format(TR, "%d sürüş · %s · ↑ %d m", n, hm(mov), Math.round(climb)), 15, p.sub,
                font("sans-serif", Typeface.NORMAL)));
        History.Chart chart = new History.Chart(this, p.acc, p.line, p.fg, p.sub);
        chart.vals = History.last7Km(rides, now);
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -6);
        for (int i = 0; i < 7; i++) {
            chart.labels[i] = i == 6 ? "Bugün" : fDay.format(cal.getTime());
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        LinearLayout.LayoutParams chl = lp(-1, dp(150), 0);
        chl.topMargin = dp(10);
        sum.addView(chart, chl);
        body.addView(sum, lp(-1, -2, 0));

        // sürüş listesi, yeniden eskiye
        TextView l2 = tv(rides.isEmpty() ? "Henüz sürüş yok. \"Sürüşü başlat\" ile başla." : "SÜRÜŞLER", 12, p.sub,
                font("sans-serif-medium", Typeface.NORMAL));
        l2.setLetterSpacing(rides.isEmpty() ? 0 : 0.16f);
        l2.setPadding(dp(6), dp(20), 0, dp(8));
        body.addView(l2);
        List<History.Ride> sorted = new ArrayList<>(rides);
        Collections.sort(sorted, (a, b) -> Long.compare(Math.abs(b.start), Math.abs(a.start)));
        for (int i = 0; i < Math.min(sorted.size(), 200); i++) {
            final History.Ride r = sorted.get(i);
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            asCard(row, 16);
            row.setPadding(dp(16), dp(11), dp(16), dp(11));
            TextView hd = tv(fRide.format(new Date(Math.abs(r.start))) + String.format(TR, " · ort %d · maks %d km/h",
                    Math.round(r.avgKmh()), Math.round(r.maxKmh)), 13, p.sub, font("sans-serif-medium", Typeface.NORMAL));
            hd.setMaxLines(1);
            hd.setEllipsize(TextUtils.TruncateAt.END);
            row.addView(hd);
            TextView d = tv(String.format(TR, "%.1f km · %s · ↑ %d m", r.m / 1000f, hm(r.movingMs), Math.round(r.climbM)),
                    18, p.fg, font("sans-serif-medium", Typeface.NORMAL));
            d.setMaxLines(1);
            d.setPadding(0, dp(5), 0, 0);
            row.addView(d);
            row.setOnLongClickListener(v -> {
                if (r.start < 0) return true; // demo
                dialog().setTitle("Sürüş silinsin mi?")
                        .setMessage(fRide.format(new Date(r.start)))
                        .setPositiveButton("Sil", (dd, w) -> {
                            List<History.Ride> all = History.load(this);
                            for (int k = 0; k < all.size(); k++)
                                if (all.get(k).start == r.start) { all.remove(k); break; }
                            History.save(this, all);
                            openPanel(PANEL_HISTORY);
                        })
                        .setNegativeButton("Vazgeç", null).show();
                return true;
            });
            LinearLayout.LayoutParams rl = lp(-1, -2, 0);
            rl.bottomMargin = dp(8);
            body.addView(row, rl);
        }
    }

    // ---------- uygulama listesi ----------
    static class App { String label; Drawable icon; Intent intent; }

    void buildDrawer() {
        drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        drawer.setBackgroundColor(p.bg);
        drawer.setPadding(dp(8), dp(4), dp(8), 0);
        TextView title = tv("‹  Uygulamalar", 24, p.fg, font("sans-serif-medium", Typeface.NORMAL));
        title.setPadding(dp(10), dp(16), dp(10), dp(16));
        title.setOnClickListener(v -> closeDrawer());
        drawer.addView(title);
        drawerList = new ListView(this);
        drawerList.setDivider(null);
        drawerList.setSelector(bgCard(0x00000000, 14));
        drawerList.setOnItemClickListener((pa, v, i, id) -> safeStart(((App) pa.getItemAtPosition(i)).intent));
        drawerList.setOnItemLongClickListener((pa, v, i, id) -> {
            App a = (App) pa.getItemAtPosition(i);
            safeStart(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + a.intent.getComponent().getPackageName())));
            return true;
        });
        drawer.addView(drawerList, lp(-1, 0, 1));
        drawer.setVisibility(View.GONE);
        root.addView(drawer, new FrameLayout.LayoutParams(-1, -1));
    }

    void openDrawer() {
        drawerOpen = true;
        drawer.setVisibility(View.VISIBLE);
        final PackageManager pm = getPackageManager();
        final String self = getPackageName();
        final ListView target = drawerList;
        new Thread(() -> {
            Intent q = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            final List<App> apps = new ArrayList<>();
            for (ResolveInfo ri : pm.queryIntentActivities(q, 0)) {
                if (ri.activityInfo.packageName.equals(self)) continue;
                App a = new App();
                a.label = ri.loadLabel(pm).toString();
                a.icon = ri.loadIcon(pm);
                a.intent = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                        .setClassName(ri.activityInfo.packageName, ri.activityInfo.name)
                        .addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED);
                apps.add(a);
            }
            final Collator c = Collator.getInstance(TR);
            Collections.sort(apps, (x, y) -> c.compare(x.label, y.label));
            h.post(() -> target.setAdapter(new AppAdapter(apps)));
        }).start();
    }

    void closeDrawer() {
        drawerOpen = false;
        if (drawer != null) drawer.setVisibility(View.GONE);
    }

    class AppAdapter extends BaseAdapter {
        final List<App> apps;
        AppAdapter(List<App> apps) { this.apps = apps; }
        @Override public int getCount() { return apps.size(); }
        @Override public Object getItem(int i) { return apps.get(i); }
        @Override public long getItemId(int i) { return i; }
        @Override public View getView(int i, View cv, ViewGroup parent) {
            LinearLayout row = (LinearLayout) cv;
            if (row == null) {
                row = new LinearLayout(MainActivity.this);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(dp(12), dp(10), dp(12), dp(10));
                row.addView(new ImageView(MainActivity.this), lp(dp(44), dp(44), 0));
                TextView t = tv("", 18, p.fg, font("sans-serif", Typeface.NORMAL));
                t.setPadding(dp(16), 0, 0, 0);
                row.addView(t);
            }
            App a = apps.get(i);
            ((ImageView) row.getChildAt(0)).setImageDrawable(a.icon);
            ((TextView) row.getChildAt(1)).setText(a.label);
            return row;
        }
    }

    // ---------- konum ----------
    void startLoc() {
        if (locOn || !hasLoc() || !resumed) return;
        try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this, Looper.getMainLooper());
            lm.registerGnssStatusCallback(gnss, h);
            alti.start();
            locOn = true;
        } catch (Exception ignored) { }
    }

    void stopLoc() {
        if (!locOn) return;
        lm.removeUpdates(this);
        lm.unregisterGnssStatusCallback(gnss);
        alti.stop();
        locOn = false;
    }

    @Override public void onLocationChanged(Location l) {
        long now = SystemClock.elapsedRealtime();
        sunLat = l.getLatitude();
        sunLon = l.getLongitude();
        if (!posKnown) { posKnown = true; maybeFetchWeather(); }
        if (l.hasBearing() && l.hasSpeed() && l.getSpeed() > 1.5f) { heading = l.getBearing(); headingAt = now; }
        last = l;
        lastFixAt = now;
        lastKmh = l.hasSpeed() ? l.getSpeed() * 3.6f : 0;
        SpeedAlert.check(prefs, lastKmh, l.getAccuracy());
        updateGps();
        // rakım arka planda çözülür; sürüş yokken sayaçları burası, sürüşte RideService sayar
        alti.resolve(l, h, (loc, a) -> {
            t.onLocation(loc, a, !ride);
            updateTrip();
        });
    }

    @Override public void onStatusChanged(String s, int st, Bundle e) { }
    @Override public void onProviderEnabled(String s) { updateGps(); }
    @Override public void onProviderDisabled(String s) { updateGps(); }

    // ---------- güncellemeler ----------
    void updateClock() {
        if (clock == null) return;
        Date now = new Date();
        clock.setText(fClock.format(now));
        date.setText(fDate.format(now));
    }

    void refreshBatt() {
        if (battText == null || battPct < 0) return;
        battText.setText("%" + battPct);
        int c = charging ? p.ok : battPct <= 20 ? p.bad : p.fg;
        battText.setTextColor(c);
        battIco.level = battPct;
        battIco.charging = charging;
        battIco.levelColor = c;
        battIco.cutColor = p.card;
        battIco.invalidateSelf();
    }

    void gpsState(int color, String text) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        gpsDot.setBackground(g);
        gpsText.setText(text);
        gpsText.setTextColor(color);
    }

    void showSpeed(boolean fix) {
        if (fix) {
            speed.setText(String.valueOf(Math.round(lastKmh)));
            speed.setTextColor(SpeedAlert.over(prefs, lastKmh) ? p.bad : p.speed);
        } else {
            speed.setText("0");
            speed.setTextColor(p.line);
        }
    }

    void updateGps() {
        if (gpsText == null) return;
        if (!hasLoc()) { showSpeed(false); gpsState(p.bad, "Konum izni yok"); return; }
        if (!lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) { showSpeed(false); gpsState(p.bad, "GPS kapalı"); return; }
        boolean fresh = last != null && SystemClock.elapsedRealtime() - lastFixAt < 4000;
        showSpeed(fresh);
        if (!fresh) gpsState(p.warn, satSeen == 0 ? "Uydu aranıyor"
                : bestCn0 < 30 ? "Sinyal zayıf · 0/" + satSeen
                : "Konum hesaplanıyor · " + satUsed + "/" + satSeen);
        else gpsState(p.ok, String.format(TR, "%d/%d uydu · ±%d m", satUsed, satSeen, Math.round(last.getAccuracy())));
    }

    void updateTrip() {
        if (stYol == null) return;
        stYol.setText(val(String.format(TR, "%.1f", t.tripM / 1000f), "km"));
        long min = t.movingMs / 60000;
        stSure.setText(String.format(TR, "%d:%02d", min / 60, min % 60));
        float avg = t.avgKmh();
        stOrt.setText(val(String.valueOf(Math.round(avg)), "km/h"));
        stMaks.setText(val(String.valueOf(Math.round(t.maxKmh)), "km/h"));
        if (stAlt != null) {
            stAlt.setText(Double.isNaN(t.alt) ? "–" : val(String.valueOf(Math.round(t.alt)), "m"));
            int sl = Float.isNaN(t.slope) ? 0 : Math.round(t.slope);
            stSlope.setText(Float.isNaN(t.slope) ? "–" : (sl < 0 ? "-%" + (-sl) : "%" + sl));
            stClimb.setText(val(String.valueOf(Math.round(t.climbM)), "m"));
        }
    }

    void updateSun() {
        if (sunChip == null) return;
        long now = System.currentTimeMillis();
        long[] s = sunTimes(now);
        String t = null;
        if (now < s[0] || now >= s[1]) t = "Hava karardı · ışıklarını aç";
        else if (s[1] - now < 3600000L) t = "Gün batımına " + ((s[1] - now + 59999) / 60000) + " dk";
        if (t == null) {
            if (sunChip.getVisibility() != View.GONE) sunChip.setVisibility(View.GONE);
            return;
        }
        if (!t.contentEquals(sunChip.getText())) sunChip.setText(t);
        if (sunChip.getVisibility() != View.VISIBLE) sunChip.setVisibility(View.VISIBLE);
    }

    void loadTrip() { t.load(prefs); }

    // ---------- hava ----------
    void maybeFetchWeather() {
        if (!prefs.getBoolean("weather", true) || !posKnown || wxBusy) return;
        long now = System.currentTimeMillis();
        if (now - wx.at < Weather.REFRESH_MS || now - lastWxTry < Weather.RETRY_MS) return;
        lastWxTry = now;
        wxBusy = true;
        final double lat = sunLat, lon = sunLon;
        new Thread(() -> {
            Weather w = null;
            try { w = Weather.fetch(lat, lon); } catch (Exception ignored) { } // çevrimdışı: eski veri kalır
            final Weather r = w;
            h.post(() -> {
                wxBusy = false;
                if (r == null) return;
                wx.tempC = r.tempC; wx.rainPct = r.rainPct; wx.windKmh = r.windKmh; wx.windFromDeg = r.windFromDeg; wx.at = r.at;
                wx.save(prefs);
                updateWeather();
            });
        }).start();
    }

    void updateWeather() {
        if (stWx == null) return;
        boolean on = prefs.getBoolean("weather", true);
        if (!on || !wx.has()) {
            stWx.setText("–");
            stWxLbl.setText("HAVA");
            stWind.setText("–");
            stWindLbl.setText("RÜZGAR");
            windIco.setAlpha(0);
            windIco.invalidateSelf();
            return;
        }
        String temp = Math.round(wx.tempC) + "°";
        if (wx.rainPct >= 0) {
            SpannableString sp = new SpannableString(temp + " %" + wx.rainPct);
            sp.setSpan(new RelativeSizeSpan(0.62f), temp.length(), sp.length(), 0);
            sp.setSpan(new ForegroundColorSpan(wx.rainPct >= 50 ? p.warn : p.sub), temp.length(), sp.length(), 0);
            stWx.setText(sp);
        } else stWx.setText(temp);
        long ageMin = (System.currentTimeMillis() - wx.at) / 60000;
        stWxLbl.setText(ageMin < 45 ? "HAVA" : ageMin < 120 ? ageMin + " DK ÖNCE" : (ageMin / 60) + " SA ÖNCE");
        boolean head = !Float.isNaN(heading) && SystemClock.elapsedRealtime() - headingAt < 30000;
        float hd = head ? heading : Float.NaN;
        stWind.setText(val(String.valueOf(Math.round(wx.windKmh)), "km/h"));
        stWindLbl.setText(Weather.relative(wx.windFromDeg, hd));
        windIco.setAlpha(255);
        windIco.rot = wx.windFromDeg + 180 - (head ? hd : 0); // okun ucu rüzgarın gittiği yön; yukarı = gidiş yönü (yoksa kuzey)
        windIco.invalidateSelf();
    }

    void saveTrip() { t.save(prefs); }
}
