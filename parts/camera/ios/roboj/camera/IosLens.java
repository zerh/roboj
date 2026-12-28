package roboj.camera;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.robovm.apple.avfoundation.AVCaptureConnection;
import org.robovm.apple.avfoundation.AVCaptureDevice;
import org.robovm.apple.avfoundation.AVCaptureDeviceInput;
import org.robovm.apple.avfoundation.AVCaptureDevicePosition;
import org.robovm.apple.avfoundation.AVCaptureDeviceType;
import org.robovm.apple.avfoundation.AVCaptureInput;
import org.robovm.apple.avfoundation.AVCaptureMetadataOutput;
import org.robovm.apple.avfoundation.AVCaptureMetadataOutputObjectsDelegateAdapter;
import org.robovm.apple.avfoundation.AVCaptureOutput;
import org.robovm.apple.avfoundation.AVCapturePhoto;
import org.robovm.apple.avfoundation.AVCapturePhotoCaptureDelegateAdapter;
import org.robovm.apple.avfoundation.AVCapturePhotoOutput;
import org.robovm.apple.avfoundation.AVCapturePhotoSettings;
import org.robovm.apple.avfoundation.AVCaptureSession;
import org.robovm.apple.avfoundation.AVCaptureSessionPreset;
import org.robovm.apple.avfoundation.AVCaptureTorchMode;
import org.robovm.apple.avfoundation.AVCaptureVideoOrientation;
import org.robovm.apple.avfoundation.AVCaptureVideoPreviewLayer;
import org.robovm.apple.avfoundation.AVLayerVideoGravity;
import org.robovm.apple.avfoundation.AVMediaType;
import org.robovm.apple.avfoundation.AVMetadataMachineReadableCodeObject;
import org.robovm.apple.avfoundation.AVMetadataObject;
import org.robovm.apple.avfoundation.AVMetadataObjectType;
import org.robovm.apple.coregraphics.CGRect;
import org.robovm.apple.dispatch.DispatchQueue;
import org.robovm.apple.foundation.NSArray;
import org.robovm.apple.foundation.NSError;
import org.robovm.apple.foundation.NSErrorException;
import org.robovm.apple.foundation.NSObject;
import org.robovm.apple.uikit.UIColor;
import org.robovm.apple.uikit.UIInterfaceOrientation;
import org.robovm.apple.uikit.UIView;
import roboj.device.Answer;
import roboj.device.Photo;
import roboj.ios.IosHost;
import roboj.platform.Words;
import roboj.plugin.NativeBox;

/** AVFoundation. iOS reads the codes by itself. */
public final class IosLens implements Lens {
    private final IosHost host;

    public IosLens(IosHost host) {
        this.host = host;
    }

    @Override
    public Engine open(Events events, boolean front, boolean codes) {
        return new Session(host, events, front, codes);
    }

    /** The image fills it, and turns with the phone. */
    private static final class Screen extends UIView {
        private final AVCaptureVideoPreviewLayer image;

        Screen(AVCaptureSession session) {
            super(new CGRect(0, 0, 1, 1));
            image = new AVCaptureVideoPreviewLayer(session);
            image.setVideoGravity(AVLayerVideoGravity.ResizeAspectFill);
            setBackgroundColor(UIColor.black());
            getLayer().addSublayer(image);
        }

        @Override
        public void layoutSubviews() {
            super.layoutSubviews();
            image.setFrame(getBounds());
            turn(image.getConnection());
        }

        /** Both have the same numbers. */
        void turn(AVCaptureConnection connection) {
            if (connection == null || getWindow() == null || getWindow().getWindowScene() == null) return;
            UIInterfaceOrientation now = getWindow().getWindowScene().getInterfaceOrientation();
            if (now != UIInterfaceOrientation.Unknown) connection.setVideoOrientation(AVCaptureVideoOrientation.valueOf(now.value()));
        }
    }

    private static final class Session implements Engine {
        private static final List<AVMetadataObjectType> KINDS = Arrays.asList(AVMetadataObjectType.QRCode, AVMetadataObjectType.EAN13Code,
                AVMetadataObjectType.EAN8Code, AVMetadataObjectType.UPCECode, AVMetadataObjectType.Code128Code);

        private final Events events;
        private final boolean codes;
        private final AVCaptureSession session = new AVCaptureSession();
        private final AVCapturePhotoOutput photos = new AVCapturePhotoOutput();
        private final AVCaptureMetadataOutput reader = new AVCaptureMetadataOutput();
        private final Screen screen = new Screen(session);
        private final NativeBox box;
        /** Starting it takes a moment, in which the app would not move. */
        private final DispatchQueue behind = DispatchQueue.create("roboj.camera", null);
        // iOS does not keep them.
        private final NSObject finder;
        private final List<NSObject> taking = Collections.synchronizedList(new ArrayList<>());
        private AVCaptureDevice device;
        private AVCaptureInput input;
        private boolean outputs;
        private volatile boolean closed;

        Session(IosHost host, Events events, boolean front, boolean codes) {
            this.events = events;
            this.codes = codes;
            box = host.embed(screen);
            Finder f = new Finder();
            finder = f;
            reader.setMetadataObjectsDelegate(f, DispatchQueue.getMainQueue());
            // The iPhone simulator has none, and there is no reason to ask then.
            if (find(front) == null) start(front);
            else AVCaptureDevice.requestAccessForMediaType(AVMediaType.Video, yes -> {
                if (yes) start(front);
                else events.denied();
            });
        }

        private static AVCaptureDevice find(boolean front) {
            return AVCaptureDevice.getDefaultDevice(AVCaptureDeviceType.BuiltInWideAngleCamera(), AVMediaType.Video, front ? AVCaptureDevicePosition.Front : AVCaptureDevicePosition.Back);
        }

        private final class Finder extends AVCaptureMetadataOutputObjectsDelegateAdapter {
            @Override
            public void didOutputMetadataObjects(AVCaptureOutput output, NSArray<AVMetadataObject> found, AVCaptureConnection connection) {
                for (AVMetadataObject o : found) {
                    if (!(o instanceof AVMetadataMachineReadableCodeObject)) continue;
                    String text = ((AVMetadataMachineReadableCodeObject) o).getStringValue();
                    if (text == null) continue;
                    events.code(text);
                    return;
                }
            }
        }

        private void start(boolean front) {
            behind.async(() -> {
                if (closed) return;
                AVCaptureDevice next = find(front);
                if (next == null) {
                    events.failed(Words.say("Este teléfono no tiene cámara", "This phone has no camera"));
                    return;
                }
                try {
                    connect(next);
                } catch (NSErrorException e) {
                    events.failed(Words.say("La cámara no abrió: ", "The camera did not open: ") + e.getError().getLocalizedDescription());
                    return;
                }
                if (!session.isRunning()) session.startRunning();
                events.ready(next.hasTorch());
                DispatchQueue.getMainQueue().async(screen::setNeedsLayout);
            });
        }

        private void connect(AVCaptureDevice next) throws NSErrorException {
            AVCaptureInput fresh = new AVCaptureDeviceInput(next);
            session.beginConfiguration();
            if (input != null) session.removeInput(input);
            if (session.canSetSessionPreset(AVCaptureSessionPreset.Photo)) session.setSessionPreset(AVCaptureSessionPreset.Photo);
            if (session.canAddInput(fresh)) session.addInput(fresh);
            if (!outputs) {
                outputs = true;
                if (session.canAddOutput(photos)) session.addOutput(photos);
                if (codes && session.canAddOutput(reader)) session.addOutput(reader);
            }
            if (codes) {
                // Only now does iOS know which ones this camera can read. Asking for another one closes the app.
                List<AVMetadataObjectType> can = new ArrayList<>(KINDS);
                can.retainAll(reader.getAvailableMetadataObjectTypes());
                reader.setMetadataObjectTypes(can);
            }
            session.commitConfiguration();
            input = fresh;
            device = next;
        }

        @Override public NativeBox box() { return box; }
        @Override public void front(boolean yes) { start(yes); }

        @Override
        public void torch(boolean on) {
            behind.async(() -> {
                AVCaptureTorchMode mode = on ? AVCaptureTorchMode.On : AVCaptureTorchMode.Off;
                if (device == null || !device.hasTorch() || !device.isTorchModeSupported(mode)) return;
                try {
                    if (!device.lockForConfiguration()) return;
                    device.setTorchMode(mode);
                    device.unlockForConfiguration();
                } catch (NSErrorException e) {
                    // Another app has it.
                }
            });
        }

        @Override
        public void photo(Answer<Photo> answer) {
            AVCaptureConnection connection = photos.getConnection(AVMediaType.Video);
            if (connection == null) {
                answer.cancelled();
                return;
            }
            screen.turn(connection);
            AVCapturePhotoCaptureDelegateAdapter delegate = new AVCapturePhotoCaptureDelegateAdapter() {
                @Override
                public void didFinishProcessingPhoto(AVCapturePhotoOutput output, AVCapturePhoto photo, NSError error) {
                    taking.remove(this);
                    if (error != null) answer.failed(Words.say("No se pudo tomar la foto: ", "Could not take the photo: ") + error.getLocalizedDescription());
                    else answer.ok(new Photo(photo.fileDataRepresentation().getBytes()));
                }
            };
            taking.add(delegate);
            photos.capturePhotoWithSettings(new AVCapturePhotoSettings(), delegate);
        }

        @Override
        public void close() {
            closed = true;
            behind.async(() -> {
                if (session.isRunning()) session.stopRunning();
                reader.setMetadataObjectsDelegate(null, null);
            });
        }
    }
}
