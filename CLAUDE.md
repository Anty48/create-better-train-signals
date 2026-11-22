# Create: Better Train Signals (port NeoForge 1.21.1)

Port a NeoForge 1.21.1 (Java 21, ModDevGradle) del mod de `../Create better train signals` (Forge 1.20.1). Mismo setup que
`../Spanish-Cantilevers-NeoForge-1.21.1`. Rama `neoforge-1.21.1` del mismo repo, sin merge con `main` (ver README.md).

- Código y comentarios en español, sin tildes en el código (igual que Spanish-Canteliver). Textos de juego en `en_us`, `es_es`, `ca_es`.
- Create se compila contra jars locales en `libs/` (flatDir + `fg.deobf`), no desde maven.
- La cabeza de semáforo **hereda** `SignalBlock`/`SignalBlockEntity` de Create: no reimplementar la señal, solo añadir encima.
- El ámbar se calcula en el servidor con `SignalPropagator.collectChainedSignals` (ver `senal/LecturaVia`). Son clases internas de Create: si se sube de versión de Create, revisar `SignalBoundary` y `SignalPropagator`.
- Los modelos los hace el usuario en Blockbench y los deja en `modelos/` (reglas en `modelos/README.md`). Los focos encendidos los pinta el renderer, no el modelo.
- Catálogo de señales y checklist (Claude Docs): https://claude.ai/code/artifact/66af807a-f5f0-4a08-ba9c-d89ca162249a
- Verificar con `./gradlew build` después de cada cambio de código.
