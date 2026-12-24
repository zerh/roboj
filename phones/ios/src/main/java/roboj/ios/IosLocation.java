package roboj.ios;

import java.util.HashSet;
import java.util.Set;
import org.robovm.apple.corelocation.CLAuthorizationStatus;
import org.robovm.apple.corelocation.CLLocation;
import org.robovm.apple.corelocation.CLLocationManager;
import org.robovm.apple.corelocation.CLLocationManagerDelegateAdapter;
import org.robovm.apple.foundation.NSArray;
import org.robovm.apple.foundation.NSError;
import roboj.device.Answer;
import roboj.device.Location;
import roboj.device.Position;
import roboj.platform.Words;

/** {@link Location} with Core Location. */
final class IosLocation implements Location {
    /** iOS does not retain delegates: they are kept here while they work. */
    private final Set<Request> working = new HashSet<>();

    @Override
    public void locate(Answer<Position> answer) {
        new Request(answer, true).start();
    }

    @Override
    public Watch follow(Answer<Position> answer) {
        Request r = new Request(answer, false);
        r.start();
        return r::finish;
    }

    private final class Request extends CLLocationManagerDelegateAdapter {
        private final CLLocationManager manager = new CLLocationManager();
        private final Answer<Position> answer;
        private final boolean once;
        private boolean asked, done;

        Request(Answer<Position> answer, boolean once) {
            this.answer = answer;
            this.once = once;
        }

        void start() {
            working.add(this);
            manager.setDelegate(this);
            manager.requestWhenInUseAuthorization();
        }

        void finish() {
            if (done) return;
            done = true;
            manager.stopUpdatingLocation();
            manager.setDelegate(null);
            working.remove(this);
        }

        @Override
        public void locationManagerDidChangeAuthorization(CLLocationManager m) {
            CLAuthorizationStatus s = CLLocationManager.getAuthorizationStatus();
            if (done || s == CLAuthorizationStatus.NotDetermined) return;
            if (s == CLAuthorizationStatus.Denied || s == CLAuthorizationStatus.Restricted) {
                finish();
                answer.denied();
            } else if (!asked) {
                asked = true;
                if (once) m.requestLocation();
                else m.startUpdatingLocation();
            }
        }

        @Override
        public void didUpdateLocations(CLLocationManager m, NSArray<CLLocation> found) {
            if (done || found.isEmpty()) return;
            CLLocation l = found.last();
            if (once) finish();
            answer.ok(new Position(l.getCoordinate().getLatitude(), l.getCoordinate().getLongitude(), l.getHorizontalAccuracy()));
        }

        @Override
        public void didFail(CLLocationManager m, NSError error) {
            // While following, it is a moment without signal: iOS keeps trying.
            if (done || !once) return;
            finish();
            answer.failed(Words.say("No pude obtener la ubicación", "Could not get the location"));
        }
    }
}
