## Text | `Text(texto)` | Muestra un texto de una o varias líneas | Etiquetas, precios y párrafos. Limita sus líneas y sigue a un signal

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

### Un texto que cambia

Una lambda lee los signals, y el texto cambia por sí solo cuando cambia uno de ellos:

```=
```

```=
```

Sin la lambda, Java calcula el texto una sola vez.

### Varios estilos en una línea

Un `Text` tiene un solo estilo. Para combinar dos, coloca uno al lado del otro en una `Row`:

```=
```

```=
```

Un `Text` también acepta `background`, `padding` y `border-radius`, así que una etiqueta no necesita otro componente.

### Textos largos

El texto continúa en otra línea al llegar al borde, y `\n` empieza una nueva. `maxLines` limita cuántas se ven, lo que mantiene las filas de una lista a la misma altura.

Para un texto junto a otra cosa, agrega `grow()`: ocupa el espacio que queda y divide ahí sus líneas. Para un texto más largo que la pantalla, usa un [`ScrollView`](@scrollview).

### Números, precios y fechas

Java los escribe en el idioma del teléfono:

```=
```

La moneda es la del país del teléfono. Si tus precios están siempre en la misma, indícala con `setCurrency(Currency.getInstance("DOP"))`.

Para traducir los textos de la app, consulta [Idiomas](#idiomas).

### Errores comunes

- **El texto no cambia.** Falta la lambda: `new Text("" + n.get())` se calcula una vez, y `new Text(() -> "" + n.get())` sigue al signal.
- **El texto se sale del borde de una `Row`.** Agrégale `grow()`.

## Button | `Button(texto, acción)` | Ejecuta una acción al tocarlo | Con icono, secundario o para borrar. Espera hasta que se cumpla una condición

```=
```

Acepta un texto, un icono con texto o solo un icono. Si solo tiene un icono, descríbelo con `label(...)` para los lectores de pantalla.

| | |
|---|---|
| `addClass("secondary")` | Sin fondo, para la acción menos importante |
| `addClass("danger")` | Rojo, para borrar |
| `enabled(() -> ...)` | Solo se puede tocar mientras se cumple la condición |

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

## IconView | `IconView(Icon.HEART)` | Uno de los iconos que incluye RoboJ | 68 iconos, en cualquier tamaño y color

```=
```

`color` cambia su color, y `width` y `height`, su tamaño. Tu editor los muestra todos cuando escribes `Icon.`. Vienen de [Lucide](https://lucide.dev).

### Tamaño y color

Un icono se dibuja, no es una imagen, así que se ve nítido en cualquier tamaño. No toma el color de su contenedor: escríbelo en el icono.

```=
```

```=
```

Con un `background` y un `padding`, el icono queda en el centro de una forma.

### Junto a un texto

```=
```

```=
```

Escrito con su nombre, como aquí, el estilo cambia todos los iconos de la app.

### Que cambia con el estado

El icono de un `IconView` es fijo. Para cambiarlo, usa un [`Dynamic`](@dynamic):

```=
```

### Cuándo usar otra cosa

- Si se toca, un [`Button`](@button) con un icono: tiene el tamaño adecuado para un dedo y su nombre para los lectores de pantalla.
- Para un dibujo de varios colores, [`Image`](@image).
- Para una forma que no está entre los iconos, [`Drawing`](@drawing).

## Row y Column | `Row(...)`, `Column(...)` | Colocan su contenido en horizontal o en vertical | La base de cualquier pantalla: espacios, alineación y cómo se reparte el ancho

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

### Repartir el espacio

`grow()` le da a un componente el espacio que queda. Si varios crecen, se lo reparten:

```=
```

```=
```

### Alinear

`justify-content` reparte el contenido a lo largo del contenedor, y `align-items` lo alinea en el otro sentido:

```=
```

```=
```

Una `Row` empieza con `align-items: center`, y una `Column`, con `stretch`, así que su contenido ocupa todo el ancho. `align-self` cambia solo uno de ellos.

### Continuar en otra línea

```=
```

```=
```

Con `flex-wrap: wrap`, los que no caben continúan abajo. `gap` separa tanto las columnas como las líneas.

### Tocar todo el contenedor

Una `Row` o una `Column` con `onTap` responde como un solo botón, y `:active` es su estilo mientras se presiona:

```=
```

### Agregar y quitar

`add(...)` y `remove(...)` cambian el contenido después de crear el contenedor. Si el contenido depende de datos, es más sencillo describirlo con un [`Dynamic`](@dynamic) o un [`ListView`](@listview), que se actualizan solos.

### Errores comunes

- **`grow()` no hace nada.** Al contenedor no le sobra espacio porque ocupa solo lo que necesita. Dale `grow()` también al contenedor.
- **El contenido se sale por abajo.** Ninguno de los dos se desplaza. Coloca el contenido en un [`ScrollView`](@scrollview).

## Stack | `Stack(base)` | Coloca componentes encima de otro | Una etiqueta sobre una foto, un contador sobre un icono o un botón flotante

```=
```

```=
```

El primer componente decide el tamaño, y `Place` indica dónde va cada uno de los demás: una esquina, un lado, `CENTER`, o `FILL` para cubrirlo todo. Para un ejemplo completo, consulta el [botón flotante](/examples/#floating).

### Encima de una foto

```=
```

```=
```

`margin` separa cada uno del borde. Uno negativo lo saca un poco.

### Cubrirlo todo

`Place.FILL` le da a un componente el tamaño completo. Sirve para una capa sobre el contenido, por ejemplo mientras se guarda algo:

```=
```

```=
```

La capa también recibe los toques, así que lo de abajo no se puede usar hasta que desaparezca.

### Un botón sobre una lista

```=
```

El `Stack` necesita `grow()` para que la lista tenga altura. Dale a la lista un `padding` al final, para que el botón no tape la última fila.

### Errores comunes

- **Lo que va encima se corta o no cabe.** El primer componente decide el tamaño. Dale un `height`.
- **`Stack` es ambiguo.** Java tiene otra clase con ese nombre en `java.util`. Agrega `import roboj.ui.Stack;`.

## ScrollView | `ScrollView(...)` | Se desplaza cuando el contenido no cabe | Formularios y textos largos. Mantiene el campo activo encima del teclado

```=
```

Ocupa el espacio libre de la pantalla y mantiene por encima del teclado el campo en el que se escribe. Crea todo lo que contiene, así que para muchos elementos parecidos usa un [`ListView`](@listview). También acepta [`onRefresh`](@listview#deslizar-para-actualizar).

### Un formulario largo

Un formulario con varios campos debe poder desplazarse, porque el teclado ocupa la mitad de la pantalla. El campo activo sube por sí solo.

```=
```

Lo que está fuera del `ScrollView`, como este botón, queda fijo.

### Su altura

Tiene `grow()` desde el principio, así que ocupa lo que queda de la pantalla. Para un área más pequeña, dale un `height` y quita el `flex-grow`:

```=
```

### Actualizar

```=
```

Funciona como en un [`ListView`](@listview): llama a `done` también cuando hay un error.

### Errores comunes

- **Un `ListView` dentro de un `ScrollView`.** Los dos se desplazan en el mismo sentido. Usa solo la lista.
- **Mil filas dentro de un `ScrollView`.** Las crea todas a la vez, y la pantalla tarda en aparecer. Un [`ListView`](@listview) solo crea lo que se ve.
- **No se desplaza.** Está dentro de una `Column` sin `grow()`, que crece tanto como su contenido. Dale `grow()` a esa `Column`.

## ScrollRow | `ScrollRow(...)` | Se desplaza hacia los lados | Categorías, tarjetas o una galería de fotos que se detiene en cada una

```=
```

```=
```

Con `snap()` siempre se detiene al principio de uno, como en una galería de fotos. Un `width` de 80% deja ver parte del siguiente, lo que indica que hay más contenido.

Si el contenido viene de un signal, dale una lambda que devuelva la lista de componentes. Puede ir dentro de un `ScrollView`: RoboJ distingue la dirección del gesto.

### Tarjetas que se detienen en el borde

```=
```

```=
```

Un porcentaje en `width` es de lo que se ve, no de toda la fila.

### Hasta el borde de la pantalla

Si la pantalla tiene `padding`, la fila se corta antes del borde. Para que las tarjetas pasen por él, dale el `padding` a la fila y no a la pantalla:

```=
```

### Desde un signal

```=
```

Cuando el signal cambia, todo el contenido se crea de nuevo. Para decenas de elementos es suficiente. Para cientos es mejor un [`ListView`](@listview) vertical, porque `ScrollRow` crea todo lo que contiene.

### Errores comunes

- **Nada indica que hay más.** Elige un `width` que deje ver parte del siguiente.
- **Acciones importantes al final de la fila.** No todos los usuarios la desplazan. Coloca primero las más usadas.

## Divider | `Divider()` | Una línea que separa | Horizontal o vertical

```=
```

`background` cambia su color, y `height`, su grosor.

### Entre filas, o vertical

`margin` deja espacio a su alrededor. Dentro de una `Row`, con `width` y `height`, es una línea vertical:

```=
```

```=
```

Si cada grupo ya tiene su propio fondo, un `gap` los separa bien y la línea no hace falta.

## ListView | `ListView(datos, clave, fila)` | Una lista larga que solo crea lo que se ve | Miles de filas. Búsqueda, títulos de sección, acciones al deslizar y actualizar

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

## Image | `Image(origen, descripción)` | Un archivo, una imagen de internet o una foto | Redonda, recortada o entera. Carga en segundo plano

```=
```

```=
```

El segundo texto describe la imagen para los lectores de pantalla. El origen puede ser un archivo de `res/`, una dirección que empiece con `https://` o un `Signal<Photo>`.

Si defines solo `width` o solo `height`, conserva sus proporciones. Si defines los dos, `object-fit: cover` llena el espacio y recorta lo que sobra, y `contain` muestra la imagen entera.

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

## TextField | `TextField(pista)` | Un campo de una línea | Correo, teléfono, números y contraseñas, con el teclado de cada uno

```=
```

`bind` lo conecta con un signal en las dos direcciones. [Formularios](#formularios) muestra uno completo, con validación.

| | |
|---|---|
| `keyboard(...)` | `TEXT`, `NUMBER`, `EMAIL`, `PHONE` o `URL` |
| `password()` | Oculta lo que se escribe, con un ojo para verlo |
| `onSubmit(...)` | Se ejecuta con el Enter del teclado |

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

## TextArea | `TextArea(pista)` | Un campo de varias líneas, que crece al escribir | Notas, comentarios y borradores. Hasta la altura que decidas

```=
```

Tiene los mismos métodos que [`TextField`](@textfield), excepto `password()` y `onSubmit(...)`, porque Enter empieza otra línea. `min-height` es su altura inicial, y con `max-height` se desplaza a partir de ese punto.

### Limitar su altura

Crece con el texto, y con una nota larga puede sacar lo demás de la pantalla. Con `max-height` deja de crecer y se desplaza por dentro:

```=
```

### Contar las letras

```=
```

```=
```

Es mejor permitir que el usuario pase el límite y lo vea que cortar lo que está escribiendo.

### Conservar un borrador

Con un signal que [se guarda solo](#guardar-datos), lo escrito sigue ahí si la app se cierra:

```=
```

Vacíalo después de enviar: `draft.set("")`.

## Select | `Select(pista, opciones)` | Elige una opción de una lista | Textos u objetos propios, en un panel en la parte de abajo

```=
```

Al tocarlo, muestra las opciones en un panel en la parte de abajo. Mientras no se haya elegido nada, el signal es `null`. Si las opciones no son texto, `show(...)` indica cómo escribirlas: `.show(Category::name)`.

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

## DatePicker y TimePicker | `DatePicker(pista)`, `TimePicker(pista)` | Eligen un día o una hora | Un calendario y un reloj en el idioma del teléfono, con 12 o 24 horas

```=
```

El calendario y el reloj están en el idioma del teléfono, y la hora usa 12 o 24 horas igual que él. `every(15)` indica qué minutos se pueden elegir: de 5 en 5 si no se indica, o 10, 15, 20, 30 o 60.

### Empezar vacío o con un valor

El signal decide lo que se ve al principio. Con `null`, el campo muestra su pista y el calendario se abre en el mes actual:

```=
```

Para el día actual, usa `signal(LocalDate.now())`.

### El calendario

```=
```

En `styles.css`, los días son `.calendar-day`, el actual es `.calendar-today` y el elegido es `.calendar-chosen`. El reloj usa `.clock-choice` y `.clock-chosen`.

### Fechas que no son válidas

El calendario permite elegir cualquier día. Si el tuyo no puede estar en el pasado, indícalo y desactiva el botón:

```=
```

```=
```

### Unir el día y la hora

```=
```

`LocalDateTime` no tiene zona horaria. Si se envía a un servidor en otro país, conviértelo con `appointment.get().atZone(ZoneId.systemDefault()).toInstant()`.

### Cuándo usar otra cosa

- Para unas pocas horas fijas, como 9:00, 11:00 y 3:00, un [`Select`](@select).
- Para una duración en minutos, un [`Slider`](@slider).

## Slider | `Slider(min, max)` | Elige un número o un rango | Volumen, precios o distancias. Con pasos y con el valor a la vista

```=
```

Con dos signals tiene dos puntos, que no se cruzan. `bindWhole` es para un `Signal<Integer>`, y `bind`, para un `Signal<Double>`.

| | |
|---|---|
| `step(5)` | Solo pasa por múltiplos de 5 |
| `show(...)` | Escribe el valor encima de cada punto |
| `onRelease(...)` | Se ejecuta al levantar el dedo |

El signal cambia mientras el dedo se mueve, así que deja lo costoso, como consultar un servidor, para `onRelease`.

### Un número con su valor

`show(...)` escribe el valor encima del punto. También se puede mostrar en otro componente, porque está en el signal:

```=
```

`label(...)` le da un nombre para los lectores de pantalla, que también dicen el valor.

### Decimales

```=
```

`bind` es para `Signal<Double>`. Sin `step`, acepta cualquier valor entre los dos límites.

### Buscar al soltarlo

```=
```

Mientras el dedo se mueve, el signal cambia muchas veces. `onRelease` se ejecuta una sola vez, al final.

### Su aspecto

`color` es el de la línea y el borde del punto, y `font-size`, el del valor. El resto de la línea es `--border`.

```=
```

### Cuándo usar otra cosa

- Para un número exacto, como un precio, un [`TextField`](@textfield) con `Keyboard.NUMBER`. Mover un dedo no es preciso.
- Para pocos valores, como una cantidad de 1 a 5, dos [botones](@button) para sumar y restar.

## Checkbox y Switch | `Checkbox(texto)`, `Switch(texto)` | Encienden o apagan algo | Opciones de un formulario y ajustes que se aplican al momento

```=
```

Se usan de la misma forma. Usa `Checkbox` en formularios que se envían con un botón, y `Switch` para un ajuste que se aplica al momento. En `styles.css`, `:checked` es el que está encendido.

### Aceptar antes de continuar

```=
```

El signal se puede dar directamente a `enabled` y a `visible`, porque es una condición.

### Un ajuste que se recuerda

```=
```

[Guardar datos](#guardar-datos) explica cómo funcionan estos signals.

### Elegir varios de una lista

Guarda los elegidos en una lista y calcula cada casilla a partir de ella:

```=
```

El constructor con tres valores indica si empieza encendido y qué hacer cuando cambia. Es útil cuando no hay un signal para cada uno.

### Su aspecto

La casilla y la pista usan `--primary` cuando están encendidas. El texto acepta `color` y `font-size`, y `:checked` cambia el estilo del que está encendido:

```=
```

### Cuándo usar otra cosa

- Para elegir solo una de varias opciones, un [`Select`](@select).
- Para una acción, como borrar, un [`Button`](@button). Un interruptor representa un estado.

## ProgressBar y Spinner | `ProgressBar(() -> 0.4)`, `Spinner()` | Muestran cuánto falta o que algo está cargando | Una barra cuando se sabe cuánto falta, y un círculo cuando no

```=
```

`ProgressBar` va de `0` a `1` y se mueve con suavidad hasta cada valor nuevo. Cuando no se sabe cuánto falta, usa `Spinner`. En ambos, `color` es lo que se mueve.

### Mientras carga

No dejes la pantalla vacía. Muestra el `Spinner` solo mientras llegan los datos:

```=
```

Si también puede fallar, un [`Dynamic`](@dynamic) con los tres estados es más claro.

### Su tamaño y color

```=
```

```=
```

En `ProgressBar`, `background` es la parte que falta.

### Cuál usar

- **Se sabe cuánto falta**, como en un formulario por pasos o una meta del día: `ProgressBar`.
- **No se sabe**, como al consultar un servidor: `Spinner`.
- **Tarda menos de medio segundo:** ninguno. Un indicador que aparece y desaparece distrae.

Para un contenido que está por aparecer, hay un ejemplo de formas grises en [Animaciones](#animaciones).

## Dynamic | `Dynamic(() -> componente)` | Cambia su contenido según el estado | Carga, error y datos; los pasos de un formulario

```=
```

Ejecuta la lambda de nuevo cuando cambia un signal que lee, y reemplaza lo que mostraba. Para mostrar u ocultar algo que siempre existe, basta con `visible(...)`. [Contenido que cambia](#contenido-que-cambia) los compara.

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

## Drawing | `Drawing((canvas, w, h) -> ...)` | Un dibujo propio: un gráfico, un medidor | Líneas, círculos, arcos y texto en un lienzo, que siguen a tus datos

Cuando ningún componente hace lo que necesitas, dibújalo. `Drawing` te da un lienzo y su tamaño.

```=
```

La lambda de afuera lee los signals y la de adentro dibuja, así que el gráfico se vuelve a dibujar cuando cambia `days`. Si el dibujo siempre es el mismo, basta con la de adentro: `new Drawing((canvas, w, h) -> ...)`.

El lienzo tiene rectángulos, círculos, líneas, arcos, texto, imágenes y trazos. Los colores se escriben `0xAARRGGBB`: opacidad, rojo, verde y azul.

### El lienzo

Las medidas están en puntos y empiezan en la esquina superior izquierda. `w` y `h` son el tamaño dentro del `padding`. Entre otros, el lienzo tiene:

| | |
|---|---|
| `fillRoundRect(x, y, w, h, radius, color)` | Un rectángulo. Con `strokeRoundRect`, solo su borde |
| `fillCircle(x, y, radius, color)` | Un círculo |
| `line(x1, y1, x2, y2, width, color)` | Una línea. Con `polyline`, varias unidas |
| `arc(x, y, radius, start, sweep, width, color)` | Parte de un círculo, en grados |
| `text(text, x, y, font, color)` | Un texto. `y` es su línea base |
| `path(path, width, color)` `fillPath(path, color)` | Una forma libre: `Path.svg("M4 12h16")` |
| `save()` `restore()` | Guarda la posición y vuelve a ella después de `translate`, `rotate` o `scale` |

Un `Drawing` no tiene un tamaño propio: dale un `height`.

### Un medidor

```=
```

Los ángulos empiezan a la derecha y avanzan en el sentido del reloj, así que `-90` es la parte de arriba.

### Un gráfico de líneas

```=
```

```=
```

### Colores en modo oscuro

Los colores de un dibujo son números, así que no siguen el tema por sí solos. `Theme.isDark()` se lee como un signal:

```=
```

### Errores comunes

- **No se ve nada.** No tiene `height`, o al color le falta la opacidad: `0xFF006AF5` se ve y `0x006AF5` es transparente.
- **No cambia con el signal.** Lee el signal en la lambda de afuera, no en la que dibuja.
- **Un lector de pantalla lo omite.** Agrega un `label(...)` que diga lo que muestra el dibujo.
