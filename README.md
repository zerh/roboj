# RoboJ

**Apps para iOS y Android en Java 25.** Una sola base de código, una sola interfaz y un simulador de escritorio que se actualiza al guardar.

> Versión 0.1, experimental. Consulta el [estado por plataforma](#estado).

## Probarlo

Solo necesitas el [JDK 25](https://adoptium.net).

| Windows | Mac / Linux |
|---|---|
| Doble clic en `probar.bat` | `./probar.sh` |

Con el simulador abierto, cambia un texto en `examples/tareas/src/tareas/HomeScreen.java` o un color en `examples/tareas/res/styles.css` y guarda. La app se actualiza sin perder lo que estabas haciendo.

| En el simulador | |
|---|---|
| Rueda o arrastrar | Desplazar |
| Arrastrar desde el borde izquierdo | Volver, como en iOS |
| `Esc` | Atrás |
| `Ctrl/Cmd + D` | Modo oscuro |
| `Ctrl/Cmd + R` | Reiniciar sin conservar el estado |

## Crear una app

```bash
./roboj create mi-app      # en Windows: roboj create mi-app
cd mi-app
./roboj dev
```

La app incluye su propia copia de RoboJ en `lib/`. En VSCode, ábrela con las extensiones de Java recomendadas y pulsa F5.

```java
public class HomeScreen extends Screen {
    private final Signal<Integer> count = signal(0);

    public HomeScreen() {
        title("Contador");
        add(
            new Text(() -> "Total: " + count.get()),
            new Button("Sumar", () -> count.update(n -> n + 1))
        );
    }
}
```

`() -> ...` se vuelve a ejecutar cuando cambia un signal que leyó. Un valor directo queda fijo.

## Componentes

`Text`, `Button`, `TextField`, `Checkbox`, `Switch`, `Row`, `Column`, `ScrollView`, `ListView`, `Dynamic`, `Drawing`, `Divider`, `Spinner` y `Screen`.

Todos aceptan `addClass`, `style`, `visible`, `enabled`, `onTap`, `grow` y `label` (texto para lectores de pantalla). Dentro de una pantalla tienes `navigate(...)`, `back()` y `toast(...)`. Para trabajo en segundo plano, `Tasks.run(trabajo, listo, error)`.

## Estilos

Un subconjunto de CSS en `res/styles.css`. Lo que no se soporta da error con su línea; nunca se ignora.

- **Selectores:** `.clase`, `Componente` y los estados `:active`, `:disabled`, `:focus` y `:checked`. Sin selectores anidados.
- **Tamaño y espacio:** `width`, `height` (y `min-`/`max-`), `padding`, `margin`, `gap`
- **Flex:** `flex-grow`, `flex-wrap`, `align-items`, `align-self`, `justify-content`
- **Aspecto:** `background`, `color`, `border`, `border-radius`, `box-shadow`, `opacity`, `transform`
- **Texto:** `font-size`, `font-weight`, `line-height`, `text-align`, `text-decoration`
- **Movimiento:** `transition` con `ease`, `linear`, `cubic-bezier(...)` o `spring(rigidez, freno)`
- **Tema:** variables en `:root` y `@media (prefers-color-scheme: dark)`

## Llevarla al teléfono

```bash
./roboj check          # avisa si usas algo que no existe en los teléfonos
./roboj run android    # necesita Android Studio (o su SDK)
./roboj run ios        # necesita una Mac con Xcode
```

La primera vez se crean las carpetas `android/` e `ios/`. Son tuyas: cambia ahí permisos, íconos y versiones. RoboJ solo reemplaza `app.jar` y los recursos.

Sin Mac, `.github/workflows/roboj.yml` compila el ejemplo para ambas plataformas en GitHub Actions.

## Java 25 en los teléfonos

Antes de D8 (Android) y MobiVM (iOS), RoboJ convierte las clases compiladas:

- Los records pasan a ser clases normales y los `switch` con patrones, comparaciones directas.
- Los métodos recientes más usados (`isBlank`, `strip`, `repeat`, `toList`, `getFirst`, `Math.clamp`...) se cambian por versiones propias.
- Lo que no se puede convertir, como los virtual threads o `HttpClient`, se avisa con archivo y línea.

La lista de API disponibles sale del código del runtime de MobiVM 3.0.2.

## Estado

| | Estado |
|---|---|
| Simulador de escritorio | Funciona; probado en Linux |
| Conversión de Java 25 | Funciona; comparada con el original y leída por el lector de bytecode de MobiVM |
| Android | El código compila contra la API de Android. **Falta probarlo en un teléfono** |
| iOS | El código compila contra los bindings de MobiVM 3.0.2. **Falta probarlo en un iPhone** |

**Todavía no hay:** imágenes, texto de varias líneas, diálogos, animaciones al mover filas, mapas, cámara, notificaciones, ni VoiceOver en iOS.

## Cómo está hecho

```
core/      signals, componentes, layout, CSS, gestos y scroll
desktop/   simulador (Java2D)
lower/     conversión de Java 25 y verificador de API
cli/       el comando roboj
phones/    proyectos base de Android e iOS
template/  lo que genera "roboj create"
```

```bash
java tools/Build.java test    # compila roboj.jar y corre las pruebas
```

## Licencia

[MIT](LICENSE). La física del scroll es una adaptación de Flutter (BSD) y la fuente incluida es Inter (OFL); ver [NOTICE](NOTICE). RoboJ no está afiliado a RoboVM, MobiVM, Flutter, Google ni Apple.
