package roboj.testing;

import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import roboj.platform.Disk;

/** A {@link Disk} that forgets everything when the test ends. */
final class MemoryDisk implements Disk {
    private final Map<String, byte[]> files;

    MemoryDisk(Map<String, byte[]> files) {
        this.files = files;
    }

    @Override
    public synchronized byte[] read(String path) {
        byte[] data = files.get(path);
        return data == null ? null : data.clone();
    }

    @Override
    public synchronized void write(String path, byte[] data) {
        files.put(path, data.clone());
    }

    @Override
    public synchronized boolean exists(String path) {
        return files.containsKey(path) || !list(path).isEmpty();
    }

    @Override
    public synchronized void delete(String path) {
        files.keySet().removeIf(p -> p.equals(path) || p.startsWith(path + "/"));
    }

    @Override
    public synchronized List<String> list(String folder) {
        TreeSet<String> out = new TreeSet<>();
        for (String p : files.keySet()) {
            if (!p.startsWith(folder + "/")) continue;
            String rest = p.substring(folder.length() + 1);
            int slash = rest.indexOf('/');
            out.add(slash < 0 ? rest : rest.substring(0, slash + 1));
        }
        return List.copyOf(out);
    }
}
