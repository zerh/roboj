package roboj.bluetooth;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothManager;
import android.bluetooth.BluetoothProfile;
import android.bluetooth.BluetoothStatusCodes;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanFilter;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelUuid;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import roboj.android.AndroidHost;

/** Until Android 11, looking for devices needs the permission of the location, because with them it can be known where one is. */
@SuppressLint("MissingPermission")
public final class AndroidRadio implements Radio {
    private static final String SCAN = "android.permission.BLUETOOTH_SCAN", CONNECT = "android.permission.BLUETOOTH_CONNECT", LOCATION = "android.permission.ACCESS_FINE_LOCATION";

    private final AndroidHost host;

    public AndroidRadio(AndroidHost host) {
        this.host = host;
    }

    private BluetoothAdapter adapter() {
        BluetoothManager m = host.activity().getSystemService(BluetoothManager.class);
        return m == null ? null : m.getAdapter();
    }

    @Override
    public void prepare(Consumer<Problem> done) {
        BluetoothAdapter adapter = adapter();
        if (adapter == null) {
            done.accept(Problem.MISSING);
            return;
        }
        ask(Build.VERSION.SDK_INT >= 31 ? List.of(SCAN, CONNECT) : List.of(LOCATION), yes -> done.accept(!yes ? Problem.DENIED : adapter.isEnabled() ? null : Problem.OFF));
    }

    private void ask(List<String> permissions, Consumer<Boolean> done) {
        if (permissions.isEmpty()) {
            done.accept(true);
            return;
        }
        host.permission(permissions.get(0), yes -> {
            if (yes) ask(permissions.subList(1, permissions.size()), done);
            else done.accept(false);
        });
    }

    @Override
    public Runnable scan(UUID service, Sight sight) {
        BluetoothLeScanner scanner = adapter().getBluetoothLeScanner();
        if (scanner == null) return () -> {};
        ScanCallback callback = new ScanCallback() {
            @Override
            public void onScanResult(int type, ScanResult r) {
                String name = r.getScanRecord() == null ? null : r.getScanRecord().getDeviceName();
                sight.seen(r.getDevice().getAddress(), name == null ? r.getDevice().getName() : name, r.getRssi());
            }

            @Override
            public void onScanFailed(int code) {
                System.err.println("RoboJ: Android does not look for devices now, code " + code);
            }
        };
        List<ScanFilter> only = service == null ? List.of() : List.of(new ScanFilter.Builder().setServiceUuid(new ParcelUuid(service)).build());
        scanner.startScan(only, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), callback);
        return () -> {
            // It was turned off meanwhile, and then it has already stopped.
            if (adapter().isEnabled()) scanner.stopScan(callback);
        };
    }

    @Override
    public Engine connect(String id, Events events) {
        // It was kept in another phone.
        if (!BluetoothAdapter.checkBluetoothAddress(id)) {
            events.lost("it is not a device of this phone");
            return new Nothing();
        }
        return new Session(host.activity(), adapter().getRemoteDevice(id), events);
    }

    private static final class Nothing implements Engine {
        @Override public void read(UUID service, UUID value) {}
        @Override public void write(UUID service, UUID value, byte[] data) {}
        @Override public void listen(UUID service, UUID value) {}
        @Override public void close() {}
    }

    private static final class Session extends BluetoothGattCallback implements Engine {
        /** What a device writes to be told of the changes of a value. */
        private static final UUID CHANGES = Uuids.of("2902");
        private static final int LONGEST = 517, MOMENT = 2000;

        private final Handler main = new Handler(Looper.getMainLooper());
        private final Events events;
        private final BluetoothGatt gatt;
        private boolean looked;
        private volatile boolean closed;

        Session(Activity activity, BluetoothDevice device, Events events) {
            this.events = events;
            gatt = device.connectGatt(activity.getApplicationContext(), false, this, BluetoothDevice.TRANSPORT_LE);
        }

        @Override
        public void onConnectionStateChange(BluetoothGatt g, int status, int state) {
            if (state == BluetoothProfile.STATE_CONNECTED) {
                main.post(() -> {
                    if (closed) return;
                    // Without this, each message has 20 bytes. Some devices do not even answer.
                    if (g.requestMtu(LONGEST)) main.postDelayed(this::look, MOMENT);
                    else look();
                });
            } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                events.lost("" + status);
            }
        }

        @Override
        public void onMtuChanged(BluetoothGatt g, int size, int status) {
            main.post(this::look);
        }

        private void look() {
            if (looked || closed) return;
            looked = true;
            if (!gatt.discoverServices()) events.lost("services");
        }

        @Override
        public void onServicesDiscovered(BluetoothGatt g, int status) {
            if (status == BluetoothGatt.GATT_SUCCESS) events.ready();
            else events.lost("" + status);
        }

        /** Null, and it is told, if the device does not have it. */
        private BluetoothGattCharacteristic find(UUID service, UUID value) {
            BluetoothGattService s = gatt.getService(service);
            BluetoothGattCharacteristic c = s == null ? null : s.getCharacteristic(value);
            if (c == null) events.failed("the device does not have it");
            return c;
        }

        private void begun(boolean yes) {
            if (!yes) events.failed("Android could not begin");
        }

        private void ended(int status, byte[] data) {
            if (status == BluetoothGatt.GATT_SUCCESS) events.done(data);
            else events.failed("code " + status);
        }

        @Override
        public void read(UUID service, UUID value) {
            BluetoothGattCharacteristic c = find(service, value);
            if (c != null) begun(gatt.readCharacteristic(c));
        }

        @SuppressWarnings("deprecation")
        @Override
        public void write(UUID service, UUID value, byte[] data) {
            BluetoothGattCharacteristic c = find(service, value);
            if (c == null) return;
            boolean answers = (c.getProperties() & BluetoothGattCharacteristic.PROPERTY_WRITE) != 0;
            int type = answers ? BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT : BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE;
            if (Build.VERSION.SDK_INT >= 33) {
                begun(gatt.writeCharacteristic(c, data, type) == BluetoothStatusCodes.SUCCESS);
                return;
            }
            c.setWriteType(type);
            c.setValue(data);
            begun(gatt.writeCharacteristic(c));
        }

        @SuppressWarnings("deprecation")
        @Override
        public void listen(UUID service, UUID value) {
            BluetoothGattCharacteristic c = find(service, value);
            if (c == null) return;
            BluetoothGattDescriptor d = c.getDescriptor(CHANGES);
            if (d == null || !gatt.setCharacteristicNotification(c, true)) {
                events.failed("the device does not tell when it changes");
                return;
            }
            boolean notifies = (c.getProperties() & BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0;
            byte[] yes = notifies ? BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE : BluetoothGattDescriptor.ENABLE_INDICATION_VALUE;
            if (Build.VERSION.SDK_INT >= 33) {
                begun(gatt.writeDescriptor(d, yes) == BluetoothStatusCodes.SUCCESS);
                return;
            }
            d.setValue(yes);
            begun(gatt.writeDescriptor(d));
        }

        @Override
        public void close() {
            closed = true;
            gatt.disconnect();
            gatt.close();
        }

        @Override
        public void onCharacteristicWrite(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            ended(status, null);
        }

        @Override
        public void onDescriptorWrite(BluetoothGatt g, BluetoothGattDescriptor d, int status) {
            ended(status, null);
        }

        // Since Android 13 the data comes with the call, and before it was in the value.

        @Override
        public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] data, int status) {
            ended(status, data);
        }

        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c, byte[] data) {
            events.heard(c.getService().getUuid(), c.getUuid(), data);
        }

        @SuppressWarnings("deprecation")
        @Override
        public void onCharacteristicRead(BluetoothGatt g, BluetoothGattCharacteristic c, int status) {
            ended(status, c.getValue());
        }

        @SuppressWarnings("deprecation")
        @Override
        public void onCharacteristicChanged(BluetoothGatt g, BluetoothGattCharacteristic c) {
            events.heard(c.getService().getUuid(), c.getUuid(), c.getValue().clone());
        }
    }
}
