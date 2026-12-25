package roboj.desktop;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The internet of the simulated phone. The app's connections go through a small SOCKS server of this
 * same process, which can delay them or cut them. The app notices nothing: it is what Java offers to
 * those who are behind a proxy.
 */
final class SimulatedNetwork extends ProxySelector {
    enum Speed {
        NORMAL("Normal", 0, 0),
        SLOW("Slow, as with a weak signal", 600, 40_000),
        OFF("No internet", 0, 0);

        private final String label;
        /** Milliseconds to connect, and bytes per second. Zero is as fast as it can. */
        final int delay, bytes;

        Speed(String label, int delay, int bytes) {
            this.label = label;
            this.delay = delay;
            this.bytes = bytes;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final ProxySelector before = ProxySelector.getDefault();
    private final Set<Socket> open = ConcurrentHashMap.newKeySet();
    private final ServerSocket server;
    private volatile Speed speed = Speed.NORMAL;

    SimulatedNetwork() throws IOException {
        server = new ServerSocket(0, 50, InetAddress.getLoopbackAddress());
        Thread.ofPlatform().daemon().name("roboj-network").start(this::accept);
    }

    /** From now on, all the connections of this process are those of the phone. */
    void install() {
        ProxySelector.setDefault(this);
    }

    Speed speed() {
        return speed;
    }

    void speed(Speed next) {
        speed = next;
        // Without internet, what was connected is cut too, as when entering a tunnel.
        if (next == Speed.OFF) open.forEach(SimulatedNetwork::close);
    }

    @Override
    public List<Proxy> select(URI uri) {
        List<Proxy> real = before == null ? List.of(Proxy.NO_PROXY) : before.select(uri);
        // Sockets always go through here, because they stay open and can be cut later.
        boolean stays = "socket".equals(uri.getScheme());
        if (speed == Speed.NORMAL && !(stays && real.contains(Proxy.NO_PROXY))) return real;
        return List.of(new Proxy(Proxy.Type.SOCKS, server.getLocalSocketAddress()));
    }

    @Override
    public void connectFailed(URI uri, SocketAddress address, IOException e) {
        if (before != null) before.connectFailed(uri, address, e);
    }

    // ---- server ----

    private void accept() {
        while (true) {
            try {
                Socket phone = server.accept();
                Thread.ofVirtual().start(() -> serve(phone));
            } catch (IOException e) {
                return;
            }
        }
    }

    private void serve(Socket phone) {
        // It must not go through the proxy that it is.
        try (phone; Socket outside = new Socket(Proxy.NO_PROXY)) {
            open.add(phone);
            open.add(outside);
            DataInputStream in = new DataInputStream(phone.getInputStream());
            OutputStream out = phone.getOutputStream();
            in.readByte();
            in.skipNBytes(in.readUnsignedByte());
            out.write(new byte[] {5, 0});
            in.skipNBytes(3);
            String host = host(in);
            int port = in.readUnsignedShort();
            Speed now = speed;
            if (now == Speed.OFF) {
                out.write(new byte[] {5, 3, 0, 1, 0, 0, 0, 0, 0, 0}); // Network unreachable.
                return;
            }
            Thread.sleep(now.delay);
            try {
                outside.connect(new InetSocketAddress(host, port), 15_000);
            } catch (IOException e) {
                out.write(new byte[] {5, 4, 0, 1, 0, 0, 0, 0, 0, 0}); // Host unreachable.
                return;
            }
            out.write(new byte[] {5, 0, 0, 1, 0, 0, 0, 0, 0, 0});
            Thread up = Thread.ofVirtual().start(() -> pass(phone, outside));
            pass(outside, phone);
            up.join();
        } catch (IOException | InterruptedException e) {
            // Whoever was on the other side left.
        } finally {
            open.remove(phone);
            open.removeIf(Socket::isClosed);
        }
    }

    private static String host(DataInputStream in) throws IOException {
        int type = in.readUnsignedByte();
        byte[] address = in.readNBytes(type == 1 ? 4 : type == 4 ? 16 : in.readUnsignedByte());
        return type == 3 ? new String(address, StandardCharsets.US_ASCII) : InetAddress.getByAddress(address).getHostAddress();
    }

    private void pass(Socket from, Socket to) {
        try {
            InputStream in = from.getInputStream();
            OutputStream out = to.getOutputStream();
            byte[] part = new byte[4096];
            for (int n; (n = in.read(part)) >= 0; ) {
                Speed now = speed;
                if (now.bytes > 0) Thread.sleep(1000L * n / now.bytes);
                out.write(part, 0, n);
            }
            to.shutdownOutput();
        } catch (IOException | InterruptedException e) {
            close(from);
            close(to);
        }
    }

    private static void close(Socket s) {
        try {
            s.close();
        } catch (IOException e) {
            // It was already closed.
        }
    }
}
