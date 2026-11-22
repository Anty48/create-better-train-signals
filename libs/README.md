# libs/

Jars necesarios para compilar y lanzar el `runClient` en **NeoForge 1.21.1** (no se suben al repo). Nombres exactos:

| Archivo | De dónde sale |
|---|---|
| `create-6.0.8.jar` | Create `1.21.1-6.0.8` (neoforge), **sin** `META-INF/jarjar/` (si no, Registrate & co. se cargan dos veces) |
| `flywheel-1.0.5.jar`, `ponder-1.0.64.jar`, `registrate-1.3.0.jar` | sacados de `META-INF/jarjar/` del jar de Create |

Son los mismos que usa `../Spanish-Cantilevers-NeoForge-1.21.1/libs/`; se copiaron de ahí.
