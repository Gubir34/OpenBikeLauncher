package tr.bisiklet.launcher;

import android.content.Context;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;

/**
 * Yalnızca test için bayraklar: /sdcard/Android/data/tr.bisiklet.launcher/files/debug dosyasındaki satırlar.
 * Bu klasöre başka uygulamalar yazamaz; adb ile yazılır, ör.:
 *   adb shell "echo sos-dry-run > /sdcard/Android/data/tr.bisiklet.launcher/files/debug"
 */
class Debug {
    static boolean has(Context c, String flag) {
        try {
            File dir = c.getExternalFilesDir(null);
            if (dir == null) return false;
            File f = new File(dir, "debug");
            if (!f.exists()) return false;
            try (BufferedReader r = new BufferedReader(new FileReader(f))) {
                for (String line; (line = r.readLine()) != null; ) if (line.trim().equals(flag)) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }
}
