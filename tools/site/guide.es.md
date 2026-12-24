## Empezar

Necesitas un JDK, versión 21 o posterior. RoboJ soporta hasta Java 25.

En macOS y Linux:

```bash
curl -fsSL https://zerh.github.io/roboj/install.sh | sh
```

En Windows, en PowerShell:

```bash
irm https://zerh.github.io/roboj/install.ps1 | iex
```

Luego crea tu app y ábrela:

```bash
roboj create mi-app
cd mi-app
roboj dev
```

Cambia algo y guarda: el simulador se recarga y conserva lo que estabas haciendo. Un error de compilación aparece en el teléfono con su archivo y línea, y debajo sigue la última versión que funcionó.

| En el simulador | |
|---|---|
| Rueda o arrastrar | Desplazar |
| Arrastrar desde el borde izquierdo | Volver, como en iOS |
| `Esc` | Cerrar o volver |
| `Ctrl/Cmd + D` | Modo oscuro |
| `Ctrl/Cmd + R` | Reiniciar sin conservar el estado |

RoboJ vive en `~/.roboj`. `roboj update` trae la última versión; para desinstalarlo, borra esa carpeta.

## Tu proyecto

```
mi-app/
  roboj.properties     nombre, id, versión, clase principal
  src/                 tu código Java
  test/                tus pruebas
  res/                 styles.css, imágenes, icon.png
  lib/roboj.jar        RoboJ, para no tener que instalar nada
  android/  ios/       se generan la primera vez que compilas para cada teléfono
```

`android/` e `ios/` son tuyas. RoboJ solo reescribe el código de la app, los recursos y el bloque marcado `roboj:permissions`.

Un `res/icon.png` cuadrado (1024 × 1024) será el icono en ambas plataformas.

## Pantallas

Una pantalla es una clase. Agrega componentes en el constructor.

```java
public class HomeScreen extends Screen {
    public HomeScreen() {
        title("Inicio");
        add(
            new Text("Hola"),
            new Button("Detalles", () -> navigate(new DetailScreen(42)))
        );
    }
}
```

`navigate(pantalla)` abre una pantalla y `back()` regresa. La transición, el botón de volver y el gesto desde el borde siguen a cada plataforma. Pasa los datos por el constructor. `toast("Guardado")` muestra un aviso breve.

## Estado

Un `Signal` guarda un valor. Lo que lo lea dentro de `() -> ...` se actualiza cuando cambia.

```java
private final Signal<Integer> count = signal(0);

new Text(() -> "Total: " + count.get());                  // se actualiza solo
new Button("Sumar", () -> count.update(n -> n + 1));
new Text("Total: " + count.get());                        // fijo: no tiene lambda
```

| | |
|---|---|
| `signal(valor)` | Un valor: `get()`, `set(v)`, `update(fn)` |
| `listSignal()` | Una lista: `add`, `remove`, `replace(viejo, nuevo)`, `removeIf`, `set` |
| `computed(() -> ...)` | Valor derivado, que se recalcula solo si hace falta |
| `Reactive.batch(() -> ...)` | Varios cambios, una sola actualización |

Los records van muy bien como estado, porque reemplazar uno es lo que dispara la actualización.

## AppLayout

La estructura principal de la app. Pestañas abajo en el teléfono, menú fijo en pantallas anchas y menú lateral si hay más de cinco secciones.

```java
public class MainLayout extends AppLayout {
    public MainLayout() {
        title("Mi shop");
        addTabs(
            new Tab("Productos", Icon.BOX, ProductsScreen::new).badge(Store::lowStock),
            new Tab("Pedidos", Icon.CART, OrdersScreen::new),
            new Tab("Ajustes", Icon.SETTINGS, SettingsScreen::new)
        );
    }
}
```

Cada `Tab` crea su pantalla al abrirla por primera vez y conserva su estado. `badge` muestra un número sobre el icono. Llama a `useDrawer()` para usar el menú lateral también en teléfonos, y a `select(tab)` para cambiar de sección desde el código.

## Componentes

| | |
|---|---|
| `Text(texto)` | `maxLines(2)` corta con puntos suspensivos |
| `Button(texto, acción)` | También `Button(Icon.PLUS, texto, acción)` o solo el icono |
| `Row(...)`, `Column(...)` | Uno al lado del otro, o uno debajo del otro |
| `ScrollView(...)` | Se desplaza cuando el contenido no cabe |
| `ListView(elementos, clave, fila)` | Listas largas |
| `Image(origen, descripción)` | Un archivo de `res/`, una dirección web o una foto |
| `IconView(Icon.HEART)` | Uno de los iconos incluidos |
| `TextField(pista)`, `TextArea(pista)` | Una línea, o varias |
| `Select(pista, opciones)` | Elegir de una lista |
| `DatePicker(pista)` | Calendario |
| `Checkbox(texto)`, `Switch(texto)` | Sí o no |
| `ProgressBar(() -> 0.4)`, `Spinner()` | Avance y espera |
| `Dynamic(() -> componente)` | Cambia su contenido cuando cambia un signal |
| `Drawing((canvas, w, h) -> ...)` | Dibuja lo que quieras |
| `Divider()` | Una línea |

Todos aceptan:

```java
.addClass("card")                            // styles.css
.addClass("active", () -> tab.get() == 1)    // solo mientras se cumpla
.style("padding: 16")                        // CSS directo
.visible(() -> cart.isEmpty(), Motion.FADE)  // NONE, FADE, SCALE, SLIDE
.enabled(() -> !name.get().isBlank())
.onTap(() -> ...)
.grow()                                      // ocupa el espacio libre
.label("Quitar producto")                    // para lectores de pantalla
```

## Tus propios componentes

Extiende `Composite` y di qué muestra con `content(...)`.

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

new Counter("Café", coffees).addClass("wide");
```

Por dentro es privado: quien usa `Counter` no puede agregarle nada ni desarmarlo, solo llamar los métodos que tú escribas. En `styles.css` tiene su propio nombre: `Counter { padding: 12 }`.

Dentro también tienes `bind(() -> ...)`, que se repite cuando cambia un signal que lee, `onMount()`, `onUnmount()`, `navigate`, `back` y `toast`.

## Listas

`ListView` solo crea las filas que se ven, así que mil elementos se desplazan como diez. La clave dice qué fila es cuál; al cambiar la lista, las filas se deslizan a su lugar.

```java
new ListView<>(products, Product::id, p ->
    new Row(
        new Text(p.name()).grow(),
        new Text("" + p.stock())
    ).addClass("card").onTap(() -> navigate(new EditScreen(p))))
```

`products` puede ser un `ListSignal`, un `computed` o cualquier lambda que devuelva una lista.

## Formularios

`bind` une un campo y un signal en las dos direcciones.

```java
private final Signal<String> email = signal("");
private final Signal<String> size = signal(null);
private final Signal<LocalDate> date = signal(null);
private final Signal<Boolean> terms = signal(false);

add(
    new TextField("Correo").keyboard(Keyboard.EMAIL).bind(email),
    new TextField("Contraseña").password().bind(password),
    new TextArea("Notas").bind(notes),
    new Select<>("Talla", List.of("S", "M", "L")).bind(size),
    new DatePicker("Entrega").bind(date),
    new Checkbox("Acepto los términos").bind(terms),
    new Button("Enviar", this::send).enabled(() -> terms.get() && email.get().contains("@"))
);
```

Si las opciones no son texto, dile a `Select` cómo escribirlas: `.show(Category::name)`. En el teléfono se escribe en el campo nativo, con su teclado y su corrector.

## Diálogos

```java
Dialog.alert("Guardado");
Dialog.confirm("¿Eliminar este producto?", () -> products.remove(p));
Dialog.prompt("Cambiar nombre", p.name(), name -> rename(p, name));
Dialog.choose("Ordenar por", List.of("Nombre", "Precio"), option -> sort(option));

new Dialog("Filtros", new Switch("Con existencias").bind(inStock)).open();
```

## Imágenes

```java
new Image("logo.png", "Logo")
new Image("https://example.com/foto.jpg", "Nuestra shop")
new Image(photo, "Foto de perfil")     // photo es un Signal<Photo>
```

Define solo `width` o solo `height` para conservar la proporción. Con ambos, `object-fit: cover` recorta y `contain` encaja.

## Estilos

`res/styles.css` es un subconjunto de CSS pequeño y estricto. Lo que no se soporta da error con su línea; nunca se ignora en silencio.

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
| Selectores | `.clase`, `Componente` y `:active` `:disabled` `:focus` `:checked`. Sin anidar |
| Orden | Componente, clase, estado y al final `style("...")` |
| Tamaño | `width` `height` `min-*` `max-*` `padding` `margin` `gap` |
| Flex | `flex-grow` `flex-wrap` `align-items` `align-self` `justify-content` |
| Aspecto | `background` `color` `border` `border-radius` `box-shadow` `opacity` `transform` `object-fit` |
| Texto | `font-size` `font-weight` `line-height` `text-align` `text-decoration` |
| Movimiento | `transition` en opacidad, transformación, colores y radio, con `ease`, `linear`, `cubic-bezier()` o `spring(rigidez, freno)` |

El tema define `--primary`, `--on-primary`, `--background`, `--surface`, `--text`, `--muted`, `--border`, `--field` y `--danger`, en claro y oscuro. Cambia las que quieras.

## Cámara y más

Una línea por servicio. La respuesta llega en el hilo de la interfaz.

```java
Camera.takePhoto(photo -> picture.set(photo));
Gallery.pickPhoto(photo -> picture.set(photo));

Notifications.show("Pedido listo", "Pasa a recogerlo");
Notifications.after(Duration.ofHours(2), "Recordatorio", "Cerrar la caja");

Location.get(place -> showMap(place.latitude(), place.longitude()));
Share.text("Mira esto");
Links.open("tel:8095550100");
Clipboard.copy("ABC-123");
Vibration.tap();
```

En el simulador, la cámara abre un archivo, las notificaciones salen sobre el teléfono y los permisos se preguntan igual. En `roboj.properties`, `simulator.photo=foto.jpg` evita la ventana de archivos y `simulator.location=18.48,-69.93` fija la posición.

## Permisos

No hay que hacer nada. RoboJ mira tu código: si usa `Camera`, el permiso se declara en cada plataforma y se pide la primera vez. Si dejas de usarla, desaparece. Si el usuario dice que no, RoboJ se lo explica y le ofrece abrir los ajustes.

Lo único opcional es el motivo que muestra iOS, que Apple revisa:

```properties
camera=Para fotografiar tus productos.
location=Para encontrar la shop más cercana.
```

## Guardar datos

```java
Signal<String> name = Storage.signal("nombre", "");       // se guarda solo
Signal<Boolean> alerts = Storage.signal("avisos", true);

ListSignal<Task> tasks = Storage.list("tareas", Task::encode, Task::decode);

Storage.write("foto-1", photo.data());
byte[] data = Storage.read("foto-1");
```

Los datos son privados de la app, pero no están cifrados: no guardes contraseñas.

## Red y segundo plano

```java
Http.get("https://api.example.com/products",
    body -> products.set(parse(body)),
    error -> toast("Sin conexión"));

Tasks.run(() -> heavyWork(), result -> show(result), error -> toast(error.getMessage()));
```

Los tipos sellados dejan claros los estados de carga, y el compilador avisa si olvidas uno:

```java
new Dynamic(() -> switch (state.get()) {
    case Loading() -> new Spinner();
    case Failed(var reason) -> new Text(reason);
    case Ready(var user) -> new Profile(user);
})
```

## Pruebas

`roboj test` corre tu app contra un teléfono en memoria. Cada método de una clase `*Test` en `test/` es una prueba.

```java
class ProductsTest {
    private final AppTester app = new AppTester(new Tienda());

    void createsAProduct() {
        app.tap("Agregar producto");
        app.tap("Nombre");
        app.type("Arroz");
        app.tap("Guardar");
        assert app.shows("Arroz");
    }
}
```

`app.phone` decide cómo se comporta el teléfono: `phone.nextPhoto`, `phone.denied.add("camera")`, `phone.position`; y registra lo que hizo la app en `phone.notifications`, `phone.shared` y `phone.stored`.

## En el teléfono

```bash
roboj check          # ¿usas algo que los teléfonos no tienen?
roboj run android    # necesita Android Studio o su SDK
roboj run ios        # necesita una Mac con Xcode
```

¿Sin Mac? El flujo de `.github/workflows/roboj.yml` compila ambas apps en GitHub y las abre en simuladores. Para publicar, abre `android/` en Android Studio, o corre `./gradlew createIPA` en `ios/` con tu certificado de Apple.

## Java 25 en los teléfonos

Los teléfonos no ejecutan Java 25, así que RoboJ convierte las clases compiladas antes de dárselas a D8 (Android) y a [MobiVM](https://mobivm.github.io) (iOS). Los records pasan a ser clases normales y los switch con patrones, comparaciones. Los métodos recientes, como `isBlank`, `toList`, `getFirst` o `Math.clamp`, se cambian por equivalentes.

Lo que no se puede convertir, como los virtual threads o `HttpClient`, se avisa con su archivo y línea:

```
HomeScreen.java:18  Thread.ofVirtual() no está disponible en los teléfonos. Usa Tasks.run(...).
```

## Arquitectura

El núcleo solo conoce interfaces. Cada plataforma las implementa, y nada más en RoboJ sabe en cuál está corriendo.

| Interfaz | Qué hace |
|---|---|
| `Platform` | Reúne a todas las demás |
| `Canvas` | Dibuja formas, texto e imágenes |
| `Window`, `Texts`, `Images`, `Resources` | Superficie, medida del texto, imágenes, archivos |
| `TextInput` | Edición de texto nativa |
| `Camera`, `Gallery`, `Notifications`, `Location`, `Storage`, `Share`, `Links`, `Clipboard`, `Vibration` | Servicios del teléfono |

| Implementación | Dónde |
|---|---|
| Android | `phones/android`, sobre el Canvas del sistema, que es Skia |
| iOS | `phones/ios`, sobre Core Graphics con MobiVM |
| Escritorio | `desktop/`, sobre Java2D |
| Pruebas | `core/src/roboj/testing`, en memoria |

## VS Code

Abre el proyecto y acepta las extensiones de Java recomendadas. F5 inicia el simulador, con puntos de interrupción. Las tareas *RoboJ: Android* y *RoboJ: iOS* compilan para cada teléfono.

## Estado del proyecto

RoboJ es experimental. Cada cambio se compila para ambas plataformas, se abre en un emulador de Android y en un simulador de iPhone, y sus capturas quedan en la [rama screenshots](https://github.com/zerh/roboj/tree/screenshots). Todavía falta probarlo en muchos teléfonos reales.

Aún no hay: mapas, video, páginas web dentro de la app, notificaciones desde un servidor, compras, texto con formato ni gestos con más de un dedo.
