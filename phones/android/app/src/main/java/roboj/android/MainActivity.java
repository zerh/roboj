package roboj.android;

import android.app.Activity;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Build;
import android.os.Bundle;
import android.window.OnBackInvokedDispatcher;
import roboj.ui.AppState;

public class MainActivity extends Activity {
    private RobojView view;
    /** {@code began} is false until the window is in front for the first time: until then nothing covers the app. */
    private boolean started, resumed, focused, began;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        // Some apps open the link inside of themselves. There is only one of this app, and it is in its place.
        if (!isTaskRoot() && link(getIntent()) != null) {
            startActivity(new Intent(getIntent()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            finish();
            return;
        }
        view = new RobojView(this, new @MAIN@(), isDark(getResources().getConfiguration()));
        view.textScale(getResources().getConfiguration().fontScale);
        setContentView(view);
        // From Android 16, onBackPressed is not called.
        if (Build.VERSION.SDK_INT >= 33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::goBack);
        // If Android is only opening it again, the link was already told.
        if (state == null) tell(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        tell(intent);
    }

    private void tell(Intent intent) {
        String link = link(intent);
        if (link != null && view != null) view.link(link);
    }

    /** Null if it was not opened with one, or if it is an old one, from the list of recent apps. */
    private static String link(Intent intent) {
        boolean old = intent == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0;
        return old || !Intent.ACTION_VIEW.equals(intent.getAction()) ? null : intent.getDataString();
    }

    @Override
    protected void onStart() {
        super.onStart();
        started = true;
        tell();
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        tell();
    }

    /** The notifications and some dialogs of the system take the focus without a pause. */
    @Override
    public void onWindowFocusChanged(boolean has) {
        super.onWindowFocusChanged(has);
        focused = has;
        if (has) began = true;
        tell();
    }

    @Override
    protected void onPause() {
        super.onPause();
        resumed = false;
        tell();
    }

    @Override
    protected void onStop() {
        super.onStop();
        started = false;
        // When the language changes, Android closes the activity to open it again: nobody left.
        if (!isChangingConfigurations()) tell();
    }

    private void tell() {
        view.appState(!started ? AppState.HIDDEN : !began || resumed && focused ? AppState.ACTIVE : AppState.COVERED);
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
        goBack();
    }

    private void goBack() {
        if (view.back()) return;
        // The music goes on, and coming back finds the app as it was.
        if (PlayerService.active()) moveTaskToBack(true);
        else finish();
    }
}
