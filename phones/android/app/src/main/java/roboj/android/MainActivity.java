package roboj.android;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;

public class MainActivity extends Activity {
    private RobojView view;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        view = new RobojView(this, new @MAIN@(), isDark(getResources().getConfiguration()));
        view.textScale(getResources().getConfiguration().fontScale);
        setContentView(view);
    }

    private static boolean isDark(Configuration c) {
        return (c.uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    @Override
    public void onConfigurationChanged(Configuration c) {
        super.onConfigurationChanged(c);
        view.dark(isDark(c));
        view.textScale(c.fontScale);
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        view.requests.onActivityResult(request, result, data);
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        view.requests.onPermissions(request, results);
    }

    @Override
    @SuppressWarnings({"deprecation", "MissingSuperCall"})
    public void onBackPressed() {
        if (view.back()) return;
        // The music goes on, and coming back finds the app as it was.
        if (PlayerService.active()) moveTaskToBack(true);
        else finish();
    }
}
