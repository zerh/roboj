# Start here

## What RoboJ is

RoboJ is a framework for making iPhone and Android apps in Java. You write one app, see it on your computer in a simulated phone that reloads when you save, and build it for both systems.

Four ideas explain most of it:

- **The interface is Java code.** There is no XML and no second language. A screen is a class, and a button is an object.
- **State updates the screen.** You change a value and whatever shows it redraws. There is no need to look up a label to change its text.
- **RoboJ draws every component.** That is why an app looks the same on both phones, and why your desktop shows what you will get. Typing, permissions, the camera and screen readers use each system's own.
- **Looks live in `styles.css`.** It is a subset of CSS that reports an error when something is misspelled.

RoboJ is for Java developers. This guide assumes that you know the language and work comfortably with interfaces, generics, records and lambdas. It does not assume that you have made a phone app before.

RoboJ is new and experimental. [Project status](#project-status) says what has been tested and what is missing.

## Install

You need a JDK, version 21 or later. RoboJ supports up to Java 25 and uses the one you already have. To check yours, run `java -version`.

On macOS and Linux:

```bash
curl -fsSL https://zerh.github.io/roboj/install.sh | sh
```

On Windows, in PowerShell:

```bash
irm https://zerh.github.io/roboj/install.ps1 | iex
```

Open a new terminal, and create your first project:

```bash
roboj create my-app
cd my-app
roboj dev
```

A window opens with a phone and a counter. That is your app, running.

RoboJ lives in `~/.roboj`. `roboj update` gets the latest version. To uninstall it, delete that folder.

For the desktop simulator you need nothing else. Android Studio and Xcode come later, when you want to [open the app on a phone](#on-a-phone).

## Your first app

This section builds a grocery list in three steps. Leave `roboj dev` running to see each change when you save.

### 1. A screen

Create `src/app/Groceries.java` with this. The imports are left out here: your editor adds them, and they all come from `roboj.ui`, `roboj.signal`, `roboj.data` and `roboj.device`.

```sample
first1
```

`Screen` is a full screen. `title` puts the bar at the top and `add` puts components below it, one under the other. A `Row` places its contents side by side, and `grow()` gives the field all the space the button does not use.

Now make it the first screen of the app, in `src/app/Main.java`:

```java
public class Main extends App {
    @Override
    public Page start() {
        return new Groceries();
    }
}
```

### 2. State

The screen does nothing yet. A list needs to keep data, and that is what signals are for:

```sample
first2
```

This is what happens when you type "Milk" and press Add:

1. `bind(name)` ties the field to the signal, so `name` now holds "Milk".
2. The button reads `name` to know whether it should be enabled. As the value changed, the button is enabled.
3. `save()` adds an item to `items`. The list reads `items`, so it shows one more row.
4. `name.set("")` empties the field, and the button is disabled again.

At no point was the button or the list updated explicitly. That is the principle of RoboJ: **the code changes the state, and the screen reflects it**.

`Item::id` is the key of each row. With it, the list knows which row is which when something moves or disappears, so each item needs a different one.

### 3. Finish it

A useful list lets you mark items, remove them, and keep them after the app closes:

```sample
first3
```

These are the changes:

- `Storage.list` replaces `listSignal`. It is the same kind of list, but it saves itself on the phone. `encode` and `decode` say how to write an item as text and how to read it back.
- `row(item)` is an ordinary method that returns a component. When a screen grows, split it into methods like this one, or into [your own components](#your-own-components).
- Tapping a row replaces the item with a copy that has `done` changed. A `record` cannot be modified, and that is an advantage: when it is replaced, the list detects the change.
- `label("Remove")` is what a screen reader says, because the button only has an icon.
- `.card:active` in the styles is the card while a finger is on it.

A test can use the app as a user would. Write this in `test/app/GroceriesTest.java` and run `roboj test`:

```java
class GroceriesTest {
    private final AppTester app = new AppTester(new Main());

    void addsAnItem() {
        app.tap("{What do you need?|¿Qué hace falta?}");
        app.type("{Milk|Leche}");
        app.tap("{Add|Agregar}");
        assert app.shows("{Milk|Leche}");
    }
}
```

The app is now complete. The rest of this guide explains each part and can be read in any order.

## Your project

```
my-app/
  roboj.properties     name, id, version, main class
  src/                 your Java code
  test/                your tests
  res/                 styles.css, images, icon.png
  responses.http       what the servers answer in the simulator and in the tests, if you want
  bluetooth.txt        the devices that are near the simulator, if you want
  lib/                 your libraries, and roboj.jar so the project needs nothing installed
  android/  ios/       generated the first time you build for each phone
```

`roboj.properties` describes the app. You need these four lines to start:

```properties
name=Groceries
id=com.mycompany.groceries
version=1.0
main=app.Main
```

This is everything it accepts:

| | |
|---|---|
| `name` | The name under the icon |
| `id` | Identifies your app in both stores. Choose it before you publish, because it cannot change afterwards |
| `version` | The one users see. It is only used [the first time](#publish) |
| `main` | The class that extends `App` |
| `camera` | Why the app wants the camera. The iPhone shows it when it [asks for the permission](#permissions) |
| `biometrics` | Why it uses Face ID |
| `location` | Why it wants the location |
| `simulator.photo` | The photo the camera returns in [the simulator](#the-simulator) |
| `simulator.location` | Where the simulated phone is: latitude and longitude, separated by a comma |

The names on the left are always in English, like code. `name`, `camera` and `location` are texts that the user sees, so you can write them in each language by adding its code:

```properties
name=My shop
name.es=Mi tienda
name.pt-BR=Minha loja
location=To find the nearest store.
location.es=Para encontrar la tienda más cercana.
```

The line without a language is used for all the others, so it is best written in English. Save the file as UTF-8.

For the icon, put a square image of 1024 × 1024 in `res/icon.png`. RoboJ makes the ones each system needs.

`android/` and `ios/` are ordinary projects and they are yours to edit. When you build again, RoboJ only rewrites the app code, the resources, the icon, the blocks marked `roboj:permissions` and `roboj:links` and its own classes, in `java/roboj`. If you changed one of those, yours is left next to it with `.old` at the end.

### The res folder

`res/` has the files that are not code and travel inside the app: they are on the phone from the moment it is installed, without internet. In Java you write their path without `res/`:

```
res/
  styles.css             the look of the app
  icon.png               the icon
  texts.properties       the texts, if the app has several languages
  logo.png               new Image("logo.png", "Logo")
  photos/house.jpg       new Image("photos/house.jpg", "House")
  santiago.mbtiles       new MbTiles("santiago.mbtiles")
```

Everything there adds to the size of the app, and the app can only read it. What it saves or downloads goes in [`Files`](#files).

## The simulator

`roboj dev` opens it. Each time you save, it compiles, reloads and keeps what you were doing: the open screen, the text you typed and your signals. If only `styles.css` changed, the new look appears without restarting anything.

If the code does not compile, the error shows up on the phone with its file and line, and the last version that worked stays underneath.

| | |
|---|---|
| Wheel or drag | Scroll |
| Drag from the left edge | Go back, as on iOS |
| `Esc` | Close or go back |
| `Ctrl/Cmd + D` | Dark mode |
| `Ctrl/Cmd + T` | Turn the phone |
| `Ctrl/Cmd + I` | Inspect components |
| `Ctrl/Cmd + ,` | Phone settings |
| `Ctrl/Cmd + M` | Less motion, as in the phone's accessibility settings |
| `Ctrl/Cmd + B` | Leave the app, and come back |
| `Ctrl/Cmd + R` | Restart without keeping state |

The menu at the top changes the device: iPhone, Android or tablet. The buttons next to it do the same as the shortcuts.

### Phone settings

This panel changes what the app does not control, to check that it is ready for it:

| | |
|---|---|
| Color | The body of the phone: black, silver or blue |
| Language | The app starts again in that language, as on a phone. It includes those of your [text files](#languages-more-languages) |
| Text size | The one the user chooses on their phone, up to twice the normal size |
| State | On screen, covered by something of the phone, or in the background. It is what [`AppState`](#when-the-user-leaves-the-app) says. A tap on the phone goes back to the app |
| Connection | Normal, slow or without internet. It affects `Http`, the images, the maps and the sockets. Without internet, open connections are cut |
| Fake answers | Whether the servers answer what you wrote in [`responses.http`](#network-answers-without-a-server) |
| Battery | How much there is left, and whether it is charging. The one of the phone changes with it |
| Bluetooth | On, off or not allowed, and which [devices](#bluetooth) are near. *Lose the connection* is as if they went far |
| Permissions | Ask, allow or deny the camera, the location and the notifications |
| Place | Where the phone is: latitude and longitude |

While the app follows the location with [`Location.watch`](#location), the arrow keys move the phone 10 meters, or 100 with `Shift`.

### Inspector

The inspector explains the look of each component. Turn it on and click on the phone. The panel shows the component and those that contain it, its size, its position and its styles. Each style says where it was written, with the line of `styles.css`. Meanwhile the app does not receive the clicks.

### Phone services

The camera opens a file, notifications appear over the phone, and permissions are asked as they would be on a real one. Two lines in `roboj.properties` set the photo and the starting location:

```properties
simulator.photo=photo.jpg
simulator.location=18.48,-69.93
```

What the app saves goes to `build/data`. Delete that folder to start as a new user.

# The basics

## Screens

A screen is a class that extends `Screen`. Everything it shows is added in the constructor.

```java
public class HomeScreen extends Screen {
    public HomeScreen() {
        title("{Home|Inicio}");
        add(
            new Text("{Hello|Hola}"),
            new Button("{Details|Detalles}", () -> navigate(new DetailScreen(42)))
        );
    }
}

class DetailScreen extends Screen {
    DetailScreen(int id) {
        title("{Order|Pedido} " + id);
        add(new Button("{Done|Listo}", this::back));
    }
}
```

`navigate(screen)` opens a screen on top of this one, and `back()` returns. RoboJ adds the back button, the gesture from the edge on iOS and the system button on Android.

**To send data to a screen**, use its constructor, as with `42` above. **To get something back**, pass a function or a signal:

```java
class PickColor extends Screen {
    PickColor(Consumer<String> done) {
        title("{Color|Color}");
        for (String color : List.of("{Red|Rojo}", "{Blue|Azul}")) {
            add(new Button(color, () -> {
                done.accept(color);
                back();
            }));
        }
    }
}
```

The previous screen keeps its state until you return. `toast("Saved")` shows a short message at the bottom.

A screen does not scroll by itself. If its content can be taller than the phone, put it in a `ScrollView`, or use a `ListView`, which already scrolls.

### Buttons in the title

`actions` puts them at the right of the title:

```java
class OrderScreen extends Screen {
    OrderScreen() {
        title("{Order|Pedido} 7");
        actions(new Button(Icon.SHARE, () -> Share.text("{Order|Pedido} 7")).label("{Share|Compartir}"));
    }
}
```

One or two, with an icon, are recommended. Always include a `label`, because a screen reader cannot interpret the icon.

## State

A `Signal` holds a value and keeps track of what reads it. When the value changes, those readers update.

```java
private final Signal<Integer> count = signal(0);

public CounterScreen() {
    add(
        new Text(() -> "{Total|Total}: " + count.get()),                 // {updates itself|se actualiza solo}
        new Button("{Add|Sumar}", () -> count.update(n -> n + 1)),
        new Text("{Total|Total}: " + count.get())                        // {stays at 0: no lambda|se queda en 0: no hay lambda}
    );
}
```

The difference between the first and the last `Text` is the most important thing in this guide. With `() -> ...`, RoboJ can run your code again when `count` changes. Without the lambda, Java calculates the text only once and passes a fixed value.

So the rule is: **if it can change, write it as a lambda**. It works for a text, for `visible`, `enabled`, `style` and `addClass`, and for the contents of a `Dynamic`.

| | |
|---|---|
| `signal(value)` | One value: `get()`, `set(v)`, `update(old -> new)` |
| `listSignal(...)` | A list: `add`, `remove`, `replace(old, new)`, `removeIf`, `set`, `clear` |
| `computed(() -> ...)` | A value that comes from others, recalculated only when needed |
| `peek()` | Reads without following later changes |
| `Reactive.batch(() -> ...)` | Several changes, one update |

`computed` avoids synchronizing two values by hand:

```java
private final ListSignal<Product> cart = listSignal();
private final Computed<Integer> total = computed(() ->
    cart.stream().mapToInt(Product::price).sum());
```

To do something when a value changes, instead of showing it, a screen or a component of yours has `bind`. It runs now and with each new value, until the screen closes:

```java
bind(name, text -> Storage.put("draft", text));
```

When it depends on several, leave out the first part. It runs again when any of the signals that it reads changes:

```java
bind(() -> {
    if (open.get() && !offline.get()) load();
});
```

**Replace, do not modify.** RoboJ detects that a signal receives another value, not that something changes inside an object. Records make this pattern easy:

```java
record User(String name, int points) {}

private final Signal<User> user = signal(new User("Ana", 5));

private void addPoint() {
    user.update(u -> new User(u.name(), u.points() + 1));
}
```

**Where to put state.** If only one screen uses it, make it a private field of that screen. If several do, put it in a class with static fields, like this one:

```java
final class Session {
    static final Signal<User> user = signal(null);
    static final ListSignal<Product> cart = listSignal();
}
```

Change signals only on the UI thread, where your buttons and lambdas already run. From another thread, use `Tasks.run` or `Tasks.ui`, explained in [Background work](#background-work).

## Layout

Layout is based on two containers. `Row` places its contents horizontally and `Column` vertically. Combined, they can build any design.

```sample
boxes
```

- **`grow()`** takes the space that is left. If two components grow, they share it.
- **`gap`** is the space between the contents of a box. `padding` is the space inside its edges, and `margin` the space around it.
- **`justify-content`** spreads the contents along the box: `flex-start`, `center`, `flex-end`, `space-between` or `space-around`.
- **`align-items`** aligns them across it: `stretch`, `flex-start`, `center` or `flex-end`. A row starts with `center` and a column with `stretch`. `align-self` changes it for one component.
- **`flex-wrap: wrap`** lets a row continue on another line when it runs out of space.

Sizes are in points, the same on every phone: a finger needs about 44. You can write `width: 120`, or `width: 50%` of the parent. What has no size takes the one its contents need.

To center something on the whole screen:

```java
new Column(new Text("{Nothing here|No hay nada}"))
    .grow()
    .style("justify-content: center; align-items: center");
```

### Placing one component over another

`Stack` puts components over the first one, which decides the size:

```java
new Stack(new Image("house.jpg", "{The house|La casa}"))
    .over(new Text("{For sale|En venta}").addClass("label"), Place.TOP_LEFT)
    .over(new Button(Icon.HEART, this::like).addClass("round"), Place.BOTTOM_RIGHT);
```

The places are the four corners, the middle of each side, `CENTER`, and `FILL`, which covers everything. `margin` separates them from the edge, and a negative one takes them out a little, like the counter on an icon.

It is also how you make a button float over a list. There is one in [the examples](../examples/#floating).

If a file also imports `java.util.*`, add `import roboj.ui.Stack;`, because Java has another class with that name.

## Styles

The look of the app is in `res/styles.css`. This is the same Java, without that file and with it:

```before
labels
```

Its code is in [the examples](../examples/#labels), with twelve more screens to copy. There are three ways to choose what to style:

```css
/* {Every button|Todos los botones} */
Button { height: 50; }

/* {What has addClass("card")|Lo que tiene addClass("card")} */
.card {
  padding: 14;
  background: var(--surface);
  border: 1px solid var(--border);
  border-radius: 12;
}

/* {A card while a finger is on it|Una tarjeta mientras tiene un dedo encima} */
.card:active { opacity: 0.8; }
```

When two rules give the same property, the later one in this order wins: component, class, state, and finally `style("...")` in Java. If two are of the same kind, the one written last wins. There are no other priority rules.

It is a subset of CSS, by design. Anything outside [this list](#styles-every-property) is an error with its line and, if it looks like a typo, a suggestion. No property is ignored without notice.

### Colors and dark mode

RoboJ comes with a theme made of variables, and every built-in component uses them. Change a variable and the whole app follows. Inside `@media (prefers-color-scheme: dark)` go the values for dark mode.

```css
:root { --primary: #0f766e; }

@media (prefers-color-scheme: dark) {
  :root { --primary: #2dd4bf; --on-primary: #06281f; }
}
```

| | |
|---|---|
| `--primary`, `--on-primary` | Buttons and what is active, and the text on top |
| `--background` | Behind the whole screen |
| `--surface` | Cards, menus and dialogs |
| `--field` | Text fields |
| `--text`, `--muted` | Main text, and secondary text |
| `--border` | Lines |
| `--danger` | Deleting and errors |

If you use these variables instead of fixed colors, dark mode works without additional effort. You can also add your own: `--sale: #f97316`.

`Button` has two ready-made variants: `.addClass("secondary")` and `.addClass("danger")`.

### Changing the theme while it runs

`Theme` changes a variable for the whole app at once. It is for the color that the user chooses, or for one app with the brand of several clients:

```java
Theme.set("--primary", "#e11d62");
Theme.set("--surface", "#ffffff", "#1f2430");    // {light and dark|claro y oscuro}
Theme.dark(true);                                // {dark, even if the phone is light|oscuro, aunque el teléfono esté en claro}
Theme.followPhone();                             // {like the phone again|otra vez como el teléfono}
```

The variable has to exist, and a wrong color is an error that changes nothing. `Theme.reset()` returns to the values of `styles.css`, and `Theme.isDark()` tells which one is on and is read like a signal.

It lasts until the app is closed. To remember it, save it and set it again when the app starts:

```java
class Shop extends App {
    static final Signal<Boolean> night = Storage.signal("night", false);

    public Page start() {
        if (night.get()) Theme.dark(true);
        return new Groceries();
    }
}
```

### Text size

Users can choose a larger text in the settings of their phone, and RoboJ respects it: every `font-size` grows in the same proportion, and so does the height of buttons and fields. For your own components, avoid a fixed `height` if they contain text, and use `min-height` instead. Check it with *Text size*, in the [settings of the simulator](#the-simulator-phone-settings).

### Every property

Numbers are points, and `px` means the same: `16` and `16px`. Only `width` and `height` accept percentages, of the space the parent gives. There is no `rem`, `em` or `vh`.

| | |
|---|---|
| `width` `height` | `120` or `50%` |
| `min-width` `max-width` `min-height` `max-height` | `120` |
| `padding` | `16`, or `8 16` for vertical and horizontal, or `8 16 12 16`: top, right, bottom, left. Also `padding-top` and the other sides |
| `margin` | The same, and it can be negative to go over a neighbor. There is no `auto`: use `align-self` |
| `gap` | `12`, between the contents of a `Row`, `Column` or list |
| `aspect-ratio` | `16 / 9` or `1`: with one side known, the other follows. For photos, videos and squares |
| `flex-grow` | `1` takes the free space, same as `grow()` |
| `flex-wrap` | `wrap` or `nowrap` |
| `justify-content` | `flex-start` `center` `flex-end` `space-between` `space-around` |
| `align-items` `align-self` | `stretch` `flex-start` `center` `flex-end` |
| `background` | One color. For a picture behind something, use `Image` |
| `color` | Of the text, of an icon, or of what moves in `ProgressBar` and `Spinner` |
| `border` | `1px solid #e2e8f0`, on the four sides, or `none`. Also `border-width` and `border-color` |
| `border-radius` | `12`, the same on the four corners. Half of the side makes a circle |
| `box-shadow` | `0 6 20 rgba(0, 0, 0, 0.12)`: how far right, how far down, blur and color. Or `none` |
| `opacity` | From `0` to `1` |
| `transform` | `translate(8, 4)` `translateX(8)` `translateY(8)` `scale(1.1)` `rotate(15deg)`. You can write several |
| `object-fit` | In an `Image`: `cover` fills and crops, `contain` shows all of it |
| `font-size` | `16` |
| `font-weight` | `400` or `normal`, `600`, and `700` or `bold`. The others use the closest one |
| `line-height` | `1.4` times the size of the text. It has no unit |
| `text-align` | `left` `center` `right` |
| `text-decoration` | `none` `underline` `line-through` |
| `transition` `animation` | See [Animations](#animations) |

**Colors** are written `#0f766e`, `#0a7`, `#0f766e80` with opacity at the end, `rgb(15, 118, 110)` or `rgba(15, 118, 110, 0.5)`. There are also a few names: `transparent`, `white`, `black`, `red`, `orange`, `yellow`, `green`, `blue`, `purple` and `gray`.

### Differences from CSS on the web

- **Nothing is inherited.** A `color` on a `Column` does not reach the texts inside. Give the class to the `Text`.
- There is no `display`, `position`, `float` or `grid`. Everything is `Row` and `Column`, and [`Stack`](#layout-placing-one-component-over-another) when one component goes over another.
- There is no `:hover`, because a touch screen has no pointer. Use `:active`.
- Selectors are not combined: `.card .title` and `.card.big` do not exist. Give each thing its own class. Two classes on the same component do work: `addClass("label", "paid")`.
- No gradients, blur or your own fonts yet.

### Customizing the included components

The components that RoboJ includes also have a name and accept styles:

| | |
|---|---|
| `Header`, `HeaderTitle` | The bar at the top and its title |
| `Tab`, `.tab-on`, `.tab-bar` | A tab, the open one, and the bar |
| `.side-menu`, `.menu-item`, `.menu-item-on`, `.menu-badge` | The side menu and its counter |
| `Dialog`, `.dialog-title`, `Sheet`, `.option` | Dialogs, and the panels that come up from the bottom, such as the one with the options of a `Select` |
| `.calendar-day`, `.calendar-today`, `.calendar-chosen` | The calendar |
| `.swipe-left`, `.swipe-right` | Under a row that is swiped |
| `.map-credits`, `.map-credit`, `.map-location`, `.map-offline` | Over a [map](#maps) |

```css
Dialog { border-radius: 28; }
.tab-bar { background: var(--primary); }
Tab { color: rgba(255, 255, 255, 0.6); }
.tab-on { color: white; }
```

## Animations

There are three tools, from the simplest to the most flexible.

**`visible` with a motion**, for something that appears and disappears:

```java
new Text("{No connection|Sin conexión}").visible(() -> offline.get(), Motion.FADE);
```

The options are `FADE`, `SCALE`, `SLIDE` and `NONE`.

**`transition`**, for going smoothly from one style to another when a class or a state changes:

```css
.card { transition: transform 140ms ease-out; }
.card:active { transform: scale(0.98); }

.panel { transform: translateY(300); transition: transform spring(300, 26); }
.open  { transform: translateY(0); }
```

```java
new Column(new Text("{Filters|Filtros}")).addClass("panel").addClass("open", () -> open.get());
```

**`@keyframes`**, for a movement with several steps or that repeats:

```sample
skeleton
```

Each percentage is a moment of the animation, and `from` and `to` are 0% and 100%. If you leave them out, it starts from and returns to the component's own style, as above. Then `animation` plays it. The name and the duration are required, and the rest is optional:

| | |
|---|---|
| `breathe` | The name of the `@keyframes` |
| `1400ms` | How long each turn takes |
| `ease-in-out` | The curve: `linear`, `ease`, `ease-in`, `ease-out`, `ease-in-out`, `cubic-bezier()` or `spring(stiffness, damping)` |
| `200ms` | A second time is the delay before starting |
| `3`, `infinite` | How many times. Once, if you do not say |
| `alternate` | Every other turn goes backwards |
| `forwards`, `backwards`, `both` | Keeps the last step at the end, shows the first one during the delay, or both |

An animation starts when its class is applied. This shakes a field when the password is wrong:

```css
@keyframes shake {
  25% { transform: translateX(-8); }
  75% { transform: translateX(8); }
}
.wrong { border-color: var(--danger); animation: shake 120ms linear 3; }
```

```java
new TextField("{Password|Clave}").password().bind(password).addClass("wrong", () -> error.get());
```

You can move `opacity`, `transform`, `background`, `color`, `border-color` and `border-radius`. `transform` takes `translate`, `translateX`, `translateY`, `scale` and `rotate`. None of them changes the position of the neighbors.

RoboJ stops repeating animations while they are off screen. If the user turned on reduced motion on the phone, `@keyframes` do not play and only the final style remains. Try it in the simulator with `Ctrl/Cmd + M`.

## App structure

Most apps have a few main sections. `AppLayout` gives you that structure: tabs at the bottom on a phone, a fixed side menu on a tablet, and a drawer when there are more than five sections.

```java
public class MainLayout extends AppLayout {
    public MainLayout() {
        title("{My shop|Mi tienda}");
        addTabs(
            new Tab("{Products|Productos}", Icon.BOX, ProductsScreen::new).badge(Store::lowStock),
            new Tab("{Orders|Pedidos}", Icon.CART, OrdersScreen::new),
            new Tab("{Settings|Ajustes}", Icon.SETTINGS, SettingsScreen::new)
        );
    }
}
```

Return it from `start()` instead of a screen. `ProductsScreen::new` means "create it when needed": each section is made the first time it is opened, and then keeps its state.

`badge` shows a number over the icon, and hides it at zero. `useDrawer()` uses the side menu on phones too. To change section from code, keep the `Tab` in a field and call `select(tab)`.

# Build the interface

## Components

```sample
gallery
```

Each one has a page with examples, styles and common mistakes.

COMPONENTS

There are also [maps](#maps), [video](#video) and [dialogs](#dialogs), and you can create [your own](#your-own-components).

### What they have in common

All of them accept these methods, which return the component so you can chain them:

```java
new Row()
    .addClass("card")                            // styles.css
    .addClass("active", () -> tab.get() == 1)    // {only while it is true|solo mientras sea verdad}
    .style("padding: 16")                        // {direct CSS|CSS directo}
    .visible(() -> cart.isEmpty(), Motion.FADE)
    .enabled(() -> !name.get().isBlank())
    .onTap(() -> toast("{Hello|Hola}"))
    .grow()                                      // {takes the free space|toma el espacio libre}
    .label("{Remove item|Quitar}");              // {for screen readers|para lectores de pantalla}
```

## Lists

```java
new ListView<>(products, Product::id, p ->
    new Row(
        new Text(p.name()).grow(),
        new Text("" + p.stock())
    ).addClass("card").onTap(() -> navigate(new EditScreen(p))));
```

It takes three things:

1. **The items.** A `ListSignal`, a `computed`, or any lambda that returns a list.
2. **The key**, which must be different for each item. An id is ideal, and a name that can repeat is not.
3. **The row**: how to draw one item.

Only the rows you can see exist, so a thousand scroll like ten. When the list changes, the rows slide to their new place.

To search or sort, do not touch the original list. Show a calculated one:

```java
private final Signal<String> search = signal("");
private final Computed<List<Product>> found = computed(() ->
    products.stream()
        .filter(p -> p.name().toLowerCase().contains(search.get().toLowerCase()))
        .sorted(Comparator.comparing(Product::name))
        .toList());
```

A row is created again only when its item changes. If something in it depends on another signal, write it as a lambda: `new Text(() -> p.price() * rate.get() + " DOP")`.

For an empty list, add a message with `visible(() -> products.get().isEmpty())`, as in [your first app](#your-first-app).

A list also has actions when [a row is swiped](@listview#swipe-a-row), [refreshes when pulled down](@listview#pull-to-refresh) and can have [section titles](@listview#with-section-titles).

## Forms

`bind` connects a field and a signal in both directions: typing changes the signal, and changing the signal changes the field.

```sample
signup
```

The button is a good example of validation without extra code: it is enabled while the condition is true. To explain what is missing, add a text that appears only when needed:

```java
new Text("{That email is not complete|Ese correo no está completo}").addClass("error")
    .visible(() -> !email.get().isEmpty() && !email.get().contains("@"));
```

Useful details:

- `keyboard(...)` chooses the right one: `TEXT`, `NUMBER`, `EMAIL`, `PHONE` or `URL`.
- `password()` hides what is typed and adds an eye to see it, and `onSubmit(...)` runs with the keyboard's Enter.
- For options that are not text, tell `Select` how to write them: `.show(Category::name)`.
- Fields always hold text. To get a number, use `Integer.parseInt(text)` and handle the case of a text that is not a number.

On a phone, RoboJ uses the system's own field while you type, with its keyboard, autocorrect and dictation. The keyboard never covers the active field if it is inside a `ScrollView`.

## Changing content

`visible` shows or hides something that always exists. `Dynamic` builds a different thing depending on the state. It is the right tool for a screen that loads:

```java
sealed interface State {}
record Loading() implements State {}
record Failed(String reason) implements State {}
record Ready(User user) implements State {}

class ProfileScreen extends Screen {
    private final Signal<State> state = signal(new Loading());

    ProfileScreen() {
        title("{Profile|Perfil}");
        add(new Dynamic(() -> switch (state.get()) {
            case Loading() -> new Spinner();
            case Failed(var reason) -> new Text(reason);
            case Ready(var user) -> new Text(user.name());
        }));
    }
}
```

The type is `sealed`, so Java knows all the cases. If tomorrow you add `Empty` and forget to draw it, the app does not compile. The error appears when compiling, and not on a phone.

## Dialogs

```java
Dialog.alert("{Saved|Guardado}");
Dialog.confirm("{Delete this product?|¿Borrar este producto?}", () -> products.remove(p));
Dialog.prompt("{Rename|Cambiar nombre}", p.name(), name -> rename(p, name));
Dialog.choose("{Sort by|Ordenar por}", List.of("{Name|Nombre}", "{Price|Precio}"), option -> sort(option));
```

None of them stops the code: what goes inside the lambda runs later, when the user answers. If they cancel, nothing runs.

For something of your own, fill a dialog with components:

```java
new Dialog("{Filters|Filtros}",
    new Switch("{In stock|Disponibles}").bind(inStock),
    new Switch("{On sale|En oferta}").bind(onSale)
).open();
```

To choose without leaving the screen, a `Sheet` comes up from the bottom, near the thumb. It takes the same as a dialog:

```java
new Sheet("{Sort by|Ordenar por}",
    new Row(new IconView(Icon.TAG), new Text("{Price|Precio}")).addClass("option").onTap(() -> sort("price")),
    new Row(new IconView(Icon.STAR), new Text("{Best rated|Mejor valorados}")).addClass("option").onTap(() -> sort("rating"))
).open();
```

It is as high as what it has inside, and what does not fit scrolls. It closes by dragging it down, by tapping outside, with the back button of Android, or with `close()`. The panel of `Dialog.choose` is one of these. For what needs an answer, such as a name or a confirmation, use a `Dialog`.

A short message at the bottom is `toast("...")`. It can have a button, and then it stays for five seconds:

```java
toast("{Order sent|Pedido enviado}", "{Undo|Deshacer}", () -> cancelOrder());
```

## Your own components

When you repeat the same combination of components, give it a name. Extend `Composite` and say what it shows with `content(...)`:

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
```

You use it like any other, and in `styles.css` it has its own name: `Counter { padding: 12 }`.

```java
new Counter("{Coffee|Café}", coffees).addClass("wide");
```

Its contents are private. The code that uses `Counter` cannot modify it: it can only call the methods you define. That way you can change it later without affecting other screens.

Notice that it receives the signal instead of a number. This lets the component change a value that belongs to the screen.

Screens and your own components also have these:

| | |
|---|---|
| `onMount()` | Runs when it enters the app: start a timer, load data |
| `onUnmount()` | Runs when it leaves: stop what you started |
| `bind(signal, value -> ...)` | Runs now, and again when that signal has another value |
| `bind(() -> ...)` | Runs now, and again when any signal it reads changes |
| `navigate` `back` `toast` | As in any screen |
| `platform()` | `IOS`, `ANDROID` or `DESKTOP`, for the cases when you need to tell them apart |

## Drawings in SVG

An `.svg` file of `res/` is sharp at any size, and it looks the same on both phones:

```java
class Welcome extends Screen {
    // Many small drawings in one file, each one in a square of 24.
    private static final SvgSheet ICONS = new SvgSheet(Svg.of("icons.svg"), 24);

    Welcome() {
        add(new SvgView("logo.svg").style("width: 160"));
        add(new SvgView(ICONS.get("truck")).style("width: 32; color: var(--primary)"));
        add(new Drawing((c, w, h) -> c.fillPath(ICONS.path("star"), 0xFFF59E0B)).style("width: 24; height: 24"));
    }
}
```

- With only `width` or `height`, it keeps its proportions. What the file draws with `currentColor` takes the `color` of the styles.
- `Svg.read(text)` reads one that is not in `res/`.

A sheet is one file with many drawings, as the tiles of a game. `SvgSheet` asks for each one by the `id` of its group or its outline, so in the file they can change places. In Figma and in Inkscape, the `id` is the name of the layer. Leave each drawing in its own square: RoboJ knows which one by where its middle is, and gives it as if that square were the first. `get` gives it with its colors, and `path` only the outline, to choose the color in Java.

It draws shapes, outlines, groups, transforms, plain colors and opacity. It does not draw gradients, text, filters, masks or `<style>`: convert the text to outlines when you export. `roboj check` says which files have something that will not be seen.

## Languages

An app starts in the language of the phone, and the user can choose another one. For two languages, a method of your own is enough:

```java
class CartScreen extends Screen {
    static String say(String en, String es) {
        return Language.is("es") ? es : en;
    }

    CartScreen() {
        title(() -> say("Your cart", "Tu carrito"));
        add(new Text(() -> say("It is empty", "Está vacío")),
            new TextField(() -> say("Search", "Buscar")),
            new Button("English", () -> Language.set("en")),
            new Button("Español", () -> Language.set("es")));
    }
}
```

`Language.set` changes everything that is written with a lambda at once, and it is remembered the next time the app opens. The dates, the calendar and RoboJ's own texts, such as "Cancel", change too. RoboJ has its own in English and Spanish, and uses English in the rest.

What is written without a lambda, such as `new Text(say(...))`, stays as it was until the screen is opened again.

### More languages

From three on, the texts are better in files. `res/texts.properties` has the ones for everyone, and next to it goes one for each language, with its code:

```properties
# res/texts.properties
cart.title=Your cart
cart.items={0} products for {1}

# res/texts.es.properties
cart.title=Tu carrito
cart.items={0} productos por {1}

# res/texts.fr.properties
cart.title=Votre panier
cart.items={0} produits pour {1}
```

In Java you ask for them by name. `{0}` and `{1}` are the values that come after it:

```java
new Text(() -> Language.say("cart.title"));
new Text(() -> Language.say("cart.items", cart.get().size(), "$40"));
```

If a text is not translated, the one of `texts.properties` is used. `roboj check` tells you which ones are missing in each language. For what changes in one country there can be another file, such as `texts.pt-BR.properties`, with only the differences.

This example lets the user choose:

```java
List<String> codes = List.of("en", "es", "fr");
List<String> names = List.of("English", "Español", "Français");

new Button(Icon.GLOBE, () -> Language.say("language"), () ->
    Dialog.choose(Language.say("language"), names,
        chosen -> Language.set(codes.get(names.indexOf(chosen)))));
```

| | |
|---|---|
| `Language.set("es")` | Changes it and remembers it |
| `Language.followPhone()` | That of the phone again |
| `Language.is("es")` | Whether it is Spanish, of any country |
| `Language.current()` | Such as `es-DO` |
| `Language.say(name, values...)` | A text of the files |

The name of the app and the reasons of the permissions are shown by the phone, always in its own language. They are translated in [`roboj.properties`](#your-project).

# Use the phone

## Camera and more

Each service takes one line. When there is an answer, your lambda receives it.

```java
Camera.takePhoto(photo -> picture.set(photo));
Gallery.pickPhoto(photo -> picture.set(photo));

Notifications.show("{Order ready|Pedido listo}", "{Come pick it up|Ven a buscarlo}");
Notifications.after(Duration.ofHours(2), "{Reminder|Recordatorio}", "{Close the register|Cierra la caja}");
Notifications.cancelAll();

Location.get(place -> showMap(place.latitude(), place.longitude()));
Share.text("{Look at this|Mira esto}");
Share.photo(photo.get());
Links.open("tel:8095550100");
Clipboard.copy("ABC-123");
Vibration.tap();
```

If the user closes the camera without taking a photo, your lambda does not run. If something fails, RoboJ shows a message.

`Links.open` also opens `https:`, `mailto:` and the addresses of other apps. `Notifications.after` works even if the app is closed.

## Permissions

Permissions need no configuration. RoboJ analyzes your code: if it uses `Camera`, it declares the permission on each system and asks for it the first time. If you stop using it, the permission disappears. If the user denies it, RoboJ explains why it is needed and offers to open the settings.

The only thing you should write is the reason iOS shows, because Apple reviews it. It goes in [`roboj.properties`](#your-project), and it can be in several languages:

```properties
camera=To take pictures of your products.
location=To find the nearest store.
location.es=Para encontrar la tienda más cercana.
```

## Camera and codes

[`Camera.takePhoto`](#camera-and-more) opens the camera of the phone, and for a photo it is usually enough. `CameraView` puts what the camera sees inside your screen, with your own buttons, and reads codes:

```java
import roboj.camera.CameraView;

class ScanScreen extends Screen {
    private final CameraView camera = new CameraView().onCode(this::found);

    ScanScreen() {
        title("{Scan|Escanear}");
        add(camera.grow(),
            new Text(camera.error::get).visible(() -> !camera.error.get().isEmpty()),
            new Row(
                new Button("{Photo|Foto}", () -> camera.takePhoto(photo::set)),
                new Button("{Light|Luz}", () -> camera.torch.set(!camera.torch.get())).visible(camera.hasTorch::get)));
    }

    private final Signal<Photo> photo = signal(null);

    private void found(String code) {
        toast(code);
    }
}
```

- `onCode` reads QR codes and the barcodes of products: EAN, UPC and Code 128. While the camera is looking at the same one, it tells you only once.
- `front.set(true)` changes to the camera that looks at the person, and `torch.set(true)` turns the light on.
- `ready` is `true` when there is an image, and `error` says why there is none.

On Android it needs two libraries, CameraX and ZXing, and RoboJ puts them only in the apps that use `CameraView`. On iPhone, the system does everything.

RoboJ asks for the permission when the component appears, and turns the camera off when it leaves the screen or the user leaves the app. The reason is the same `camera=` of the [permissions](#permissions). Do not trust what a code says: check it as you would check any text that a stranger writes.

The simulator has no camera. A tap writes the code that it sees, and `takePhoto` gives the photo of [the simulated camera](#the-simulator-phone-services).

## Fingerprint and face

```java
import roboj.biometrics.Biometrics;

class LoginScreen extends Screen {
    LoginScreen() {
        add(new Button(Icon.LOCK, "{Enter with fingerprint or face|Entrar con huella o cara}", () ->
            Biometrics.confirm("{Open your account|Abrir tu cuenta}", ok -> {
                if (ok) navigate(new Groceries());
            })).visible(Biometrics::available));
    }
}
```

The phone shows its own dialog and never gives the fingerprint or the face to the app. `ok` is `false` if the person cancels or is not recognized. `available()` is `false` if the phone does not have it, if the person has not set it up, and before Android 10, so keep another way in, such as a password.

It confirms that whoever has the phone is its owner. It does not say who that is, and it does not replace the session with your server. The reason for Face ID goes in `roboj.properties`, as [the others](#permissions): `biometrics=To open your account.`

In the simulator, a dialog lets you choose what happens.

## Location

`Location.get` answers once. To follow the phone as it moves, use `Location.watch`, which calls your lambda each time and gives you a `Watch` to stop it:

```java
class Trip extends Screen {
    private final Signal<Position> here = signal(null);
    private Location.Watch watch;

    Trip() { add(new Text(() -> here.get() == null ? "{Looking for you...|Buscándote...}" : here.get().latitude() + ", " + here.get().longitude())); }

    protected void onMount() { watch = Location.watch(here::set); }
    protected void onUnmount() { watch.stop(); }
}
```

Stop it when the screen closes, because the GPS uses battery. A `Position` has `latitude()`, `longitude()` and `accuracy()`, the margin of error in meters.

It works while the app is open. RoboJ does not follow the location in the background.

## Battery

`Battery.percent()` and `Battery.charging()` are read like signals, so what shows them changes with them:

```java
add(new Text(() -> Battery.percent() + "%" + (Battery.charging() ? " ⚡" : "")));
bind(() -> { if (Battery.percent() <= 15 && !Battery.charging()) pause(); });
```

It is `Battery.UNKNOWN`, which is -1, where the phone does not say it, as in the iPhone simulator of Xcode. An iPhone changes the number in steps, so it can be a little different from the one above.

## Bluetooth

`Bluetooth` talks to devices of low energy, which are almost all of the new ones: bands, sensors, scales, locks, ESP32 boards. It is new, and it needs to be tried with more devices.

```java
import roboj.bluetooth.*;

class HeartScreen extends Screen {
    private static final String HEART = "180d", BEATS = "2a37";

    private final ListSignal<Device> devices = listSignal();
    private final Signal<Integer> beats = signal(0);
    private Bluetooth.Scan scan;
    private Link link;

    HeartScreen() {
        add(new Text(() -> beats.get() + " {beats a minute|latidos por minuto}"));
        add(new ListView<>(devices, Device::id, d -> new Button(d.name(), () -> connect(d))).grow());
    }

    @Override
    protected void onMount() {
        scan = Bluetooth.scan(HEART, devices::add);
    }

    private void connect(Device device) {
        scan.stop();
        device.connect(link -> {
            this.link = link;
            link.listen(HEART, BEATS, data -> beats.set(data[1] & 0xFF));
            link.onLost(() -> toast("{The band went away|La banda se alejó}"));
        });
    }

    @Override
    protected void onUnmount() {
        scan.stop();
        if (link != null) link.close();
    }
}
```

A device has services, and each one has values. Those of the standard have four digits, such as `180d` for the heart rate, and each maker has their own, which are longer. They are in the manual of the device, and apps such as nRF Connect show them.

Your lambda receives the bytes just as the device sent them, the same on both phones. The standard, or the manual of the device, says what each one is: in the heart rate, the second one is the beats. `& 0xFF` is needed because a `byte` in Java goes from -128 to 127.

| | |
|---|---|
| `Bluetooth.scan(service, found)` | Looks for the devices that have that service. Without `service`, for all of them |
| `device.name()` `device.strength()` | They are read like signals, because they change. The strength goes from about -40, very near, to -90 |
| `device.id()` | To connect another day without looking for it: `Device.connect(id, ...)`. It only works on the same phone |
| `link.read(service, value, done)` | Reads a value once |
| `link.write(service, value, data)` | Writes it |
| `link.listen(service, value, changed)` | Your lambda runs each time that the device changes it |
| `link.onLost(action)` `link.onProblem(action)` | The device went away, or something that you asked for did not work |

You can ask for several things in a row, because `Link` waits for each one to end. RoboJ asks for the permission, tells the person if Bluetooth is off, and tries again when Android fails to connect. The reason for iOS goes in `roboj.properties`, like [the others](#permissions): `bluetooth=To read your heart rate.` On Android 11 and older, the permission is the one of the location.

It works while the app is open. It is not for headphones, which the phone takes care of, nor for old printers and modules such as the HC-05, which use another Bluetooth.

### Devices in the simulator

The simulator pretends that there is a band and a lamp nearby. To have yours, click *Edit them* in its [settings](#the-simulator-phone-settings). It creates `bluetooth.txt`, beside `roboj.properties`, with those two as an example:

```
Heart band
180d 2a37 every 1000: 00 48, 00 4b, 00 4e
180d 2a38: 01

###
Lamp
fff0 fff1: 00
```

`every` changes the value by itself, in milliseconds, and `###` separates the devices. The simulator reads the file when the app starts, so press `Ctrl/Cmd + R` after changing it.

The file is only for the simulator: it does not go in the app, and the phones do not know about it. You can delete it at any time, and the band and the lamp of the example come back.

## Maps

`MapView` is a map that moves with one finger and zooms with two, or with two quick taps. You specify which place to show and where its images come from:

```sample
map
```

- A **marker** is any component. The middle of its bottom edge goes on the place, like the tip of a pin. It can have `onTap`, styles and animations, like everything else.
- If you give the marker a lambda, it follows the signal: when `truck` changes, the truck moves.
- A **shape** is `Shape.line`, `Shape.area` or `Shape.circle`, which is measured in meters. Colors are written as in `styles.css`, and `onTap` works here too.
- `fit` moves the map so that all those places can be seen.

Inside a list, dragging the map moves the map. Leave some space next to it, so that the list can be scrolled.

### Where the images come from

A map is made of square images called tiles. They come from an address where RoboJ writes the zoom and the position:

```java
Tiles streets = new Tiles("https://tile.openstreetmap.org/{z}/{x}/{y}.png", "© OpenStreetMap contributors")
    .link("https://www.openstreetmap.org/copyright");
```

The second text says who made the map, and it is always on screen. Many maps ask for one, such as "© OpenStreetMap contributors". Write the one that yours requires.

OpenStreetMap's server is good for starting and for small apps. It is run by volunteers, and [its rules](https://operations.osmfoundation.org/policies/tiles/) allow neither heavy use nor downloading areas in advance. For an app with many users, hire a tile provider or run your own map server: you only change the address. There are many options, and these are some:

| | Cost | On your own server |
|---|---|---|
| [OpenStreetMap](https://www.openstreetmap.org) | Free | Yes, with its data |
| [MapTiler](https://www.maptiler.com) | Free to start | Yes |
| [Stadia Maps](https://stadiamaps.com) | Free to start | Yes, asking them for it |
| [Mapbox](https://www.mapbox.com) | Free to start | Yes, with another license |
| [Thunderforest](https://www.thunderforest.com) | Free to start | No |

Each one has its own conditions. Read them before you publish your app. The address has to give images, such as `.png`, and not only data.

If the address has `{r}`, RoboJ asks for the sharper images that some providers have. `dark(...)` takes the address of another map for dark mode, and `zooms(0, 18)` says which zooms exist. Closer than that, the last one is enlarged.

The areas already seen are kept on the phone, up to 60 MB for each map, and are still available without a connection. If something is missing, the map says there is no connection and tries again by itself.

### Without connection

An address that does not start with `https://` is a folder inside [`res/`](#your-project-the-res-folder), as in the example above. For a whole city, a single `.mbtiles` file is more convenient. Put it in `res/`, or let the app download it to `Files`:

```java
Tiles city = new Tiles(new MbTiles("santiago.mbtiles"), "© OpenStreetMap contributors").zooms(10, 16);
```

It has to be made of images. Vector ones, of type `pbf`, do not work. The file is read whole the first time, so keep it under about 50 MB. Check that the map's license lets you distribute it.

If your tiles come from somewhere else, implement `TileSource`. It is a single method that receives the zoom, `x` and `y`, and returns the bytes of the image.

### Example: download Punta Cana

The user downloads the area once, with Wi-Fi, and can then see the map without internet.

**1. Create the file on your computer.** A program such as [QGIS](https://qgis.org), which is free, takes the data of the area, for example [those of Geofabrik](https://download.geofabrik.de/central-america/haiti-and-domrep.html), and creates `punta-cana.mbtiles` with *Generate XYZ tiles (MBTiles)*. Zooms from 11 to 16 are enough to explore the area on foot. Each additional level has four times as many images.

**2. Upload it to your server.**

**3. The app downloads it and saves it in the phone:**

```java
class Maps extends Screen {
    static final String NAME = "punta-cana.mbtiles";
    private static final String ADDRESS = "https://example.com/maps/punta-cana.mbtiles";

    private final Signal<Boolean> here = signal(Files.exists(NAME)), busy = signal(false);

    Maps() {
        title("{Offline maps|Mapas sin conexión}");
        add(
            new Button(() -> busy.get() ? "{Downloading...|Descargando...}" : "{Download Punta Cana|Descargar Punta Cana}", this::download)
                .visible(() -> !here.get()),
            new Button("{Open the map|Abrir el mapa}", () -> navigate(new PuntaCana())).visible(here::get),
            new Button("{Delete it|Borrarlo}", this::delete).visible(here::get)
        );
    }

    private void download() {
        if (busy.peek()) return;
        busy.set(true);
        Tasks.run(() -> {
            byte[] map = Http.send("GET", ADDRESS, null);   // {downloads it from your server|lo descarga de tu servidor}
            Files.write(NAME, map);                         // {saves it in the phone|lo guarda en el teléfono}
            return true;
        }, done -> {
            busy.set(false);
            here.set(true);
        }, error -> {
            busy.set(false);
            toast("{Could not download the map|No se pudo descargar el mapa}");
        });
    }

    private void delete() {
        Files.delete(NAME);
        here.set(false);
    }
}

class PuntaCana extends Screen {
    PuntaCana() {
        title("Punta Cana");
        Tiles map = new Tiles(new MbTiles(Maps.NAME), "© OpenStreetMap contributors").zooms(11, 16);
        add(new MapView(new Position(18.5601, -68.3725), 13).add(map).zooms(11, 17).grow());
    }
}
```

Do not create the file from the images of a third-party server, such as OpenStreetMap's: almost all of them forbid it.

### The location of the phone

`location` draws the blue dot with its margin of error. The position comes from [`Location.watch`](#location):

```java
class Nearby extends Screen {
    private final Signal<Position> here = signal(null);
    private final MapView map = new MapView(new Position(18.4861, -69.9312), 13)
        .add(new Tiles("https://tile.openstreetmap.org/{z}/{x}/{y}.png", "© OpenStreetMap contributors"))
        .location(here::get);
    private Location.Watch watch;

    Nearby() {
        title("{Nearby|Cerca de ti}");
        add(map.grow(), new Button("{Where am I?|¿Dónde estoy?}", () -> { if (here.get() != null) map.moveTo(here.get(), 16); }));
    }

    protected void onMount() { watch = Location.watch(here::set); }
    protected void onUnmount() { watch.stop(); }
}
```

### GeoJSON

GeoJSON is the usual format for routes, neighborhoods and lists of places. RoboJ understands it, but it does not read JSON by itself: you pass the function that turns the text into a `Map`, such as the one of [Gson](#network).

```java
for (GeoJson.Feature f : GeoJson.read(text, json -> new Gson().fromJson(json, Map.class))) {
    for (Shape s : f.shapes()) map.add(s.onTap(() -> toast(f.text("name"))));
    for (Position p : f.points()) map.marker(p, new IconView(Icon.PIN));
}
```

`f.text("name")` is a piece of that element's data.

### The rest

| | |
|---|---|
| `moveTo(place)` `moveTo(place, zoom)` | Goes there, with an animation |
| `fit(places)` | Shows them all |
| `center()` `zoom()` | Where it is looking |
| `zooms(min, max)` | How far the user can zoom |
| `onTap(place -> ...)` | The map was tapped, but not a marker or a shape with `onTap` |
| `onMove(() -> ...)` | It moved |
| `shapes(() -> list)` | Shapes that change with your signals |
| `remove(shape)` `removeMarker(component)` | Takes them away |

The map does not rotate or tilt, and it does not calculate routes or search for addresses. For that, query a service with `Http` and draw its answer.

## Sound and music

A short sound takes one line. It does not stop the music that is playing, and it respects the silent switch:

```java
Audio.play("ding.mp3");
```

For something longer, `Audio.open` gives you a `Player`. Its state is held in signals, so the buttons and a `Slider` follow it by themselves:

```sample
player
```

| | |
|---|---|
| `play()` `pause()` `toggle()` | |
| `seek(30)` | Goes to second 30 |
| `volume(0.5)` | From 0 to 1 |
| `playing()` | A signal with whether it is playing |
| `progress()` | From 0 to 1. Changing it moves the sound, which is what the `Slider` does |
| `position()` `duration()` | In seconds. The duration is 0 until it is known |
| `onEnd(() -> ...)` | It reached the end |
| `close()` | Frees it. Call it in `onUnmount` |

The sound can be in `res/`, in `Files` or at an `https://` address. MP3, M4A and WAV work on both phones.

**Outside of the app.** Normally the sound stops when the user leaves the app. With `background(new NowPlaying(title, artist))` it goes on, also with the phone locked, with its controls on the lock screen. RoboJ declares what each system asks for. If it stops because of a phone call, or because the headphones are unplugged, `playing()` reflects it.

In the simulator, Java only plays WAV. The rest advances in silence, as if it lasted three minutes.

## Video

```java
new Video("https://example.com/intro.mp4");
new Video("intro.mp4").autoplay().style("aspect-ratio: 1");
```

It is the player of each phone, with its controls, so it hardly adds to the size of the app. It takes all the width, in 16:9 unless you say otherwise. MP4 with H.264 works everywhere, and so do HLS broadcasts, which end in `.m3u8`. `video.player()` gives you the same `Player` as sound, while the video is on screen.

The phone draws it over what RoboJ draws. That is why it hides by itself while there is a dialog or a menu open, and why you cannot put anything on top with `Stack`. In the simulator you see a black box, and a tap opens the video outside.

YouTube does not provide the file of its videos: open them with `Links.open`.

## Web pages

`WebView` is a component, with the browser of the phone inside: Chrome on Android and Safari on iPhone.

```java
import roboj.web.WebView;

class HelpScreen extends Screen {
    private final WebView web = new WebView("https://example.com/help");

    HelpScreen() {
        title("{Help|Ayuda}");
        add(new Spinner().visible(web.loading::get),
            web.grow(),
            new Text(web.error::get).visible(() -> !web.error.get().isEmpty()));
        actions(new Button(Icon.REFRESH, web::reload).label("{Reload|Recargar}"));
    }
}
```

- `new WebView("help.html")` opens a page of your [`res/`](#your-project-the-res-folder) folder, without internet. `web.html("<h1>...")` shows one that your code writes.
- `loading`, `title`, `address`, `canGoBack` and `error` are signals. With `goBack()` and `reload()` you can make your own bar.
- Phones only open `https` addresses. Links such as `tel:` or `mailto:` open their own app.
- Like [video](#video), the phone draws it over the rest: it hides while there is a dialog, and `Stack` cannot put anything on top.

The app and a page of yours can talk to each other. In the page, `roboj.send` gives a text to the app. In the app, `run` runs JavaScript in the page:

```java
WebView web = new WebView("map.html").onMessage(text -> toast(text));
web.run("select('Santo Domingo')");
```

```html
<button onclick="roboj.send('saved')">Save</button>
```

Use `onMessage` only with pages that you trust, because any other that opens there can also send. The payment page of a bank does not need it: see where it is with `address`.

The simulator has no browser. It shows the address, and a tap opens the page in the one of your computer. If the page asks for photos, iPhone also needs [the reasons](#permissions) for the camera in `ios/Info.plist.xml`.

## When the user leaves the app

`AppState.now()` says whether the user is with your app. It is read like any signal, and it is the same on both phones:

```java
bind(AppState.now(), state -> {
    switch (state) {
        case ACTIVE -> load();
        case COVERED -> pause();
        case HIDDEN -> save();
    }
});
```

| | |
|---|---|
| `ACTIVE` | It is on screen and receives the touches. Also when the app opens |
| `COVERED` | It can still be seen, but there is something over it: a call, a permission, the notifications |
| `HIDDEN` | The user went to another app or locked the phone |

Write only the ones you need. `COVERED` does not always come before `HIDDEN`, so nothing important should depend on it.

**Save in `HIDDEN`.** An iPhone stops the app a few seconds later, and Android can do it too. If they need the memory, they close it without saying anything else. A [saved signal](#saving-data) does not need this, because it saves itself.

**Load again in `ACTIVE`.** Hours may have passed, and connections that were open are probably closed.

It is also useful to show something else, or together with other signals:

```java
add(new Text(() -> AppState.now().get() == AppState.ACTIVE ? "$120" : "••••"));
```

In the simulator, `Ctrl/Cmd + B` leaves the app and comes back.

### Finishing what had started

When the app is left, `Background.finish` asks for time to end something that had already started:

```java
Background.finish(() -> Http.send("POST", "https://api.example.com/orders", data),
    answer -> toast("{Sent|Enviado}"),
    error -> toast("{Could not send it|No se pudo enviar}"));
```

It is like [`Tasks.run`](#background-work), and it works the same on both phones: about 30 seconds on an iPhone and a minute on Android. It is not for long work or for something that repeats every so often, which RoboJ does not do yet. For music there is [`background`](#sound-and-music).

Something that does not end by itself, such as a connection that has to stay open, asks for the time when the user leaves and gives it back when they return:

```java
class ChatScreen extends Screen {
    private Background.Time time;

    ChatScreen() {
        bind(AppState.now(), state -> {
            switch (state) {
                case HIDDEN -> time = Background.begin("chat");
                case ACTIVE -> { if (time != null) time.end(); }
                case COVERED -> {}
            }
        });
    }
}
```

When the time is over, the phone stops the app all the same.

## Links to your app

A link in a web page, a message or another app can open yours. Choose how yours begin, and write it in `roboj.properties`:

```properties
links=shop
```

Now `shop://product/7` opens the app, and `App` receives it:

```java
public class Shop extends App {
    private final Signal<String> wanted = signal("");

    @Override
    public Page start() {
        return new ProductScreen(wanted);
    }

    @Override
    protected void onLink(URI link) {
        wanted.set(link.getPath().substring(1));    // 7
    }
}

class ProductScreen extends Screen {
    ProductScreen(Signal<String> wanted) {
        add(new Text(() -> "{Product|Producto} " + wanted.get()));
    }
}
```

It is the same whether the app was closed or open: `start` has always been called before. A link can carry signs that it should not, such as `irc://irc.libera.chat/##java`, and `URI` gives them as they were written.

If the link takes the user to another place, `backToStart()` closes what is over the first screen, and then you open yours.

Anyone can write a link, so what it says is only a proposal. Ask the user before something that cannot be undone, and check that `/7` exists.

To try it, write one in *Open a link*, in the [settings of the simulator](#the-simulator-phone-settings), or use `app.open("shop://product/7")` in a [test](#testing). If two apps want the same links, Android asks which one opens and iOS chooses. If no app wants them, nothing happens, so in your page put the way to install yours next to it.

Links that begin with `https` and open the app instead of the browser are not supported yet.

## Saving data

There are three ways, and the first one is enough for many apps:

| | |
|---|---|
| `Storage` | Settings and short lists. A signal that saves itself |
| `Files` | Photos, documents and downloads |
| `Database` | Many records, or anything you want to search, join or add up |

What they save is private to the app and is still there after closing it. It goes away when the app is uninstalled. It is not encrypted, so do not store passwords.

You use a saved signal like any other, and the next time the app opens it still has its value:

```java
static final Signal<String> name = Storage.signal("name", "");
static final Signal<Boolean> alerts = Storage.signal("alerts", true);
static final ListSignal<Item> items = Storage.list("items", Item::encode, Item::decode);
```

The first text is the name it is saved under, and the second value is the one it has the first time. It works with text, `int`, `double` and `boolean`. For a list, you say how each item becomes text and back, as in [your first app](#your-first-app).

The whole list is written again with every change. With more than a few hundred items, use a database.

## Files

```java
Files.write("invoices/7.txt", "{Total: 40|Total: 40}");    // {text, or bytes|texto, o bytes}
Files.write("photos/1.jpg", photo.get().data());

String invoice = Files.readText("invoices/7.txt");   // {null if it does not exist|null si no existe}
byte[] image = Files.read("photos/1.jpg");

List<String> names = Files.list("invoices");         // [7.txt]
Files.delete("invoices");                            // {the folder and everything in it|la carpeta y todo lo que tiene}
```

Folders create themselves. Paths use `/` on every system and never leave the app's own folder, so you do not need any permission.

A file is replaced whole or not at all: if the phone turns off halfway, the previous one is still there. If there is no space left, `write` throws an `UncheckedIOException`.

To show a saved photo:

```java
new Image(() -> new Photo(Files.read("photos/1.jpg")), "{Product|Producto}");
```

Big files take time. Read and write them inside [`Tasks.run`](#background-work).

## Database

RoboJ uses SQLite, which is already in every phone. You write the SQL and the rows arrive as your records.

```sample
expenses
```

This screen has no list of expenses in memory. `live` is a query that repeats itself when the database changes, so after the `INSERT` the totals are already up to date.

`static final` creates the database once for the whole app. If several screens use it, put it in a class of its own, with the methods they need.

### Queries

```java
int changed = db.run("UPDATE product SET stock = stock - 1 WHERE id = ?", 7);
long id = db.insert("INSERT INTO product (name, stock) VALUES (?, ?)", "{Coffee|Café}", 12);

List<Product> cheap = db.query(Product.class, "SELECT * FROM product WHERE price < ?", 100);
Product one = db.first(Product.class, "SELECT * FROM product WHERE id = ?", id);   // {or null|o null}
int total = db.first(Integer.class, "SELECT count(*) FROM product");
```

**Always pass values with `?`**, never by joining texts. That way a name with a quote does not break the SQL, and code injection is prevented.

**A record is the result of a query, not a table.** Each component takes the column with the same name, and `unitPrice` also takes `unit_price`. That is why it works the same for a `JOIN` or a sum: write a record with what you ask for. For a single column, use its type, as with the `count(*)`.

If it is not a record, or you want to decide what goes where, pass a function that receives each row:

```java
List<Label> labels = db.query(
    row -> new Label(row.getString("name").toUpperCase(), row.getInt("price")),
    "SELECT name, price FROM product");
```

It works the same in `first` and `live`. If you repeat it, keep it in a constant of type `RowMapper<Label>`. For dates, enums and columns that can be empty there is `row.get("since", LocalDate.class)`.

The values can be text, numbers, `boolean`, `byte[]`, enums and the dates of `java.time`. If a column can be empty, use `Integer` instead of `int` in the record.

In `live`, an argument can be a signal. This list searches while you type:

```java
Signal<String> search = signal("");
Computed<List<Product>> found = db.live(Product.class,
    "SELECT * FROM product WHERE name LIKE '%' || ? || '%' ORDER BY name", search);
```

### Several changes at once

Inside a transaction, either everything is saved or nothing is. If something throws an error, the database goes back to how it was.

```java
db.transaction(() -> {
    db.run("UPDATE account SET balance = balance - ? WHERE id = ?", 50, 1);
    db.run("UPDATE account SET balance = balance + ? WHERE id = ?", 50, 2);
});
```

It is also much faster for saving many rows.

### Versions

In time you will need another column, and there will be phones with the previous tables. Each `version` says how to get there from the one before:

```java
static final Database db = Database.open("shop")
    .version(1, "CREATE TABLE product (id INTEGER PRIMARY KEY, name TEXT, stock INTEGER)")
    .version(2, "ALTER TABLE product ADD COLUMN price INTEGER NOT NULL DEFAULT 0")
    .version(3,
        "CREATE TABLE sale (id INTEGER PRIMARY KEY, product INTEGER REFERENCES product(id))",
        "CREATE INDEX sale_product ON sale(product)");
```

A new phone runs all three. One that had version 1 runs only 2 and 3. If one fails, the database stays in the previous version, with its data.

**Do not change a version that you have already published.** The phones that have it will not run it again. Add another one.

While you develop, before publishing, you can change version 1 as much as you like: delete `build/data` and start over.

To delete a table you no longer use, add a version with `DROP TABLE`. To delete a whole database:

```java
Database.delete("old-shop");
```

If it does not exist, it has no effect. You can leave that line in the app's `start()` to clean the phones that still have it.

### Good to know

- **Threads.** You can use it from any thread, and `live` always notifies the interface. A quick query can go directly in the screen. If it reads thousands of rows, use [`Tasks.run`](#background-work).
- **Relations.** `REFERENCES` is enforced: SQLite rejects a sale of a product that does not exist.
- **Errors.** They are a `DatabaseException`, with SQLite's explanation, the SQL that failed and the version of SQLite.
- **On your computer.** Java does not bring SQLite. The first time a project uses a database, the simulator downloads it (12 MB) to `~/.roboj/lib`. It does not go into your app.

### SQLite versions

Each phone uses the SQLite of its system, and an old phone does not include the most recent features. The usual ones work on all of them: `SELECT`, `JOIN`, `GROUP BY`, `WITH`, indexes, triggers and transactions. Before using something from this list, check which version the phones you support have:

| SQL | SQLite | Android | iOS |
|---|---|---|---|
| `ON CONFLICT ... DO UPDATE` | 3.24 | 11 | 12 |
| Window functions, with `OVER` | 3.25 | 11 | 13 |
| `ALTER TABLE ... RENAME COLUMN` | 3.25 | 11 | 13 |
| `RETURNING`, `ALTER TABLE ... DROP COLUMN` | 3.35 | 14 | 15 |
| `STRICT` tables | 3.37 | 14 | 15.4 |

| Android | SQLite | | iOS | SQLite |
|---|---|---|---|---|
| 8 | 3.18 | | 13 | 3.28 |
| 9, 10 | 3.22 | | 14 | 3.32 |
| 11 | 3.28 | | 15 | 3.36 |
| 12, 13 | 3.32 | | 16 | 3.39 |
| 14 | 3.39 | | 18 | 3.43 |
| 15, 16 | 3.44 | | 26 | 3.51 |
| 17 | 3.50 | | 27 | 3.54 |

They are the versions each system started with, according to [Google](https://developer.android.com/reference/android/database/sqlite/package-summary) and, as Apple does not publish them, to the lists of [GRDB](https://github.com/groue/GRDB.swift/wiki/SQLite-versions) and [YapDatabase](https://github.com/yapstudios/YapDatabase/wiki/SQLite-version-%28bundled-with-OS%29). Some Android manufacturers use a different one. To know for sure: `db.first(String.class, "SELECT sqlite_version()")`.

Your computer has a newer one, so the simulator accepts statements that an old phone rejects. If you use something from this list, try it on the oldest phone you want to support.

## Libraries

What is in the `lib/` folder is part of your app: in the simulator, in the tests and on both phones. There is nothing else to configure.

### Add one

`roboj add` downloads a library from Maven Central, where almost every Java library is. Look for its name in [central.sonatype.com](https://central.sonatype.com): it has two parts, with `:` between them. This is Gson, for JSON:

```
roboj add com.google.code.gson:gson
```

```
+ gson-2.15.0.jar                              316 KB
+ error_prone_annotations-2.50.0.jar            20 KB   needed by gson
337 KB in total
```

From then on you can write `new Gson()` in your code. If the simulator is open, it reloads by itself.

Without a version it takes the latest one that is finished. To choose another, write it at the end. You can also add several at once:

```
roboj add com.google.code.gson:gson:2.11.0 org.apache.commons:commons-csv:1.14.0
```

RoboJ asks Gradle to find them, the same one that builds your app for Android. If you had never used it, the first time it has to download it, about 130 MB.

### What a library needs

Many libraries need others to work, and those need more. `roboj add` brings them all and tells who needs each one, as with `error_prone_annotations` above.

An app has room for only one version of each library. If two of them ask for different versions of a third one, the newest stays. What a library only uses for its own tests, or marks as optional, is not downloaded.

Everything goes inside your app and adds to its size, so look at the total before you keep a library.

### Update and remove

```
roboj add com.google.code.gson:gson
roboj remove gson
```

The first line updates one that you already had to the latest version, or to the one you write. The second one takes it out, with everything that came with it, unless another library needs it. The lines that start with `+` are the files that arrived, and those with `-` the ones that left.

### What is in the folder

```
lib/
  libraries.txt                          what you asked for
  gson-2.15.0.jar                        the library
  error_prone_annotations-2.50.0.jar     what it needs
  company.jar                            one that you copied
  roboj.jar                              RoboJ, for your editor
```

- **The `.jar` files are what counts.** Building the app only looks at them, so it does not download anything.
- **`libraries.txt` is written by the commands.** It is what lets them update and remove. If you change it by hand, or a file is missing, `roboj add` with nothing else leaves the folder as the list says.
- **Keep the folder with your project**, in Git too. That way anyone can open it without internet.
- **A `.jar` that is not in Maven Central**, such as one of your company, is copied there by hand. RoboJ uses it like the others, and `roboj add` and `roboj remove` never touch it. To take it out, delete the file.

If your company has its own repository, write it in `init.gradle`, in the `.gradle` folder of your user. Gradle reads it always, and `roboj add` looks there too:

```groovy
allprojects {
    repositories {
        maven { url = uri('https://repository.example.com/maven') }
    }
}
```

### Which ones work

RoboJ converts libraries like your own code, so they can be made with a recent Java. Those that only calculate, read or write data usually work: JSON, CSV, dates, text, mathematics. These do not:

- Those for servers, for databases with JDBC, or for windows with Swing or JavaFX.
- Those made only for Android, with their own screens. `roboj add` tells you and does not add them.
- Those that create classes while they run, such as many that make copies or simulate objects for tests.

To know before you depend on one:

1. Run `roboj check`. It tells you if your app gets to a part of the library that uses something phones do not have. It is a warning and not an error, because libraries usually work without it.
2. Try it on both phones. On iPhone, only the classes that your code mentions, directly or through others, go in the app. A library that looks for classes by their name may not find them.

For the camera, the location, notifications, audio or the database you do not need a library: [RoboJ has them](#camera-and-more). Neither for [web pages](#web-pages), [the fingerprint](#fingerprint-and-face) or [the codes](#camera-and-codes).

### If it does not find it

| Message | What to do |
|---|---|
| `... is not the name of a library` | Write both parts: `com.google.code.gson:gson`, not only `gson` |
| `Maven Central does not have ...` | Look for the exact name and version in [central.sonatype.com](https://central.sonatype.com) |
| `... has no .jar that works on both phones` | It is only for Android. Look for another one |
| `Write the version of ...` | It has no finished version yet. If you want it anyway, write which one |
| `Could not reach Maven Central` | Check the connection. In a company, also the proxy that Gradle uses |
| `Careful: ... was copied by hand` | The same library is twice in `lib/`. Delete the file it says |

When something fails, `lib/` stays as it was.

## Plugins

A plugin is a library that also has code for Android and for iPhone. With one, an app can use something of the phone that RoboJ does not have, such as a card reader. Other people make them, and [you can too](#write-a-plugin).

They are added like any other [library](#libraries): from Maven Central, or from a `.jar` or a folder that you have.

```
roboj add com.example:battery
roboj add battery.jar
roboj add ../battery
```

There is nothing to configure in Android Studio or in Xcode. RoboJ connects the code of each phone, with its permissions and what it needs, and only if your app uses the plugin. `roboj remove battery` takes it out.

Add only the ones you trust: their code runs with the permissions of your app.

### Replace a part of RoboJ

A plugin can also bring another version of something that RoboJ already does, such as a different browser for [`WebView`](#web-pages). When you add it, it takes the place of the one of RoboJ, and your code does not change.

If you have two for the same, RoboJ asks you to choose by name in `roboj.properties`:

```properties
plugin.roboj.web.Web=other-browser
```

## Write a plugin

If you need something of the phone that nobody has done, you can write it, for your app or for everybody. You need to know how it is done in Android or in iOS, but it is all Java:

```
roboj create plugin card-reader
cd card-reader
roboj dev
```

This creates a plugin that already works, and an app to try it. Inside its folder, `roboj dev`, `roboj test`, `roboj run android` and `roboj run iphone` use that app, and the simulator reloads when you save.

```
card-reader/
  roboj-plugin.properties   its name, who implements it and what it needs
  src/                      the interface that the app uses, and the simulator
  android/                  the code for Android
  ios/                      the code for iPhone
  example/                  the app to try it
```

### The interface

It is what the app sees, so it does not mention any phone. A plugin that tells how much battery is left:

```java
public interface Battery {
    int percent();

    static Battery now() {
        return Plugins.get(Battery.class);
    }
}
```

`Plugins.get` gives the implementation of the place where the app is running, always the same object. If yours works on only one of the phones, the app asks first with `Plugins.has(Battery.class)`.

An answer that takes time goes in a `Consumer`, as in the [rest of RoboJ](#camera-and-more). The phone can call it from another thread: `Services.onUi(...)` goes back to the one of the screen.

### The code of each phone

Each class has a constructor with the `host`, which is what RoboJ gives it. On Android:

```java=android
package battery;

import android.content.Context;
import android.os.BatteryManager;
import roboj.android.AndroidHost;

public final class AndroidBattery implements Battery {
    private final BatteryManager manager;

    public AndroidBattery(AndroidHost host) {
        manager = (BatteryManager) host.activity().getSystemService(Context.BATTERY_SERVICE);
    }

    @Override
    public int percent() {
        return manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
    }
}
```

On iPhone, the classes of Apple are in `org.robovm.apple`, with their own names. That folder is compiled as Java 8, so it has lambdas but not `var` or records:

```java=ios
package battery;

import org.robovm.apple.uikit.UIDevice;
import roboj.ios.IosHost;

public final class IosBattery implements Battery {
    public IosBattery(IosHost host) {
        UIDevice.getCurrentDevice().setBatteryMonitoringEnabled(true);
    }

    @Override
    public int percent() {
        return Math.round(UIDevice.getCurrentDevice().getBatteryLevel() * 100);
    }
}
```

| `AndroidHost` | |
|---|---|
| `activity()` | The `Activity` of the app |
| `permission(name, yes -> ...)` | Asks for a permission, if the app does not have it yet |
| `start(intent, (ok, data) -> ...)` | Opens another app or screen, and waits for its answer |
| `embed(view)` | Puts a view inside the app |

| `IosHost` | |
|---|---|
| `controller()` | The `UIViewController` of the app, to present another one over it |
| `embed(view)` | Puts a `UIView` or a `UIViewController` inside the app |

### A view of the phone

To show something that the phone draws, such as a signature pad, make a component with `NativeView`. It has its place, its size and its styles like any other, and moves with the lists:

```java
public interface Pad {
    NativeBox open();
}

public final class SignaturePad extends NativeView<SignaturePad> {
    @Override
    protected NativeBox open() {
        return Plugins.get(Pad.class).open();
    }
}
```

On each phone, `open()` returns `host.embed(view)`. RoboJ calls it when the component appears, and `closed()` when it is gone. In the simulator, return a `DrawnBox`, with an icon and a text, or draw your own in its `paint`.

### roboj-plugin.properties

```properties
name=battery
contract=battery.Battery
android=battery.AndroidBattery
ios=battery.IosBattery
simulator=battery.SimulatedBattery
```

| | |
|---|---|
| `test` | Another class for `roboj test`. Without it, tests use the one of the simulator |
| `dependencies` | Libraries that `src/` needs, separated by commas. They go in the app, like any other |
| `android.dependencies`, `ios.dependencies` | Libraries only for that phone |
| `permission.camera.android` | A permission of Android, or several. Without dots, it is one of `android.permission`. `BLUETOOTH until 30` is only for the old versions, and `BLUETOOTH_SCAN neverForLocation` says that it is not to know where the person is |
| `permission.camera.ios` | The key of `Info.plist` with the reason |
| `permission.camera.purpose` | The end of "My app needs it to ...", if the app does not write its own reason |
| `ios.plist.Key` | Another line of `Info.plist`: a text, `true` or `false` |

`camera` is the name that the app uses in its `roboj.properties` to write the reason. Permissions and libraries only go in the apps that use the plugin.

A plugin can also implement an interface that is not its own, to bring a different version. It puts that one in `contract`. In RoboJ, they are `roboj.web.Web` for [`WebView`](#web-pages), `roboj.camera.Lens` for [`CameraView`](#camera-and-codes), `roboj.biometrics.Biometrics` and `roboj.platform.Videos`, which is the player of [`Video`](#video).

### Share it

`roboj pack` makes `build/battery.jar`, with the code of both phones. Give that file to whoever you want, attach it to a release on GitHub or publish it in Maven Central like any library:

```
roboj add battery.jar
roboj add ../battery
roboj add com.example:battery
```

The second one uses the folder directly, and the app has your changes each time it is compiled.

What it cannot bring yet: Kotlin or Swift code, frameworks that Apple does not include, and `services` or `activities` for the `AndroidManifest.xml`. Those go in the `android/` or `ios/` folder of the app.

## Network

`Http` makes the request in the background, so the screen does not freeze. It gives you the answer where you can already change signals.

```java
Http.get("https://api.example.com/products",
    body -> products.set(parse(body)),
    error -> toast("{No connection|Sin conexión}"));

Http.post("https://api.example.com/orders", "{\"product\": 7}",
    body -> toast("{Sent|Enviado}"),
    error -> toast("{Could not send it|No se pudo enviar}"));
```

An answer from the server of 400 or more also counts as an error.

If you need other methods or headers, use Java's `HttpURLConnection` inside `Tasks.run`. The newer `HttpClient` does not exist on phones.

Use `https`. Both systems block `http` addresses unless you configure an exception.

### Answers without a server

To program before the server exists, or to try what happens when it fails, write what it would answer in `responses.http`, beside `roboj.properties`:

```
GET https://api.example.com/products

[{"name": "Coffee", "price": 250}]

###
POST https://api.example.com/orders
status: 500
delay: 2000

###
GET https://api.example.com/users/*
file: samples/user.json
```

`###` separates them, and what the server answers goes after an empty line. `status` and `delay`, in milliseconds, are only needed if they are not the usual ones. `file` takes the answer from another file. An asterisk is any text, and what is not in the file goes to the internet.

The simulator reads it again each time you save it, and `roboj test` uses it too. *Edit them*, in the [settings of the simulator](#the-simulator-phone-settings), creates it with an example. It does not go in the app, and you can delete it at any time: then everything goes to the internet. It answers what goes through `Http`, which includes the images, and not the sockets.

### JSON

RoboJ does not bring a JSON reader. [Add](#libraries) the one you like, such as Gson:

```
roboj add com.google.code.gson:gson
```

A record with the same names as the JSON is enough:

```java
class CatalogScreen extends Screen {
    record Offer(int id, String name, double price) {}

    private static final Gson GSON = new Gson();
    private final ListSignal<Offer> offers = listSignal();

    CatalogScreen() {
        title("{Offers|Ofertas}");
        add(new ListView<>(offers, Offer::id, o -> new Text(o.name())).grow());
        Http.get("https://api.example.com/offers",
            body -> offers.set(List.of(GSON.fromJson(body, Offer[].class))),
            error -> toast("{No connection|Sin conexión}"));
    }

    void send(Offer offer) {
        Http.post("https://api.example.com/offers", GSON.toJson(offer), body -> toast("{Sent|Enviado}"), error -> toast(error.getMessage()));
    }
}
```

The names have to be the same, but not their order: each phone writes them in its own.

What the JSON does not have is left as `null`, or as `0`. On phones Gson fills the record without going through its constructor, so any validation there does not run. Dates travel as text: keep them as `String` and read them with `LocalDate.parse`.

## Background work

The interface runs on one thread. If you do something slow there, such as reading a big file, the app freezes until it finishes. `Tasks.run` takes it to another thread and brings back the result:

```java
Tasks.run(
    () -> summarize(bigFile),              // {on another thread|en otro hilo}
    summary -> result.set(summary),        // {back on the UI thread|de vuelta en el hilo de la interfaz}
    error -> toast(error.getMessage()));
```

It has four threads for the whole app, so it is for work that ends. For something that keeps waiting, such as a connection, create your own `Thread` and use `Tasks.ui` to update the screen:

```java
Tasks.ui(() -> messages.add(text));
```

Never change a signal or a component directly from another thread.

## Sockets

Java already has them, and they work in RoboJ: `Socket` to connect and `ServerSocket` to receive connections. This screen listens on port 5055 and shows each line that arrives, for example from the waiters' phones on the same Wi-Fi:

```java
public class Kitchen extends Screen {
    record Order(long id, String text) {}

    private final ListSignal<Order> orders = listSignal();
    private volatile ServerSocket server;

    public Kitchen() {
        title("{Kitchen|Cocina}");
        add(new ListView<>(orders, Order::id, order -> new Text(order.text())));
    }

    @Override
    protected void onMount() {
        start(this::listen);
    }

    @Override
    protected void onUnmount() {
        try {
            if (server != null) server.close();
        } catch (IOException e) {
            // {It was already closed.|Ya estaba cerrado.}
        }
    }

    private void listen() {
        try (ServerSocket s = new ServerSocket(5055)) {
            server = s;
            while (true) {
                Socket client = s.accept();
                start(() -> read(client));
            }
        } catch (IOException e) {
            // {close() ends the wait: the screen was left.|close() termina la espera: se salió de la pantalla.}
        }
    }

    private void read(Socket client) {
        try (var in = new BufferedReader(new InputStreamReader(client.getInputStream(), StandardCharsets.UTF_8))) {
            for (String line; (line = in.readLine()) != null; ) {
                String text = line;
                Tasks.ui(() -> orders.add(new Order(System.nanoTime(), text)));
            }
        } catch (IOException e) {
            // {The other phone disconnected.|El otro teléfono se desconectó.}
        }
    }

    private static void start(Runnable work) {
        Thread thread = new Thread(work);
        thread.setDaemon(true);
        thread.start();
    }
}
```

`accept()` and `readLine()` wait without a time limit, which is why each one has its own thread. The only thing that belongs to RoboJ is `Tasks.ui`, which returns to the thread that can change the list.

The other phone sends like this:

```java
Tasks.run(() -> {
    try (Socket socket = new Socket(address, 5055)) {
        socket.getOutputStream().write((text + "\n").getBytes(StandardCharsets.UTF_8));
    }
    return true;
}, sent -> toast("{Sent|Enviado}"), error -> toast("{The kitchen does not answer|La cocina no responde}"));
```

Phones have three limits, with any framework:

- When the app goes to the background, the system soon stops it. A phone works as a server while its app is open, not as a permanent one.
- Over mobile data, other phones cannot reach it. It has to be the same Wi-Fi, or a server on the internet that both connect to.
- iOS asks permission to connect to devices on the local network. Explain why in `ios/Info.plist.xml`, with the key `NSLocalNetworkUsageDescription`.

WebSocket is not in Java's phone libraries, and RoboJ does not have it yet.

# Finish the app

## Testing

`roboj test` runs your app on a phone in memory, without a window. Every method of a class in `test/` whose name ends in `Test` is a test, and `assert` checks the results.

```java
class ProductsTest {
    private final AppTester app = new AppTester(new Shop());

    void createsAProduct() {
        app.tap("{Add product|Agregar producto}");
        app.tap("{Name|Nombre}");
        app.type("{Rice|Arroz}");
        app.tap("{Save|Guardar}");
        assert app.shows("{Rice|Arroz}");
    }

    void survivesWithoutCamera() {
        app.phone.denied.add("camera");
        app.tap("{Add product|Agregar producto}");
        app.tap("{Take photo|Tomar foto}");
        assert app.shows("{Save|Guardar}");
    }
}
```

`tap` finds components by their text, as a user would. If it cannot, the error lists what is on screen.

| | |
|---|---|
| `tap(text)` `type(text)` `back()` | The actions of the user |
| `shows(text)` `texts()` | What is visible |
| `open(link)` | Taps a [link to your app](#links-to-your-app) |
| `hide()` `show()` | Leaves the app and comes back. `cover()` puts something over it |
| `settle(millis)` | Lets time pass |
| `swipeLeft(text)`, `swipeRight(text)` | Swipes the row that has that text |
| `refresh()` | Pulls the list down to load it again |
| `phone.nextPhoto`, `phone.position` | What the camera and the location will answer |
| `phone.moveTo(latitude, longitude)` | Moves the phone, for `Location.watch` |
| `phone.players`, `phone.sounds` | What it played, to move it with `at(seconds)` and `end()` |
| `phone.denied` | Permissions to refuse: `"camera"`, `"location"`, `"notifications"` |
| `phone.responses.on("GET", url, body)` | What a server answers, before what [`responses.http`](#network-answers-without-a-server) says. `asked` is what the app asked for |
| `phone.charge(percent, charging)` | Changes the battery |
| `phone.notifications`, `phone.shared`, `phone.opened`, `phone.stored` | What the app did |

Each `AppTester` is a new phone: it has no files, and its databases are in memory, with a real SQLite.

### Web pages, camera, fingerprint and Bluetooth

In the tests there is no browser, camera, fingerprint or Bluetooth. The test does their part:

```java
void opensWithTheFace() {
    AppTester app = new AppTester(new Shop());
    roboj.biometrics.FakeBiometrics.now().answer = true;
    app.tap("Enter with fingerprint or face");
    assert app.shows("Groceries");
}
```

`FakeWeb.now()` is the page that is open: `showing()` says which one it is, and `says("saved")` does what its `roboj.send` would do. `FakeLens.now().sees("7501031311309")` puts a code in front of the camera. `FakeRadio.now().add(...)` brings a device near the phone:

```java
void countsTheBeats() {
    AppTester app = new AppTester(new Shop());
    var band = new roboj.bluetooth.FakeDevice("Band").with("180d", "2a37", (byte) 0, (byte) 72);
    roboj.bluetooth.FakeRadio.now().add(band);
    app.tap("Band");
    band.says("180d", "2a37", (byte) 0, (byte) 90);
    assert app.shows("90");
    band.leave();
}
```

## On a phone

First check that your code only uses what phones have:

```bash
roboj check
```

There are three commands to see the app outside the RoboJ simulator:

| | Where it opens | What it needs |
|---|---|---|
| `roboj run android` | Your Android phone, or an emulator | Windows, macOS or Linux |
| `roboj run iphone` | Your iPhone or iPad | A Mac with Xcode |
| `roboj run ios` | Apple's iPhone simulator | A Mac with Xcode |

They install the app as it is now. When you change the code, run the command again: reloading on save is only for `roboj dev`.

### Android

Install [Android Studio](https://developer.android.com/studio). You do not have to open it: RoboJ only uses its tools. Then, in the phone, only once:

1. In *Settings > About phone*, tap *Build number* 7 times. That shows the developer options.
2. In *Settings > System > Developer options*, turn on *USB debugging*. In some brands these menus have other names.
3. Connect the phone with a cable and accept the authorization that it shows.

```bash
roboj run android
```

It needs Android 8 or later. With a phone and an emulator at the same time, the app goes to the phone.

**Without the cable**, from Android 11 and on the same Wi-Fi: in the developer options, turn on *Wireless debugging* and tap *Pair device with pairing code*. Then write what the phone shows, with the `adb` that is in the `platform-tools` folder of the Android SDK:

```bash
adb pair 192.168.1.20:37123
adb connect 192.168.1.20:41555
```

The two numbers after the `:` are different: the second one is in the main screen of that option.

### iPhone

You need a Mac with Xcode, and an Apple account. A free one is enough to try your apps. Only once:

1. Open Xcode, and in *Settings > Accounts* press *+* and sign in.
2. Connect the iPhone with the cable, unlock it and tap *Trust*.
3. In the iPhone, turn on *Settings > Privacy & Security > Developer Mode*. It restarts.

```bash
roboj run iphone
```

Before building, RoboJ looks at the phone and asks Apple for the signature, without opening Xcode. If something is missing, it says what and how to fix it. The first time it builds for several minutes, because all the Java code is compiled for the iPhone's processor. The next ones are much faster.

While the app is open, what it writes with `System.out.println` appears in the terminal. `Ctrl + C` leaves it.

- **The first time with a free account**, the iPhone asks you to authorize your developer account: *Settings > General > VPN & Device Management*, your account, *Trust*.
- **If the Mac asks for its password** to use a key called *Apple Development*, write it and choose *Always Allow*. It is `codesign`, the program of Apple that signs.
- **If you are in more than one team**, RoboJ shows them and you write which one signs, in `roboj.properties`: `apple.team=ABCDE12345`.
- **The `id` of the app must be unique.** If it is already registered, choose another one, with your name or your domain.

| | Free account | Apple Developer Program |
|---|---|---|
| Try the app in your iPhone | Yes, for 7 days. Then run the command again | Yes, for a year |
| New apps | 10 each week | No limit |
| Publish in the App Store | No | Yes |

### iPhone simulator

```bash
roboj run ios
```

It opens the app in the simulator of Xcode, without an account or a signature: in the iPhone that is already open or, if there is none, in one with the newest iOS. It has no real camera, it does not vibrate, and it does not show how fast the app is in an iPhone.

If you do not have a Mac, GitHub can build it for you. RoboJ's own [workflow](https://github.com/zerh/roboj/blob/main/.github/workflows/roboj.yml) builds both apps and opens them in simulators, and you can start from it.

## Publish

On both stores, the version users see and an internal number must go up with each release. The `version` in `roboj.properties` is only used the first time the phone projects are created. After that, change it here:

| | |
|---|---|
| Android | `versionName` and `versionCode`, in `android/app/build.gradle` |
| iOS | `app.version` and `app.build`, in `ios/robovm.properties` |

**Android.** Open the `android/` folder in Android Studio and choose *Build > Generate Signed App Bundle*. Keep the key it creates in a safe place, because every update needs it.

**iOS.** You need an account in the Apple Developer Program. With your certificate installed on the Mac, run `./gradlew createIPA` in the `ios/` folder and upload the result with Apple's Transporter app.

## Java on phones

You write modern Java, up to version 25. Phones do not run it, so RoboJ converts the compiled code before the tools of each system see it: D8 on Android and [MobiVM](https://mobivm.github.io) on iOS.

- Records, sealed types, pattern matching, text blocks and `var` work.
- Recent methods such as `isBlank`, `toList`, `getFirst` or `Math.clamp` are replaced with equivalents.
- What cannot be converted, such as virtual threads or `HttpClient`, is an error with its line and, when there is one, an alternative:

```
HomeScreen.java:18  Thread.ofVirtual is not available on phones. Use Tasks.run(...).
```

The simulator shows the same warnings while you work, so problems are found from the beginning.

## VS Code

Open the project folder and accept the recommended Java extensions. Press F5 to open the simulator with breakpoints. In *Terminal > Run Task* you will find *RoboJ: Android*, *RoboJ: iPhone*, *RoboJ: iPhone simulator* and *RoboJ: check for phones*.

Any other Java editor works too. Add `lib/roboj.jar` to the project and leave `roboj dev` running in a terminal.

# Help

## Common problems

**A text does not change when I change the signal.** It is probably missing the lambda: `new Text(() -> "" + count.get())`. See [State](#state).

**I changed an object and the screen did not update.** The signal still holds the same object. Give it a new one with `set`, or `replace` in a list.

**"ListView: the key ... is repeated".** Two items gave the same key. Use an id instead of the name.

**Part of the screen is cut off.** Put the content in a `ScrollView`.

**A component does not fill the width.** Inside a `Row`, use `grow()`. Inside a `Column`, check that no one set `align-items` to something other than `stretch`.

**"... is not on screen yet".** You called `navigate`, `back` or `toast` from the constructor. Do it in `onMount()`, or in answer to a tap.

**"Signal cycle".** A `bind` changes a signal that it also reads, so it never ends. Read it with `peek()`, or use a `computed`.

**The simulator kept old data.** Press `Ctrl/Cmd + R`, or delete `build/data` for what was saved.

**It works in the simulator and not on the phone.** Run `roboj check`. If it says all is good, [open an issue](https://github.com/zerh/roboj/issues) with your phone's model. Those reports help to improve the project.

## Commands

| | |
|---|---|
| `roboj create my-app` | Creates a project |
| `roboj dev` | Opens the simulator |
| `roboj check` | Looks for errors, also in the styles and in the drawings, and for code that phones do not support |
| `roboj test` | Runs the tests |
| `roboj add group:name[:version]` | Adds or updates [a library](#libraries), with what it needs |
| `roboj add folder` | The same with [a plugin](#plugins) that you have, or its `.jar` |
| `roboj remove name` | Takes it out, with what came with it |
| `roboj create plugin name` | Creates [a plugin](#write-a-plugin), with an app to try it |
| `roboj pack` | Makes the `.jar` of a plugin, to share it |
| `roboj run android` | Installs the app on a phone or emulator |
| `roboj run iphone` | Installs it on [your iPhone](#on-a-phone) |
| `roboj run ios` | Opens it in the iPhone simulator |
| `roboj prepare android` | Only generates the project, without building. Also `ios` |
| `roboj update` | Gets the latest version of RoboJ |
| `roboj version` | Shows which one you have |

All of them work on the current folder, or on the one you write at the end.

Your projects are built with the RoboJ you installed, so `roboj update` updates them all. The copy in `lib/roboj.jar` is for your editor, and for those who open the project without installing anything: after updating, the first command that you run in the project brings it up to date too. The [changelog](https://github.com/zerh/roboj/blob/main/CHANGELOG.md) says what changed. Until 1.0, a new minor version such as 0.5 can break existing code, and a patch such as 0.5.1 cannot.

## Inside RoboJ

This section describes the architecture, for those who want to contribute.

The core has the components, the state, the layout, the CSS and the gestures, and it only knows interfaces. Each platform implements them. The rest of RoboJ does not depend on any of them.

| Interface | What it does |
|---|---|
| `Platform` | Gathers all the others |
| `Canvas` | Draws shapes, text and images |
| `Layer` | Keeps on the GPU what is already drawn, on the systems that need it |
| `Window`, `Texts`, `Images`, `Resources` | Surface, text measuring, pictures, files |
| `TextInput` | Native text editing |
| `Camera`, `Gallery`, `Notifications`, `Location`, `Share`, `Links`, `Clipboard`, `Vibration`, `Media`, `Background` | Phone services |
| `Disk`, `SqlEngine` | The app's folder and its SQLite, under `Storage`, `Files` and `Database` |

| Implementation | Where |
|---|---|
| Android | `phones/android`, on the system Canvas, which is Skia |
| iOS | `phones/ios`, on Core Graphics and Core Animation through MobiVM |
| Desktop | `desktop/`, on Java2D |
| Tests | `core/src/roboj/testing`, in memory |

In each frame, RoboJ reads the touches, updates what changed, calculates the layout if needed, and draws. When nothing moves, it draws nothing.

What moves does not need to be drawn again either. Android already draws with the GPU. On iOS, RoboJ separates each frame into layers: the rows of a list, a screen that slides in, a dialog, or whatever has a `transform`. Core Graphics draws each one once, and the GPU moves it. To know what changed, RoboJ compares what each layer draws with the previous frame, so it needs no configuration.

## Project status

RoboJ is experimental. Every change is built for both platforms, opened in an Android emulator and an iPhone simulator, and captured in the [screenshots branch](https://github.com/zerh/roboj/tree/screenshots). It still needs testing on many real phones, and the camera, location, notifications and sockets especially.

Not there yet: WebSocket, tasks that repeat in the background, push notifications from a server, in-app purchases, rich text, and your own gestures with more than one finger.
