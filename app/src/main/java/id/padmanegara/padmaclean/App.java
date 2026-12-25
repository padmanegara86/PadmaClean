package id.padmanegara.padmaclean;

import android.app.Application;
import android.content.Context;

/**
 * attachBaseContext berjalan sebelum ContentProvider dan Activity,
 * jadi crash handler terpasang paling awal (v1.0 mental di titik itu).
 */
public class App extends Application {
    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        CrashLog.install(this);
    }
}
