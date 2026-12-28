package roboj.camera;

import android.Manifest;
import android.app.Activity;
import android.app.Application;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Size;
import android.view.Display;
import androidx.camera.core.Camera;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.core.UseCase;
import androidx.camera.core.resolutionselector.ResolutionSelector;
import androidx.camera.core.resolutionselector.ResolutionStrategy;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import com.google.common.util.concurrent.ListenableFuture;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import roboj.android.AndroidHost;
import roboj.device.Answer;
import roboj.device.Photo;
import roboj.platform.Words;
import roboj.plugin.NativeBox;

/** CameraX, which hides the differences between cameras, and ZXing for the codes. */
public final class AndroidLens implements Lens {
    private final AndroidHost host;

    public AndroidLens(AndroidHost host) {
        this.host = host;
    }

    @Override
    public Engine open(Events events, boolean front, boolean codes) {
        return new Session(host, events, front, codes);
    }

    private static final class Session implements Engine, LifecycleOwner, Application.ActivityLifecycleCallbacks {
        private final Activity activity;
        private final Events events;
        private final boolean codes;
        private final PreviewView view;
        private final NativeBox box;
        private final Handler handler = new Handler(Looper.getMainLooper());
        private final Executor ui = handler::post;
        /** Looking for codes takes longer than a frame. */
        private final ExecutorService behind = Executors.newSingleThreadExecutor();
        /** CameraX turns the camera off when this says that nobody is there. */
        private final LifecycleRegistry life = new LifecycleRegistry(this);
        private ProcessCameraProvider provider;
        private Camera camera;
        private ImageCapture photo;
        private boolean front, closed;

        Session(AndroidHost host, Events events, boolean front, boolean codes) {
            activity = host.activity();
            this.events = events;
            this.front = front;
            this.codes = codes;
            view = new PreviewView(activity);
            // The other mode does not move with a list.
            view.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
            box = host.embed(view);
            life.setCurrentState(Lifecycle.State.RESUMED);
            activity.getApplication().registerActivityLifecycleCallbacks(this);
            host.permission(Manifest.permission.CAMERA, yes -> {
                if (closed) return;
                if (yes) start();
                else events.denied();
            });
        }

        private void start() {
            ListenableFuture<ProcessCameraProvider> future = ProcessCameraProvider.getInstance(activity);
            future.addListener(() -> {
                try {
                    provider = future.get();
                    bind();
                } catch (Exception e) {
                    failed(e);
                }
            }, ui);
        }

        private void failed(Exception e) {
            events.failed(Words.say("La cámara no abrió: ", "The camera did not open: ") + e.getMessage());
        }

        private void bind() {
            if (closed || provider == null) return;
            provider.unbindAll();
            camera = null;
            try {
                CameraSelector which = front ? CameraSelector.DEFAULT_FRONT_CAMERA : CameraSelector.DEFAULT_BACK_CAMERA;
                if (!provider.hasCamera(which)) {
                    events.failed(front ? Words.say("Este teléfono no tiene cámara delantera", "This phone has no front camera") : Words.say("Este teléfono no tiene cámara", "This phone has no camera"));
                    return;
                }
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(view.getSurfaceProvider());
                photo = new ImageCapture.Builder().build();
                List<UseCase> uses = new ArrayList<>(List.of(preview, photo));
                if (codes) uses.add(reader());
                camera = provider.bindToLifecycle(this, which, uses.toArray(new UseCase[0]));
                events.ready(camera.getCameraInfo().hasFlashUnit());
            } catch (Exception e) {
                failed(e);
            }
        }

        private ImageAnalysis reader() {
            ResolutionSelector size = new ResolutionSelector.Builder()
                    .setResolutionStrategy(new ResolutionStrategy(new Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build();
            ImageAnalysis analysis = new ImageAnalysis.Builder().setResolutionSelector(size).setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
            Codes reader = new Codes();
            analysis.setAnalyzer(behind, image -> {
                try (image) {
                    var plane = image.getPlanes()[0];
                    String text = reader.read(plane.getBuffer(), plane.getRowStride(), image.getWidth(), image.getHeight(), image.getImageInfo().getRotationDegrees());
                    if (text != null) events.code(text);
                }
            });
            return analysis;
        }

        @Override public NativeBox box() { return box; }

        @Override
        public void front(boolean yes) {
            front = yes;
            bind();
        }

        @Override
        public void torch(boolean on) {
            if (camera != null && camera.getCameraInfo().hasFlashUnit()) camera.getCameraControl().enableTorch(on);
        }

        @Override
        public void photo(Answer<Photo> answer) {
            if (camera == null) {
                answer.cancelled();
                return;
            }
            Display display = view.getDisplay();
            if (display != null) photo.setTargetRotation(display.getRotation());
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            photo.takePicture(new ImageCapture.OutputFileOptions.Builder(out).build(), behind, new ImageCapture.OnImageSavedCallback() {
                @Override
                public void onImageSaved(ImageCapture.OutputFileResults results) {
                    answer.ok(new Photo(out.toByteArray()));
                }

                @Override
                public void onError(ImageCaptureException e) {
                    answer.failed(Words.say("No se pudo tomar la foto: ", "Could not take the photo: ") + e.getMessage());
                }
            });
        }

        @Override
        public void close() {
            closed = true;
            activity.getApplication().unregisterActivityLifecycleCallbacks(this);
            life.setCurrentState(Lifecycle.State.DESTROYED);
            behind.shutdown();
        }

        // ---- the app comes and goes ----

        @Override public Lifecycle getLifecycle() { return life; }
        @Override public void onActivityStarted(Activity a) { if (a == activity) life.setCurrentState(Lifecycle.State.RESUMED); }
        @Override public void onActivityStopped(Activity a) { if (a == activity) life.setCurrentState(Lifecycle.State.CREATED); }
        @Override public void onActivityCreated(Activity a, Bundle state) {}
        @Override public void onActivityResumed(Activity a) {}
        @Override public void onActivityPaused(Activity a) {}
        @Override public void onActivitySaveInstanceState(Activity a, Bundle state) {}
        @Override public void onActivityDestroyed(Activity a) {}
    }
}
