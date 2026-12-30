# Changelog

RoboJ follows [Semantic Versioning](https://semver.org). Until 1.0, a new minor version (0.4, 0.5) can break existing code and a patch (0.4.1) cannot.

## [0.18.1] - 2026-12-30

### Changed

- RoboJ has a new logo. It is the icon of the apps without their own `res/icon.png`, which get it the next time they are built.
- The window of the simulator shows the logo, and the Dock of a Mac too.

## [0.18.0] - 2026-12-28

### Added

- Links that open your app. `links=shop` in `roboj.properties`, and `App.onLink` receives `shop://product/7`, whether the app was closed or open. The simulator has a field to try them, and `AppTester` has `open`.
- `backToStart()`, in a component: closes everything that is over the first screen.

## [0.17.0] - 2026-12-28

### Added

- `Bluetooth`: looks for devices of low energy, connects, reads, writes and listens. The permissions are declared and asked for by themselves, and what the app asks for waits for its turn. It is new: it has been compiled for both phones and tried with devices that are not real.
- `Svg` and `SvgView`: drawings of `res/` in SVG. `SvgSheet` takes the pieces of a file with many of them, by their name.
- `Battery`: how much is left and whether it is charging, as signals.
- `Background.begin`: time for what does not end by itself, such as a connection.
- `responses.http`: what the servers answer, in the simulator and in `roboj test`, with errors and delays. A test can add its own with `phone.responses`.
- The settings of the simulator have the battery, the Bluetooth and its devices, and the fake answers.
- `roboj check` and `roboj test` read `styles.css`, so a mistake there is known before opening the app. `roboj check` also says what an `.svg` has that will not be seen.

### Changed

- The corners of the Android of the simulator are a little less round.
- A plugin can ask Android for a permission only in the old versions, `BLUETOOTH until 30`, or say that it is not to know where the person is, `BLUETOOTH_SCAN neverForLocation`.

## [0.16.0] - 2026-12-28

### Changed

- `WebView`, `CameraView` and `Biometrics` are in RoboJ, and there is nothing to add. Their code, their permissions and the libraries of the camera still go only in the apps that use them. Your code does not change: RoboJ takes `roboj-webview.jar`, `roboj-camera.jar` and `roboj-biometrics.jar` out of `lib/`.
- Plugins are now only what others make, or you. One that does the same as a part of RoboJ takes its place, without choosing it in `roboj.properties`.

### Removed

- `roboj add webview`, `camera` and `biometrics`.

## [0.15.0] - 2026-12-27

### Added

- Plugins: libraries that also have code for Android and for iPhone. `roboj add` connects them on both phones, with their permissions and what they need from Maven. They can come from RoboJ, from Maven Central, from a `.jar` or from a folder.
- `roboj add webview`: `WebView` shows web pages, or pages of `res/`, with the browser of the phone. Your page can talk to the app.
- `roboj add biometrics`: `Biometrics.confirm` asks for the fingerprint or the face.
- `roboj add camera`: `CameraView` shows what the camera sees inside a screen, takes photos with your own buttons, and reads QR codes and the barcodes of products. With the light and the front camera.
- `roboj create plugin <folder>`: a plugin that already works on both phones, with an app to try it. In its folder, `roboj dev`, `test` and `run` use that app, and the simulator reloads with the changes of the plugin.
- `roboj pack`: the `.jar` of a plugin, to share it.
- `NativeView`: a component with a view of the phone inside. `Video` is one now.
- `Plugins`: which implementation an interface has on each phone, in the simulator and in the tests. A plugin can also bring another player for `Video`, with the contract `roboj.platform.Videos`.
- The guide explains how to use plugins and how to write one.

### Changed

- The `build.gradle` of each phone applies `roboj.gradle`, which RoboJ writes. A project that already has its folders gets that line the first time it has a plugin.
- `VideoBox` is now a `NativeBox`. It only matters if you had written your own `Platform`.

### Fixed

- On Android, `Camera.takePhoto` asks for the permission of the camera if a plugin or the `AndroidManifest.xml` declares it. Android did not open the camera without it.

## [0.14.0] - 2026-12-27

### Added

- `AppState`: whether the user is with the app (`ACTIVE`), there is something over it (`COVERED`) or has left it (`HIDDEN`). `AppState.now()` is read like a signal, on both phones.
- `bind(signal, value -> ...)`: runs with each new value of that signal, and only of that one. `bind(() -> ...)` is still there for when it depends on several.
- In the simulator, `Ctrl/Cmd + B` leaves the app and comes back, and the phone settings also cover it.
- `AppTester.hide()`, `show()` and `cover()`.

### Fixed

- On Android 16, the back button of the phone goes back one screen. It left the app.
- On Android, tapping the icon goes back to the app as it was. If the store or `roboj run android` had opened it, Android opened it again on top. A project that already has its `android/` folder also needs `android:launchMode="singleTop"` in the activity of its `AndroidManifest.xml`.
- On Android, the app does not start again when the phone recognizes its SIM or connects a mouse. It is also in `AndroidManifest.xml`, in `configChanges`.

## [0.13.2] - 2026-12-27

### Fixed

- iPhone: `LocalDate.now()`, `LocalDateTime.now()`, `ZonedDateTime` and everything else that needs a time zone. They closed the app with "No time-zone data files registered", and with them `DatePicker` and `TimePicker`.
- iPhone: `Character.toString(int)` closed the app.
- `DateTimeFormatter.ofLocalizedTime` and `ofLocalizedDate` write the time and the date as the phone does. On iPhone the time came out as `PM ├Minute: 5┤`.
- iPhone: an image drawn after `Canvas.alpha` is as transparent as the rest. It came out opaque.

### Changed

- iPhone: shadows are blurred once and then stretched, instead of blurring them each time something with a shadow is drawn.
- When a page slides in, only the edge of its shadow is drawn, and not the shadow of the whole screen.
- iPhone: less memory to collect when drawing text, boxes and colors.
- iPhone: animations ask for 120 frames per second on the screens that have them.

## [0.13.1] - 2026-12-26

### Fixed

- `roboj run ios` finds the simulators of an older Xcode, such as 15.3. It said "Unable to find a matching device" with all of them there.
- `roboj run ios` looks at Xcode before building, and says what to do if the Mac does not use it, if its license is not accepted or if there is no iPhone.

### Changed

- `roboj run ios` opens the app in the iPhone of the simulator that is already open. If there is none, in one with the newest iOS.

## [0.13.0] - 2026-12-25

### Added

- `Sheet`: a panel that comes up from the bottom with whatever you put inside. It closes by dragging it down, and what does not fit scrolls.
- After `roboj update`, the first command in a project also updates its `lib/roboj.jar`, the copy that the editor reads.

### Changed

- The panel of `Dialog.choose` and of `Select` is a `Sheet`, so it can also be dragged down.

## [0.12.0] - 2026-12-25

### Added

In the simulator:

- Phone settings, with `Ctrl/Cmd + ,`: the language, the text size, a slow connection or none, the permissions one by one, and the location.
- An inspector, with `Ctrl/Cmd + I`: click on a component to see what contains it, its size, and each of its styles with the line of `styles.css` that gives it.
- `Ctrl/Cmd + T` turns the phone.
- The arrow keys move the phone while the app follows its location.
- The simulator looks like a phone, in black, silver or blue.

On the phones:

- The text grows with the size that the user chose in the settings of the phone, up to twice. Buttons and fields grow with it.
- With the phone on its side, the content stays clear of the camera.

### Changed

- When an app opens the settings, the simulator shows its own, instead of forgetting all the permissions.
- The guide has a more formal tone, in English and in Spanish.

## [0.11.0] - 2026-12-25

### Added

- `roboj run iphone` installs the app on your iPhone or iPad and opens it. Before building, it looks at the phone and gets the signature from Apple, also with a free account, without opening Xcode. If something is missing, it says what to do.
- `apple.team`, in `roboj.properties`, says which team signs the app, for those who are in more than one.

### Changed

- `roboj run android` with several devices installs the app in the phone, and not in the emulators. If there is none, or it has not accepted the computer yet, it says so before building.

## [0.10.0] - 2026-12-24

### Added

- Libraries. The `.jar` files of `lib/` are part of the app: in the simulator, in `roboj test` and on both phones, converted like your own code.
- `roboj add com.google.code.gson:gson` downloads one from Maven Central to `lib/`, with everything that it needs, and says who needs what. Gradle finds them, the same copy that builds the Android app.
- `roboj remove gson` takes it out, with what came with it. A `.jar` that you copied by hand is never touched.
- `roboj check` tells what a library uses that phones do not have, if your app can get to it.

### Changed

- If a project already had other `.jar` files in `lib/`, now they go inside the app. Take out the ones that you do not use.
- iPhone apps download about 1 MB less. The dates, numbers and currencies of each language are the same: what left is what Java cannot ask for.

## [0.9.0] - 2026-12-24

### Added

Components:

- `onSwipeLeft` and `onSwipeRight` in `ListView`: swipe a row to delete it, archive it or whatever you want, with an icon and a text or with your own component. Screen readers get the same actions by name.
- `onRefresh` in `ListView` and `ScrollView`: pull down to load again.
- `ScrollRow` scrolls sideways, and `snap()` makes it stop with one of its contents at the edge.
- `Stack` puts components on top of another, in a corner, in the center or covering it.
- `Slider`, for a number or, with two signals, a range.
- `TimePicker`, with 12 or 24 hours like the phone.
- `actions(...)` puts buttons at the right of a screen's title.
- `toast` can have a button, such as "Undo".
- Password fields have an eye to see what was typed.

Sound, video and background:

- `Audio.play` for short sounds and `Audio.open` for music, with a `Player` whose state are signals.
- `player.background(new NowPlaying(...))`: the sound goes on outside of the app, with controls on the lock screen.
- `Video`, with the player of each phone inside the app.
- `Background.finish` ends something that had started although the person leaves the app.

Languages:

- `Language.set("es")` changes the language of the app while it runs and remembers it, with the dates and RoboJ's own texts. `Language.is("es")` tells which one is on.
- `Language.say("cart.title")` takes the texts from `res/texts.properties` and `res/texts.es.properties`, and `roboj check` tells which ones are not translated.
- Titles, hints, labels and tabs accept a lambda, so they can follow the language or any other signal.

Look:

- `Theme` changes the look of the whole app while it runs: `Theme.set("--primary", "#e11d62")`, and `Theme.dark(true)` for dark mode from the app's own settings. The status bar and the keyboard follow.
- `aspect-ratio` in `styles.css`.
- Icons `PLAY`, `PAUSE`, `PREVIOUS`, `NEXT`, `VOLUME` and `MUSIC`.

Tests and simulator:

- `app.swipeLeft(...)`, `app.swipeRight(...)` and `app.refresh()`, and the messages of `toast` are seen with `app.shows(...)`.
- Shift and the wheel, or two fingers to the sides on a trackpad, scroll sideways.

### Changed

- Placing a screen with many boxes inside others is several times faster. The result is the same.
- A title that does not fit is cut with an ellipsis instead of taking two lines.
- **Breaking:** if you implement `Platform` or `Window` yourself, they have new methods.

### Fixed

- After updating RoboJ, an app that already had its `android/` or `ios/` folder kept the classes of the previous version there, and stopped compiling. Now they are updated, and what you had changed is kept with `.old` at the end.
- On an iPhone that is not in English, the calendar and the dates came out as "2026 M03 9", and the numbers and currencies in the English way. Now they are those of each language, also in your own `DateTimeFormatter` and `NumberFormat`. The app downloads about 2 MB more.

## [0.8.0] - 2026-12-24

### Added

- `MapView`: a map that moves with one finger and zooms with two. Its tiles come from any provider, from `res/` or from an `.mbtiles` file, markers are ordinary components, and it draws lines, areas, circles and GeoJSON. It keeps what was already seen for when there is no connection, and always shows who made the map.
- `Location.watch` follows the phone while it moves.
- `roboj.properties` accepts `name`, `camera` and `location` in several languages, such as `name.es`.
- In tests, `phone.moveTo(...)` moves the person.

### Changed

- **Breaking:** if you implement `Canvas`, `Platform`, `SqlEngine` or `Location` yourself, they have new methods.
- New Android projects take the app's name from `roboj.properties` each time they are built. In existing ones, write `android:label="@string/app_name"` in `AndroidManifest.xml` to translate it.

## [0.7.0] - 2026-12-24

### Added

- On iPhone, the GPU moves what is already drawn: lists, changes of screen, dialogs, side menus, and CSS transforms, opacity and animations. Before, the processor drew the whole screen again in each frame. There is nothing to turn on.

### Changed

- The simulator's window has a new look, with [FlatLaf](https://github.com/JFormDesigner/FlatLaf). It follows the dark mode button. `roboj.jar` grows by 0.8 MB, and the apps do not.
- On iPhone, frames follow the refresh of the screen instead of a timer.
- On iPhone, a component with `opacity` keeps its own layer, like those that move.

### Fixed

- On iPhone, the app could freeze on a black screen at startup if it loaded an image while drawing the first frame.

## [0.6.0] - 2026-12-24

### Added

- `Database`: the SQLite that each phone already has, with your own SQL. Rows arrive as records, or as whatever your own function makes of them; `version(...)` brings old phones up to date, and `live(...)` is a query that repeats itself when the data changes.
- `Files`: photos, documents and downloads in the app's private folder.
- In tests, each `AppTester` has its own files and databases, in memory.
- The simulator downloads SQLite the first time a project uses a database. It does not go into the app.

### Changed

- **Breaking:** `Storage` moved from `roboj.device` to `roboj.data`, next to `Files` and `Database`. Change the import.
- **Breaking:** `Storage.read` and `Storage.write` are gone. Use `Files.read` and `Files.write`.
- **Breaking:** what an app saved with an earlier version is not read by this one.
- If a value cannot be saved because the phone is out of space, the app says so.
- The example shop keeps its products in a database and their photos in files.

## [0.5.0] - 2026-12-24

### Added

- `@keyframes` and `animation` in `styles.css`, with percentages, delay, repetitions, `infinite`, `alternate` and `forwards`. Loops rest while they are off screen.
- Animations respect the phone's "reduce motion" setting. In the simulator, `Ctrl/Cmd + M` turns it on.
- `Tasks.ui(...)` returns to the UI thread from a thread of your own, such as one that reads a `java.net.Socket`.
- The guide starts from zero, with a complete first app, and explains each part with examples whose Java is compiled on every change.

### Fixed

- `style("...")` after `grow()` no longer cancels it. It also made a `ListView` with its own style stop filling the screen.

## [0.4.0] - 2026-12-24

### Added

- `Composite`, the base for your own components: it hides what it is made of and has its own name in `styles.css`.
- `Page`, the common type of `Screen` and `AppLayout`. `App.start()` returns it and `navigate` accepts it.

### Changed

- **Breaking:** only a screen can add to itself. `add` and `remove` are now protected in `Screen`, and `add` in `Dialog`.
- **Breaking:** `AppLayout` and `Dynamic` no longer have `add`, `remove` or `removeAll`. `AppLayout` is no longer a `Screen`, so it cannot be the content of a `Tab`.
- **Breaking:** `TextField.Keyboard` is now `Keyboard`.
- **Breaking:** `Component` can no longer be extended directly. Use `Composite`, or `Drawing` to paint.
- `addClass`, `style`, `grow` and the other common methods return the component's own type, so they can be chained in any order: `new TextField("Name").addClass("wide").bind(name)`.
- The message about a denied permission says which one it is, also in English.

### Removed

- **Breaking:** what only the platforms used is out of the way of apps: `Device`, `Words`, and the editing methods of `TextField` and `TextArea`.

## [0.3.1] - 2026-12-24

### Changed

- Runs with Java 21 to 25. Before, it required 25.
- Installers use the JDK already on the machine.
- Error messages in the simulator break between words.

### Fixed

- After a reboot, the simulator could delete the newest build instead of the oldest.
- On Windows, `roboj` works inside a project when Java is not in the `PATH`.

## [0.3.0] - 2026-12-24

First release with installers for macOS, Linux and Windows.

[0.4.0]: https://github.com/zerh/roboj/compare/v0.3.1...v0.4.0
[0.3.1]: https://github.com/zerh/roboj/compare/v0.3.0...v0.3.1
[0.3.0]: https://github.com/zerh/roboj/releases/tag/v0.3.0
