## Text | `Text(text)` | Shows text of one or several lines | Labels, prices and paragraphs. Limits its lines and follows a signal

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

### Text that changes

A lambda reads the signals, and the text changes by itself when one of them does:

```piece_text_live
Signal<Integer> guests = signal(3);
add(
    new Text(() -> "{Guests: |Invitados: }" + guests.get()),
    new Text(() -> "Total: $" + guests.get() * 15).addClass("total"),
    new Button("{Add a guest|Agregar un invitado}", () -> guests.update(n -> n + 1))
);
```

```css
.total { font-size: 28; font-weight: 700; }
```

Without the lambda, Java calculates the text only once.

### Several styles in one line

A `Text` has a single style. To combine two, place one next to the other in a `Row`:

```piece_text_mixed
add(
    new Row(new Text("$24").addClass("price"), new Text("$30").addClass("before")),
    new Text("{New|Nuevo}").addClass("label")
);
```

```css
.price  { font-size: 26; font-weight: 700; color: var(--primary); }
.before { color: var(--muted); text-decoration: line-through; }
.label  { background: #dcfce7; color: #166534; font-size: 13; font-weight: 600; padding: 3 10; border-radius: 12; align-self: flex-start; }
```

A `Text` also accepts `background`, `padding` and `border-radius`, so a label does not need another component.

### Long texts

The text continues on another line when it reaches the edge, and `\n` starts a new one. `maxLines` limits how many are seen, which keeps the rows of a list at the same height.

For a text next to something else, add `grow()`: it takes the space that is left and breaks its lines there. For a text longer than the screen, use a [`ScrollView`](@scrollview).

### Numbers, prices and dates

Java writes them in the language of the phone:

```java
new Text(NumberFormat.getCurrencyInstance().format(p.price()));
new Text(LocalDate.now().format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG)));
```

The currency is the one of the country of the phone. If your prices are always in the same one, set it with `setCurrency(Currency.getInstance("DOP"))`.

To translate the texts of the app, see [Languages](#languages).

### Common mistakes

- **The text does not change.** The lambda is missing: `new Text("" + n.get())` is calculated once, and `new Text(() -> "" + n.get())` follows the signal.
- **The text goes past the edge of a `Row`.** Add `grow()` to it.

## Button | `Button(text, action)` | Runs an action when it is tapped | With an icon, secondary or for deleting. Waits until a condition is true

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

## IconView | `IconView(Icon.HEART)` | One of the icons that RoboJ includes | 68 icons, in any size and color

```piece_icon
add(new Row(
    new IconView(Icon.HOME),
    new IconView(Icon.HEART).style("color: #e02424"),
    new IconView(Icon.CAMERA).style("width: 40; height: 40; color: var(--primary)")
));
```

`color` changes its color, and `width` and `height` its size. Your editor shows all of them when you type `Icon.`. They come from [Lucide](https://lucide.dev).

### Size and color

An icon is drawn, not a picture, so it is sharp at any size. It does not take the color of its container: write it in the icon.

```piece_icon_sizes
add(new Row(
    new IconView(Icon.STAR).style("width: 16; height: 16"),
    new IconView(Icon.STAR),
    new IconView(Icon.STAR).style("width: 36; height: 36; color: #f59e0b"),
    new IconView(Icon.STAR).addClass("badge")
));
```

```css
.badge { width: 48; height: 48; padding: 12; background: var(--primary); color: white; border-radius: 24; }
```

With a `background` and a `padding`, the icon stays in the center of a shape.

### Next to a text

```piece_icon_text
add(
    new Row(new IconView(Icon.PIN), new Text("{12 Duarte Street|Calle Duarte 12}")).addClass("line"),
    new Row(new IconView(Icon.CLOCK), new Text("{Open until 8:00 PM|Abierto hasta las 8:00 p. m.}")).addClass("line")
);
```

```css
.line    { gap: 10; }
IconView { width: 20; height: 20; color: var(--muted); }
```

Written with its name, as here, the style changes every icon of the app.

### That changes with the state

The icon of an `IconView` is fixed. To change it, use a [`Dynamic`](@dynamic):

```java
new Dynamic(() -> new IconView(offline.get() ? Icon.OFFLINE : Icon.GLOBE));
```

### When to use something else

- If it is tapped, a [`Button`](@button) with an icon: it has the right size for a finger and its name for screen readers.
- For a picture with several colors, [`Image`](@image).
- For a shape that is not among the icons, [`Drawing`](@drawing).

## Row and Column | `Row(...)`, `Column(...)` | Place their contents side by side, or stacked | The base of any screen: spacing, alignment and how the width is shared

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

### Share the space

`grow()` gives a component the space that is left. If several grow, they share it:

```piece_boxes_grow
add(
    new Row(new Text("A").grow(), new Text("B").grow()),
    new Row(new Text("A").grow(), new Text("B").style("width: 90"))
);
```

```css
Text { background: var(--primary); color: white; padding: 12; border-radius: 10; text-align: center; }
```

### Align

`justify-content` distributes the contents along the container, and `align-items` aligns them across it:

```piece_boxes_align
add(
    new Row(new Text("1"), new Text("2"), new Text("3")).style("justify-content: space-between"),
    new Row(new Text("1"), new Text("2"), new Text("3")).style("justify-content: center"),
    new Row(new Text("1"), new Text("2"), new Text("3")).style("justify-content: flex-end")
);
```

```css
Row  { background: var(--border); padding: 8; border-radius: 12; }
Text { background: var(--surface); padding: 8 16; border-radius: 8; }
```

A `Row` starts with `align-items: center`, and a `Column` with `stretch`, so its contents take the whole width. `align-self` changes only one of them.

### Continue on another line

```piece_boxes_wrap
Signal<String> chosen = signal("{Vegan|Vegano}");
Row tags = new Row().style("flex-wrap: wrap");
for (String tag : List.of("{Vegan|Vegano}", "{Gluten free|Sin gluten}", "{Spicy|Picante}", "{Cold|Frío}", "{For sharing|Para compartir}")) {
    tags.add(new Text(tag).addClass("tag").addClass("on", () -> chosen.get().equals(tag)).onTap(() -> chosen.set(tag)));
}
add(tags);
```

```css
.tag { background: var(--surface); padding: 8 16; border-radius: 18; }
.on  { background: var(--primary); color: white; }
```

With `flex-wrap: wrap`, the ones that do not fit continue below. `gap` separates both the columns and the lines.

### Tap the whole container

A `Row` or a `Column` with `onTap` responds as a single button, and `:active` is its style while it is pressed:

```java
new Row(new Text(p.name()).grow(), new IconView(Icon.RIGHT))
    .addClass("card")
    .onTap(() -> navigate(new EditScreen(p)));
```

### Add and remove

`add(...)` and `remove(...)` change the contents after creating the container. If the contents depend on data, it is simpler to describe them with a [`Dynamic`](@dynamic) or a [`ListView`](@listview), which update by themselves.

### Common mistakes

- **`grow()` does nothing.** The container has no space left because it only takes what it needs. Give `grow()` to the container too.
- **The content goes past the bottom.** Neither of them scrolls. Place the contents in a [`ScrollView`](@scrollview).

## Stack | `Stack(base)` | Places components over another one | A label on a photo, a counter on an icon or a floating button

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

### Over a photo

```piece_stack_photo
add(new Stack(new Image("photo.png", "{Coffee|Café}").addClass("photo"))
    .over(new Text("{New|Nuevo}").addClass("label"), Place.TOP_LEFT)
    .over(new Button(Icon.HEART, () -> toast("{Saved|Guardado}")).addClass("round").label("{Save|Guardar}"), Place.BOTTOM_RIGHT));
```

```css
.photo { height: 200; border-radius: 16; }
.label { background: white; color: #18273a; font-size: 13; font-weight: 600; padding: 4 12; margin: 12; border-radius: 14; }
.round { width: 44; padding: 0; margin: 12; border-radius: 22; }
```

`margin` separates each one from the edge. A negative one takes it out a little.

### Cover everything

`Place.FILL` gives the whole size to a component. It is used for a layer over the content, for example while something is being saved:

```piece_stack_fill
Signal<Boolean> saving = signal(true);
add(new Stack(new Column(new TextField("{Name|Nombre}"), new TextField("{Address|Dirección}"), new Button("{Save|Guardar}", () -> saving.set(true))))
    .over(new Column(new Spinner()).addClass("wait").visible(saving), Place.FILL));
```

```css
.wait  { background: rgba(120, 135, 155, 0.45); justify-content: center; border-radius: 12; }
Column { gap: 10; }
```

The layer also receives the taps, so what is below cannot be used until it disappears.

### A button over a list

```java
add(new Stack(new ListView<>(products, Product::id, p -> new Text(p.name())))
    .over(new Button(Icon.PLUS, () -> navigate(new EditScreen(null))).addClass("floating").label("{Add|Agregar}"), Place.BOTTOM_RIGHT)
    .grow());
```

The `Stack` needs `grow()` so that the list has a height. Give the list a `padding` at the end, so that the button does not cover the last row.

### Common mistakes

- **What goes on top is cut or does not fit.** The first component decides the size. Give it a `height`.
- **`Stack` is ambiguous.** Java has another class with that name in `java.util`. Add `import roboj.ui.Stack;`.

## ScrollView | `ScrollView(...)` | Scrolls when the content does not fit | Forms and long texts. Keeps the active field above the keyboard

```java
add(new ScrollView(
    new Text("{Terms|Condiciones}").style("font-weight: 700"),
    new Text(text)
).style("padding: 16; gap: 12"));
```

It takes the free space of the screen, and it keeps the field that is being typed in above the keyboard. It creates everything it contains, so for many similar elements use a [`ListView`](@listview). It also accepts [`onRefresh`](@listview#pull-to-refresh).

### A long form

A form with several fields must be able to scroll, because the keyboard takes half of the screen. The active field moves above it by itself.

```piece_scrollview_form
Signal<String> name = signal(""), street = signal(""), city = signal("");
add(
    new ScrollView(
        new TextField("{Name|Nombre}").bind(name),
        new TextField("{Street|Calle}").bind(street),
        new TextField("{City|Ciudad}").bind(city),
        new TextArea("{Notes|Notas}")
    ).style("gap: 12"),
    new Button("{Save|Guardar}", () -> toast("{Saved|Guardado}"))
);
```

What is outside the `ScrollView`, such as this button, stays fixed.

### Its height

It has `grow()` from the beginning, so it takes what is left in the screen. For a smaller area, give it a `height` and remove the `flex-grow`:

```java
new ScrollView(new Text(text)).style("height: 200; flex-grow: 0");
```

### Refresh

```java
new ScrollView(new Text(() -> result.get()))
    .onRefresh(done -> Http.get("https://api.example.com/today", body -> { result.set(body); done.run(); }, error -> done.run()));
```

It works as in a [`ListView`](@listview): call `done` also when there is an error.

### Common mistakes

- **A `ListView` inside a `ScrollView`.** Both scroll in the same direction. Use only the list.
- **A thousand rows inside a `ScrollView`.** It creates all of them at once, and the screen takes long to appear. A [`ListView`](@listview) only creates what is visible.
- **It does not scroll.** It is inside a `Column` without `grow()`, which grows as much as its contents. Give `grow()` to that `Column`.

## ScrollRow | `ScrollRow(...)` | Scrolls to the sides | Categories, cards or a photo gallery that stops at each one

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

### Cards that stop at the edge

```piece_scrollrow_snap
add(new ScrollRow(
    new Column(new Text("{Breakfast|Desayuno}").addClass("name"), new Text("{From $5|Desde $5}")).addClass("offer"),
    new Column(new Text("{Lunch|Almuerzo}").addClass("name"), new Text("{From $9|Desde $9}")).addClass("offer"),
    new Column(new Text("{Dinner|Cena}").addClass("name"), new Text("{From $12|Desde $12}")).addClass("offer")
).snap());
```

```css
.offer    { width: 80%; height: 130; padding: 18; background: var(--surface); border-radius: 16; justify-content: flex-end; }
.name     { font-size: 20; font-weight: 700; }
ScrollRow { gap: 12; }
```

A percentage in `width` is of what is seen, not of the whole row.

### Up to the edge of the screen

If the screen has `padding`, the row is cut before the edge. For the cards to pass through it, give the `padding` to the row and not to the screen:

```css
ScrollRow { gap: 12; padding: 0 16; }
```

### From a signal

```java
new ScrollRow(() -> products.stream().<Component>map(p -> new Text(p.name()).addClass("card")).toList());
```

When the signal changes, all the contents are created again. For dozens of elements it is enough. For hundreds, a vertical [`ListView`](@listview) is better, because `ScrollRow` creates everything it contains.

### Common mistakes

- **Nothing shows that there is more.** Choose a `width` that leaves part of the next one in sight.
- **Important actions at the end of the row.** Not all users scroll it. Place the most used ones first.

## Divider | `Divider()` | A line that separates | Horizontal or vertical

```piece_divider
add(
    new Text("Subtotal: $20"),
    new Divider(),
    new Text("Total: $24").style("font-weight: 700")
);
```

`background` changes its color, and `height` its thickness.

### Between rows, or vertical

`margin` leaves space around it. Inside a `Row`, with `width` and `height`, it is a vertical line:

```piece_divider_vertical
add(new Row(
    new Text("{120 orders|120 pedidos}").grow(),
    new Divider().addClass("vertical"),
    new Text("{4.8 stars|4.8 estrellas}").grow()
));
```

```css
.vertical { width: 1; height: 28; margin: 0 8; }
```

If each group already has its own background, a `gap` separates them well and the line is not needed.

## ListView | `ListView(items, key, row)` | A long list that only creates what is visible | Thousands of rows. Search, section titles, swipe actions and pull to refresh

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

## Image | `Image(source, description)` | A file, an image from the internet or a photo | Round, cropped or whole. Loads in the background

```piece_image
add(new Image("photo.png", "{Coffee and bread|Café y pan}").addClass("photo"));
```

```css
.photo { height: 180; border-radius: 16; }
```

The second text describes the image for screen readers. The source can be a file in `res/`, an address that starts with `https://`, or a `Signal<Photo>`.

If you set only `width` or only `height`, it keeps its proportions. If you set both, `object-fit: cover` fills the space and crops what is left over, and `contain` shows the whole image.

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

## TextField | `TextField(hint)` | A field of one line | Email, phone, numbers and passwords, with the keyboard of each one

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

## TextArea | `TextArea(hint)` | A field of several lines, which grows as it is typed in | Notes, comments and drafts. Up to the height that you decide

```piece_area
Signal<String> note = signal("{Leave it at the front desk.\nThank you!|Dejar en la recepción.\n¡Gracias!}");
add(new TextArea("{Notes for the delivery|Notas para la entrega}").bind(note));
```

It has the same methods as [`TextField`](@textfield), except `password()` and `onSubmit(...)`, because Enter starts another line. `min-height` is its initial height, and with `max-height` it scrolls after that point.

### Limit its height

It grows with the text, and in a long note it can push the rest out of the screen. With `max-height` it stops growing and scrolls inside:

```css
TextArea { min-height: 120; max-height: 240; }
```

### Count the letters

```piece_area_count
Signal<String> review = signal("{Very good service.|Muy buen servicio.}");
add(
    new TextArea("{Your opinion|Tu opinión}").bind(review),
    new Text(() -> review.get().length() + " / 200").addClass("count").addClass("over", () -> review.get().length() > 200),
    new Button("{Send|Enviar}", () -> toast("{Thank you|Gracias}")).enabled(() -> !review.get().isBlank() && review.get().length() <= 200)
);
```

```css
.count { color: var(--muted); font-size: 13; text-align: right; }
.over  { color: var(--danger); }
```

It is better to let the user go over the limit and see it than to cut what is being typed.

### Keep a draft

With a signal that is [saved by itself](#saving-data), what was typed is still there if the app closes:

```java
Signal<String> draft = Storage.signal("draft", "");
add(new TextArea("{Write here|Escribe aquí}").bind(draft));
```

Empty it after sending: `draft.set("")`.

## Select | `Select(hint, options)` | Chooses one option from a list | Texts or your own objects, in a panel at the bottom

```piece_select
Signal<String> size = signal(null);
add(new Select<>("{Size|Talla}", List.of("S", "M", "L", "XL")).bind(size));
```

When tapped, it shows the options in a panel at the bottom. While nothing has been chosen, the signal is `null`. If the options are not text, `show(...)` says how to write them: `.show(Category::name)`.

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

## DatePicker and TimePicker | `DatePicker(hint)`, `TimePicker(hint)` | Choose a day, or a time | A calendar and a clock in the language of the phone, with 12 or 24 hours

```piece_dates
Signal<LocalDate> day = signal(LocalDate.of(2027, 3, 9));
Signal<LocalTime> at = signal(LocalTime.of(19, 30));
add(
    new DatePicker("{Day|Día}").bind(day),
    new TimePicker("{Time|Hora}").every(15).bind(at)
);
```

The calendar and the clock are in the language of the phone, and the time uses 12 or 24 hours as the phone does. `every(15)` says which minutes can be chosen: 5 by default, or 10, 15, 20, 30 or 60.

### Start empty, or with a value

The signal decides what is seen at the beginning. With `null`, the field shows its hint, and the calendar opens on the current month:

```piece_dates_empty
Signal<LocalDate> birthday = signal(null);
Signal<LocalDate> delivery = signal(LocalDate.of(2027, 3, 9));
add(
    new DatePicker("{Date of birth|Fecha de nacimiento}").bind(birthday),
    new DatePicker("{Delivery|Entrega}").bind(delivery),
    new Button("{Continue|Continuar}", () -> {}).enabled(() -> birthday.get() != null)
);
```

For the current day, use `signal(LocalDate.now())`.

### The calendar

```piece_dates_open
Signal<LocalDate> day = signal(LocalDate.of(2027, 3, 9));
add(new DatePicker("{Day|Día}").bind(day));
```

In `styles.css`, the days are `.calendar-day`, the current one is `.calendar-today` and the chosen one is `.calendar-chosen`. The clock uses `.clock-choice` and `.clock-chosen`.

### Dates that are not valid

The calendar allows any day to be chosen. If yours cannot be in the past, say so and disable the button:

```piece_dates_check
Signal<LocalDate> from = signal(LocalDate.of(2027, 3, 9)), to = signal(LocalDate.of(2027, 3, 5));
Computed<Boolean> wrong = computed(() -> to.get().isBefore(from.get()));
add(
    new DatePicker("{Arrival|Llegada}").bind(from),
    new DatePicker("{Departure|Salida}").bind(to),
    new Text("{The departure must be after the arrival|La salida debe ser después de la llegada}").addClass("error").visible(wrong),
    new Button("{Book|Reservar}", () -> {}).enabled(() -> !wrong.get())
);
```

```css
.error { color: var(--danger); font-size: 14; }
```

### Join the day and the time

```java
Signal<LocalDate> day = signal(LocalDate.now());
Signal<LocalTime> at = signal(LocalTime.of(9, 0));
Computed<LocalDateTime> appointment = computed(() -> LocalDateTime.of(day.get(), at.get()));
```

`LocalDateTime` has no time zone. If it is sent to a server in another country, convert it with `appointment.get().atZone(ZoneId.systemDefault()).toInstant()`.

### When to use something else

- For a few fixed times, such as 9:00, 11:00 and 3:00, a [`Select`](@select).
- For a duration in minutes, a [`Slider`](@slider).

## Slider | `Slider(min, max)` | Chooses a number, or a range | Volume, prices or distances. With steps and with the value in sight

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

### A number with its value

`show(...)` writes the value over the point. It can also be shown in another component, because it is in the signal:

```piece_slider_show
Signal<Integer> people = signal(4);
add(
    new Text(() -> "{Table for |Mesa para }" + people.get()).style("font-weight: 700"),
    new Slider(1, 12).bindWhole(people).label("{People|Personas}"),
    new Text(() -> people.get() > 8 ? "{We will call you to confirm|Llamaremos para confirmar}" : "{Confirmed at once|Se confirma al momento}")
);
```

`label(...)` gives it a name for screen readers, which also say the value.

### Decimals

```piece_slider_decimal
Signal<Double> weight = signal(2.5);
add(new Slider(0, 5).step(0.5).bind(weight).show(v -> v + " kg"));
```

`bind` is for `Signal<Double>`. Without `step`, it accepts any value between the two limits.

### Search when it is released

```java
new Slider(0, 500).step(10).bindWhole(from, to)
    .show(v -> "$" + (int) v)
    .onRelease(() -> search());
```

While the finger moves, the signal changes many times. `onRelease` runs only once, at the end.

### Its look

`color` is that of the line and the edge of the point, and `font-size` that of the value. The rest of the line is `--border`.

```css
Slider { color: #0f766e; font-size: 14; }
```

### When to use something else

- For an exact number, such as a price, a [`TextField`](@textfield) with `Keyboard.NUMBER`. Moving a finger is not precise.
- For few values, such as a quantity from 1 to 5, two [buttons](@button) to add and subtract.

## Checkbox and Switch | `Checkbox(label)`, `Switch(label)` | Turn something on or off | Options of a form, and settings that apply at once

```piece_toggles
Signal<Boolean> gift = signal(true), alerts = signal(true);
add(
    new Checkbox("{Gift wrap|Envolver para regalo}").bind(gift),
    new Switch("{Notifications|Notificaciones}").bind(alerts)
);
```

They are used in the same way. Use `Checkbox` in forms that are sent with a button, and `Switch` for a setting that applies at once. In `styles.css`, `:checked` is the one that is on.

### Accept before continuing

```piece_toggles_accept
Signal<Boolean> accepted = signal(false);
add(
    new Checkbox("{I accept the terms|Acepto las condiciones}").bind(accepted),
    new Button("{Create account|Crear cuenta}", () -> {}).enabled(accepted)
);
```

The signal can be given directly to `enabled` and to `visible`, because it is a condition.

### A setting that is remembered

```java
Signal<Boolean> alerts = Storage.signal("alerts", true);
add(new Switch("{Notifications|Notificaciones}").bind(alerts));
```

[Saving data](#saving-data) explains how these signals work.

### Choose several from a list

Keep the chosen ones in a list, and calculate each box from it:

```piece_toggles_list
ListSignal<String> chosen = listSignal("{Cheese|Queso}");
for (String extra : List.of("{Cheese|Queso}", "{Bacon|Tocineta}", "{Avocado|Aguacate}")) {
    add(new Checkbox(extra, chosen.get().contains(extra), on -> {
        if (on) chosen.add(extra);
        else chosen.remove(extra);
    }));
}
add(new Text(() -> "{Chosen: |Elegidos: }" + String.join(", ", chosen.get())).style("color: var(--muted)"));
```

The constructor with three values says whether it starts on, and what to do when it changes. It is useful when there is no signal for each one.

### Its look

The box and the track use `--primary` when they are on. The text accepts `color` and `font-size`, and `:checked` changes the style of the one that is on:

```css
Checkbox:checked { font-weight: 600; }
```

### When to use something else

- To choose only one of several, a [`Select`](@select).
- For an action, such as deleting, a [`Button`](@button). A switch represents a state.

## ProgressBar and Spinner | `ProgressBar(() -> 0.4)`, `Spinner()` | Show how much is done, or that something is loading | A bar when it is known how much is left, and a circle when it is not

```piece_progress
Signal<Integer> done = signal(3);
add(
    new Text(() -> done.get() + " {of 5 steps|de 5 pasos}"),
    new ProgressBar(() -> done.get() / 5.0),
    new Spinner()
);
```

`ProgressBar` goes from `0` to `1` and moves smoothly to each new value. When there is no way to know how much is left, use `Spinner`. In both, `color` is what moves.

### While it loads

Do not leave the screen empty. Show the `Spinner` only while the data arrives:

```java
Signal<Boolean> loading = signal(true);
add(
    new Spinner().visible(loading),
    new ListView<>(products, Product::id, p -> new Text(p.name()))
);
```

If it can also fail, a [`Dynamic`](@dynamic) with the three states is clearer.

### Its size and color

```piece_progress_look
add(
    new ProgressBar(() -> 0.7).addClass("thick"),
    new Row(new Spinner().addClass("small"), new Text("{Saving...|Guardando...}"))
);
```

```css
.thick { height: 14; border-radius: 7; color: #16a34a; }
.small { width: 18; height: 18; color: var(--muted); }
```

In `ProgressBar`, `background` is the part that is missing.

### Which one to use

- **It is known how much is left**, as in a form by steps or a goal of the day: `ProgressBar`.
- **It is not known**, as when asking a server: `Spinner`.
- **It takes less than half a second:** neither. An indicator that appears and disappears is a distraction.

For content that is about to appear, there is an example of gray shapes in [Animations](#animations).

## Dynamic | `Dynamic(() -> component)` | Changes its contents according to the state | Loading, error and data; the steps of a form

```piece_dynamic
Signal<Boolean> loading = signal(false);
add(new Dynamic(() -> loading.get()
    ? new Spinner()
    : new Button("{Load again|Cargar de nuevo}", () -> loading.set(true))));
```

It runs the lambda again when a signal that it reads changes, and replaces what it showed. To show or hide something that always exists, `visible(...)` is enough. [Changing content](#changing-content) compares them.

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

## Drawing | `Drawing((canvas, w, h) -> ...)` | A drawing of your own: a chart, a gauge | Lines, circles, arcs and text on a canvas, which follow your data

When no component does what you need, draw it. `Drawing` gives you a canvas and its size.

```sample
drawing
```

The outer lambda reads the signals and the inner one draws, so the chart is drawn again when `days` changes. If the drawing is always the same, the inner one is enough: `new Drawing((canvas, w, h) -> ...)`.

The canvas has rectangles, circles, lines, arcs, text, images and paths. Colors are written `0xAARRGGBB`: opacity, red, green and blue.

### The canvas

The measures are in points and start at the top left corner. `w` and `h` are the size inside the `padding`. Among others, the canvas has:

| | |
|---|---|
| `fillRoundRect(x, y, w, h, radius, color)` | A rectangle. With `strokeRoundRect`, only its edge |
| `fillCircle(x, y, radius, color)` | A circle |
| `line(x1, y1, x2, y2, width, color)` | A line. With `polyline`, several joined |
| `arc(x, y, radius, start, sweep, width, color)` | Part of a circle, in degrees |
| `text(text, x, y, font, color)` | A text. `y` is its base line |
| `path(path, width, color)` `fillPath(path, color)` | A free shape: `Path.svg("M4 12h16")` |
| `save()` `restore()` | Keeps the position, and returns to it after `translate`, `rotate` or `scale` |

A `Drawing` has no size of its own: give it a `height`.

### A gauge

```piece_drawing_gauge
Signal<Integer> battery = signal(72);
add(new Drawing(() -> {
    int value = battery.get();
    return (canvas, w, h) -> {
        float x = w / 2, y = h / 2, radius = h / 2 - 10;
        canvas.arc(x, y, radius, 0, 360, 12, 0x33888888);
        canvas.arc(x, y, radius, -90, 3.6f * value, 12, 0xFF16A34A);
        canvas.text(value + "%", x - 26, y + 9, new Font(26, 700), 0xFF16A34A);
    };
}).style("height: 160").label(() -> "{Battery: |Batería: }" + battery.get() + "%"));
```

The angles start at the right and advance clockwise, so `-90` is the top.

### A line chart

```piece_drawing_line
List<Integer> values = List.of(12, 18, 9, 22, 17, 26, 24);
add(new Drawing((canvas, w, h) -> {
    float[] points = new float[values.size() * 2];
    for (int i = 0; i < values.size(); i++) {
        points[i * 2] = 6 + (w - 12) * i / (values.size() - 1);
        points[i * 2 + 1] = h - 6 - (h - 12) * values.get(i) / 26;
    }
    canvas.polyline(points, 3, 0xFF006AF5);
    canvas.fillCircle(points[points.length - 2], points[points.length - 1], 6, 0xFF006AF5);
}).addClass("chart").label("{Visits of the week|Visitas de la semana}"));
```

```css
.chart { height: 160; padding: 14; background: var(--surface); border-radius: 16; }
```

### Colors in dark mode

The colors of a drawing are numbers, so they do not follow the theme by themselves. `Theme.isDark()` is read like a signal:

```java
new Drawing(() -> {
    int ink = Theme.isDark() ? 0xFFEEF3F9 : 0xFF18273A;
    return (canvas, w, h) -> canvas.line(0, h / 2, w, h / 2, 2, ink);
});
```

### Common mistakes

- **Nothing is seen.** It has no `height`, or the color does not have the opacity: `0xFF006AF5` is seen and `0x006AF5` is transparent.
- **It does not change with the signal.** Read the signal in the outer lambda, not in the one that draws.
- **A screen reader skips it.** Add a `label(...)` that says what the drawing shows.
