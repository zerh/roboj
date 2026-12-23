package roboj.android;

import android.app.Activity;
import android.content.res.Configuration;
import android.os.Bundle;

public class MainActivity extends Activity {
    private RobojView view;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        view = new RobojView(this, new @MAIN@(), isDark(getResources().getConfiguration()));
        setContentView(view);
    }

    private static boolean isDark(Configuration c) {
        return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        view.dark(isDark(c));
    }

    @Override
    @SuppressWarnings({"deprecation", "MissingSuperCall"})
    public void onBackPressed() {
        if (!view.back()) finish();
    }
}
