package roboj.bluetooth;

import java.util.UUID;
import java.util.function.Consumer;

/** The Bluetooth of each phone. Apps use {@link Bluetooth}. All that it tells can come from any thread. */
public interface Radio {
    /** Asks for the permission if it is missing. {@code done} receives null if it can be used. */
    void prepare(Consumer<Problem> done);

    /** {@code service} can be null, for all of them. What it returns stops looking. */
    Runnable scan(UUID service, Sight sight);

    Engine connect(String id, Events events);

    /** A device that is near. It is told again for as long as it is seen. */
    interface Sight {
        /** {@code name} can be null, and {@code strength} is in dBm. */
        void seen(String id, String name, int strength);
    }

    /** An open connection. It is only asked for one thing at a time, and it answers with {@link Events#done} or {@link Events#failed}. */
    interface Engine {
        void read(UUID service, UUID value);

        void write(UUID service, UUID value, byte[] data);

        void listen(UUID service, UUID value);

        /** After this, it tells nothing else. */
        void close();
    }

    interface Events {
        void ready();

        /** Also when it could not connect. */
        void lost(String why);

        /** {@code data} is only of a reading. */
        void done(byte[] data);

        void failed(String why);

        /** Something that was listened to has changed. */
        void heard(UUID service, UUID value, byte[] data);
    }
}
