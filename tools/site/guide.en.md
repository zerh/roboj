## Start

You need a JDK, version 21 or later. RoboJ supports up to Java 25.

On macOS and Linux:

```bash
curl -fsSL https://zerh.github.io/roboj/install.sh | sh
```

On Windows, in PowerShell:

```bash
irm https://zerh.github.io/roboj/install.ps1 | iex
```

Then create your app and open it:

```bash
roboj create my-app
cd my-app
roboj dev
```

Change something and save: the simulator reloads and keeps what you were doing. A compile error shows up on the phone with its file and line, and the last working version keeps running underneath.

| In the simulator | |
|---|---|
| Wheel or drag | Scroll |
| Drag from the left edge | Go back, as on iOS |
| `Esc` | Close or go back |
| `Ctrl/Cmd + D` | Dark mode |
| `Ctrl/Cmd + R` | Restart without keeping state |

RoboJ lives in `~/.roboj`. `roboj update` gets the latest version; to uninstall it, delete that folder.

## Your project

```
my-app/
  roboj.properties     name, id, version, main class
  src/                 your Java code
  test/                your tests
  res/                 styles.css, images, icon.png
  lib/roboj.jar        RoboJ, so the project needs nothing installed
  android/  ios/       generated the first time you build for each phone
```

`android/` and `ios/` are yours to edit. RoboJ only rewrites the app code, the resources and the block marked `roboj:permissions`.

A square `res/icon.png` (1024 × 1024) becomes the icon on both platforms.

## Screens

A screen is a class. Add components in the constructor.

```java
public class HomeScreen extends Screen {
    public HomeScreen() {
        title("Home");
        add(
            new Text("Hello"),
            new Button("Details", () -> navigate(new DetailScreen(42)))
        );
    }
}
```

`navigate(screen)` opens a screen and `back()` returns. The transition, the back button and the edge gesture follow each platform. Pass data through the constructor. `toast("Saved")` shows a short message.

## State

A `Signal` holds a value. Whatever reads it inside `() -> ...` updates when it changes.

```java
private final Signal<Integer> count = signal(0);

new Text(() -> "Total: " + count.get());                  // updates itself
new Button("Add", () -> count.update(n -> n + 1));
new Text("Total: " + count.get());                        // fixed: no lambda
```

| | |
|---|---|
| `signal(value)` | A value: `get()`, `set(v)`, `update(fn)` |
| `listSignal()` | A list: `add`, `remove`, `replace(old, new)`, `removeIf`, `set` |
| `computed(() -> ...)` | Derived value, recalculated only when needed |
| `Reactive.batch(() -> ...)` | Several changes, one update |

Records work well as state, because replacing one is what triggers the update.

## AppLayout

The main structure of an app. Tabs at the bottom on a phone, a fixed side menu on wide screens, and a drawer when there are more than five sections.

```java
public class MainLayout extends AppLayout {
    public MainLayout() {
        title("My shop");
        addTabs(
            new Tab("Products", Icon.BOX, ProductsScreen::new).badge(Store::lowStock),
            new Tab("Orders", Icon.CART, OrdersScreen::new),
            new Tab("Settings", Icon.SETTINGS, SettingsScreen::new)
        );
    }
}
```

Each `Tab` creates its screen when first opened and keeps its state. `badge` shows a number over the icon. Call `useDrawer()` to use the side menu on phones too, and `select(tab)` to change section from code.

## Components

| | |
|---|---|
| `Text(text)` | `maxLines(2)` cuts with an ellipsis |
| `Button(text, action)` | Also `Button(Icon.PLUS, text, action)` or only the icon |
| `Row(...)`, `Column(...)` | Side by side, or stacked |
| `ScrollView(...)` | Scrolls when the content does not fit |
| `ListView(items, key, row)` | Long lists |
| `Image(source, description)` | A file in `res/`, a URL, or a photo |
| `IconView(Icon.HEART)` | One of the built-in icons |
| `TextField(hint)`, `TextArea(hint)` | One line, or several |
| `Select(hint, options)` | Choose from a list |
| `DatePicker(hint)` | Calendar |
| `Checkbox(label)`, `Switch(label)` | On or off |
| `ProgressBar(() -> 0.4)`, `Spinner()` | Progress and waiting |
| `Dynamic(() -> component)` | Swaps its content when a signal changes |
| `Drawing((canvas, w, h) -> ...)` | Draw anything yourself |
| `Divider()` | A line |

All of them accept:

```java
.addClass("card")                            // styles.css
.addClass("active", () -> tab.get() == 1)    // only while true
.style("padding: 16")                        // direct CSS
.visible(() -> cart.isEmpty(), Motion.FADE)  // NONE, FADE, SCALE, SLIDE
.enabled(() -> !name.get().isBlank())
.onTap(() -> ...)
.grow()                                      // takes the free space
.label("Remove item")                        // for screen readers
```

## Your own components

Extend `Composite` and say what it shows with `content(...)`.

```java
public class Counter extends Composite {
    public Counter(String name, Signal<Integer> count) {
        content(new Row(
            new Text(name).grow(),
            new Button(Icon.MINUS, () -> count.update(n -> n - 1)),
            new Text(() -> "" + count.get()),
            new Button(Icon.PLUS, () -> count.update(n -> n + 1))
        ));
    }
}

new Counter("Coffee", coffees).addClass("wide");
```

The inside is private: whoever uses `Counter` cannot add to it or take it apart, only call the methods you write. In `styles.css` it has its own name: `Counter { padding: 12 }`.

Inside it you also have `bind(() -> ...)`, which runs again when a signal it reads changes, `onMount()`, `onUnmount()`, `navigate`, `back` and `toast`.

## Lists

`ListView` only creates the rows you can see, so a thousand items scroll like ten. The key tells which row is which; rows slide into place when the list changes.

```java
new ListView<>(products, Product::id, p ->
    new Row(
        new Text(p.name()).grow(),
        new Text("" + p.stock())
    ).addClass("card").onTap(() -> navigate(new EditScreen(p))))
```

`products` can be a `ListSignal`, a `computed` or any lambda that returns a list.

## Forms

`bind` connects a field and a signal in both directions.

```java
private final Signal<String> email = signal("");
private final Signal<String> size = signal(null);
private final Signal<LocalDate> date = signal(null);
private final Signal<Boolean> terms = signal(false);

add(
    new TextField("Email").keyboard(Keyboard.EMAIL).bind(email),
    new TextField("Password").password().bind(password),
    new TextArea("Notes").bind(notes),
    new Select<>("Size", List.of("S", "M", "L")).bind(size),
    new DatePicker("Delivery").bind(date),
    new Checkbox("I accept the terms").bind(terms),
    new Button("Send", this::send).enabled(() -> terms.get() && email.get().contains("@"))
);
```

For options that are not text, tell `Select` how to write them: `.show(Category::name)`. On a phone, typing uses the native field, with its keyboard and autocorrect.

## Dialogs

```java
Dialog.alert("Saved");
Dialog.confirm("Delete this product?", () -> products.remove(p));
Dialog.prompt("Rename", p.name(), name -> rename(p, name));
Dialog.choose("Sort by", List.of("Name", "Price"), option -> sort(option));

new Dialog("Filters", new Switch("In stock").bind(inStock)).open();
```

## Images

```java
new Image("logo.png", "Logo")
new Image("https://example.com/photo.jpg", "Our store")
new Image(photo, "Profile photo")     // photo is a Signal<Photo>
```

Set only `width` or only `height` to keep the proportions. With both, `object-fit: cover` crops and `contain` fits.

## Styles

`res/styles.css` is a small, strict subset of CSS. Anything unsupported is an error with its line, never silently ignored.

```css
:root { --primary: #006af5; }

@media (prefers-color-scheme: dark) {
  :root { --primary: #3d8bff; }
}

.card {
  padding: 14;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12;
  transition: transform 140ms ease-out;
}
.card:active { transform: scale(0.98); }
```

| | |
|---|---|
| Selectors | `.class`, `Component`, and `:active` `:disabled` `:focus` `:checked`. No nesting |
| Order | Component, class, state, then `style("...")` |
| Size | `width` `height` `min-*` `max-*` `padding` `margin` `gap` |
| Flex | `flex-grow` `flex-wrap` `align-items` `align-self` `justify-content` |
| Look | `background` `color` `border` `border-radius` `box-shadow` `opacity` `transform` `object-fit` |
| Text | `font-size` `font-weight` `line-height` `text-align` `text-decoration` |
| Motion | `transition` on opacity, transform, colors and radius, with `ease`, `linear`, `cubic-bezier()` or `spring(stiffness, damping)` |

The theme defines `--primary`, `--on-primary`, `--background`, `--surface`, `--text`, `--muted`, `--border`, `--field` and `--danger`, in light and dark. Change the ones you want.

## Camera and more

One line per service. The answer arrives on the UI thread.

```java
Camera.takePhoto(photo -> picture.set(photo));
Gallery.pickPhoto(photo -> picture.set(photo));

Notifications.show("Order ready", "Come pick it up");
Notifications.after(Duration.ofHours(2), "Reminder", "Close the register");

Location.get(place -> showMap(place.latitude(), place.longitude()));
Share.text("Look at this");
Links.open("tel:8095550100");
Clipboard.copy("ABC-123");
Vibration.tap();
```

In the simulator, the camera opens a file, notifications appear over the phone and permissions are asked just the same. In `roboj.properties`, `simulator.photo=photo.jpg` skips the file dialog and `simulator.location=18.48,-69.93` sets the position.

## Permissions

There is nothing to do. RoboJ looks at your code: if it uses `Camera`, the permission is declared on each platform and requested the first time. Stop using it and it disappears. If the user says no, RoboJ explains it and offers to open the settings.

The only optional part is the reason iOS shows, which Apple reviews:

```properties
camera=To take pictures of your products.
location=To find the nearest store.
```

## Saving data

```java
Signal<String> name = Storage.signal("name", "");       // saves itself
Signal<Boolean> alerts = Storage.signal("alerts", true);

ListSignal<Task> tasks = Storage.list("tasks", Task::encode, Task::decode);

Storage.write("photo-1", photo.data());
byte[] data = Storage.read("photo-1");
```

Data is private to the app but not encrypted: do not store passwords.

## Network and background work

```java
Http.get("https://api.example.com/products",
    body -> products.set(parse(body)),
    error -> toast("No connection"));

Tasks.run(() -> heavyWork(), result -> show(result), error -> toast(error.getMessage()));
```

Sealed types make loading states clear, and the compiler tells you if you forget one:

```java
new Dynamic(() -> switch (state.get()) {
    case Loading() -> new Spinner();
    case Failed(var reason) -> new Text(reason);
    case Ready(var user) -> new Profile(user);
})
```

## Testing

`roboj test` runs your app against a phone in memory. Every method of a `*Test` class in `test/` is a test.

```java
class ProductsTest {
    private final AppTester app = new AppTester(new Shop());

    void createsAProduct() {
        app.tap("Add product");
        app.tap("Name");
        app.type("Rice");
        app.tap("Save");
        assert app.shows("Rice");
    }
}
```

`app.phone` decides how the phone behaves: `phone.nextPhoto`, `phone.denied.add("camera")`, `phone.position`, and records what the app did in `phone.notifications`, `phone.shared` and `phone.stored`.

## On a phone

```bash
roboj check          # uses anything phones do not have?
roboj run android    # needs Android Studio or its SDK
roboj run ios        # needs a Mac with Xcode
```

No Mac? The workflow in `.github/workflows/roboj.yml` builds both apps on GitHub and opens them in simulators. To publish, open `android/` in Android Studio, or run `./gradlew createIPA` in `ios/` with your Apple certificate.

## Java 25 on phones

Phones do not run Java 25, so RoboJ converts the compiled classes before D8 (Android) and [MobiVM](https://mobivm.github.io) (iOS) see them. Records become plain classes and pattern switches become comparisons. Recent methods such as `isBlank`, `toList`, `getFirst` or `Math.clamp` are replaced with equivalents.

What cannot be converted, like virtual threads or `HttpClient`, is reported with its file and line:

```
HomeScreen.java:18  Thread.ofVirtual() is not available on phones. Use Tasks.run(...).
```

## Architecture

The core only knows interfaces. Each platform implements them, and nothing else in RoboJ knows which one it is running on.

| Interface | What it does |
|---|---|
| `Platform` | Gathers all the others |
| `Canvas` | Draws shapes, text and images |
| `Window`, `Texts`, `Images`, `Resources` | Surface, text measuring, pictures, files |
| `TextInput` | Native text editing |
| `Camera`, `Gallery`, `Notifications`, `Location`, `Storage`, `Share`, `Links`, `Clipboard`, `Vibration` | Phone services |

| Implementation | Where |
|---|---|
| Android | `phones/android`, on the system Canvas, which is Skia |
| iOS | `phones/ios`, on Core Graphics through MobiVM |
| Desktop | `desktop/`, on Java2D |
| Tests | `core/src/roboj/testing`, in memory |

## VS Code

Open the project and accept the recommended Java extensions. F5 starts the simulator, with breakpoints. The tasks *RoboJ: Android* and *RoboJ: iOS* build for each phone.

## Project status

RoboJ is experimental. Every change is built for both platforms, opened in an Android emulator and an iPhone simulator, and captured in the [screenshots branch](https://github.com/zerh/roboj/tree/screenshots). It still needs testing on many real devices.

Not there yet: maps, video, web views, push notifications from a server, in-app purchases, rich text, and more than one finger at a time. Console messages and compiler hints are still in Spanish.
