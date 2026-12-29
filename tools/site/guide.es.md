# Empieza aquí

## Qué es RoboJ

RoboJ es un framework para hacer apps de iPhone y Android en Java. Escribes una sola app, la ves en tu computadora en un teléfono simulado que se recarga al guardar, y la compilas para los dos sistemas.

Cuatro ideas explican casi todo:

- **La interfaz es código Java.** No hay XML ni un segundo lenguaje. Una pantalla es una clase y un botón es un objeto.
- **El estado actualiza la pantalla.** Cambias un valor y lo que lo muestra se vuelve a dibujar. No hace falta buscar una etiqueta para cambiar su texto.
- **RoboJ dibuja cada componente.** Por eso la app se ve igual en ambos teléfonos, y por eso tu escritorio muestra lo que vas a obtener. Para escribir, pedir permisos, usar la cámara y leer la pantalla en voz alta usa lo propio de cada sistema.
- **El aspecto vive en `styles.css`.** Es un subconjunto de CSS, que informa un error cuando algo está mal escrito.

RoboJ es para desarrolladores Java. Esta guía da por hecho que conoces el lenguaje y trabajas con soltura con interfaces, genéricos, records y lambdas. No da por hecho que hayas hecho antes una app para teléfonos.

RoboJ es nuevo y experimental. [Estado del proyecto](#estado-del-proyecto) dice qué se ha probado y qué falta.

## Instalar

Necesitas un JDK, versión 21 o posterior. RoboJ soporta hasta Java 25 y usa el que ya tienes. Para ver cuál es, ejecuta `java -version`.

En macOS y Linux:

```=
```

En Windows, en PowerShell:

```=
```

Abre una terminal nueva y crea tu primer proyecto:

```=
```

Se abre una ventana con un teléfono y un contador. Esa es tu app en ejecución.

RoboJ vive en `~/.roboj`. `roboj update` trae la última versión. Para desinstalarlo, borra esa carpeta.

Para el simulador de escritorio no necesitas nada más. Android Studio y Xcode vienen después, cuando quieras [abrir la app en un teléfono](#en-un-telefono).

## Tu primera app

En esta sección se construye una lista de compras en tres pasos. Deja `roboj dev` abierto para ver cada cambio al guardar.

### 1. Una pantalla

Crea `src/app/Groceries.java` con esto. Aquí no aparecen los imports: tu editor los agrega, y todos vienen de `roboj.ui`, `roboj.signal`, `roboj.data` y `roboj.device`.

```=
```

`Screen` es una pantalla completa. `title` pone la barra de arriba y `add` coloca los componentes debajo, uno tras otro. Un `Row` pone su contenido uno al lado del otro, y `grow()` le da al campo todo el espacio que no usa el botón.

Ahora haz que sea la primera pantalla de la app, en `src/app/Main.java`:

```=
```

### 2. Estado

La pantalla todavía no hace nada. Una lista necesita conservar datos, y para eso existen los signals:

```=
```

Esto es lo que ocurre cuando escribes "Leche" y tocas Agregar:

1. `bind(name)` conecta el campo con el signal, así que `name` ahora contiene "Leche".
2. El botón lee `name` para saber si debe estar activo. Como el valor cambió, el botón se activa.
3. `save()` agrega un elemento a `items`. La lista lee `items`, así que muestra una fila más.
4. `name.set("")` vacía el campo, y el botón se desactiva de nuevo.

En ningún momento se actualizó el botón o la lista de forma explícita. Ese es el principio de RoboJ: **el código cambia el estado y la pantalla lo refleja**.

`Item::id` es la clave de cada fila. Con ella, la lista identifica cada elemento cuando algo se mueve o desaparece, así que debe ser distinta para cada uno.

### 3. Terminarla

Una lista útil permite marcar elementos, quitarlos y conservarlos al cerrar la app:

```=
```

Estos son los cambios:

- `Storage.list` reemplaza a `listSignal`. Es el mismo tipo de lista, pero se guarda sola en el teléfono. `encode` y `decode` dicen cómo escribir un elemento como texto y cómo volver a leerlo.
- `row(item)` es un método normal que devuelve un componente. Cuando una pantalla crezca, divídela en métodos como este o en [tus propios componentes](#tus-propios-componentes).
- Al tocar una fila, se reemplaza el elemento por una copia con `done` cambiado. Un `record` no se puede modificar, y eso es una ventaja: al reemplazarlo, la lista detecta el cambio.
- `label("Quitar")` es lo que dice un lector de pantalla, porque el botón solo tiene un icono.
- `.card:active` en los estilos es la tarjeta mientras se toca.

Una prueba puede usar la app como lo haría un usuario. Escribe esto en `test/app/GroceriesTest.java` y ejecuta `roboj test`:

```=
```

Con esto la app está completa. El resto de la guía explica cada parte y se puede leer en cualquier orden.

## Tu proyecto

```
my-app/
  roboj.properties     nombre, id, versión, clase principal
  src/                 tu código Java
  test/                tus pruebas
  res/                 styles.css, imágenes, icon.png
  lib/                 tus librerías, y roboj.jar para que el proyecto no necesite nada instalado
  android/  ios/       se generan la primera vez que compilas para cada teléfono
```

`roboj.properties` describe la app. Para empezar necesitas estas cuatro líneas:

```=
```

Esto es todo lo que acepta:

| | |
|---|---|
| `name` | El nombre debajo del icono |
| `id` | Identifica tu app en las dos tiendas. Elígelo antes de publicar, porque después no se puede cambiar |
| `version` | La que ven los usuarios. Solo se usa [la primera vez](#publicar) |
| `main` | La clase que extiende `App` |
| `camera` | Para qué quiere la app la cámara. El iPhone lo muestra al [pedir el permiso](#permisos) |
| `biometrics` | Para qué usa Face ID |
| `location` | Para qué quiere la ubicación |
| `simulator.photo` | La foto que devuelve la cámara en [el simulador](#el-simulador) |
| `simulator.location` | Dónde se encuentra el teléfono simulado: latitud y longitud, separadas por una coma |

Los nombres de la izquierda van siempre en inglés, como el código. `name`, `camera` y `location` son textos que ve el usuario, así que puedes escribirlos en cada idioma agregando su código:

```=
```

La línea sin idioma se usa en todos los demás, por lo que conviene escribirla en inglés. Guarda el archivo en UTF-8.

Para el icono, pon una imagen cuadrada de 1024 × 1024 en `res/icon.png`. RoboJ hace los que necesita cada sistema.

`android/` e `ios/` son proyectos normales y son tuyos: puedes editarlos. Cuando vuelves a compilar, RoboJ solo reescribe el código de la app, los recursos, el icono, los bloques marcados `roboj:permissions` y `roboj:links` y sus propias clases, en `java/roboj`. Si habías cambiado una de ellas, la tuya queda al lado con `.old` al final.

### La carpeta res

`res/` tiene los archivos que no son código y viajan dentro de la app: están en el teléfono desde que se instala, sin internet. En Java escribes su ruta sin `res/`:

```
res/
  styles.css             el aspecto de la app
  icon.png               el icono
  texts.properties       los textos, si la app tiene varios idiomas
  logo.png               new Image("logo.png", "Logo")
  photos/house.jpg       new Image("photos/house.jpg", "Casa")
  santiago.mbtiles       new MbTiles("santiago.mbtiles")
```

Todo lo que hay ahí suma al tamaño de la app, y la app solo puede leerlo. Lo que guarda o descarga va en [`Files`](#archivos).

## El simulador

Se abre con `roboj dev`. Cada vez que guardas, compila, recarga y conserva lo que estabas haciendo: la pantalla abierta, el texto que escribiste y tus signals. Si solo cambió `styles.css`, el aspecto nuevo aparece sin reiniciar nada.

Si el código no compila, el error sale en el teléfono con su archivo y su línea, y debajo sigue la última versión que funcionaba.

| | |
|---|---|
| Rueda o arrastrar | Desplazarse |
| Arrastrar desde el borde izquierdo | Volver, como en iOS |
| `Esc` | Cerrar o volver |
| `Ctrl/Cmd + D` | Modo oscuro |
| `Ctrl/Cmd + T` | Girar el teléfono |
| `Ctrl/Cmd + I` | Inspeccionar componentes |
| `Ctrl/Cmd + ,` | Ajustes del teléfono |
| `Ctrl/Cmd + M` | Menos movimiento, como en los ajustes de accesibilidad |
| `Ctrl/Cmd + B` | Salir de la app, y volver |
| `Ctrl/Cmd + R` | Reiniciar sin conservar el estado |

El menú de arriba cambia el dispositivo: iPhone, Android o tableta. Los botones que están al lado hacen lo mismo que los atajos.

### Ajustes del teléfono

Este panel cambia lo que la app no controla, para comprobar que está preparada:

| | |
|---|---|
| Color | El cuerpo del teléfono: negro (*Black*), plateado (*Silver*) o azul (*Blue*) |
| Language | La app empieza de nuevo en ese idioma, como en un teléfono. Incluye los de tus [archivos de textos](#idiomas-mas-idiomas) |
| Text size | El tamaño de letra que el usuario elige en su teléfono, hasta el doble del normal |
| State | En pantalla (*On screen*), tapada por algo del teléfono (*Covered*) o en segundo plano (*In the background*). Es lo que dice [`AppState`](#cuando-el-usuario-sale-de-la-app). Un toque en el teléfono vuelve a la app |
| Connection | Normal, lenta (*Slow*) o sin internet (*No internet*). Afecta a `Http`, las imágenes, los mapas y los sockets. Sin internet, las conexiones abiertas se cortan |
| Fake answers | Si los servidores responden lo que escribiste en [`responses.http`](#red-respuestas-sin-un-servidor) |
| Battery | Cuánta queda, y si está cargando (*Charging*). La del teléfono cambia con ella |
| Bluetooth | Encendido (*On*), apagado (*Off*) o sin permiso (*Not allowed*), y qué [aparatos](#bluetooth) hay cerca. *Lose the connection* es como si se alejaran |
| Permissions | Preguntar (*Ask*), permitir (*Allow*) o negar (*Deny*) la cámara, la ubicación y las notificaciones |
| Place | Dónde se encuentra el teléfono: latitud y longitud |

Mientras la app sigue la ubicación con [`Location.watch`](#ubicacion), las flechas del teclado mueven el teléfono 10 metros, o 100 con `Shift`.

### Inspector

El inspector explica el aspecto de cada componente. Actívalo y haz clic en el teléfono. El panel muestra el componente y los que lo contienen, su tamaño, su posición y sus estilos. Cada estilo indica dónde se escribió, con la línea de `styles.css`. Mientras tanto, la app no recibe los clics.

### Servicios del teléfono

La cámara abre un archivo, las notificaciones aparecen sobre el teléfono y los permisos se piden como en uno real. Dos líneas en `roboj.properties` indican la foto y la ubicación inicial:

```=
```

Lo que la app guarda va a `build/data`. Borra esa carpeta para empezar como un usuario nuevo.

# Lo básico

## Pantallas

Una pantalla es una clase que extiende `Screen`. Todo lo que muestra se agrega en el constructor.

```=
```

`navigate(screen)` abre una pantalla encima de esta, y `back()` vuelve. RoboJ agrega el botón de volver, el gesto desde el borde en iOS y el botón del sistema en Android.

**Para enviarle datos a una pantalla**, usa su constructor, como el `42` de arriba. **Para recibir algo de vuelta**, pásale una función o un signal:

```=
```

La pantalla anterior conserva su estado hasta que vuelves. `toast("Guardado")` muestra un mensaje corto abajo.

Una pantalla no se desplaza sola. Si su contenido puede ser más alto que el teléfono, ponlo en un `ScrollView`, o usa un `ListView`, que ya se desplaza.

### Botones en el título

`actions` los pone a la derecha del título:

```=
```

Se recomienda usar uno o dos, con icono. Incluye siempre un `label`, porque un lector de pantalla no puede interpretar el icono.

## Estado

Un `Signal` contiene un valor y registra quién lo lee. Cuando el valor cambia, esos lectores se actualizan.

```=
```

La diferencia entre el primer `Text` y el último es lo más importante de esta guía. Con `() -> ...`, RoboJ puede volver a ejecutar tu código cuando `count` cambia. Sin la lambda, Java calcula el texto una sola vez y pasa un valor fijo.

La regla es: **si puede cambiar, escríbelo como lambda**. Sirve para un texto, para `visible`, `enabled`, `style` y `addClass`, y para el contenido de un `Dynamic`.

| | |
|---|---|
| `signal(valor)` | Un valor: `get()`, `set(v)`, `update(viejo -> nuevo)` |
| `listSignal(...)` | Una lista: `add`, `remove`, `replace(viejo, nuevo)`, `removeIf`, `set`, `clear` |
| `computed(() -> ...)` | Un valor que sale de otros, recalculado solo cuando hace falta |
| `peek()` | Lee sin seguir los cambios posteriores |
| `Reactive.batch(() -> ...)` | Varios cambios, una sola actualización |

`computed` evita sincronizar dos valores a mano:

```=
```

Para hacer algo cuando un valor cambia, en vez de mostrarlo, una pantalla o un componente tuyo tiene `bind`. Corre ahora y con cada valor nuevo, hasta que la pantalla se cierra:

```=
```

Cuando depende de varios, quita la primera parte. Corre otra vez cuando cambia cualquiera de los signals que lee:

```=
```

**Reemplaza, no modifiques.** RoboJ detecta que un signal recibe otro valor, no que algo cambia dentro de un objeto. Los records facilitan este patrón:

```=
```

**Dónde poner el estado.** Si lo usa una sola pantalla, hazlo un campo privado de esa pantalla. Si lo usan varias, ponlo en una clase con campos estáticos, como esta:

```=
```

Cambia los signals solo en el hilo de la interfaz, que es donde ya corren tus botones y lambdas. Desde otro hilo, usa `Tasks.run` o `Tasks.ui`, que se explican en [Trabajo en segundo plano](#trabajo-en-segundo-plano).

## Distribución

La distribución se basa en dos contenedores. `Row` coloca su contenido en horizontal y `Column` en vertical. Combinados permiten construir cualquier diseño.

```=
```

- **`grow()`** toma el espacio que sobra. Si dos componentes crecen, se lo reparten.
- **`gap`** es el espacio entre los contenidos de un contenedor. `padding` es el espacio dentro de sus bordes, y `margin` el que hay alrededor.
- **`justify-content`** reparte el contenido a lo largo del contenedor: `flex-start`, `center`, `flex-end`, `space-between` o `space-around`.
- **`align-items`** lo alinea en el otro sentido: `stretch`, `flex-start`, `center` o `flex-end`. Una fila empieza con `center` y una columna con `stretch`. `align-self` lo cambia para un solo componente.
- **`flex-wrap: wrap`** deja que una fila siga en otra línea cuando se queda sin espacio.

Los tamaños van en puntos, iguales en todos los teléfonos: un dedo necesita unos 44. Puedes escribir `width: 120`, o `width: 50%` del contenedor. Lo que no tiene tamaño toma el que necesita su contenido.

Para centrar algo en toda la pantalla:

```=
```

### Superponer componentes

`Stack` pone componentes sobre el primero, que es el que decide el tamaño:

```=
```

Los lugares son las cuatro esquinas, el centro de cada lado, `CENTER`, y `FILL`, que lo cubre todo. `margin` los separa del borde, y uno negativo los saca un poco, como el contador sobre un icono.

También es la forma de hacer que un botón flote sobre una lista. Hay uno en [los ejemplos](../examples/#floating).

Si un archivo también importa `java.util.*`, agrega `import roboj.ui.Stack;`, porque Java tiene otra clase con ese nombre.

## Estilos

El aspecto de la app está en `res/styles.css`. Este es el mismo Java, sin ese archivo y con él:

```=
```

Su código está en [los ejemplos](../examples/#labels), con doce pantallas más para copiar. Hay tres formas de elegir a qué le das estilo:

```=
```

Cuando dos reglas dan la misma propiedad, gana la que viene después en este orden: componente, clase, estado y, al final, `style("...")` en Java. Si son del mismo tipo, gana la última escrita. No existen otras reglas de prioridad.

Es un subconjunto de CSS, por diseño. Lo que no esté en [esta lista](#estilos-todas-las-propiedades) da un error con su línea y, si parece un error de escritura, una sugerencia. Ninguna propiedad se ignora sin aviso.

### Colores y modo oscuro

RoboJ trae un tema hecho de variables, y todos sus componentes las usan. Cambia una variable y toda la app la sigue. Dentro de `@media (prefers-color-scheme: dark)` van los valores del modo oscuro.

```=
```

| | |
|---|---|
| `--primary`, `--on-primary` | Botones y lo que está activo, y el texto que va encima |
| `--background` | El fondo de la pantalla |
| `--surface` | Tarjetas, menús y diálogos |
| `--field` | Campos de texto |
| `--text`, `--muted` | Texto principal y texto secundario |
| `--border` | Líneas |
| `--danger` | Borrar y errores |

Si usas estas variables en vez de colores fijos, el modo oscuro funciona sin trabajo adicional. También puedes crear las tuyas: `--sale: #f97316`.

`Button` tiene dos variantes listas: `.addClass("secondary")` y `.addClass("danger")`.

### Cambiar el tema mientras corre

`Theme` cambia una variable en toda la app a la vez. Sirve para el color que elige el usuario, o para una misma app con la marca de varios clientes:

```=
```

La variable tiene que existir, y un color mal escrito es un error que no cambia nada. `Theme.reset()` vuelve a los valores de `styles.css`, y `Theme.isDark()` dice cuál está puesto y se lee como un signal.

Dura hasta que se cierra la app. Para recordarlo, guárdalo y ponlo otra vez al empezar:

```=
```

### Tamaño de letra

El usuario puede elegir una letra más grande en los ajustes de su teléfono, y RoboJ la respeta: cada `font-size` crece en la misma proporción, y también la altura de los botones y los campos. En tus componentes, evita un `height` fijo si contienen texto, y usa `min-height` en su lugar. Compruébalo con *Text size*, en los [ajustes del simulador](#el-simulador-ajustes-del-telefono).

### Todas las propiedades

Los números son puntos, y `px` significa lo mismo: `16` y `16px`. Solo `width` y `height` aceptan porcentajes, del espacio que da el padre. No hay `rem`, `em` ni `vh`.

| | |
|---|---|
| `width` `height` | `120` o `50%` |
| `min-width` `max-width` `min-height` `max-height` | `120` |
| `padding` | `16`, o `8 16` para vertical y horizontal, o `8 16 12 16`: arriba, derecha, abajo, izquierda. También `padding-top` y los demás lados |
| `margin` | Igual, y puede ser negativo para ponerse sobre un vecino. No hay `auto`: usa `align-self` |
| `gap` | `12`, entre los contenidos de un `Row`, un `Column` o una lista |
| `aspect-ratio` | `16 / 9` o `1`: si se conoce un lado, el otro lo sigue. Para fotos, videos y cuadrados |
| `flex-grow` | `1` toma el espacio libre, igual que `grow()` |
| `flex-wrap` | `wrap` o `nowrap` |
| `justify-content` | `flex-start` `center` `flex-end` `space-between` `space-around` |
| `align-items` `align-self` | `stretch` `flex-start` `center` `flex-end` |
| `background` | Un color. Para una foto detrás de algo, usa `Image` |
| `color` | Del texto, de un icono, o de lo que se mueve en `ProgressBar` y `Spinner` |
| `border` | `1px solid #e2e8f0`, en los cuatro lados, o `none`. También `border-width` y `border-color` |
| `border-radius` | `12`, igual en las cuatro esquinas. La mitad del lado hace un círculo |
| `box-shadow` | `0 6 20 rgba(0, 0, 0, 0.12)`: cuánto a la derecha, cuánto abajo, desenfoque y color. O `none` |
| `opacity` | De `0` a `1` |
| `transform` | `translate(8, 4)` `translateX(8)` `translateY(8)` `scale(1.1)` `rotate(15deg)`. Puedes escribir varios |
| `object-fit` | En un `Image`: `cover` llena y recorta, `contain` la muestra entera |
| `font-size` | `16` |
| `font-weight` | `400` o `normal`, `600`, y `700` o `bold`. Los demás usan el más cercano |
| `line-height` | `1.4` veces el tamaño del texto. No lleva unidad |
| `text-align` | `left` `center` `right` |
| `text-decoration` | `none` `underline` `line-through` |
| `transition` `animation` | Consulta [Animaciones](#animaciones) |

**Los colores** se escriben `#0f766e`, `#0a7`, `#0f766e80` con la opacidad al final, `rgb(15, 118, 110)` o `rgba(15, 118, 110, 0.5)`. También hay algunos nombres: `transparent`, `white`, `black`, `red`, `orange`, `yellow`, `green`, `blue`, `purple` y `gray`.

### Diferencias con el CSS de la web

- **Nada se hereda.** Un `color` en un `Column` no llega a los textos que tiene dentro. Ponle la clase al `Text`.
- No hay `display`, `position`, `float` ni `grid`. Todo es `Row` y `Column`, y [`Stack`](#distribucion-superponer-componentes) cuando un componente va encima de otro.
- No hay `:hover`, porque una pantalla táctil no tiene puntero. Usa `:active`.
- Los selectores no se combinan: `.card .title` y `.card.big` no existen. Dale a cada cosa su propia clase. Dos clases en el mismo componente sí funcionan: `addClass("label", "paid")`.
- Todavía no hay degradados, desenfoque ni fuentes propias.

### Personalizar los componentes incluidos

Los componentes que incluye RoboJ también tienen nombre y aceptan estilos:

| | |
|---|---|
| `Header`, `HeaderTitle` | La barra de arriba y su título |
| `Tab`, `.tab-on`, `.tab-bar` | Una pestaña, la que está abierta y la barra |
| `.side-menu`, `.menu-item`, `.menu-item-on`, `.menu-badge` | El menú lateral y su contador |
| `Dialog`, `.dialog-title`, `Sheet`, `.option` | Los diálogos, y los paneles que suben desde abajo, como el de las opciones de un `Select` |
| `.calendar-day`, `.calendar-today`, `.calendar-chosen` | El calendario |
| `.swipe-left`, `.swipe-right` | Debajo de una fila que se desliza |
| `.map-credits`, `.map-credit`, `.map-location`, `.map-offline` | Sobre un [mapa](#mapas) |

```=
```

## Animaciones

Hay tres herramientas, de la más simple a la más flexible.

**`visible` con un movimiento**, para algo que aparece y desaparece:

```=
```

Las opciones son `FADE`, `SCALE`, `SLIDE` y `NONE`.

**`transition`**, para pasar suavemente de un estilo a otro cuando cambia una clase o un estado:

```=
```

```=
```

**`@keyframes`**, para un movimiento con varios pasos o que se repite:

```=
```

Cada porcentaje es un momento de la animación, y `from` y `to` son 0% y 100%. Si no los pones, sale del estilo propio del componente y vuelve a él, como arriba. Después `animation` la pone en marcha. El nombre y la duración son obligatorios, y lo demás es opcional:

| | |
|---|---|
| `breathe` | El nombre de los `@keyframes` |
| `1400ms` | Cuánto dura cada vuelta |
| `ease-in-out` | La curva: `linear`, `ease`, `ease-in`, `ease-out`, `ease-in-out`, `cubic-bezier()` o `spring(rigidez, freno)` |
| `200ms` | Un segundo tiempo es la espera antes de empezar |
| `3`, `infinite` | Cuántas veces. Una, si no lo dices |
| `alternate` | Alterna el sentido en cada vuelta |
| `forwards`, `backwards`, `both` | Conserva el último paso al terminar, muestra el primero durante la espera, o las dos cosas |

Una animación empieza cuando se aplica su clase. Esta sacude un campo cuando la contraseña es incorrecta:

```=
```

```=
```

Puedes mover `opacity`, `transform`, `background`, `color`, `border-color` y `border-radius`. `transform` acepta `translate`, `translateX`, `translateY`, `scale` y `rotate`. Ninguna cambia de lugar a los vecinos.

RoboJ detiene las animaciones que se repiten mientras están fuera de la pantalla. Si el usuario activó la reducción de movimiento en el teléfono, los `@keyframes` no corren y solo queda el estilo final. Pruébalo en el simulador con `Ctrl/Cmd + M`.

## Estructura de la app

La mayoría de las apps tienen unas pocas secciones principales. `AppLayout` ofrece esa estructura: pestañas abajo en un teléfono, un menú lateral fijo en una tableta, y uno desplegable cuando hay más de cinco secciones.

```=
```

Devuélvelo en `start()` en lugar de una pantalla. `ProductsScreen::new` significa "créala cuando haga falta": cada sección se crea la primera vez que se abre, y después conserva su estado.

`badge` muestra un número sobre el icono, y lo oculta en cero. `useDrawer()` usa el menú lateral también en teléfonos. Para cambiar de sección desde el código, guarda el `Tab` en un campo y llama a `select(tab)`.

# Construye la interfaz

## Componentes

```=
```

Cada uno tiene su página, con ejemplos, estilos y errores comunes.

COMPONENTS

También hay [mapas](#mapas), [video](#video) y [diálogos](#dialogos), y puedes crear [los tuyos](#tus-propios-componentes).

### Lo que tienen en común

Todos aceptan estos métodos, que devuelven el componente para que puedas encadenarlos:

```=
```

## Listas

```=
```

Recibe tres cosas:

1. **Los datos.** Un `ListSignal`, un `computed` o cualquier lambda que devuelva una lista.
2. **La clave**, que debe ser distinta para cada elemento. Un id es ideal, y un nombre que se pueda repetir no sirve.
3. **La fila**: cómo se dibuja un elemento.

Solo existen las filas que se ven, así que mil se desplazan igual que diez. Cuando la lista cambia, las filas se deslizan a su nuevo lugar.

Para buscar u ordenar, no modifiques la lista original. Muestra una calculada:

```=
```

Una fila solo se crea de nuevo cuando cambia su elemento. Si algo en ella depende de otro signal, escríbelo como lambda: `new Text(() -> p.price() * rate.get() + " DOP")`.

Para una lista vacía, agrega un mensaje con `visible(() -> products.get().isEmpty())`, como en [tu primera app](#tu-primera-app).

Una lista también tiene acciones [al deslizar una fila](@listview#deslizar-una-fila), [se actualiza al deslizar hacia abajo](@listview#deslizar-para-actualizar) y puede tener [títulos de sección](@listview#con-titulos-de-seccion).

## Formularios

`bind` conecta un campo y un signal en las dos direcciones: escribir cambia el signal, y cambiar el signal cambia el campo.

```=
```

El botón es un buen ejemplo de validación sin código extra: está activo mientras la condición se cumple. Para explicar qué falta, agrega un texto que aparezca solo cuando haga falta:

```=
```

Detalles útiles:

- `keyboard(...)` elige el adecuado: `TEXT`, `NUMBER`, `EMAIL`, `PHONE` o `URL`.
- `password()` oculta lo que se escribe y agrega un ojo para verlo, y `onSubmit(...)` corre con el Enter del teclado.
- Si las opciones no son texto, dile a `Select` cómo escribirlas: `.show(Category::name)`.
- Los campos siempre contienen texto. Para obtener un número, usa `Integer.parseInt(text)` y contempla el caso de un texto que no sea un número.

En un teléfono, RoboJ usa el campo del propio sistema mientras escribes, con su teclado, su autocorrección y su dictado. El teclado nunca tapa el campo activo si está dentro de un `ScrollView`.

## Contenido que cambia

`visible` muestra u oculta algo que siempre existe. `Dynamic` construye una cosa distinta según el estado. Es la herramienta adecuada para una pantalla que carga:

```=
```

El tipo es `sealed`, así que Java conoce todos los casos. Si mañana agregas `Empty` y olvidas dibujarlo, la app no compila. Así el error aparece al compilar y no en un teléfono.

## Diálogos

```=
```

Ninguno detiene el código: lo que va dentro de la lambda corre después, cuando el usuario responde. Si cancela, no corre nada.

Para algo tuyo, llena un diálogo con componentes:

```=
```

Para elegir sin salir de la pantalla, un `Sheet` sube desde abajo, cerca del pulgar. Recibe lo mismo que un diálogo:

```=
```

Es tan alto como lo que lleva dentro, y lo que no cabe se desliza. Se cierra arrastrándolo hacia abajo, tocando fuera, con el botón de volver de Android o con `close()`. El panel de `Dialog.choose` es uno de estos. Para lo que necesita una respuesta, como un nombre o una confirmación, usa un `Dialog`.

Un mensaje corto abajo es `toast("...")`. Puede tener un botón, y entonces se queda cinco segundos:

```=
```

## Tus propios componentes

Cuando una combinación de componentes se repite, conviene convertirla en un componente propio. Extiende `Composite` y di qué muestra con `content(...)`:

```=
```

Lo usas como cualquier otro, y en `styles.css` tiene su propio nombre: `Counter { padding: 12 }`.

```=
```

Su contenido es privado. El código que usa `Counter` no puede modificarlo: solo puede llamar los métodos que tú definas. Así puedes cambiarlo después sin afectar otras pantallas.

Observa que recibe el signal y no un número. Eso permite al componente cambiar un valor que pertenece a la pantalla.

Las pantallas y tus propios componentes también tienen esto:

| | |
|---|---|
| `onMount()` | Corre cuando entra en la app: iniciar un reloj, cargar datos |
| `onUnmount()` | Corre cuando sale: detén lo que iniciaste |
| `bind(signal, valor -> ...)` | Corre ahora, y otra vez cuando ese signal tiene otro valor |
| `bind(() -> ...)` | Corre ahora, y otra vez cuando cambia cualquier signal que lee |
| `navigate` `back` `toast` | Como en cualquier pantalla |
| `platform()` | `IOS`, `ANDROID` o `DESKTOP`, para los casos en que haga falta distinguirlos |

## Dibujos en SVG

Un archivo `.svg` de `res/` se ve nítido a cualquier tamaño, e igual en los dos teléfonos:

```=
```

- Con solo `width` o `height`, conserva sus proporciones. Lo que el archivo dibuja con `currentColor` toma el `color` de los estilos.
- `Svg.read(texto)` lee uno que no está en `res/`.

Una hoja es un solo archivo con muchos dibujos, como las piezas de un juego. `SvgSheet` pide cada uno por el `id` de su grupo o de su trazo, así que en el archivo pueden cambiar de lugar. En Figma y en Inkscape, el `id` es el nombre de la capa. Deja cada dibujo en su propio cuadro: RoboJ sabe cuál es por dónde está su centro, y lo entrega como si ese cuadro fuera el primero. `get` lo da con sus colores, y `path` solo el trazo, para elegir el color en Java.

Dibuja formas, trazos, grupos, transformaciones, colores planos y opacidad. No dibuja degradados, texto, filtros, máscaras ni `<style>`: convierte el texto en trazos al exportar. `roboj check` dice qué archivos tienen algo que no se verá.

## Idiomas

Una app empieza en el idioma del teléfono, y el usuario puede elegir otro. Para dos idiomas basta con un método tuyo:

```=
```

`Language.set` cambia al momento todo lo que está escrito con una lambda, y se recuerda la próxima vez que se abre la app. También cambian las fechas, el calendario y los textos de RoboJ, como "Cancelar". RoboJ tiene los suyos en inglés y español, y usa el inglés en los demás.

Lo que está escrito sin lambda, como `new Text(say(...))`, se queda como estaba hasta que la pantalla se abre otra vez.

### Más idiomas

A partir de tres, los textos están mejor en archivos. `res/texts.properties` tiene los de todos, y al lado va uno por cada idioma, con su código:

```=
```

En Java los pides por su nombre. `{0}` y `{1}` son los valores que van después:

```=
```

Si un texto no está traducido, se usa el de `texts.properties`. `roboj check` te dice cuáles faltan en cada idioma. Para lo que cambia en un solo país puede haber otro archivo, como `texts.pt-BR.properties`, solo con las diferencias.

Este ejemplo permite que el usuario elija:

```=
```

| | |
|---|---|
| `Language.set("es")` | Lo cambia y lo recuerda |
| `Language.followPhone()` | Otra vez el del teléfono |
| `Language.is("es")` | Si es español, de cualquier país |
| `Language.current()` | Por ejemplo `es-DO` |
| `Language.say(nombre, valores...)` | Un texto de los archivos |

El nombre de la app y los motivos de los permisos los muestra el teléfono, siempre en su propio idioma. Se traducen en [`roboj.properties`](#tu-proyecto).

# Usa el teléfono

## Cámara y más

Cada servicio se usa con una línea. Cuando hay respuesta, tu lambda la recibe.

```=
```

Si el usuario cierra la cámara sin tomar una foto, tu lambda no corre. Si algo falla, RoboJ muestra un mensaje.

`Links.open` también abre `https:`, `mailto:` y direcciones de otras apps. `Notifications.after` funciona aunque la app esté cerrada.

## Permisos

Los permisos no requieren configuración. RoboJ analiza tu código: si usa `Camera`, declara el permiso en cada sistema y lo pide la primera vez. Si dejas de usarla, el permiso desaparece. Si el usuario lo rechaza, RoboJ le explica para qué se necesita y le ofrece abrir los ajustes.

Lo único que debes escribir es la razón que muestra iOS, porque Apple la revisa. Va en [`roboj.properties`](#tu-proyecto), y puede estar en varios idiomas:

```properties
camera=To take pictures of your products.
location=To find the nearest store.
location.es=Para encontrar la tienda más cercana.
```

## Cámara y códigos

[`Camera.takePhoto`](#camara-y-mas) abre la cámara del teléfono, y para una foto suele bastar. `CameraView` pone lo que ve la cámara dentro de tu pantalla, con tus propios botones, y lee códigos:

```=
```

- `onCode` lee códigos QR y los códigos de barras de los productos: EAN, UPC y Code 128. Mientras la cámara siga viendo el mismo, te avisa una sola vez.
- `front.set(true)` cambia a la cámara que mira a la persona, y `torch.set(true)` enciende la luz.
- `ready` es `true` cuando hay imagen, y `error` dice por qué no la hay.

En Android necesita dos librerías, CameraX y ZXing, y RoboJ las pone solo en las apps que usan `CameraView`. En iPhone, el sistema lo hace todo.

RoboJ pide el permiso cuando el componente aparece, y apaga la cámara cuando sale de la pantalla o cuando el usuario sale de la app. La razón es la misma `camera=` de los [permisos](#permisos). No confíes en lo que dice un código: compruébalo como cualquier texto que escribe un desconocido.

El simulador no tiene cámara. Un toque escribe el código que ve, y `takePhoto` da la foto de [la cámara simulada](#el-simulador-servicios-del-telefono).

## Huella y cara

```=
```

El teléfono muestra su propio diálogo y nunca le da la huella ni la cara a la app. `ok` es `false` si la persona cancela o no es reconocida. `available()` es `false` si el teléfono no lo tiene, si la persona no lo ha configurado, y antes de Android 10, así que deja otra forma de entrar, como una contraseña.

Confirma que quien tiene el teléfono es su dueño. No dice quién es, ni reemplaza la sesión con tu servidor. La razón de Face ID va en `roboj.properties`, como [las demás](#permisos): `biometrics=To open your account.`

En el simulador, un diálogo te deja elegir qué pasa.

## Ubicación

`Location.get` responde una vez. Para seguir el teléfono mientras se mueve, usa `Location.watch`, que llama a tu lambda cada vez y te da un `Watch` para detenerlo:

```=
```

Detenlo cuando la pantalla se cierre, porque el GPS consume batería. Una `Position` tiene `latitude()`, `longitude()` y `accuracy()`, el margen de error en metros.

Funciona mientras la app está abierta. RoboJ no sigue la ubicación en segundo plano.

## Batería

`Battery.percent()` y `Battery.charging()` se leen como signals, así que lo que los muestra cambia con ellos:

```=
```

Vale `Battery.UNKNOWN`, que es -1, donde el teléfono no lo dice, como en el simulador de iPhone de Xcode. Un iPhone cambia el número por pasos, así que puede ser un poco distinto del que se ve arriba.

## Bluetooth

`Bluetooth` habla con aparatos de bajo consumo, que son casi todos los nuevos: bandas, sensores, básculas, cerraduras, placas ESP32. Es nuevo, y falta probarlo con más aparatos.

```=
```

Un aparato tiene servicios, y cada uno tiene valores. Los del estándar tienen cuatro dígitos, como `180d` para el ritmo cardíaco, y cada fabricante tiene los suyos, que son más largos. Están en el manual del aparato, y apps como nRF Connect los muestran.

Tu lambda recibe los bytes tal como los mandó el aparato, igual en los dos teléfonos. El estándar, o el manual del aparato, dice qué es cada uno: en el ritmo cardíaco, el segundo son los latidos. `& 0xFF` hace falta porque un `byte` de Java va de -128 a 127.

| | |
|---|---|
| `Bluetooth.scan(servicio, encontrado)` | Busca los aparatos que tienen ese servicio. Sin `servicio`, todos |
| `device.name()` `device.strength()` | Se leen como signals, porque cambian. La fuerza va de unos -40, muy cerca, a -90 |
| `device.id()` | Para conectarse otro día sin buscarlo: `Device.connect(id, ...)`. Solo sirve en el mismo teléfono |
| `link.read(servicio, valor, listo)` | Lee un valor una vez |
| `link.write(servicio, valor, datos)` | Lo escribe |
| `link.listen(servicio, valor, cambio)` | Tu lambda corre cada vez que el aparato lo cambia |
| `link.onLost(accion)` `link.onProblem(accion)` | El aparato se alejó, o algo que pediste no funcionó |

Puedes pedir varias cosas seguidas, porque `Link` espera a que termine cada una. RoboJ pide el permiso, le avisa a la persona si el Bluetooth está apagado, y lo intenta otra vez cuando Android falla al conectar. La razón para iOS va en `roboj.properties`, como [las demás](#permisos): `bluetooth=To read your heart rate.` En Android 11 y anteriores, el permiso es el de la ubicación.

Funciona mientras la app está abierta. No es para audífonos, de los que se encarga el teléfono, ni para impresoras y módulos antiguos como el HC-05, que usan otro Bluetooth.

### Aparatos en el simulador

El simulador finge que hay cerca una banda y una lámpara. Para tener los tuyos, haz clic en *Edit them* en sus [ajustes](#el-simulador-ajustes-del-telefono). Crea `bluetooth.txt`, junto a `roboj.properties`, con esos dos de ejemplo:

```=
```

`every` cambia el valor solo, en milisegundos, y `###` separa los aparatos. El simulador lee el archivo cuando la app empieza, así que pulsa `Ctrl/Cmd + R` después de cambiarlo.

El archivo es solo para el simulador: no va dentro de la app, y los teléfonos no saben que existe. Puedes borrarlo cuando quieras, y vuelven la banda y la lámpara del ejemplo.

## Mapas

`MapView` es un mapa que se mueve con un dedo y se acerca con dos, o con dos toques rápidos. Se le indica qué lugar mostrar y de dónde obtener sus imágenes:

```=
```

- Un **marcador** es cualquier componente. El centro de su borde inferior queda sobre el lugar, como la punta de un alfiler. Puede tener `onTap`, estilos y animaciones, como todo lo demás.
- Si al marcador le das una lambda, sigue al signal: cuando `truck` cambia, el camión se mueve.
- Una **figura** es `Shape.line`, `Shape.area` o `Shape.circle`, que se mide en metros. Los colores se escriben como en `styles.css`, y `onTap` también funciona aquí.
- `fit` mueve el mapa para que se vean todos esos lugares.

Dentro de una lista, arrastrar sobre el mapa mueve el mapa. Deja algo de espacio al lado, para que se pueda desplazar la lista.

### De dónde salen las imágenes

Un mapa está hecho de imágenes cuadradas que se llaman tiles. Vienen de una dirección en la que RoboJ escribe el acercamiento y la posición:

```=
```

El segundo texto dice quién hizo el mapa, y siempre está en pantalla. Muchos mapas piden uno, como "© OpenStreetMap contributors". Escribe el que exija el tuyo.

El servidor de OpenStreetMap sirve para empezar y para apps pequeñas. Lo mantienen voluntarios, y [sus reglas](https://operations.osmfoundation.org/policies/tiles/) no permiten ni un uso intenso ni descargar zonas por adelantado. Para una app con muchos usuarios, contrata un proveedor de tiles o monta tu propio servidor de mapas: solo cambias la dirección. Hay muchas opciones, y estas son algunas:

| | Costo | En tu propio servidor |
|---|---|---|
| [OpenStreetMap](https://www.openstreetmap.org) | Gratis | Sí, con sus datos |
| [MapTiler](https://www.maptiler.com) | Gratis para empezar | Sí |
| [Stadia Maps](https://stadiamaps.com) | Gratis para empezar | Sí, pidiéndoselo |
| [Mapbox](https://www.mapbox.com) | Gratis para empezar | Sí, con otra licencia |
| [Thunderforest](https://www.thunderforest.com) | Gratis para empezar | No |

Cada uno tiene sus condiciones. Léelas antes de publicar tu app. La dirección tiene que dar imágenes, como `.png`, y no solo datos.

Si la dirección tiene `{r}`, RoboJ pide las imágenes más nítidas que ofrecen algunos proveedores. `dark(...)` recibe la dirección de otro mapa para el modo oscuro, y `zooms(0, 18)` dice qué acercamientos existen. Más cerca que eso, se agranda el último.

Las zonas ya vistas se guardan en el teléfono, hasta 60 MB por mapa, y siguen disponibles sin conexión. Si falta algo, el mapa avisa que no hay conexión y lo intenta otra vez solo.

### Sin conexión

Una dirección que no empieza con `https://` es una carpeta dentro de [`res/`](#tu-proyecto-la-carpeta-res), como en el ejemplo de arriba. Para una ciudad entera es más cómodo un solo archivo `.mbtiles`. Ponlo en `res/`, o deja que la app lo descargue en `Files`:

```=
```

Tiene que estar hecho de imágenes. Los vectoriales, de tipo `pbf`, no funcionan. El archivo se lee entero la primera vez, así que mantenlo por debajo de unos 50 MB. Comprueba que la licencia del mapa te permita distribuirlo.

Si tus tiles vienen de otro lugar, implementa `TileSource`. Es un solo método que recibe el acercamiento, `x` e `y`, y devuelve los bytes de la imagen.

### Ejemplo: descargar Punta Cana

El usuario descarga la zona una vez, con wifi, y después puede consultar el mapa sin internet.

**1. Crea el archivo en tu computadora.** Un programa como [QGIS](https://qgis.org), que es gratis, toma los datos de la zona, por ejemplo [los de Geofabrik](https://download.geofabrik.de/central-america/haiti-and-domrep.html), y crea `punta-cana.mbtiles` con *Generar teselas XYZ (MBTiles)*. Los acercamientos del 11 al 16 bastan para recorrer la zona a pie. Cada nivel adicional tiene cuatro veces más imágenes.

**2. Súbelo a tu servidor.**

**3. La app lo descarga y lo guarda en el teléfono:**

```=
```

No crees el archivo con las imágenes de un servidor ajeno, como el de OpenStreetMap: casi todos lo prohíben.

### La ubicación del teléfono

`location` dibuja el punto azul con su margen de error. La posición viene de [`Location.watch`](#ubicacion):

```=
```

### GeoJSON

GeoJSON es el formato habitual para rutas, barrios y listas de lugares. RoboJ lo entiende, pero no lee JSON por su cuenta: le pasas la función que convierte el texto en un `Map`, como la de [Gson](#red).

```=
```

`f.text("name")` es un dato de ese elemento.

### Lo demás

| | |
|---|---|
| `moveTo(lugar)` `moveTo(lugar, zoom)` | Va hasta ahí, con una animación |
| `fit(lugares)` | Los muestra todos |
| `center()` `zoom()` | Adónde está mirando |
| `zooms(min, max)` | Cuánto se puede acercar y alejar |
| `onTap(lugar -> ...)` | Se tocó el mapa, y no un marcador ni una figura con `onTap` |
| `onMove(() -> ...)` | Se movió |
| `shapes(() -> lista)` | Figuras que cambian con tus signals |
| `remove(figura)` `removeMarker(componente)` | Los quita |

El mapa no gira ni se inclina, y no calcula rutas ni busca direcciones. Para eso, consulta un servicio con `Http` y dibuja su respuesta.

## Sonido y música

Un sonido corto requiere una línea. No detiene la música que esté sonando, y respeta el interruptor de silencio:

```=
```

Para algo más largo, `Audio.open` te da un `Player`. Su estado son signals, así que los botones y un `Slider` lo siguen solos:

```=
```

| | |
|---|---|
| `play()` `pause()` `toggle()` | |
| `seek(30)` | Va al segundo 30 |
| `volume(0.5)` | De 0 a 1 |
| `playing()` | Un signal que dice si está sonando |
| `progress()` | De 0 a 1. Cambiarlo mueve el sonido, que es lo que hace el `Slider` |
| `position()` `duration()` | En segundos. La duración es 0 hasta que se conoce |
| `onEnd(() -> ...)` | Llegó al final |
| `close()` | Lo libera. Llámalo en `onUnmount` |

El sonido puede estar en `res/`, en `Files` o en una dirección `https://`. MP3, M4A y WAV funcionan en los dos teléfonos.

**Fuera de la app.** Normalmente el sonido se detiene cuando el usuario sale de la app. Con `background(new NowPlaying(titulo, artista))` sigue, también con el teléfono bloqueado, con sus controles en la pantalla de bloqueo. RoboJ declara lo que pide cada sistema. Si se detiene por una llamada, o porque desconectaron los audífonos, `playing()` lo refleja.

En el simulador, Java solo reproduce WAV. Lo demás avanza en silencio, como si durara tres minutos.

## Video

```=
```

Es el reproductor de cada teléfono, con sus controles, así que casi no aumenta el tamaño de la app. Toma todo el ancho, en 16:9 si no dices otra cosa. MP4 con H.264 funciona en todos lados, y también las transmisiones HLS, que terminan en `.m3u8`. `video.player()` te da el mismo `Player` que el sonido, mientras el video está en pantalla.

El teléfono lo dibuja encima de lo que dibuja RoboJ. Por eso se esconde solo mientras hay un diálogo o un menú abierto, y por eso no puedes ponerle nada encima con `Stack`. En el simulador ves un recuadro negro, y un toque abre el video afuera.

YouTube no ofrece el archivo de sus videos: ábrelos con `Links.open`.

## Páginas web

`WebView` es un componente que lleva dentro el navegador del teléfono: Chrome en Android y Safari en iPhone.

```=
```

- `new WebView("help.html")` abre una página de tu carpeta [`res/`](#tu-proyecto-la-carpeta-res), sin internet. `web.html("<h1>...")` muestra una que escribe tu código.
- `loading`, `title`, `address`, `canGoBack` y `error` son signals. Con `goBack()` y `reload()` puedes hacer tu propia barra.
- Los teléfonos solo abren direcciones `https`. Los enlaces como `tel:` o `mailto:` abren su propia app.
- Como el [video](#video), el teléfono la dibuja encima de lo demás: se esconde mientras hay un diálogo, y `Stack` no puede ponerle nada encima.

La app y una página tuya pueden hablarse. En la página, `roboj.send` le da un texto a la app. En la app, `run` ejecuta JavaScript en la página:

```=
```

```=
```

Usa `onMessage` solo con páginas de confianza, porque cualquier otra que se abra ahí también puede enviar. La página de pago de un banco no lo necesita: mira por dónde va con `address`.

El simulador no tiene navegador. Muestra la dirección, y un toque abre la página en el de tu computadora. Si la página pide fotos, el iPhone también necesita [las razones](#permisos) de la cámara en `ios/Info.plist.xml`.

## Cuando el usuario sale de la app

`AppState.now()` dice si el usuario está en tu app. Se lee como cualquier signal, y es igual en los dos teléfonos:

```=
```

| | |
|---|---|
| `ACTIVE` | Está en pantalla y recibe los toques. También cuando la app se abre |
| `COVERED` | Todavía se ve, pero tiene algo encima: una llamada, un permiso, las notificaciones |
| `HIDDEN` | El usuario pasó a otra app o bloqueó el teléfono |

Escribe solo los que necesites. `COVERED` no siempre llega antes de `HIDDEN`, así que nada importante debe depender de él.

**Guarda en `HIDDEN`.** Un iPhone detiene la app a los pocos segundos, y Android también puede hacerlo. Si necesitan la memoria, la cierran sin avisar nada más. Un [signal guardado](#guardar-datos) no necesita esto, porque se guarda solo.

**Carga otra vez en `ACTIVE`.** Pueden haber pasado horas, y las conexiones que estaban abiertas probablemente se cerraron.

También sirve para mostrar otra cosa, o junto con otros signals:

```=
```

En el simulador, `Ctrl/Cmd + B` sale de la app y vuelve.

### Terminar lo que ya empezó

Al salir de la app, `Background.finish` pide tiempo para terminar algo que ya había empezado:

```=
```

Es como [`Tasks.run`](#trabajo-en-segundo-plano), y funciona igual en los dos teléfonos: unos 30 segundos en un iPhone y un minuto en Android. No es para un trabajo largo ni para algo que se repite cada cierto tiempo, que RoboJ todavía no hace. Para la música está [`background`](#sonido-y-musica).

Algo que no termina por sí solo, como una conexión que tiene que seguir abierta, pide el tiempo cuando el usuario sale y lo devuelve cuando regresa:

```=
```

Cuando el tiempo se acaba, el teléfono detiene la app de todas formas.

## Links a tu app

Un link en una página, en un mensaje o en otra app puede abrir la tuya. Elige cómo empiezan los tuyos y escríbelo en `roboj.properties`:

```=
```

Ahora `shop://product/7` abre la app, y `App` lo recibe:

```=
```

Es igual si la app estaba cerrada o abierta: `start` siempre se llamó antes. Un link puede traer signos que no debería, como `irc://irc.libera.chat/##java`, y `URI` los da como se escribieron.

Si el link lleva al usuario a otro sitio, `backToStart()` cierra lo que haya sobre la primera pantalla, y después abres la tuya.

Cualquiera puede escribir un link, así que lo que dice es solo una propuesta. Pregunta al usuario antes de algo que no se pueda deshacer, y comprueba que `/7` existe.

Para probarlo, escribe uno en *Open a link*, en los [ajustes del simulador](#el-simulador-ajustes-del-telefono), o usa `app.open("shop://product/7")` en una [prueba](#pruebas). Si dos apps quieren los mismos links, Android pregunta cuál lo abre e iOS elige. Si ninguna los quiere, no pasa nada, así que en tu página pon al lado la forma de instalar la tuya.

Los links que empiezan por `https` y abren la app en vez del navegador todavía no se pueden usar.

## Guardar datos

Hay tres formas, y la primera es suficiente para muchas apps:

| | |
|---|---|
| `Storage` | Ajustes y listas cortas. Un signal que se guarda solo |
| `Files` | Fotos, documentos y descargas |
| `Database` | Muchos registros, o algo que quieras buscar, cruzar o sumar |

Lo que guardan es privado de la app y sigue ahí después de cerrarla. Desaparece al desinstalarla. No está cifrado, así que no guardes contraseñas.

Un signal guardado se usa como cualquier otro, y la próxima vez que se abre la app sigue teniendo su valor:

```=
```

El primer texto es el nombre con que se guarda, y el segundo valor es el que tiene la primera vez. Funciona con texto, `int`, `double` y `boolean`. Para una lista, dices cómo cada elemento se convierte en texto y cómo vuelve, igual que en [tu primera app](#tu-primera-app).

La lista entera se vuelve a escribir con cada cambio. Si tiene más de unos cientos de elementos, usa una base de datos.

## Archivos

```=
```

Las carpetas se crean solas. Las rutas usan `/` en todos los sistemas y nunca salen de la carpeta de la app, así que no necesitas ningún permiso.

Un archivo se reemplaza entero o no se toca: si el teléfono se apaga a la mitad, sigue estando el anterior. Si no queda espacio, `write` lanza una `UncheckedIOException`.

Para mostrar una foto guardada:

```=
```

Los archivos grandes tardan. Léelos y escríbelos dentro de [`Tasks.run`](#trabajo-en-segundo-plano).

## Base de datos

RoboJ usa SQLite, que ya viene en todos los teléfonos. Tú escribes el SQL y las filas llegan como tus records.

```=
```

Esta pantalla no tiene ninguna lista de gastos en memoria. `live` es una consulta que se repite sola cuando cambia la base de datos, así que después del `INSERT` los totales ya están al día.

`static final` crea la base de datos una sola vez para toda la app. Si la usan varias pantallas, ponla en una clase propia, con los métodos que necesiten.

### Consultas

```=
```

**Pasa siempre los valores con `?`**, nunca concatenando textos. Así un nombre con comillas no rompe el SQL y se evita la inyección de código.

**Un record es el resultado de una consulta, no una tabla.** Cada componente toma la columna del mismo nombre, y `unitPrice` también toma `unit_price`. Por eso funciona igual para un `JOIN` o una suma: escribe un record con lo que pides. Para una sola columna, usa su tipo, como en el `count(*)`.

Si no es un record, o quieres decidir tú qué va en cada sitio, pasa una función que recibe cada fila:

```=
```

Funciona igual en `first` y en `live`. Si la repites, guárdala en una constante de tipo `RowMapper<Label>`. Para fechas, enums y columnas que pueden estar vacías está `row.get("since", LocalDate.class)`.

Los valores pueden ser texto, números, `boolean`, `byte[]`, enums y las fechas de `java.time`. Si una columna puede estar vacía, usa `Integer` en vez de `int` en el record.

En `live`, un argumento puede ser un signal. Esta lista busca mientras escribes:

```=
```

### Varios cambios a la vez

Dentro de una transacción se guarda todo o no se guarda nada. Si algo lanza un error, la base de datos vuelve a como estaba.

```=
```

También es mucho más rápido para guardar muchas filas.

### Versiones

Con el tiempo hará falta otra columna, y habrá teléfonos con las tablas anteriores. Cada `version` dice cómo llegar a ella desde la anterior:

```=
```

Un teléfono nuevo corre las tres. Uno que tenía la versión 1 corre solo la 2 y la 3. Si una falla, la base de datos se queda en la versión anterior, con sus datos.

**No cambies una versión que ya publicaste.** Los teléfonos que la tienen no la volverán a correr. Agrega otra.

Mientras desarrollas, antes de publicar, puedes cambiar la versión 1 todo lo que quieras: borra `build/data` y empieza de nuevo.

Para eliminar una tabla que ya no usas, agrega una versión con `DROP TABLE`. Para eliminar una base de datos completa:

```=
```

Si no existe, no tiene efecto. Puedes dejar esa línea en el `start()` de la app para limpiar los teléfonos que todavía la tengan.

### Detalles importantes

- **Hilos.** Puedes usarla desde cualquier hilo, y `live` siempre le avisa a la interfaz. Una consulta rápida puede ir directamente en la pantalla. Si lee miles de filas, usa [`Tasks.run`](#trabajo-en-segundo-plano).
- **Relaciones.** `REFERENCES` se respeta: SQLite rechaza la venta de un producto que no existe.
- **Errores.** Son una `DatabaseException`, con la explicación de SQLite, el SQL que falló y la versión de SQLite.
- **En tu computadora.** Java no trae SQLite. La primera vez que un proyecto usa una base de datos, el simulador lo descarga (12 MB) en `~/.roboj/lib`. No va dentro de tu app.

### Versiones de SQLite

Cada teléfono usa el SQLite de su sistema, y uno antiguo no incluye las funciones más recientes. Las habituales funcionan en todos: `SELECT`, `JOIN`, `GROUP BY`, `WITH`, índices, triggers y transacciones. Antes de usar algo de esta lista, comprueba qué versión tienen los teléfonos que soportas:

| SQL | SQLite | Android | iOS |
|---|---|---|---|
| `ON CONFLICT ... DO UPDATE` | 3.24 | 11 | 12 |
| Funciones de ventana, con `OVER` | 3.25 | 11 | 13 |
| `ALTER TABLE ... RENAME COLUMN` | 3.25 | 11 | 13 |
| `RETURNING`, `ALTER TABLE ... DROP COLUMN` | 3.35 | 14 | 15 |
| Tablas `STRICT` | 3.37 | 14 | 15.4 |

| Android | SQLite | | iOS | SQLite |
|---|---|---|---|---|
| 8 | 3.18 | | 13 | 3.28 |
| 9, 10 | 3.22 | | 14 | 3.32 |
| 11 | 3.28 | | 15 | 3.36 |
| 12, 13 | 3.32 | | 16 | 3.39 |
| 14 | 3.39 | | 18 | 3.43 |
| 15, 16 | 3.44 | | 26 | 3.51 |
| 17 | 3.50 | | 27 | 3.54 |

Son las versiones con las que empezó cada sistema, según [Google](https://developer.android.com/reference/android/database/sqlite/package-summary) y, como Apple no las publica, según las listas de [GRDB](https://github.com/groue/GRDB.swift/wiki/SQLite-versions) y [YapDatabase](https://github.com/yapstudios/YapDatabase/wiki/SQLite-version-%28bundled-with-OS%29). Algunos fabricantes de Android usan otra. Para saberlo con certeza: `db.first(String.class, "SELECT sqlite_version()")`.

Tu computadora tiene una más nueva, así que el simulador acepta instrucciones que un teléfono antiguo rechaza. Si usas algo de esta lista, pruébalo en el teléfono más antiguo que quieras soportar.

## Librerías

Lo que está en la carpeta `lib/` es parte de tu app: en el simulador, en las pruebas y en los dos teléfonos. No hay nada más que configurar.

### Agregar una

`roboj add` descarga una librería desde Maven Central, donde están casi todas las de Java. Busca su nombre en [central.sonatype.com](https://central.sonatype.com): tiene dos partes, separadas por `:`. Esta es Gson, para JSON:

```=
```

```=
```

Desde ese momento puedes escribir `new Gson()` en tu código. Si el simulador está abierto, se recarga solo.

Sin versión, toma la última que esté terminada. Para elegir otra, escríbela al final. También puedes agregar varias a la vez:

```=
```

RoboJ le pide a Gradle que las busque, el mismo que compila tu app para Android. Si nunca lo habías usado, la primera vez tiene que descargarlo, unos 130 MB.

### Lo que necesita una librería

Muchas librerías necesitan otras para funcionar, y esas necesitan más. `roboj add` las trae todas y dice quién necesita cada una, como `error_prone_annotations` en el ejemplo de arriba.

En una app solo cabe una versión de cada librería. Si dos piden versiones distintas de una tercera, se queda la más nueva. Lo que una librería usa solo para sus propias pruebas, o marca como opcional, no se descarga.

Todo va dentro de tu app y suma a su tamaño, así que mira el total antes de quedarte con una librería.

### Actualizar y quitar

```=
```

La primera línea actualiza una que ya tenías a la última versión, o a la que escribas. La segunda la quita, con todo lo que vino con ella, salvo lo que necesite otra librería. Las líneas que empiezan con `+` son los archivos que llegaron, y las de `-` los que se fueron.

### Lo que hay en la carpeta

```
lib/
  libraries.txt                          lo que pediste
  gson-2.15.0.jar                        la librería
  error_prone_annotations-2.50.0.jar     lo que ella necesita
  company.jar                            una que copiaste tú
  roboj.jar                              RoboJ, para tu editor
```

- **Lo que cuenta son los `.jar`.** Al compilar la app solo se miran ellos, así que no se descarga nada.
- **`libraries.txt` lo escriben los comandos.** Es lo que les permite actualizar y quitar. Si lo cambias a mano, o falta un archivo, `roboj add` sin nada más deja la carpeta como dice la lista.
- **Guarda la carpeta con tu proyecto**, también en Git. Así cualquiera puede abrirlo sin internet.
- **Un `.jar` que no está en Maven Central**, como uno de tu empresa, se copia ahí a mano. RoboJ lo usa igual que los demás, y `roboj add` y `roboj remove` nunca lo tocan. Para quitarlo, borra el archivo.

Si tu empresa tiene su propio repositorio, escríbelo en `init.gradle`, en la carpeta `.gradle` de tu usuario. Gradle lo lee siempre, y `roboj add` también buscará ahí:

```=
```

### Cuáles funcionan

RoboJ convierte las librerías igual que tu código, así que pueden estar hechas con un Java reciente. Las que solo calculan, leen o escriben datos suelen funcionar: JSON, CSV, fechas, texto, matemáticas. Estas no:

- Las de servidores, las de bases de datos con JDBC y las de ventanas con Swing o JavaFX.
- Las hechas solo para Android, con sus propias pantallas. `roboj add` te avisa y no las agrega.
- Las que crean clases mientras corren, como muchas que hacen copias o simulan objetos para las pruebas.

Para saberlo antes de depender de una:

1. Ejecuta `roboj check`. Te dice si tu app llega a una parte de la librería que usa algo que los teléfonos no tienen. Es un aviso y no un error, porque las librerías suelen funcionar sin eso.
2. Pruébala en los dos teléfonos. En iPhone solo van dentro de la app las clases que tu código menciona, directamente o a través de otras. Una librería que busca clases por su nombre podría no encontrarlas.

Para la cámara, la ubicación, las notificaciones, el audio o la base de datos no necesitas una librería: [las trae RoboJ](#camara-y-mas).

### Si no la encuentra

| Mensaje | Qué hacer |
|---|---|
| `... is not the name of a library` | Escribe las dos partes: `com.google.code.gson:gson`, no solo `gson` |
| `Maven Central does not have ...` | Busca el nombre y la versión exactos en [central.sonatype.com](https://central.sonatype.com) |
| `... has no .jar that works on both phones` | Es solo para Android. Busca otra |
| `Write the version of ...` | Todavía no tiene ninguna versión terminada. Si la quieres igual, escribe cuál |
| `Could not reach Maven Central` | Revisa la conexión. En una empresa, también el proxy que usa Gradle |
| `Careful: ... was copied by hand` | La misma librería está dos veces en `lib/`. Borra el archivo que dice |

Cuando algo falla, `lib/` queda como estaba.

## Plugins

Un plugin es una librería que además tiene código para Android y para iPhone. Con uno, una app puede usar algo del teléfono que RoboJ no tiene, como un lector de tarjetas. Los hacen otras personas, y [tú también puedes](#escribe-un-plugin).

Se agregan como cualquier otra [librería](#librerias): desde Maven Central, o desde un `.jar` o una carpeta que tengas.

```=
```

No hay nada que configurar en Android Studio ni en Xcode. RoboJ conecta el código de cada teléfono, con sus permisos y lo que necesita, y solo si tu app usa el plugin. `roboj remove battery` lo quita.

Agrega solo los de confianza: su código corre con los permisos de tu app.

### Reemplaza una parte de RoboJ

Un plugin también puede traer otra versión de algo que RoboJ ya hace, como un navegador distinto para [`WebView`](#paginas-web). Cuando lo agregas, toma el lugar del de RoboJ, y tu código no cambia.

Si tienes dos para lo mismo, RoboJ te pide elegir por su nombre en `roboj.properties`:

```=
```

## Escribe un plugin

Si necesitas algo del teléfono que nadie ha hecho, puedes escribirlo, para tu app o para todos. Hace falta saber cómo se hace en Android o en iOS, pero todo es Java:

```=
```

Esto crea un plugin que ya funciona, y una app para probarlo. Dentro de su carpeta, `roboj dev`, `roboj test`, `roboj run android` y `roboj run iphone` usan esa app, y el simulador se recarga cuando guardas.

```
card-reader/
  roboj-plugin.properties   su nombre, quién lo implementa y qué necesita
  src/                      la interfaz que usa la app, y el simulador
  android/                  el código para Android
  ios/                      el código para iPhone
  example/                  la app para probarlo
```

### La interfaz

Es lo que ve la app, así que no menciona ningún teléfono. Un plugin que dice cuánta batería queda:

```=
```

`Plugins.get` da la implementación del lugar donde corre la app, siempre el mismo objeto. Si el tuyo funciona solo en uno de los teléfonos, la app pregunta antes con `Plugins.has(Battery.class)`.

Una respuesta que tarda va en un `Consumer`, como en el [resto de RoboJ](#camara-y-mas). El teléfono puede llamarlo desde otro hilo: `Services.onUi(...)` vuelve al de la pantalla.

### El código de cada teléfono

Cada clase tiene un constructor con el `host`, que es lo que RoboJ le da. En Android:

```=
```

En iPhone, las clases de Apple están en `org.robovm.apple`, con sus propios nombres. Esa carpeta se compila como Java 8, así que tiene lambdas pero no `var` ni records:

```=
```

| `AndroidHost` | |
|---|---|
| `activity()` | La `Activity` de la app |
| `permission(nombre, sí -> ...)` | Pide un permiso, si la app todavía no lo tiene |
| `start(intent, (ok, data) -> ...)` | Abre otra app o pantalla, y espera su respuesta |
| `embed(vista)` | Pone una vista dentro de la app |

| `IosHost` | |
|---|---|
| `controller()` | El `UIViewController` de la app, para presentar otro encima |
| `embed(vista)` | Pone un `UIView` o un `UIViewController` dentro de la app |

### Una vista del teléfono

Para mostrar algo que dibuja el teléfono, como un panel para firmar, haz un componente con `NativeView`. Tiene su lugar, su tamaño y sus estilos como cualquier otro, y se mueve con las listas:

```=
```

En cada teléfono, `open()` devuelve `host.embed(view)`. RoboJ lo llama cuando el componente aparece, y a `closed()` cuando ya no está. En el simulador, devuelve un `DrawnBox`, con un icono y un texto, o dibuja lo tuyo en su `paint`.

### roboj-plugin.properties

```=
```

| | |
|---|---|
| `test` | Otra clase para `roboj test`. Sin ella, las pruebas usan la del simulador |
| `dependencies` | Librerías que necesita `src/`, separadas por comas. Van en la app, como cualquier otra |
| `android.dependencies`, `ios.dependencies` | Librerías solo para ese teléfono |
| `permission.camera.android` | Un permiso de Android, o varios. Sin puntos, es uno de `android.permission`. `BLUETOOTH until 30` es solo para las versiones antiguas, y `BLUETOOTH_SCAN neverForLocation` dice que no es para saber dónde está la persona |
| `permission.camera.ios` | La clave de `Info.plist` con la razón |
| `permission.camera.purpose` | El final de "My app needs it to ...", si la app no escribe su propia razón |
| `ios.plist.Clave` | Otra línea de `Info.plist`: un texto, `true` o `false` |

`camera` es el nombre que usa la app en su `roboj.properties` para escribir la razón. Los permisos y las librerías solo van en las apps que usan el plugin.

Un plugin también puede implementar una interfaz que no es suya, para traer una versión distinta. La pone en `contract`. En RoboJ son `roboj.web.Web` para [`WebView`](#paginas-web), `roboj.camera.Lens` para [`CameraView`](#camara-y-codigos), `roboj.biometrics.Biometrics` y `roboj.platform.Videos`, que es el reproductor de [`Video`](#video).

### Compártelo

`roboj pack` crea `build/battery.jar`, con el código de los dos teléfonos. Dale ese archivo a quien quieras, adjúntalo a un release en GitHub o publícalo en Maven Central como cualquier librería:

```=
```

El segundo usa la carpeta directamente, y la app tiene tus cambios cada vez que se compila.

Lo que todavía no puede traer: código en Kotlin o Swift, frameworks que Apple no incluye, ni `services` o `activities` para el `AndroidManifest.xml`. Eso va en la carpeta `android/` o `ios/` de la app.

## Red

`Http` hace la petición en segundo plano, así que la pantalla no se congela. Te da la respuesta donde ya puedes cambiar signals.

```=
```

Una respuesta del servidor de 400 o más también cuenta como error.

Si necesitas otros métodos o encabezados, usa `HttpURLConnection` de Java dentro de `Tasks.run`. El `HttpClient` más nuevo no existe en los teléfonos.

Usa `https`. Los dos sistemas bloquean las direcciones `http`, salvo que configures una excepción.

### Respuestas sin un servidor

Para programar antes de que exista el servidor, o para probar qué pasa cuando falla, escribe lo que respondería en `responses.http`, junto a `roboj.properties`:

```=
```

`###` las separa, y lo que responde el servidor va después de una línea vacía. `status` y `delay`, en milisegundos, solo hacen falta si no son los normales. `file` toma la respuesta de otro archivo. Un asterisco es cualquier texto, y lo que no está en el archivo va a internet.

El simulador lo lee otra vez cada vez que lo guardas, y `roboj test` también lo usa. *Edit them*, en los [ajustes del simulador](#el-simulador-ajustes-del-telefono), lo crea con un ejemplo. No va dentro de la app, y puedes borrarlo cuando quieras: entonces todo va a internet. Responde lo que pasa por `Http`, que incluye las imágenes, y no los sockets.

### JSON

RoboJ no trae un lector de JSON. [Agrega](#librerias) el que prefieras, como Gson:

```=
```

Basta con un record que tenga los mismos nombres que el JSON:

```=
```

Los nombres tienen que ser iguales, pero no su orden: cada teléfono los escribe en el suyo.

Lo que el JSON no trae queda en `null`, o en `0`. En los teléfonos, Gson llena el record sin pasar por su constructor, así que las validaciones que hagas ahí no se ejecutan. Las fechas viajan como texto: guárdalas como `String` y léelas con `LocalDate.parse`.

## Trabajo en segundo plano

La interfaz corre en un solo hilo. Si ahí haces algo lento, como leer un archivo grande, la app se congela hasta que termine. `Tasks.run` lo lleva a otro hilo y trae el resultado:

```=
```

Tiene cuatro hilos para toda la app, así que es para trabajos que terminan. Para algo que se queda esperando, como una conexión, crea tu propio `Thread` y usa `Tasks.ui` para actualizar la pantalla:

```=
```

Nunca cambies un signal o un componente directamente desde otro hilo.

## Sockets

Java ya los trae, y funcionan en RoboJ: `Socket` para conectarte y `ServerSocket` para recibir conexiones. Esta pantalla escucha en el puerto 5055 y muestra cada línea que llega, por ejemplo desde los teléfonos de los camareros en la misma red Wi-Fi:

```=
```

`accept()` y `readLine()` esperan sin límite de tiempo, y por eso cada uno tiene su propio hilo. Lo único que es de RoboJ es `Tasks.ui`, que vuelve al hilo que puede cambiar la lista.

El otro teléfono envía así:

```=
```

Los teléfonos tienen tres límites, con cualquier framework:

- Cuando la app pasa a segundo plano, el sistema la detiene pronto. Un teléfono sirve como servidor mientras su app está abierta, no como uno permanente.
- Con datos móviles, otros teléfonos no pueden llegar a él. Tiene que ser la misma red Wi-Fi, o un servidor en internet al que ambos se conecten.
- iOS pide permiso para conectarse a dispositivos de la red local. Explica el motivo en `ios/Info.plist.xml`, con la clave `NSLocalNetworkUsageDescription`.

WebSocket no viene en las librerías de Java de los teléfonos, y RoboJ todavía no lo tiene.

# Termina la app

## Pruebas

`roboj test` corre tu app en un teléfono en memoria, sin ventana. Cada método de una clase de `test/` cuyo nombre termine en `Test` es una prueba, y `assert` comprueba los resultados.

```=
```

`tap` busca los componentes por su texto, como lo haría un usuario. Si no lo encuentra, el error indica qué hay en pantalla.

| | |
|---|---|
| `tap(texto)` `type(texto)` `back()` | Las acciones del usuario |
| `shows(texto)` `texts()` | Lo que se ve |
| `open(link)` | Toca un [link a tu app](#links-a-tu-app) |
| `hide()` `show()` | Sale de la app y vuelve. `cover()` le pone algo encima |
| `settle(milis)` | Deja pasar el tiempo |
| `swipeLeft(texto)`, `swipeRight(texto)` | Desliza la fila que tiene ese texto |
| `refresh()` | Tira de la lista hacia abajo para cargarla otra vez |
| `phone.nextPhoto`, `phone.position` | Lo que responderán la cámara y la ubicación |
| `phone.moveTo(latitud, longitud)` | Mueve el teléfono, para `Location.watch` |
| `phone.players`, `phone.sounds` | Lo que reprodujo, para moverlo con `at(segundos)` y `end()` |
| `phone.denied` | Permisos que se niegan: `"camera"`, `"location"`, `"notifications"` |
| `phone.responses.on("GET", url, texto)` | Lo que responde un servidor, antes que lo que dice [`responses.http`](#red-respuestas-sin-un-servidor). `asked` es lo que pidió la app |
| `phone.charge(porcentaje, cargando)` | Cambia la batería |
| `phone.notifications`, `phone.shared`, `phone.opened`, `phone.stored` | Lo que hizo la app |

Cada `AppTester` es un teléfono nuevo: no tiene archivos, y sus bases de datos están en memoria, con un SQLite real.

### Páginas web, cámara, huella y Bluetooth

En las pruebas no hay navegador, cámara, huella ni Bluetooth. La prueba hace su parte:

```=
```

`FakeWeb.now()` es la página que está abierta: `showing()` dice cuál es, y `says("saved")` hace lo que haría su `roboj.send`. `FakeLens.now().sees("7501031311309")` pone un código frente a la cámara. `FakeRadio.now().add(...)` acerca un aparato al teléfono:

```=
```

## En un teléfono

Primero, comprueba que tu código solo usa lo que tienen los teléfonos:

```=
```

Hay tres comandos para ver la app fuera del simulador de RoboJ:

| | Dónde se abre | Qué necesita |
|---|---|---|
| `roboj run android` | Tu teléfono Android, o un emulador | Windows, macOS o Linux |
| `roboj run iphone` | Tu iPhone o iPad | Una Mac con Xcode |
| `roboj run ios` | El simulador de iPhone de Apple | Una Mac con Xcode |

Instalan la app tal como está en ese momento. Cuando cambies el código, repite el comando: la recarga al guardar es solo de `roboj dev`.

### Android

Instala [Android Studio](https://developer.android.com/studio). No tienes que abrirlo: RoboJ solo usa sus herramientas. Luego, en el teléfono, una sola vez:

1. En *Ajustes > Información del teléfono*, toca 7 veces *Número de compilación*. Eso muestra las opciones de desarrollador.
2. En *Ajustes > Sistema > Opciones para desarrolladores*, activa *Depuración por USB*. En algunas marcas estos menús tienen otros nombres.
3. Conecta el teléfono con un cable y acepta la autorización que muestra.

```=
```

Necesita Android 8 o posterior. Si hay un teléfono y un emulador a la vez, la app va al teléfono.

**Sin cable**, desde Android 11 y en el mismo wifi: en las opciones de desarrollador, activa *Depuración inalámbrica* y toca *Vincular dispositivo con código*. Luego escribe lo que muestra el teléfono, con el `adb` que está en la carpeta `platform-tools` del SDK de Android:

```=
```

Los dos números que van después de `:` son distintos: el segundo está en la pantalla principal de esa opción.

### iPhone

Necesitas una Mac con Xcode y una cuenta de Apple. Una gratis alcanza para probar tus apps. Una sola vez:

1. Abre Xcode, y en *Settings > Accounts* pulsa *+* e inicia sesión.
2. Conecta el iPhone con el cable, desbloquéalo y toca *Confiar*.
3. En el iPhone, activa *Ajustes > Privacidad y seguridad > Modo de desarrollador*. Se reinicia.

```=
```

Antes de compilar, RoboJ revisa el teléfono y le pide la firma a Apple, sin abrir Xcode. Si falta algo, te dice qué es y cómo arreglarlo. La primera vez compila durante varios minutos, porque todo el código Java se convierte para el procesador del iPhone. Las siguientes son mucho más rápidas.

Mientras la app está abierta, lo que escribe con `System.out.println` aparece en la terminal. `Ctrl + C` sale.

- **La primera vez con una cuenta gratis**, el iPhone pide autorizar tu cuenta de desarrollador: *Ajustes > General > VPN y gestión de dispositivos*, tu cuenta, *Confiar*.
- **Si la Mac pide su contraseña** para usar una clave llamada *Apple Development*, escríbela y elige *Permitir siempre*. Es `codesign`, el programa de Apple que firma.
- **Si estás en más de un equipo**, RoboJ te los muestra y escribes cuál firma, en `roboj.properties`: `apple.team=ABCDE12345`.
- **El `id` de la app debe ser único.** Si ya está registrado, elige otro, con tu nombre o tu dominio.

| | Cuenta gratis | Apple Developer Program |
|---|---|---|
| Probar la app en tu iPhone | Sí, durante 7 días. Luego repites el comando | Sí, durante un año |
| Apps nuevas | 10 por semana | Sin límite |
| Publicar en la App Store | No | Sí |

### Simulador de iPhone

```=
```

Abre la app en el simulador de Xcode, sin cuenta ni firma: en el iPhone que ya esté abierto o, si no hay ninguno, en uno con el iOS más nuevo. No tiene cámara real, no vibra, y no muestra qué tan rápida es la app en un iPhone.

Si no tienes una Mac, GitHub puede compilarla por ti. El [workflow](https://github.com/zerh/roboj/blob/main/.github/workflows/roboj.yml) del propio RoboJ compila las dos apps y las abre en simuladores, y puedes partir de él.

## Publicar

En las dos tiendas, la versión que ven los usuarios y un número interno deben subir con cada entrega. La `version` de `roboj.properties` solo se usa la primera vez que se crean los proyectos de los teléfonos. Después, cámbiala aquí:

| | |
|---|---|
| Android | `versionName` y `versionCode`, en `android/app/build.gradle` |
| iOS | `app.version` y `app.build`, en `ios/robovm.properties` |

**Android.** Abre la carpeta `android/` en Android Studio y elige *Build > Generate Signed App Bundle*. Guarda bien la clave que crea, porque cada actualización la necesita.

**iOS.** Necesitas una cuenta en el Apple Developer Program. Con tu certificado instalado en la Mac, ejecuta `./gradlew createIPA` en la carpeta `ios/` y sube el resultado con la app Transporter de Apple.

## Java en los teléfonos

Escribes Java moderno, hasta la versión 25. Los teléfonos no lo ejecutan, así que RoboJ convierte el código compilado antes de que lo vean las herramientas de cada sistema: D8 en Android y [MobiVM](https://mobivm.github.io) en iOS.

- Funcionan los records, los tipos sellados, los patrones, los bloques de texto y `var`.
- Métodos recientes como `isBlank`, `toList`, `getFirst` o `Math.clamp` se reemplazan por equivalentes.
- Lo que no se puede convertir, como los hilos virtuales o `HttpClient`, es un error con su línea y, cuando la hay, una alternativa:

```=
```

El simulador muestra los mismos avisos mientras trabajas, así que los problemas se detectan desde el principio.

## VS Code

Abre la carpeta del proyecto y acepta las extensiones de Java recomendadas. Pulsa F5 para abrir el simulador con puntos de interrupción. En *Terminal > Run Task* están *RoboJ: Android*, *RoboJ: iPhone*, *RoboJ: iPhone simulator* y *RoboJ: check for phones*.

Cualquier otro editor de Java también sirve. Agrega `lib/roboj.jar` al proyecto y deja `roboj dev` abierto en una terminal.

# Ayuda

## Problemas comunes

**Un texto no cambia cuando cambio el signal.** Es probable que falte la lambda: `new Text(() -> "" + count.get())`. Consulta [Estado](#estado).

**Cambié un objeto y la pantalla no se actualizó.** El signal sigue teniendo el mismo objeto. Dale uno nuevo con `set`, o con `replace` en una lista.

**"ListView: the key ... is repeated".** Dos elementos dieron la misma clave. Usa un id en lugar del nombre.

**Una parte de la pantalla queda cortada.** Pon el contenido en un `ScrollView`.

**Un componente no ocupa todo el ancho.** Dentro de un `Row`, usa `grow()`. Dentro de un `Column`, comprueba que `align-items` no tenga un valor distinto de `stretch`.

**"... is not on screen yet".** Llamaste a `navigate`, `back` o `toast` desde el constructor. Hazlo en `onMount()`, o como respuesta a un toque.

**"Signal cycle".** Un `bind` cambia un signal que también lee, así que nunca termina. Léelo con `peek()`, o usa un `computed`.

**El simulador conservó datos anteriores.** Pulsa `Ctrl/Cmd + R`, o borra `build/data` si son datos guardados.

**Funciona en el simulador y no en el teléfono.** Ejecuta `roboj check`. Si dice que todo está bien, [abre un issue](https://github.com/zerh/roboj/issues) con el modelo de tu teléfono. Esos informes ayudan a mejorar el proyecto.

## Comandos

| | |
|---|---|
| `roboj create my-app` | Crea un proyecto |
| `roboj dev` | Abre el simulador |
| `roboj check` | Busca errores, también en los estilos y en los dibujos, y código que los teléfonos no soportan |
| `roboj test` | Corre las pruebas |
| `roboj add grupo:nombre[:versión]` | Agrega o actualiza [una librería](#librerias), con lo que necesita |
| `roboj add carpeta` | Lo mismo con [un plugin](#plugins) que tengas, o su `.jar` |
| `roboj remove nombre` | La quita, con lo que vino con ella |
| `roboj create plugin nombre` | Crea [un plugin](#escribe-un-plugin), con una app para probarlo |
| `roboj pack` | Crea el `.jar` de un plugin, para compartirlo |
| `roboj run android` | Instala la app en un teléfono o emulador |
| `roboj run iphone` | La instala en [tu iPhone](#en-un-telefono) |
| `roboj run ios` | La abre en el simulador de iPhone |
| `roboj prepare android` | Solo genera el proyecto, sin compilar. También `ios` |
| `roboj update` | Trae la última versión de RoboJ |
| `roboj version` | Muestra cuál tienes |

Todos trabajan sobre la carpeta actual, o sobre la que escribas al final.

Tus proyectos se compilan con el RoboJ que instalaste, así que `roboj update` los actualiza todos. La copia de `lib/roboj.jar` es para tu editor y para quien abra el proyecto sin instalar nada: después de actualizar, el primer comando que ejecutes en el proyecto también la pone al día. El [changelog](https://github.com/zerh/roboj/blob/main/CHANGELOG.md) dice qué cambió. Hasta la 1.0, una versión menor nueva como 0.5 puede romper código existente, y un parche como 0.5.1 no.

## RoboJ por dentro

Esta sección describe la arquitectura, para quien quiera contribuir.

El núcleo tiene los componentes, el estado, la distribución, el CSS y los gestos, y solo conoce interfaces. Cada plataforma las implementa. El resto de RoboJ no depende de ninguna.

| Interfaz | Qué hace |
|---|---|
| `Platform` | Reúne a todas las demás |
| `Canvas` | Dibuja formas, texto e imágenes |
| `Layer` | Guarda en la GPU lo que ya está dibujado, en los sistemas que lo necesitan |
| `Window`, `Texts`, `Images`, `Resources` | Superficie, medida del texto, imágenes, archivos |
| `TextInput` | Edición de texto nativa |
| `Camera`, `Gallery`, `Notifications`, `Location`, `Share`, `Links`, `Clipboard`, `Vibration`, `Media`, `Background` | Servicios del teléfono |
| `Disk`, `SqlEngine` | La carpeta de la app y su SQLite, debajo de `Storage`, `Files` y `Database` |

| Implementación | Dónde |
|---|---|
| Android | `phones/android`, sobre el Canvas del sistema, que es Skia |
| iOS | `phones/ios`, sobre Core Graphics y Core Animation por medio de MobiVM |
| Escritorio | `desktop/`, sobre Java2D |
| Pruebas | `core/src/roboj/testing`, en memoria |

En cada cuadro, RoboJ lee los toques, actualiza lo que cambió, calcula la distribución si hace falta y dibuja. Cuando nada se mueve, no dibuja nada.

Lo que se mueve tampoco hay que volver a dibujarlo. Android ya dibuja con la GPU. En iOS, RoboJ separa cada cuadro en capas: las filas de una lista, una pantalla que entra, un diálogo o lo que tenga un `transform`. Core Graphics dibuja cada una una sola vez y la GPU la mueve. Para saber qué cambió, RoboJ compara lo que dibuja cada capa con el cuadro anterior, así que no requiere configuración.

## Estado del proyecto

RoboJ es experimental. Cada cambio se compila para las dos plataformas, se abre en un emulador de Android y un simulador de iPhone, y se captura en la [rama screenshots](https://github.com/zerh/roboj/tree/screenshots). Todavía falta probarlo en muchos teléfonos reales, sobre todo la cámara, la ubicación, las notificaciones y los sockets.

Aún no hay: WebSocket, tareas que se repiten en segundo plano, notificaciones push desde un servidor, compras dentro de la app, texto enriquecido ni gestos tuyos con más de un dedo.
