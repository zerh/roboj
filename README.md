<p align="center">
  <img src="docs/assets/social-en.png" alt="RoboJ: iOS and Android apps, in Java" width="800">
</p>

<p align="center">
  <a href="https://zerh.github.io/roboj/">Website</a> ·
  <a href="https://zerh.github.io/roboj/guide/">Guide</a> ·
  <a href="https://zerh.github.io/roboj/es/">Español</a>
</p>

[![Build](https://github.com/zerh/roboj/actions/workflows/roboj.yml/badge.svg)](https://github.com/zerh/roboj/actions/workflows/roboj.yml)

RoboJ builds iOS and Android apps from one codebase in **Java**. You see the app in a phone on your desktop, and it reloads every time you save.

```java
public class HomeScreen extends Screen {
    private final Signal<Integer> count = signal(0);

    public HomeScreen() {
        title("Counter");
        add(
            new Text(() -> "Total: " + count.get()),
            new Button("Add", () -> count.update(n -> n + 1)),
            new Button(Icon.CAMERA, "Photo", () -> Camera.takePhoto(this::save))
        );
    }
}
```

## Install

You need a JDK, version 21 or later. RoboJ supports up to Java 25.

macOS and Linux:

```bash
curl -fsSL https://zerh.github.io/roboj/install.sh | sh
```

Windows (PowerShell):

```powershell
irm https://zerh.github.io/roboj/install.ps1 | iex
```

Then create your app and open it:

```bash
roboj create my-app
cd my-app
roboj dev
```

To try the shop example, clone this repository and run `roboj dev examples/shop`.

## What you get

- **Up to Java 25 on both phones.** Records, sealed types and pattern matching are converted before the Android and iOS compilers run.
- **One interface.** Components, lists, dialogs, forms and an `AppLayout` that adapts from phone to tablet, styled with a strict subset of CSS.
- **A simulator for what a phone goes through.** Another language, larger text, no internet, a denied permission or the phone on its side, and an inspector that tells where each style comes from.
- **Phone services in one line.** Camera, gallery, notifications, location, sharing and more.
- **Data without ceremony.** Signals that save themselves, files, and the SQLite of each phone with your own SQL.
- **Maps.** Tiles from any provider or from a file inside the app, markers that are ordinary components, routes, areas and GeoJSON.
- **Your libraries.** `roboj add com.google.code.gson:gson` downloads one with what it needs, and it works in the simulator and on both phones.
- **Web pages, codes and fingerprint.** `WebView`, `CameraView` with QR codes and barcodes, and `Biometrics`. What they need goes only in the apps that use them.
- **Plugins.** `roboj add` also brings libraries with code for each phone, and `roboj create plugin` starts yours, all in Java. Nothing to configure in Android Studio or Xcode.
- **Several languages.** The app follows the phone, or the language that each person chooses, and changes at once.
- **No permission files.** RoboJ sees what your code uses, declares it and asks for it.
- **Tests without a phone.** `roboj test` runs your app against a phone in memory.

## On a phone

```bash
roboj run android    # needs Android Studio or its SDK
roboj run iphone     # your iPhone; needs a Mac with Xcode
roboj run ios        # the iPhone simulator
```

Without a Mac, copy [the workflow](.github/workflows/roboj.yml): it builds both apps on GitHub and opens them in simulators.

## Status

Experimental. Every change is built for both platforms and opened in an Android emulator and an iPhone simulator; see the latest [screenshots](https://github.com/zerh/roboj/tree/screenshots). It still needs testing on many real devices.

## How it works

The core only knows interfaces (`Platform`, `Canvas`, `TextInput`, `Camera`...). Android implements them on the system Canvas, iOS on Core Graphics through [MobiVM](https://mobivm.github.io), and the desktop on Java2D.

```
core/       components, state, layout, CSS, gestures and the interfaces
desktop/    the simulator
lower/      Java 25 conversion and the phone API checker
cli/        the roboj command
phones/     Android and iOS implementations
template/   what "roboj create" generates
docs/       the website, built by tools/site/build.py
tools/site/ its guide, and the samples whose screens are drawn by the simulator
```

```bash
java tools/Build.java test    # build roboj.jar and run the tests
```

Changes are in the [changelog](CHANGELOG.md). A release is published when `VERSION` goes up.

## License

[MIT](LICENSE). Scrolling is adapted from Flutter (BSD), icons are from Lucide (ISC), class files are read with ASM (BSD) and the bundled font is Inter (OFL); see [NOTICE](NOTICE). RoboJ is not affiliated with RoboVM, MobiVM, Vaadin, Flutter, Google or Apple.
