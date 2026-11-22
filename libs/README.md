# libs/

Jars necesarios para compilar y lanzar el `runClient` (no se suben al repo). Nombres exactos:

| Archivo | De dónde sale |
|---|---|
| `create-6.0.8.1.jar` | Create `1.20.1-6.0.8` **sin** la carpeta `META-INF/jarjar/` (si no, Registrate se carga dos veces) |
| `registrate-1.3.3.jar`, `flywheel-1.0.5.jar`, `ponder-1.0.91.jar` | sacados de `META-INF/jarjar/` del jar de Create |
| `jei-15.62.0.217.jar` | JEI 1.20.1 forge 15.62.0.217 (solo para probar) |

Son los mismos que usa `Spanish-Canteliver/libs/`; se copiaron de ahí.

Para `runClient` hace falta además `run/mods/mixinextras-0.4.1.jar` (Create lo lleva dentro, pero aquí se le quitó
el jar-in-jar). Se copia de `../Spanish-Canteliver/libs/`.
