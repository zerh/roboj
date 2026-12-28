package roboj.bluetooth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import org.robovm.apple.corebluetooth.CBAdvertisementData;
import org.robovm.apple.corebluetooth.CBCentralManager;
import org.robovm.apple.corebluetooth.CBCentralManagerDelegateAdapter;
import org.robovm.apple.corebluetooth.CBCentralManagerScanOptions;
import org.robovm.apple.corebluetooth.CBCharacteristic;
import org.robovm.apple.corebluetooth.CBCharacteristicProperties;
import org.robovm.apple.corebluetooth.CBCharacteristicWriteType;
import org.robovm.apple.corebluetooth.CBManagerState;
import org.robovm.apple.corebluetooth.CBPeripheral;
import org.robovm.apple.corebluetooth.CBPeripheralDelegateAdapter;
import org.robovm.apple.corebluetooth.CBService;
import org.robovm.apple.corebluetooth.CBUUID;
import org.robovm.apple.foundation.NSArray;
import org.robovm.apple.foundation.NSData;
import org.robovm.apple.foundation.NSError;
import org.robovm.apple.foundation.NSNumber;
import org.robovm.apple.foundation.NSUUID;
import roboj.ios.IosHost;

/** Core Bluetooth. All of it happens on the main thread. */
public final class IosRadio implements Radio {
    /** iOS asks for the permission when it is made, so it waits until the app needs it. */
    private CBCentralManager center;
    /** iOS does not keep the ones that listen. */
    private Watcher watcher;
    private final List<Consumer<Problem>> asking = new ArrayList<>();
    private Sight sight;
    /** iOS forgets a device that nobody keeps. */
    private final Map<String, CBPeripheral> known = new HashMap<>();
    private final Map<String, Session> open = new HashMap<>();

    public IosRadio(IosHost host) {}

    @Override
    public void prepare(Consumer<Problem> done) {
        if (center == null) {
            watcher = new Watcher();
            asking.add(done);
            center = new CBCentralManager(watcher, null);
        } else if (undecided(center.getState())) {
            asking.add(done);
        } else {
            done.accept(problem(center.getState()));
        }
    }

    private static boolean undecided(CBManagerState s) {
        return s == CBManagerState.Unknown || s == CBManagerState.Resetting;
    }

    private static Problem problem(CBManagerState s) {
        return s == CBManagerState.PoweredOn ? null : s == CBManagerState.PoweredOff ? Problem.OFF : s == CBManagerState.Unauthorized ? Problem.DENIED : Problem.MISSING;
    }

    @Override
    public Runnable scan(UUID service, Sight sight) {
        this.sight = sight;
        NSArray<CBUUID> only = service == null ? null : new NSArray<>(new CBUUID(service.toString()));
        center.scanForPeripherals(only, new CBCentralManagerScanOptions().setAllowsDuplicates(true));
        return () -> {
            // Another search may have begun after this one.
            if (this.sight != sight) return;
            this.sight = null;
            center.stopScan();
        };
    }

    @Override
    public Engine connect(String id, Events events) {
        CBPeripheral device = known.get(id);
        if (device == null && id.matches("[0-9A-Fa-f]{8}(-[0-9A-Fa-f]{4}){3}-[0-9A-Fa-f]{12}")) {
            NSArray<CBPeripheral> before = center.retrievePeripheralsWithId(new NSArray<>(new NSUUID(id)));
            if (before != null && !before.isEmpty()) device = before.first();
        }
        if (device == null) {
            events.lost("it is not near");
            return new Nothing();
        }
        known.put(id, device);
        Session session = new Session(id, device, events);
        open.put(id, session);
        center.connectPeripheral(device, null);
        return session;
    }

    private static String id(CBPeripheral p) {
        return p.getIdentifier().asString();
    }

    private static String said(NSError error) {
        return error == null ? "" : error.getLocalizedDescription();
    }

    private static UUID uuid(CBUUID id) {
        return Uuids.of(id.getUUIDString());
    }

    private final class Watcher extends CBCentralManagerDelegateAdapter {
        @Override
        public void didUpdateState(CBCentralManager c) {
            if (undecided(c.getState())) return;
            List<Consumer<Problem>> all = new ArrayList<>(asking);
            asking.clear();
            for (Consumer<Problem> a : all) a.accept(problem(c.getState()));
        }

        @Override
        public void didDiscoverPeripheral(CBCentralManager c, CBPeripheral p, CBAdvertisementData says, NSNumber strength) {
            known.put(id(p), p);
            String name = says.getLocalName();
            if (sight != null) sight.seen(id(p), name == null ? p.getName() : name, strength.intValue());
        }

        @Override
        public void didConnectPeripheral(CBCentralManager c, CBPeripheral p) {
            Session s = open.get(id(p));
            if (s != null) p.discoverServices(null);
        }

        @Override
        public void didFailToConnectPeripheral(CBCentralManager c, CBPeripheral p, NSError error) {
            lost(p, error);
        }

        @Override
        public void didDisconnectPeripheral(CBCentralManager c, CBPeripheral p, NSError error) {
            lost(p, error);
        }

        private void lost(CBPeripheral p, NSError error) {
            Session s = open.remove(id(p));
            if (s != null) s.events.lost(said(error));
        }
    }

    /** A device that was not there. */
    private static final class Nothing implements Engine {
        @Override public void read(UUID service, UUID value) {}
        @Override public void write(UUID service, UUID value, byte[] data) {}
        @Override public void listen(UUID service, UUID value) {}
        @Override public void close() {}
    }

    private final class Session extends CBPeripheralDelegateAdapter implements Engine {
        private final String id;
        private final CBPeripheral device;
        private final Events events;
        /** The services whose values have not arrived yet. */
        private int missing;
        /** The one that is being read: iOS tells it in the same way as a change. */
        private CBCharacteristic reading;

        Session(String id, CBPeripheral device, Events events) {
            this.id = id;
            this.device = device;
            this.events = events;
            device.setDelegate(this);
        }

        @Override
        public void didDiscoverServices(CBPeripheral p, NSError error) {
            NSArray<CBService> all = p.getServices();
            if (error != null || all == null) {
                events.lost(said(error));
                return;
            }
            missing = all.size();
            if (missing == 0) events.ready();
            for (CBService s : all) p.discoverCharacteristics(null, s);
        }

        @Override
        public void didDiscoverCharacteristics(CBPeripheral p, CBService service, NSError error) {
            if (--missing == 0) events.ready();
        }

        private CBCharacteristic find(UUID service, UUID value) {
            for (CBService s : device.getServices()) {
                if (!uuid(s.getUUID()).equals(service) || s.getCharacteristics() == null) continue;
                for (CBCharacteristic c : s.getCharacteristics()) if (uuid(c.getUUID()).equals(value)) return c;
            }
            events.failed("the device does not have it");
            return null;
        }

        private void ended(NSError error, byte[] data) {
            if (error == null) events.done(data);
            else events.failed(said(error));
        }

        @Override
        public void read(UUID service, UUID value) {
            reading = find(service, value);
            if (reading != null) device.readValue(reading);
        }

        @Override
        public void write(UUID service, UUID value, byte[] data) {
            CBCharacteristic c = find(service, value);
            if (c == null) return;
            boolean answers = c.getProperties().contains(CBCharacteristicProperties.Write);
            device.writeValue(new NSData(data), c, answers ? CBCharacteristicWriteType.WithResponse : CBCharacteristicWriteType.WithoutResponse);
            if (!answers) events.done(null);
        }

        @Override
        public void listen(UUID service, UUID value) {
            CBCharacteristic c = find(service, value);
            if (c != null) device.setNotifyValue(true, c);
        }

        @Override
        public void close() {
            if (open.remove(id, this)) center.cancelPeripheralConnection(device);
        }

        @Override
        public void didUpdateValue(CBPeripheral p, CBCharacteristic c, NSError error) {
            byte[] data = c.getValue() == null ? new byte[0] : c.getValue().getBytes();
            if (reading != null && reading.getUUID().getUUIDString().equals(c.getUUID().getUUIDString())) {
                reading = null;
                ended(error, data);
            } else if (error == null) {
                events.heard(uuid(c.getService().getUUID()), uuid(c.getUUID()), data);
            }
        }

        @Override
        public void didWriteValue(CBPeripheral p, CBCharacteristic c, NSError error) {
            ended(error, null);
        }

        @Override
        public void didUpdateNotificationState(CBPeripheral p, CBCharacteristic c, NSError error) {
            ended(error, null);
        }
    }
}
