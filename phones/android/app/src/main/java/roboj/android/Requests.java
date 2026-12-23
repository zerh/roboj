package roboj.android;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.util.SparseArray;

/** Convierte las respuestas de Android, que llegan a la Activity, en llamadas directas. */
final class Requests {
    interface OnResult {
        void result(boolean ok, Intent data);
    }

    interface OnPermission {
        void granted(boolean yes);
    }

    private final Activity activity;
    private final SparseArray<OnResult> results = new SparseArray<>();
    private final SparseArray<OnPermission> permissions = new SparseArray<>();
    private int next = 100;

    Requests(Activity activity) {
        this.activity = activity;
    }

    /** Falso si no hay ninguna app que atienda el pedido. */
    @SuppressWarnings("deprecation")
    boolean start(Intent intent, OnResult done) {
        int id = next++;
        results.put(id, done);
        try {
            activity.startActivityForResult(intent, id);
            return true;
        } catch (ActivityNotFoundException e) {
            results.remove(id);
            return false;
        }
    }

    void onActivityResult(int id, int result, Intent data) {
        OnResult r = results.get(id);
        results.remove(id);
        if (r != null) r.result(result == Activity.RESULT_OK, data);
    }

    void permission(OnPermission done, String... names) {
        for (String n : names) {
            if (activity.checkSelfPermission(n) == PackageManager.PERMISSION_GRANTED) {
                done.granted(true);
                return;
            }
        }
        int id = next++;
        permissions.put(id, done);
        activity.requestPermissions(names, id);
    }

    void onPermissions(int id, int[] answers) {
        OnPermission p = permissions.get(id);
        permissions.remove(id);
        if (p == null) return;
        boolean any = false;
        for (int a : answers) any |= a == PackageManager.PERMISSION_GRANTED;
        p.granted(any);
    }
}
