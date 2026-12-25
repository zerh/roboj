## Text | `Text(text)` | Shows text of one or several lines

```piece_text
add(
    new Text("{Fresh coffee|Café fresco}").addClass("title"),
    new Text("{Roasted this week in small batches, and delivered to your door.|Tostado esta semana en lotes pequeños y entregado en tu puerta.}"),
    new Text("{A long description that only takes one line of the screen|Una descripción larga que solo ocupa una línea de la pantalla}").maxLines(1)
);
```

```css
.title { font-size: 24; font-weight: 700; }
```

If the text can change, write it as a lambda: `new Text(() -> "Total: " + total.get())`.

| | |
|---|---|
| `maxLines(2)` | Cuts with an ellipsis after that many lines |
| `font-size` `font-weight` `line-height` | Size, thickness and space between lines |
| `text-align` `text-decoration` | Alignment, underline and line-through |

## Button | `Button(text, action)` | Runs an action when it is tapped

```piece_button
Signal<Integer> cups = signal(2);
add(
    new Text(() -> cups.get() + " {cups|tazas}"),
    new Button(Icon.PLUS, "{Add one|Agregar una}", () -> cups.update(n -> n + 1)),
    new Button("{Start over|Empezar de nuevo}", () -> cups.set(0)).addClass("secondary")
);
```

It accepts a text, an icon with text, or only an icon. With only an icon, describe it with `label(...)` for screen readers.

| | |
|---|---|
| `addClass("secondary")` | Without a background, for the less important action |
| `addClass("danger")` | Red, for deleting |
| `enabled(() -> ...)` | Can only be tapped while the condition is true |

<!-- page -->

### Icon, text or both

```piece_button_icons
add(new Row(
    new Button("{Save|Guardar}", () -> toast("{Saved|Guardado}")),
    new Button(Icon.SHARE, "{Share|Compartir}", () -> toast("{Shared|Compartido}")).addClass("secondary"),
    new Button(Icon.TRASH, () -> toast("{Deleted|Borrado}")).addClass("danger", "square").label("{Delete|Borrar}")
));
```

```css
.square { width: 44; padding: 0; }
```

The space at the sides is made for a text. For a square button, set the `width` and remove the `padding`, as in this example. Do not make a button smaller than 44 points: it is hard to tap.

### Width

In a `Column`, a button takes the whole width. To take only what it needs, use `align-self`. In a `Row` it is the opposite: it takes what it needs, and `grow()` makes it share the free space.

```piece_button_width
add(
    new Button("{Pay|Pagar}", () -> {}),
    new Button("{See the details|Ver el detalle}", () -> {}).addClass("secondary").style("align-self: flex-start"),
    new Row(
        new Button("{Cancel|Cancelar}", () -> {}).addClass("secondary").grow(),
        new Button("{Accept|Aceptar}", () -> {}).grow()
    )
);
```

The text of a button takes a single line, so keep it short. One or two words with a verb are usually enough.

### While something is being sent

An action that takes time can be tapped twice. Keep a signal that says whether it is in progress, and use it for the text and to disable the button:

```piece_button_busy
Signal<Boolean> sending = signal(false);
add(new Button(() -> sending.get() ? "{Sending...|Enviando...}" : "{Send order|Enviar pedido}", () -> {
    sending.set(true);
    Http.get("https://api.example.com/order",
        answer -> { sending.set(false); toast("{Order sent|Pedido enviado}"); },
        error -> { sending.set(false); toast("{No connection|Sin conexión}"); });
}).enabled(() -> !sending.get()));
```

Set it back to `false` after an error too. Otherwise, the user cannot try again.

### Your own look

Written with its name, `Button` changes all the buttons of the app. A class changes only the ones that have it.

```piece_button_look
add(
    new Button("{Buy now|Comprar ahora}", () -> {}).addClass("round"),
    new Button(Icon.HEART, "{Add to favorites|Agregar a favoritos}", () -> {}).addClass("soft")
);
```

```css
.round { border-radius: 22; background: #18273a; color: white; }
.round:active { transform: scale(0.95); }
.soft { background: #ffe4ea; color: #be123c; }
```

`:active` is the button while it is pressed, and `:disabled` when it cannot be tapped. The icon takes the `color` of the text and grows with `font-size`.

### When to use something else

- To turn something on or off, a [`Switch`](@checkbox-and-switch).
- To choose one of several options, a [`Select`](@select).
- To tap a whole card, `onTap(...)` on the `Row` or `Column`.

## IconView | `IconView(Icon.HEART)` | One of the icons that RoboJ includes

```piece_icon
add(new Row(
    new IconView(Icon.HOME),
    new IconView(Icon.HEART).style("color: #e02424"),
    new IconView(Icon.CAMERA).style("width: 40; height: 40; color: var(--primary)")
));
```

`color` changes its color, and `width` and `height` its size. Your editor shows all of them when you type `Icon.`. They come from [Lucide](https://lucide.dev).

## Row and Column | `Row(...)`, `Column(...)` | Place their contents side by side, or stacked

```piece_boxes
add(new Row(
    new IconView(Icon.TRUCK),
    new Column(
        new Text("{Order 1042|Pedido 1042}").style("font-weight: 600"),
        new Text("{Arrives today|Llega hoy}")
    ).grow(),
    new Text("$24")
).addClass("order"));
```

```css
.order  { background: var(--surface); padding: 14; gap: 12; border-radius: 12; }
Column  { gap: 2; }
```

`grow()` gives the free space to the middle one, and that sends the price to the edge. The rest is in [Layout](#layout).

| | |
|---|---|
| `gap` `padding` | Space between the contents, and around them |
| `align-items` `justify-content` | How they are aligned across, and distributed along |
| `flex-wrap: wrap` | In a `Row`, continues on another line when they do not fit |

## Stack | `Stack(base)` | Places components over another one

```piece_stack
add(new Stack(new IconView(Icon.CART).addClass("cart"))
    .over(new Text("3").addClass("count"), Place.TOP_RIGHT)
    .style("align-self: flex-start"));
```

```css
.cart  { width: 40; height: 40; margin: 6 10 0 0; }
.count { background: var(--danger); color: white; font-size: 12; font-weight: 700; padding: 1 7; border-radius: 10; }
```

The first component decides the size, and `Place` says where each of the others goes: a corner, a side, `CENTER`, or `FILL` to cover everything. For a complete example, see the [floating button](/examples/#floating).

## ScrollView | `ScrollView(...)` | Scrolls when the content does not fit

```java
add(new ScrollView(
    new Text("{Terms|Condiciones}").style("font-weight: 700"),
    new Text(text)
).style("padding: 16; gap: 12"));
```

It takes the free space of the screen, and it keeps the field that is being typed in above the keyboard. It creates everything it contains, so for many similar elements use a [`ListView`](@listview). It also accepts [`onRefresh`](@listview#pull-to-refresh).

## ScrollRow | `ScrollRow(...)` | Scrolls to the sides

```piece_scrollrow
add(new ScrollRow(
    new Text("{Coffee|Café}").addClass("tag"), new Text("{Bakery|Panadería}").addClass("tag"),
    new Text("{Fruit|Frutas}").addClass("tag"), new Text("{Drinks|Bebidas}").addClass("tag"),
    new Text("{Cleaning|Limpieza}").addClass("tag")
));
```

```css
.tag { background: var(--surface); border: 1px solid var(--border); padding: 8 16; border-radius: 20; }
```

With `snap()` it always stops at the beginning of one, as in a photo gallery. A `width` of 80% leaves part of the next one in sight, which shows that there is more content.

If the contents come from a signal, give it a lambda that returns the list of components. It can go inside a `ScrollView`: RoboJ detects the direction of the gesture.

## Divider | `Divider()` | A line that separates

```piece_divider
add(
    new Text("Subtotal: $20"),
    new Divider(),
    new Text("Total: $24").style("font-weight: 700")
);
```

`background` changes its color, and `height` its thickness.

## ListView | `ListView(items, key, row)` | A long list that only creates what is visible

```piece_list
record Product(int id, String name, int stock) {}
ListSignal<Product> products = listSignal(
    new Product(1, "{Rice|Arroz}", 12), new Product(2, "{Coffee|Café}", 5), new Product(3, "{Soap|Jabón}", 0));

add(new ListView<>(products, Product::id, p -> new Row(
    new Text(p.name()).grow(),
    new Text("" + p.stock())
).addClass("card")));
```

```css
.card    { background: var(--surface); padding: 14; border-radius: 12; }
ListView { gap: 8; }
```

It takes the data, the key of each element, and how to draw a row. [Lists](#lists) explains each one.

| | |
|---|---|
| `onSwipeLeft(...)` `onSwipeRight(...)` | Actions when a row is swiped |
| `onRefresh(...)` | Pull down to refresh |
| `scrollTo(index)` | Scrolls to an element |

<!-- page -->

### Search and sort

Do not change the original list. Show a `computed` that calculates what is seen, and the list animates the difference:

```piece_list_search
record Product(int id, String name) {}
ListSignal<Product> products = listSignal(
    new Product(1, "{Rice|Arroz}"), new Product(2, "{Coffee|Café}"), new Product(3, "{Soap|Jabón}"), new Product(4, "{Sugar|Azúcar}"));
Signal<String> search = signal("");
Computed<List<Product>> found = computed(() -> products.stream()
    .filter(p -> p.name().toLowerCase().contains(search.get().toLowerCase()))
    .sorted(Comparator.comparing(Product::name))
    .toList());

add(
    new TextField("{Search|Buscar}").bind(search),
    new Text("{Nothing matches|No hay resultados}").visible(() -> found.get().isEmpty()),
    new ListView<>(found, Product::id, p -> new Text(p.name()).addClass("card"))
);
```

```css
.card    { background: var(--surface); padding: 14; border-radius: 12; }
ListView { gap: 8; }
```

### When a row is drawn again

A row is created again only when its element changes, that is, when `equals` says that it is another one. With records this works without additional code: `products.replace(p, new Product(...))` updates that row and no other.

If something in the row depends on another signal, such as the one that is chosen, write it as a lambda:

```piece_list_chosen
ListSignal<String> sizes = listSignal("{Small|Pequeño}", "{Medium|Mediano}", "{Large|Grande}");
Signal<String> chosen = signal("{Medium|Mediano}");

add(new ListView<>(sizes, s -> s, s -> new Row(
    new Text(s).grow(),
    new IconView(Icon.CHECK).visible(() -> s.equals(chosen.get()))
).addClass("card").addClass("chosen", () -> s.equals(chosen.get())).onTap(() -> chosen.set(s))));
```

```css
.card    { background: var(--surface); padding: 14; border-radius: 12; border: 2px solid transparent; min-height: 56; }
.chosen  { border-color: var(--primary); }
ListView { gap: 8; }
```

### With section titles

A list can have rows of different kinds. Describe them with a `sealed` type, and draw each one with a `switch`:

```java
sealed interface Line {}
record Title(String text) implements Line {}
record Contact(int id, String name) implements Line {}

class Contacts extends Screen {
    Contacts(ListSignal<Line> lines) {
        title("{Contacts|Contactos}");
        add(new ListView<>(lines, line -> line, this::draw));
    }

    private Component draw(Line line) {
        return switch (line) {
            case Title(var text) -> new Text(text).addClass("section");
            case Contact(var id, var name) -> new Text(name).addClass("card");
        };
    }
}
```

Here the key is the element itself, because a record with the same data is equal to another one. It works as long as there are no two identical.

### Swipe a row

A row can run an action when it is swiped to each side. It takes the same as a button: an icon, a text, and what to do with that element.

```piece_list_swipe
ListSignal<String> messages = listSignal("{Your order is ready|Tu pedido está listo}", "{New prices|Precios nuevos}", "{Welcome|Te damos la bienvenida}");

add(new ListView<>(messages, m -> m, m -> new Text(m).addClass("card"))
    .onSwipeLeft(Icon.TRASH, "{Delete|Borrar}", m -> {
        int at = messages.get().indexOf(m);
        messages.remove(m);
        toast("{Deleted|Borrado}", "{Undo|Deshacer}", () -> messages.add(at, m));
    })
    .onSwipeRight(Icon.CHECK, "{Done|Listo}", m -> messages.remove(m)));
```

```css
.card    { background: var(--surface); padding: 14; border-radius: 12; }
.swipe   { border-radius: 12; }
ListView { gap: 8; }
```

Past the middle, or with a quick movement, the row leaves and your action runs. If the action takes the element out of the list, the rest close the gap. If not, the row comes back to its place.

It is easy to swipe by accident, so when deleting, offer to undo it. Also provide another way to do the same, such as a button in the detail screen, because not all users discover the gesture. For screen readers it is also an action with its name.

The colors are `.swipe-left` and `.swipe-right` in `styles.css`. To show something else under the row, give it a component of your own instead of the icon and the text. It has the size of the row, and it does not respond to taps:

```java
new ListView<>(products, Product::id, p -> new Text(p.name()).addClass("card"))
    .onSwipeRight(p -> new Text("{Add|Agregar} " + p.name()).addClass("add"), p -> cart.add(p.name()));
```

### Pull to refresh

```java
new ListView<>(products, Product::id, p -> new Text(p.name()))
    .onRefresh(done -> Http.get("https://api.example.com/products",
        body -> { products.set(parse(body)); done.run(); },
        error -> { toast("{No connection|Sin conexión}"); done.run(); }));
```

Pulling down from the top runs your lambda, and the circle turns until you run `done`. Run it after an error too. If it is not called, the circle stops by itself after 30 seconds and a notice appears in the console. It also works in a `ScrollView`, and in tests it is `app.refresh()`.

### Go to an element

Keep the list in a variable to call `scrollTo` with the position:

```java
ListView<String> chat = new ListView<>(messages, m -> m, m -> new Text(m));
add(chat, new Button("{Latest|Último}", () -> chat.scrollTo(messages.get().size() - 1)));
```

### Common mistakes

- **Repeated keys.** The app fails with the error `the key ... is repeated`. Use an id, not a name.
- **A list inside a `ScrollView`.** The list already scrolls and takes the free space. Place what goes above it directly on the screen.
- **A list for four fixed options.** A `Column` is simpler.

## Image | `Image(source, description)` | A file, an image from the internet or a photo

```piece_image
add(new Image("photo.png", "{Coffee and bread|Café y pan}").addClass("photo"));
```

```css
.photo { height: 180; border-radius: 16; }
```

The second text describes the image for screen readers. The source can be a file in `res/`, an address that starts with `https://`, or a `Signal<Photo>`.

If you set only `width` or only `height`, it keeps its proportions. If you set both, `object-fit: cover` fills the space and crops what is left over, and `contain` shows the whole image.

<!-- page -->

### Where the image comes from

```java
new Image("logo.png", "{Logo|Logo}");                                 // {a file in res/|un archivo de res/}
new Image("https://example.com/store.jpg", "{Our store|La tienda}");  // {from the internet|de internet}
new Image(photo, "{Profile photo|Foto de perfil}");                   // {a Signal<Photo>|un Signal<Photo>}
```

With a signal, the image changes when the signal does, for example after [taking a photo](#camera-and-more). While the signal is `null`, nothing is drawn.

### Size and shape

```piece_image_shapes
add(new Row(
    new Image("photo.png", "").addClass("square"),
    new Image("photo.png", "").addClass("round"),
    new Image("photo.png", "").addClass("whole")
));
```

```css
.square { width: 100; height: 100; border-radius: 12; }
.round  { width: 100; height: 100; border-radius: 50; }
.whole  { width: 100; height: 100; object-fit: contain; background: var(--border); }
```

Half of the side as `border-radius` makes a circle. If the image only decorates, leave its description empty, and screen readers skip it.

### While it loads

An image from the internet has no size until it arrives, and the content below it moves when it appears. To prevent it, reserve the space with `height` or `aspect-ratio`, and set a background:

```css
.cover { aspect-ratio: 16 / 9; background: var(--border); border-radius: 12; }
```

If it cannot be loaded, an icon appears in its place, and the reason is written in the console.

### Size of the files

Images are loaded in the background, and the most recent ones stay in memory. Any image larger than 1600 pixels is reduced when it is read, but a large file still takes longer to download and makes the app heavier. For a photo that takes the whole width, 1200 pixels are enough.

### When to use something else

- For an icon, [`IconView`](@iconview), which takes the colors of the theme.
- For a chart, [`Drawing`](@drawing).
- To place a text over the image, a [`Stack`](@stack).

## TextField | `TextField(hint)` | A field of one line

```piece_field
Signal<String> name = signal(""), phone = signal("");
add(
    new TextField("{Name|Nombre}").bind(name),
    new TextField("{Phone|Teléfono}").bind(phone).keyboard(Keyboard.PHONE)
);
```

`bind` connects it with a signal in both directions. [Forms](#forms) shows a complete one, with validation.

| | |
|---|---|
| `keyboard(...)` | `TEXT`, `NUMBER`, `EMAIL`, `PHONE` or `URL` |
| `password()` | Hides what is typed, with an eye to see it |
| `onSubmit(...)` | Runs with the keyboard's Enter |

<!-- page -->

### With a title

The hint disappears when the user types. In a long form, a title above each field helps to remember what it is for:

```piece_field_title
Signal<String> email = signal("");
add(new Column(
    new Text("{Email|Correo}").addClass("title"),
    new TextField("ana@mail.com").bind(email).keyboard(Keyboard.EMAIL).label("{Email|Correo}"),
    new Text("{We only use it for your receipts|Solo lo usamos para tus recibos}").addClass("help")
));
```

```css
.title { font-size: 14; font-weight: 600; }
.help  { font-size: 13; color: var(--muted); }
Column { gap: 6; }
```

`label(...)` is what a screen reader says. Without it, it reads the hint.

### Say what is wrong

Show the error when there is something to correct, and not before the user begins:

```piece_field_error
Signal<String> email = signal("ana.mail.com");
Computed<Boolean> wrong = computed(() -> !email.get().isEmpty() && !email.get().contains("@"));
add(
    new TextField("{Email|Correo}").bind(email).addClass("wrong", wrong),
    new Text("{The email needs an @|Al correo le falta la @}").addClass("error").visible(wrong)
);
```

```css
.wrong { border-color: var(--danger); }
.error { color: var(--danger); font-size: 14; }
```

### Passwords and Enter

`password()` hides the text and adds the eye. `onSubmit` runs with the Enter of the keyboard, so the user does not have to look for the button. Without `onSubmit`, Enter closes the keyboard.

```piece_field_password
Signal<String> password = signal("secret");
add(new TextField("{Password|Contraseña}").bind(password).password().onSubmit(() -> toast("{Welcome|Te damos la bienvenida}")));
```

### Numbers

A field always holds text. `NUMBER` shows the keyboard with digits, but the text can still be empty or have a decimal point, so check it when converting:

```java
static int whole(String text, int otherwise) {
    try {
        return Integer.parseInt(text.strip());
    } catch (NumberFormatException e) {
        return otherwise;
    }
}
```

To choose from a range, a [`Slider`](@slider) or two buttons avoid typing.

### On the phone

While it is being typed in, RoboJ uses the field of the system itself, with its keyboard, autocorrect and dictation. The keyboard never covers the active field if it is inside a `ScrollView`.

### Styles

`:focus` is the active field, and `:disabled` the one that cannot be edited. The color of the hint is `--muted`, and that of the cursor is `--primary`.

```css
TextField       { height: 50; border-radius: 14; }
TextField:focus { border-color: #0f766e; }
```

## TextArea | `TextArea(hint)` | A field of several lines, which grows as it is typed in

```piece_area
Signal<String> note = signal("{Leave it at the front desk.\nThank you!|Dejar en la recepción.\n¡Gracias!}");
add(new TextArea("{Notes for the delivery|Notas para la entrega}").bind(note));
```

It has the same methods as [`TextField`](@textfield), except `password()` and `onSubmit(...)`, because Enter starts another line. `min-height` is its initial height, and with `max-height` it scrolls after that point.

## Select | `Select(hint, options)` | Chooses one option from a list

```piece_select
Signal<String> size = signal(null);
add(new Select<>("{Size|Talla}", List.of("S", "M", "L", "XL")).bind(size));
```

When tapped, it shows the options in a panel at the bottom. While nothing has been chosen, the signal is `null`. If the options are not text, `show(...)` says how to write them: `.show(Category::name)`.

<!-- page -->

### The panel

```piece_select_open
Signal<String> size = signal("M");
add(new Select<>("{Size|Talla}", List.of("S", "M", "L", "XL")).bind(size));
```

The chosen one has a check mark. With more than seven options, the panel scrolls. In `styles.css` the panel is `Sheet`, and each option is `.option`.

### Options with more data

Use a record or an `enum`, and the signal keeps the whole object, not only its text:

```piece_select_record
record Shipping(String name, int days, int price) {}
List<Shipping> ways = List.of(new Shipping("{Standard|Normal}", 5, 0), new Shipping("{Express|Rápido}", 1, 9));
Signal<Shipping> chosen = signal(ways.get(1));

add(
    new Select<>("{Shipping|Envío}", ways).bind(chosen).show(s -> s.name() + ", $" + s.price()),
    new Text(() -> "{Arrives in days: |Días de entrega: }" + chosen.get().days())
);
```

To start with one already chosen, give the signal that value. The option is recognized with `equals`, so an equal record is enough and it does not have to be the same object.

### Options that depend on another one

The options do not change after the field is created. To change them, create the field inside a [`Dynamic`](@dynamic), and clear the choice that is no longer valid:

```java
Map<String, List<String>> cities = Map.of("{Dominican Republic|República Dominicana}", List.of("Santo Domingo", "Santiago"), "{Spain|España}", List.of("Madrid", "Sevilla"));
Signal<String> country = signal(null), city = signal(null);
bind(() -> { country.get(); city.set(null); });

add(
    new Select<>("{Country|País}", List.copyOf(cities.keySet())).bind(country),
    new Dynamic(() -> country.get() == null ? null : new Select<>("{City|Ciudad}", cities.get(country.get())).bind(city))
);
```

### When to use something else

- For yes or no, a [`Switch`](@checkbox-and-switch).
- For choosing an action and not a value, `Dialog.choose(...)`, in [Dialogs](#dialogs).
- For hundreds of options, a screen with a [`ListView`](@listview) and a search field.

## DatePicker and TimePicker | `DatePicker(hint)`, `TimePicker(hint)` | Choose a day, or a time

```piece_dates
Signal<LocalDate> day = signal(LocalDate.of(2027, 3, 9));
Signal<LocalTime> at = signal(LocalTime.of(19, 30));
add(
    new DatePicker("{Day|Día}").bind(day),
    new TimePicker("{Time|Hora}").every(15).bind(at)
);
```

The calendar and the clock are in the language of the phone, and the time uses 12 or 24 hours as the phone does. `every(15)` says which minutes can be chosen: 5 by default, or 10, 15, 20, 30 or 60.

## Slider | `Slider(min, max)` | Chooses a number, or a range

```piece_slider
Signal<Integer> volume = signal(40), from = signal(100), to = signal(350);
add(
    new Slider(0, 100).step(5).bindWhole(volume),
    new Slider(0, 500).step(10).bindWhole(from, to).show(v -> "$" + (int) v)
);
```

With two signals it has two points, and they do not cross. `bindWhole` is for a `Signal<Integer>`, and `bind` for a `Signal<Double>`.

| | |
|---|---|
| `step(5)` | Only goes through multiples of 5 |
| `show(...)` | Writes the value over each point |
| `onRelease(...)` | Runs when the finger is lifted |

The signal changes while the finger moves, so leave what is expensive, such as asking a server, for `onRelease`.

## Checkbox and Switch | `Checkbox(label)`, `Switch(label)` | Turn something on or off

```piece_toggles
Signal<Boolean> gift = signal(true), alerts = signal(true);
add(
    new Checkbox("{Gift wrap|Envolver para regalo}").bind(gift),
    new Switch("{Notifications|Notificaciones}").bind(alerts)
);
```

They are used in the same way. Use `Checkbox` in forms that are sent with a button, and `Switch` for a setting that applies at once. In `styles.css`, `:checked` is the one that is on.

## ProgressBar and Spinner | `ProgressBar(() -> 0.4)`, `Spinner()` | Show how much is done, or that something is loading

```piece_progress
Signal<Integer> done = signal(3);
add(
    new Text(() -> done.get() + " {of 5 steps|de 5 pasos}"),
    new ProgressBar(() -> done.get() / 5.0),
    new Spinner()
);
```

`ProgressBar` goes from `0` to `1` and moves smoothly to each new value. When there is no way to know how much is left, use `Spinner`. In both, `color` is what moves.

## Dynamic | `Dynamic(() -> component)` | Changes its contents according to the state

```piece_dynamic
Signal<Boolean> loading = signal(false);
add(new Dynamic(() -> loading.get()
    ? new Spinner()
    : new Button("{Load again|Cargar de nuevo}", () -> loading.set(true))));
```

It runs the lambda again when a signal that it reads changes, and replaces what it showed. To show or hide something that always exists, `visible(...)` is enough. [Changing content](#changing-content) compares them.

<!-- page -->

### Load, fail and show

Describe the states with a `sealed` type. Java then requires you to draw them all, and it is not possible to show the data and the error at the same time:

```java
sealed interface State {}
record Loading() implements State {}
record Failed(String reason) implements State {}
record Ready(List<String> names) implements State {}

class TeamScreen extends Screen {
    private final Signal<State> state = signal(new Loading());

    TeamScreen() {
        title("{Team|Equipo}");
        add(new Dynamic(() -> switch (state.get()) {
            case Loading() -> new Spinner();
            case Failed(var reason) -> new Column(new Text(reason), new Button("{Try again|Reintentar}", this::load));
            case Ready(var names) -> new ListView<>(() -> names, n -> n, n -> new Text(n));
        }).grow());
        load();
    }

    private void load() {
        state.set(new Loading());
        Http.get("https://api.example.com/team", body -> state.set(new Ready(List.of(body.split("\n")))), error -> state.set(new Failed("{No connection|Sin conexión}")));
    }
}
```

The `grow()` gives the free space to the `Dynamic`, which the list inside needs in order to scroll.

### A form in steps

```piece_dynamic_steps
Signal<Integer> step = signal(1);
Signal<String> name = signal(""), address = signal("");
add(
    new Text(() -> "{Step |Paso }" + step.get() + "{ of 2| de 2}").addClass("step"),
    new Dynamic(() -> step.get() == 1
        ? new TextField("{Name|Nombre}").bind(name)
        : new TextField("{Address|Dirección}").bind(address)),
    new Row(
        new Button("{Back|Atrás}", () -> step.set(1)).addClass("secondary").enabled(() -> step.get() == 2),
        new Button("{Next|Siguiente}", () -> step.set(2)).enabled(() -> step.get() == 1).grow()
    )
);
```

```css
.step { color: var(--muted); font-size: 14; }
```

The signals are outside the `Dynamic`. When going back, the field is created again, but what was typed is still there. If they were created inside, they would start empty each time.

### Read only what decides

All that the lambda reads directly makes it run again. If only a text changes, read that signal in a lambda inside, so that the rest stays as it is:

```java
new Dynamic(() -> new Text("{Hello, |Hola, }" + name.get()));        // {creates everything again with each letter|crea todo de nuevo con cada letra}
new Dynamic(() -> open.get() ? new Text(() -> "{Hello, |Hola, }" + name.get()) : null);  // {only when it opens|solo cuando se abre}
```

Returning `null` shows nothing.

### When to use something else

- To show or hide, `visible(...)`. It keeps what the component had, and accepts an animation: `visible(open, Motion.FADE)`.
- For a list of data, a [`ListView`](@listview), which only creates the rows that change.

## Drawing | `Drawing((canvas, w, h) -> ...)` | A drawing of your own: a chart, a gauge

When no component does what you need, draw it. `Drawing` gives you a canvas and its size.

```sample
drawing
```

The outer lambda reads the signals and the inner one draws, so the chart is drawn again when `days` changes. If the drawing is always the same, the inner one is enough: `new Drawing((canvas, w, h) -> ...)`.

The canvas has rectangles, circles, lines, arcs, text, images and paths. Colors are written `0xAARRGGBB`: opacity, red, green and blue.
