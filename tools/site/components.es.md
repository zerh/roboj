## Text | `Text(texto)` | Muestra un texto de una o varias líneas

```=
```

```=
```

Si el texto puede cambiar, escríbelo como lambda: `new Text(() -> "Total: " + total.get())`.

| | |
|---|---|
| `maxLines(2)` | Corta con puntos suspensivos después de esa cantidad de líneas |
| `font-size` `font-weight` `line-height` | Tamaño, grosor y espacio entre líneas |
| `text-align` `text-decoration` | Alineación, subrayado y tachado |

## Button | `Button(texto, acción)` | Ejecuta una acción al tocarlo

```=
```

Acepta un texto, un icono con texto o solo un icono. Si solo tiene un icono, descríbelo con `label(...)` para los lectores de pantalla.

| | |
|---|---|
| `addClass("secondary")` | Sin fondo, para la acción menos importante |
| `addClass("danger")` | Rojo, para borrar |
| `enabled(() -> ...)` | Solo se puede tocar mientras se cumple la condición |

<!-- page -->

### Icono, texto o ambos

```=
```

```=
```

El espacio a los lados está pensado para un texto. Para un botón cuadrado, define el `width` y quita el `padding`, como en este ejemplo. No hagas un botón de menos de 44 puntos, porque es difícil de tocar.

### Ancho

En una `Column`, un botón ocupa todo el ancho. Para que ocupe solo lo necesario, usa `align-self`. En una `Row` ocurre lo contrario: ocupa lo necesario, y con `grow()` se reparte el espacio libre.

```=
```

El texto de un botón ocupa una sola línea, así que conviene que sea corto. Una o dos palabras con un verbo suelen bastar.

### Mientras se envía algo

Una acción que tarda se puede tocar dos veces. Guarda en un signal si está en curso, y úsalo para el texto y para desactivar el botón:

```=
```

Devuélvelo a `false` también después de un error. De lo contrario, el usuario no puede intentarlo de nuevo.

### Un aspecto propio

Escrito con su nombre, `Button` cambia todos los botones de la app. Una clase cambia solo los que la tienen.

```=
```

```=
```

`:active` es el botón mientras se presiona, y `:disabled` cuando no se puede tocar. El icono toma el `color` del texto y crece con `font-size`.

### Cuándo usar otra cosa

- Para encender o apagar algo, un [`Switch`](@checkbox-and-switch).
- Para elegir una de varias opciones, un [`Select`](@select).
- Para tocar una tarjeta entera, `onTap(...)` en la `Row` o la `Column`.

## IconView | `IconView(Icon.HEART)` | Uno de los iconos que incluye RoboJ

```=
```

`color` cambia su color, y `width` y `height`, su tamaño. Tu editor los muestra todos cuando escribes `Icon.`. Vienen de [Lucide](https://lucide.dev).

## Row y Column | `Row(...)`, `Column(...)` | Colocan su contenido en horizontal o en vertical

```=
```

```=
```

`grow()` le da el espacio libre al del medio, y eso envía el precio al borde. El resto está en [Distribución](#distribucion).

| | |
|---|---|
| `gap` `padding` | Espacio entre los contenidos y alrededor de ellos |
| `align-items` `justify-content` | Cómo se alinean y cómo se reparten |
| `flex-wrap: wrap` | En una `Row`, continúa en otra línea cuando no caben |

## Stack | `Stack(base)` | Coloca componentes encima de otro

```=
```

```=
```

El primer componente decide el tamaño, y `Place` indica dónde va cada uno de los demás: una esquina, un lado, `CENTER`, o `FILL` para cubrirlo todo. Para un ejemplo completo, consulta el [botón flotante](/examples/#floating).

## ScrollView | `ScrollView(...)` | Se desplaza cuando el contenido no cabe

```=
```

Ocupa el espacio libre de la pantalla y mantiene por encima del teclado el campo en el que se escribe. Crea todo lo que contiene, así que para muchos elementos parecidos usa un [`ListView`](@listview). También acepta [`onRefresh`](@listview#deslizar-para-actualizar).

## ScrollRow | `ScrollRow(...)` | Se desplaza hacia los lados

```=
```

```=
```

Con `snap()` siempre se detiene al principio de uno, como en una galería de fotos. Un `width` de 80% deja ver parte del siguiente, lo que indica que hay más contenido.

Si el contenido viene de un signal, dale una lambda que devuelva la lista de componentes. Puede ir dentro de un `ScrollView`: RoboJ distingue la dirección del gesto.

## Divider | `Divider()` | Una línea que separa

```=
```

`background` cambia su color, y `height`, su grosor.

## ListView | `ListView(datos, clave, fila)` | Una lista larga que solo crea lo que se ve

```=
```

```=
```

Recibe los datos, la clave de cada elemento y cómo dibujar una fila. [Listas](#listas) explica cada uno.

| | |
|---|---|
| `onSwipeLeft(...)` `onSwipeRight(...)` | Acciones al deslizar una fila |
| `onRefresh(...)` | Deslizar hacia abajo para actualizar |
| `scrollTo(index)` | Se desplaza hasta un elemento |

<!-- page -->

### Buscar y ordenar

No modifiques la lista original. Muestra un `computed` que calcule lo que se ve, y la lista anima la diferencia:

```=
```

```=
```

### Cuándo se vuelve a dibujar una fila

Una fila se crea de nuevo solo cuando cambia su elemento, es decir, cuando `equals` indica que es otro. Con records funciona sin código adicional: `products.replace(p, new Product(...))` actualiza esa fila y ninguna otra.

Si algo en la fila depende de otro signal, como cuál está elegida, escríbelo como lambda:

```=
```

```=
```

### Con títulos de sección

Una lista puede tener filas de distintos tipos. Descríbelas con un tipo `sealed` y dibuja cada una con un `switch`:

```=
```

Aquí la clave es el propio elemento, porque un record con los mismos datos es igual a otro. Funciona siempre que no haya dos idénticos.

### Deslizar una fila

Una fila puede ejecutar una acción cuando se desliza hacia cada lado. Recibe lo mismo que un botón: un icono, un texto y qué hacer con ese elemento.

```=
```

```=
```

Pasada la mitad, o con un movimiento rápido, la fila sale y se ejecuta tu acción. Si la acción saca el elemento de la lista, las demás cierran el hueco. Si no, la fila vuelve a su lugar.

Es fácil deslizar por accidente, así que al borrar conviene ofrecer la opción de deshacer. Ofrece también otra forma de hacer lo mismo, como un botón en la pantalla de detalle, porque no todos los usuarios descubren el gesto. Para los lectores de pantalla también es una acción con su nombre.

Los colores son `.swipe-left` y `.swipe-right` en `styles.css`. Para mostrar otra cosa debajo de la fila, dale un componente propio en vez del icono y el texto. Ocupa el tamaño de la fila y no responde a los toques:

```=
```

### Deslizar para actualizar

```=
```

Deslizar hacia abajo desde el principio ejecuta tu lambda, y el círculo gira hasta que llames a `done`. Llámalo también después de un error. Si no se llama, se detiene solo a los 30 segundos y lo avisa en la consola. También funciona en un `ScrollView`, y en las pruebas es `app.refresh()`.

### Ir a un elemento

Guarda la lista en una variable para llamar a `scrollTo` con la posición:

```=
```

### Errores comunes

- **Claves repetidas.** La app falla con el error `the key ... is repeated`. Usa un id, no un nombre.
- **Una lista dentro de un `ScrollView`.** La lista ya se desplaza y ocupa el espacio libre. Coloca lo que va encima directamente en la pantalla.
- **Una lista para cuatro opciones fijas.** Una `Column` es más sencilla.

## Image | `Image(origen, descripción)` | Un archivo, una imagen de internet o una foto

```=
```

```=
```

El segundo texto describe la imagen para los lectores de pantalla. El origen puede ser un archivo de `res/`, una dirección que empiece con `https://` o un `Signal<Photo>`.

Si defines solo `width` o solo `height`, conserva sus proporciones. Si defines los dos, `object-fit: cover` llena el espacio y recorta lo que sobra, y `contain` muestra la imagen entera.

<!-- page -->

### De dónde viene la imagen

```=
```

Con un signal, la imagen cambia cuando cambia el signal, por ejemplo después de [tomar una foto](#camara-y-mas). Mientras el signal es `null`, no se dibuja nada.

### Tamaño y forma

```=
```

```=
```

La mitad del lado como `border-radius` forma un círculo. Si la imagen es solo decorativa, deja vacía su descripción, y los lectores de pantalla la omiten.

### Mientras carga

Una imagen de internet no tiene tamaño hasta que llega, y el contenido de abajo se mueve cuando aparece. Para evitarlo, reserva el espacio con `height` o `aspect-ratio`, y define un fondo:

```=
```

Si no se puede cargar, aparece un icono en su lugar y el motivo se escribe en la consola.

### Tamaño de los archivos

Las imágenes se cargan en segundo plano, y las más recientes se quedan en memoria. Una imagen de más de 1600 píxeles se reduce al leerla, pero un archivo grande tarda más en descargarse y hace más pesada la app. Para una foto que ocupa todo el ancho, 1200 píxeles son suficientes.

### Cuándo usar otra cosa

- Para un icono, [`IconView`](@iconview), que usa los colores del tema.
- Para un gráfico, [`Drawing`](@drawing).
- Para colocar un texto sobre la imagen, un [`Stack`](@stack).

## TextField | `TextField(pista)` | Un campo de una línea

```=
```

`bind` lo conecta con un signal en las dos direcciones. [Formularios](#formularios) muestra uno completo, con validación.

| | |
|---|---|
| `keyboard(...)` | `TEXT`, `NUMBER`, `EMAIL`, `PHONE` o `URL` |
| `password()` | Oculta lo que se escribe, con un ojo para verlo |
| `onSubmit(...)` | Se ejecuta con el Enter del teclado |

<!-- page -->

### Con un título

La pista desaparece cuando el usuario escribe. En un formulario largo, un título encima de cada campo ayuda a recordar para qué es:

```=
```

```=
```

`label(...)` es lo que dice un lector de pantalla. Si no está, lee la pista.

### Indicar qué está mal

Muestra el error cuando haya algo que corregir, y no antes de que el usuario empiece:

```=
```

```=
```

### Contraseñas y Enter

`password()` oculta el texto y agrega el ojo. `onSubmit` se ejecuta con el Enter del teclado, así el usuario no tiene que buscar el botón. Sin `onSubmit`, Enter cierra el teclado.

```=
```

### Números

Un campo siempre contiene texto. `NUMBER` muestra el teclado con dígitos, pero el texto puede estar vacío o tener un punto decimal, así que compruébalo al convertirlo:

```=
```

Para elegir dentro de un rango, un [`Slider`](@slider) o dos botones evitan escribir.

### En el teléfono

Mientras se escribe, RoboJ usa el campo del propio sistema, con su teclado, su autocorrección y su dictado. El teclado nunca tapa el campo activo si está dentro de un `ScrollView`.

### Estilos

`:focus` es el campo activo, y `:disabled`, el que no se puede editar. El color de la pista es `--muted`, y el del cursor, `--primary`.

```=
```

## TextArea | `TextArea(pista)` | Un campo de varias líneas, que crece al escribir

```=
```

Tiene los mismos métodos que [`TextField`](@textfield), excepto `password()` y `onSubmit(...)`, porque Enter empieza otra línea. `min-height` es su altura inicial, y con `max-height` se desplaza a partir de ese punto.

## Select | `Select(pista, opciones)` | Elige una opción de una lista

```=
```

Al tocarlo, muestra las opciones en un panel en la parte de abajo. Mientras no se haya elegido nada, el signal es `null`. Si las opciones no son texto, `show(...)` indica cómo escribirlas: `.show(Category::name)`.

<!-- page -->

### El panel

```=
```

La opción elegida tiene una marca. Con más de siete opciones, el panel se desplaza. En `styles.css` el panel es `Sheet`, y cada opción es `.option`.

### Opciones con más datos

Usa un record o un `enum`, y el signal guarda el objeto completo, no solo su texto:

```=
```

Para empezar con una ya elegida, dale ese valor al signal. La opción se reconoce con `equals`, así que basta un record igual, sin que tenga que ser el mismo objeto.

### Opciones que dependen de otra

Las opciones no cambian después de crear el campo. Para cambiarlas, crea el campo dentro de un [`Dynamic`](@dynamic) y borra la elección que ya no es válida:

```=
```

### Cuándo usar otra cosa

- Para sí o no, un [`Switch`](@checkbox-and-switch).
- Para elegir una acción y no un valor, `Dialog.choose(...)`, en [Diálogos](#dialogos).
- Para cientos de opciones, una pantalla con un [`ListView`](@listview) y un campo de búsqueda.

## DatePicker y TimePicker | `DatePicker(pista)`, `TimePicker(pista)` | Eligen un día o una hora

```=
```

El calendario y el reloj están en el idioma del teléfono, y la hora usa 12 o 24 horas igual que él. `every(15)` indica qué minutos se pueden elegir: de 5 en 5 si no se indica, o 10, 15, 20, 30 o 60.

## Slider | `Slider(min, max)` | Elige un número o un rango

```=
```

Con dos signals tiene dos puntos, que no se cruzan. `bindWhole` es para un `Signal<Integer>`, y `bind`, para un `Signal<Double>`.

| | |
|---|---|
| `step(5)` | Solo pasa por múltiplos de 5 |
| `show(...)` | Escribe el valor encima de cada punto |
| `onRelease(...)` | Se ejecuta al levantar el dedo |

El signal cambia mientras el dedo se mueve, así que deja lo costoso, como consultar un servidor, para `onRelease`.

## Checkbox y Switch | `Checkbox(texto)`, `Switch(texto)` | Encienden o apagan algo

```=
```

Se usan de la misma forma. Usa `Checkbox` en formularios que se envían con un botón, y `Switch` para un ajuste que se aplica al momento. En `styles.css`, `:checked` es el que está encendido.

## ProgressBar y Spinner | `ProgressBar(() -> 0.4)`, `Spinner()` | Muestran cuánto falta o que algo está cargando

```=
```

`ProgressBar` va de `0` a `1` y se mueve con suavidad hasta cada valor nuevo. Cuando no se sabe cuánto falta, usa `Spinner`. En ambos, `color` es lo que se mueve.

## Dynamic | `Dynamic(() -> componente)` | Cambia su contenido según el estado

```=
```

Ejecuta la lambda de nuevo cuando cambia un signal que lee, y reemplaza lo que mostraba. Para mostrar u ocultar algo que siempre existe, basta con `visible(...)`. [Contenido que cambia](#contenido-que-cambia) los compara.

<!-- page -->

### Cargar, fallar y mostrar

Describe los estados con un tipo `sealed`. Java exige entonces dibujarlos todos, y no es posible mostrar los datos y el error a la vez:

```=
```

El `grow()` le da el espacio libre al `Dynamic`, que la lista necesita para desplazarse.

### Un formulario por pasos

```=
```

```=
```

Los signals están fuera del `Dynamic`. Al volver atrás, el campo se crea de nuevo, pero lo escrito sigue ahí. Si se crearan dentro, empezarían vacíos cada vez.

### Leer solo lo que decide

Todo lo que la lambda lee directamente hace que se ejecute de nuevo. Si solo cambia un texto, lee ese signal en una lambda interior, para que lo demás quede como está:

```=
```

Devolver `null` no muestra nada.

### Cuándo usar otra cosa

- Para mostrar u ocultar, `visible(...)`. Conserva lo que tenía el componente y acepta una animación: `visible(open, Motion.FADE)`.
- Para una lista de datos, un [`ListView`](@listview), que solo crea las filas que cambian.

## Drawing | `Drawing((canvas, w, h) -> ...)` | Un dibujo propio: un gráfico, un medidor

Cuando ningún componente hace lo que necesitas, dibújalo. `Drawing` te da un lienzo y su tamaño.

```=
```

La lambda de afuera lee los signals y la de adentro dibuja, así que el gráfico se vuelve a dibujar cuando cambia `days`. Si el dibujo siempre es el mismo, basta con la de adentro: `new Drawing((canvas, w, h) -> ...)`.

El lienzo tiene rectángulos, círculos, líneas, arcos, texto, imágenes y trazos. Los colores se escriben `0xAARRGGBB`: opacidad, rojo, verde y azul.
