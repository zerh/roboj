package roboj.android;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.HapticFeedbackConstants;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import roboj.device.Answer;
import roboj.device.Camera;
import roboj.device.Clipboard;
import roboj.device.Gallery;
import roboj.device.Links;
import roboj.device.Location;
import roboj.device.Notifications;
import roboj.device.Photo;
import roboj.device.Position;
import roboj.device.Share;
import roboj.device.Storage;
import roboj.device.Vibration;
import roboj.platform.Images;
import roboj.platform.Platform;
import roboj.platform.Resources;
import roboj.platform.TextInput;
import roboj.platform.Texts;
import roboj.platform.Window;
import roboj.platform.Words;

/** {@link Platform} for Android. */
final class AndroidPlatform implements Platform {
    private static final int PHOTO_SIDE = 2400;

    private final Activity activity;
    private final RobojView view;
    private final Fonts fonts;
    private final Requests requests;
    private final NativeEditor editor;
    private final Handler main = new Handler(Looper.getMainLooper());

    AndroidPlatform(Activity activity, RobojView view, Fonts fonts, Requests requests, NativeEditor editor) {
        this.activity = activity;
        this.view = view;
        this.fonts = fonts;
        this.requests = requests;
        this.editor = editor;
    }

    static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[16384];
        for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
        return out.toByteArray();
    }

    private static byte[] readFile(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            return readAll(in);
        }
    }

    private static void writeFile(File f, byte[] data) throws IOException {
        try (FileOutputStream out = new FileOutputStream(f)) {
            out.write(data);
        }
    }

    @Override public Kind kind() { return Kind.ANDROID; }
    @Override public boolean cupertino() { return false; }

    /** "Remove animations", in the accessibility settings. */
    @Override
    public boolean reduceMotion() {
        return Settings.Global.getFloat(activity.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1) == 0;
    }

    @Override public Texts texts() { return (text, font) -> fonts.paint(font).measureText(text); }
    @Override public Images images() { return AndroidBitmap::decode; }
    @Override public TextInput textInput() { return editor; }
    @Override public Vibration vibration() { return () -> view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); }

    @Override
    public void openSettings() {
        activity.startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", activity.getPackageName(), null)));
    }

    @Override
    public Window window() {
        return new Window() {
            @Override public void requestFrame() { view.postInvalidateOnAnimation(); }
            @Override public void run(Runnable task) { main.post(task); }
        };
    }

    @Override
    public Resources resources() {
        return name -> {
            try (InputStream in = activity.getAssets().open(name)) {
                return readAll(in);
            } catch (IOException e) {
                return null;
            }
        };
    }

    // ---- photos ----

    private interface Source {
        byte[] read() throws IOException;
    }

    /** Straightens and shrinks the photo off the UI thread. */
    private static void deliver(Source source, Answer<Photo> answer) {
        new Thread(() -> {
            try {
                AndroidBitmap b = AndroidBitmap.decode(source.read(), PHOTO_SIDE);
                if (b == null) answer.failed(Words.say("No pude leer la foto", "Could not read the photo"));
                else answer.ok(new Photo(b.jpeg()));
            } catch (IOException | OutOfMemoryError e) {
                answer.failed(Words.say("No pude leer la foto", "Could not read the photo"));
            }
        }, "roboj-foto").start();
    }

    @Override
    public Camera camera() {
        return answer -> {
            // The camera app takes the photo, so the CAMERA permission is not needed.
            String name = "foto.jpg";
            File file = SharedFiles.file(activity, name);
            file.delete();
            Uri uri = SharedFiles.uri(activity, name);
            Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, uri);
            i.setClipData(ClipData.newRawUri("", uri));
            i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
            boolean started = requests.start(i, (ok, data) -> {
                if (!ok || file.length() == 0) answer.cancelled();
                else deliver(() -> readFile(file), answer);
            });
            if (!started) answer.failed(Words.say("Este teléfono no tiene cámara", "This phone has no camera"));
        };
    }

    @Override
    public Gallery gallery() {
        return answer -> {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
            boolean started = requests.start(i, (ok, data) -> {
                if (!ok || data == null || data.getData() == null) {
                    answer.cancelled();
                    return;
                }
                Uri uri = data.getData();
                deliver(() -> {
                    try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
                        return readAll(in);
                    }
                }, answer);
            });
            if (!started) answer.failed(Words.say("No encontré una galería", "No gallery found"));
        };
    }

    // ---- notifications ----

    @Override
    public Notifications notifications() {
        return new Notifications() {
            @Override
            public void post(String title, String body, long delay, Answer<Void> answer) {
                Requests.OnPermission show = yes -> {
                    if (!yes) {
                        answer.denied();
                        return;
                    }
                    Reminder.post(activity.getApplicationContext(), title, body, delay);
                    answer.ok(null);
                };
                if (Build.VERSION.SDK_INT < 33) show.granted(true);
                else requests.permission(show, "android.permission.POST_NOTIFICATIONS");
            }

            @Override
            public void clearScheduled() {
                Reminder.clear(activity.getApplicationContext());
            }
        };
    }

    // ---- location ----

    @Override
    public Location location() {
        return answer -> requests.permission(yes -> {
            if (yes) locate(answer);
            else answer.denied();
        }, Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION);
    }

    private static Position position(android.location.Location l) {
        return new Position(l.getLatitude(), l.getLongitude(), l.getAccuracy());
    }

    @SuppressWarnings({"deprecation", "MissingPermission"})
    private void locate(Answer<Position> answer) {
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

    // ---- everything else ----

    @Override
    public Storage storage() {
        File dir = new File(activity.getFilesDir(), "roboj");
        dir.mkdirs();
        return new Storage() {
            private File file(String name) {
                try {
                    return new File(dir, URLEncoder.encode(name, "UTF-8"));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }

            @Override
            public byte[] load(String name) {
                try {
                    return file(name).exists() ? readFile(file(name)) : null;
                } catch (IOException e) {
                    return null;
                }
            }

            @Override
            public void store(String name, byte[] data) {
                File f = file(name);
                if (data == null) {
                    f.delete();
                    return;
                }
                // Written aside and renamed: if the app dies halfway, the previous data remains.
                File temporary = new File(dir, f.getName() + ".tmp");
                try {
                    writeFile(temporary, data);
                    if (!temporary.renameTo(f)) throw new IOException("rename");
                } catch (IOException e) {
                    android.util.Log.e("RoboJ", "Could not save " + name, e);
                }
            }
        };
    }

    @Override
    public Share share() {
        return (text, photo) -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            if (photo != null) {
                try {
                    writeFile(SharedFiles.file(activity, "compartir.jpg"), photo.data());
                } catch (IOException e) {
                    return;
                }
                Uri uri = SharedFiles.uri(activity, "compartir.jpg");
                i.setType("image/jpeg").putExtra(Intent.EXTRA_STREAM, uri).setClipData(ClipData.newRawUri("", uri));
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                i.setType("text/plain");
            }
            if (text != null) i.putExtra(Intent.EXTRA_TEXT, text);
            activity.startActivity(Intent.createChooser(i, null));
        };
    }

    @Override
    public Links links() {
        return url -> {
            try {
                activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                return true;
            } catch (ActivityNotFoundException | SecurityException e) {
                return false;
            }
        };
    }

    @Override
    public Clipboard clipboard() {
        ClipboardManager manager = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        return new Clipboard() {
            @Override
            public String read() {
                ClipData clip = manager.getPrimaryClip();
                return clip == null || clip.getItemCount() == 0 ? null : String.valueOf(clip.getItemAt(0).coerceToText(activity));
            }

            @Override
            public void write(String text) {
                manager.setPrimaryClip(ClipData.newPlainText("text", text));
            }
        };
    }
}
