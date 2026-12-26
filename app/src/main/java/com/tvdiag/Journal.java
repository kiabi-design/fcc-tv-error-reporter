package com.tvdiag;

import android.content.Context;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/** Локальный журнал. Два файла по 1 МБ, старое вытесняется. */
final class Journal {
    private static final long LIMIT = 1024 * 1024;

    static synchronized void add(Context c, String tag, String text) {
        File f = new File(c.getFilesDir(), "journal.txt");
        if (f.length() > LIMIT) {
            File old = new File(c.getFilesDir(), "journal.old.txt");
            old.delete();
            f.renameTo(old);
        }
        String time = new SimpleDateFormat("dd.MM HH:mm:ss.SSS", Locale.US).format(new Date());
        try (Writer w = new OutputStreamWriter(new FileOutputStream(f, true), StandardCharsets.UTF_8)) {
            w.write(time + " [" + tag + "] " + text + "\n");
        } catch (IOException e) {
            android.util.Log.w("tvdiag", e);
        }
    }

    static synchronized String read(Context c) {
        StringBuilder sb = new StringBuilder();
        for (String name : new String[]{"journal.old.txt", "journal.txt"}) {
            try (BufferedReader r = new BufferedReader(new InputStreamReader(
                    new FileInputStream(new File(c.getFilesDir(), name)), StandardCharsets.UTF_8))) {
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
            } catch (IOException ignored) {
            }
        }
        return sb.toString();
    }

    static synchronized void clear(Context c) {
        new File(c.getFilesDir(), "journal.txt").delete();
        new File(c.getFilesDir(), "journal.old.txt").delete();
    }
}
