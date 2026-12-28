# @NAME@

A plugin for [RoboJ](https://zerh.github.io/roboj/).

| | |
|---|---|
| `roboj-plugin.properties` | Its name, who implements it and what it needs |
| `src/` | What the app uses, and the version of the simulator |
| `android/` | The code for Android |
| `ios/` | The code for iPhone |
| `example/` | An app to try it |

From this folder, `roboj dev`, `roboj test`, `roboj run android` and `roboj run iphone` use the example. `roboj pack` makes the `.jar` that others add to their apps:

```
roboj add @NAME@.jar
```
