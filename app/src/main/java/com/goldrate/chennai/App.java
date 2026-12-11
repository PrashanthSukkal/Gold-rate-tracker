package com.goldrate.chennai;

import android.app.Application;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

/** Saves any crash to crash.txt so the app can show it on the next launch. */
public class App extends Application {
    static File crashFile(android.content.Context c) {
        return new File(c.getFilesDir(), "crash.txt");
    }

    static String trace(Throwable t) {
        StringWriter sw = new StringWriter();
        t.printStackTrace(new PrintWriter(sw));
        return sw.toString();
    }

    @Override
    public void onCreate() {
        super.onCreate();
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, ex) -> {
            try (FileOutputStream out = new FileOutputStream(crashFile(this))) {
                out.write(("Thread: " + thread.getName() + "\n" + trace(ex)).getBytes(StandardCharsets.UTF_8));
            } catch (Exception ignored) {
            }
            if (prev != null) prev.uncaughtException(thread, ex);
        });
    }
}
