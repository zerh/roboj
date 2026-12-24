package roboj.platform;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A {@link Disk} on a real folder. All the platforms use it, each with its own. */
public final class FolderDisk implements Disk {
    private final File root;

    public FolderDisk(File root) {
        this.root = root;
    }

    private File file(String path) {
        return path.isEmpty() ? root : new File(root, path);
    }

    @Override
    public synchronized byte[] read(String path) {
        File f = file(path);
        if (!f.isFile()) return null;
        try (InputStream in = new FileInputStream(f)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public synchronized void write(String path, byte[] data) {
        File target = file(path), folder = target.getParentFile(), draft = new File(folder, target.getName() + ".tmp");
        folder.mkdirs();
        try {
            try (FileOutputStream out = new FileOutputStream(draft)) {
                out.write(data);
                out.getFD().sync();
            }
            // Windows does not rename over an existing file.
            if (!draft.renameTo(target) && !(target.delete() && draft.renameTo(target))) throw new IOException("Could not write " + path);
        } catch (IOException e) {
            draft.delete();
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public synchronized boolean exists(String path) {
        return file(path).exists();
    }

    @Override
    public synchronized void delete(String path) {
        delete(file(path));
    }

    private static void delete(File f) {
        File[] inside = f.listFiles();
        if (inside != null) for (File each : inside) delete(each);
        f.delete();
    }

    @Override
    public synchronized List<String> list(String folder) {
        List<String> out = new ArrayList<>();
        File[] inside = file(folder).listFiles();
        if (inside != null) for (File f : inside) if (!f.getName().endsWith(".tmp")) out.add(f.isDirectory() ? f.getName() + "/" : f.getName());
        Collections.sort(out);
        return out;
    }
}
