# Create: Better Train Signals

Addon de Create 6.0.8 para Forge 1.20.1 (Java 17, ForgeGradle, mappings oficiales). Mismo setup que `../Spanish-Canteliver`.
Port a NeoForge 1.21.1 en `../Create-Better-Train-Signals-NeoForge-1.21.1` (rama `neoforge-1.21.1`, sin merge con `main`):
lo que se cambie aqui hay que portarlo alli.

- Código y comentarios en español, sin tildes en el código (igual que Spanish-Canteliver). Textos de juego en `en_us`, `es_es`, `ca_es`.
- Create se compila contra jars locales en `libs/` (flatDir + `fg.deobf`), no desde maven.
- La cabeza de semáforo **hereda** `SignalBlock`/`SignalBlockEntity` de Create: no reimplementar la señal, solo añadir encima.
- El ámbar se calcula en el servidor con `SignalPropagator.collectChainedSignals` (ver `senal/LecturaVia`). Son clases internas de Create: si se sube de versión de Create, revisar `SignalBoundary` y `SignalPropagator`.
- Los modelos los hace el usuario en Blockbench y los deja en `bbmodels n textures/`; `python tools/generar_recursos.py` los pasa al mod (escala x1.2, bombillas aparte, textura de la ventana, escena de Ponder). Las bombillas las pinta el renderer, no el modelo.
- Catálogo de señales y checklist (Claude Docs): https://claude.ai/code/artifact/66af807a-f5f0-4a08-ba9c-d89ca162249a
- Verificar con `./gradlew build` después de cada cambio de código.
