package roboj.android;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import roboj.device.Answer;
import roboj.device.Location;
import roboj.device.Position;
import roboj.platform.Words;

/** {@link Location} with the phone's own services, without Google's. */
final class AndroidLocation implements Location {
    private final Activity activity;
    private final Requests requests;
    private final Handler main = new Handler(Looper.getMainLooper());

    AndroidLocation(Activity activity, Requests requests) {
        this.activity = activity;
        this.requests = requests;
    }

    private void allowed(Answer<Position> answer, Runnable action) {
        requests.permission(yes -> {
            if (yes) action.run();
            else answer.denied();
        }, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    @Override
    public void locate(Answer<Position> answer) {
        allowed(answer, () -> once(answer));
    }

    @Override
    public Watch follow(Answer<Position> answer) {
        Following f = new Following(answer);
        allowed(answer, f::start);
        return f::stop;
    }

    /** Listens to the GPS and to the network, and keeps the better one. */
    private final class Following implements LocationListener {
        private final LocationManager manager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        private final Answer<Position> answer;
        private android.location.Location last;
        private boolean stopped;

        Following(Answer<Position> answer) {
            this.answer = answer;
        }

        void start() {
            if (stopped) return;
            boolean any = false;
            for (String p : new String[] {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
                if (!manager.isProviderEnabled(p)) continue;
                try {
                    manager.requestLocationUpdates(p, 1000, 1, this, Looper.getMainLooper());
                    any = true;
                } catch (SecurityException e) {
                    continue; // Only approximate location was allowed.
                }
                android.location.Location known = safeLast(manager, p);
                if (known != null && System.currentTimeMillis() - known.getTime() < 60_000) onLocationChanged(known);
            }
            if (!any) answer.failed(Words.say("Activa la ubicación del teléfono", "Turn on the phone's location"));
        }

        void stop() {
            stopped = true;
            manager.removeUpdates(this);
        }

        @Override
        public void onLocationChanged(android.location.Location l) {
            if (stopped) return;
            // The network is less exact: it only counts if the GPS has said nothing for a while.
            if (last != null && l.getAccuracy() > last.getAccuracy() * 2 && l.getTime() - last.getTime() < 10_000) return;
            last = l;
            answer.ok(position(l));
        }

        @Override public void onStatusChanged(String p, int s, Bundle extras) {}
        @Override public void onProviderEnabled(String p) {}
        @Override public void onProviderDisabled(String p) {}
    }

    private static Position position(android.location.Location l) {
        return new Position(l.getLatitude(), l.getLongitude(), l.getAccuracy());
    }

    @SuppressWarnings({"deprecation", "MissingPermission"})
    private void once(Answer<Position> answer) {
        LocationManager manager = (LocationManager) activity.getSystemService(Context.LOCATION_SERVICE);
        android.location.Location best = null;
        for (String p : manager.getProviders(true)) {
            android.location.Location l = safeLast(manager, p);
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        }
        if (best != null && System.currentTimeMillis() - best.getTime() < 60_000) {
            answer.ok(position(best));
            return;
        }
        String provider = manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER) ? LocationManager.NETWORK_PROVIDER : LocationManager.GPS_PROVIDER;
        if (!manager.isProviderEnabled(provider)) {
            answer.failed(Words.say("Activa la ubicación del teléfono", "Turn on the phone's location"));
            return;
        }
        android.location.Location fallback = best;
        boolean[] done = {false};
        LocationListener listener = new LocationListener() {
            @Override
            public void onLocationChanged(android.location.Location l) {
                if (done[0]) return;
                done[0] = true;
                answer.ok(position(l));
            }

            @Override public void onStatusChanged(String p, int s, Bundle extras) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        try {
            manager.requestSingleUpdate(provider, listener, Looper.getMainLooper());
        } catch (SecurityException e) {
            answer.denied();
            return;
        }
        main.postDelayed(() -> {
            if (done[0]) return;
            done[0] = true;
            manager.removeUpdates(listener);
            if (fallback != null) answer.ok(position(fallback));
            else answer.failed(Words.say("No pude obtener la ubicación", "Could not get the location"));
        }, 20_000);
    }

    private static android.location.Location safeLast(LocationManager m, String provider) {
        try {
            return m.getLastKnownLocation(provider);
        } catch (SecurityException e) {
            return null; // Only approximate location was allowed.
        }
    }
}
