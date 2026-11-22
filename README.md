# Create: Better Train Signals (NeoForge 1.21.1)

Port a **NeoForge 1.21.1** del mod de `main` (Forge 1.20.1, carpeta `../Create better train signals`).
Mismo `mod_id` (`bettertrainsignals`), mismo contenido. Rama `neoforge-1.21.1` del mismo repo, con historia propia:
**no se mergea con `main`**; se mantiene al dia con un merge a 3 bandas (base = el commit de Forge de la ultima
sincronizacion).

Ultima sincronizacion: Forge `0b508a5`.

## Diferencias con la version de Forge

- Red: payloads (`CustomPacketPayload` + `StreamCodec`, registro en `ModRed`) en vez de SimpleChannel.
- Bloques: `useItemOn` / `useWithoutItem` en vez de `use`; `playerWillDestroy` devuelve el estado.
- Block entity y SavedData con `HolderLookup.Provider`; las posiciones en NBT se guardan a mano como `{X, Y, Z}`.
- Modelos de las bombillas con `ModelResourceLocation.standalone`; la caja de dibujo esta en el renderer.
- Modelos escalados con `"loader": "neoforge:elements"` (en Forge, `forge:elements`).
- Datapack en singular (`loot_table`, `recipe`, `tags/block`) y recetas con `result.id`.

## Compilar y probar

```
./gradlew build        # jar en build/libs/bettertrainsignals-neoforge-<version>.jar
./gradlew runClient
```

Requiere los jars de `libs/` (ver `libs/README.md`). Java 21.
