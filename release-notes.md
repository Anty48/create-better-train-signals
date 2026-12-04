## 0.2.0-beta - Functions, frequencies and a separate 4th light

### New
- **Several functions per light** (up to 4), in priority order: the light obeys the highest function that has something to say right now (a track state that is happening, redstone that is on, Always off). Reorder them with the arrows.
- **New redstone effect "Turns this light off"**, so a redstone signal can override the functions below it.
- **Redstone Link frequencies:** a redstone function can listen to a Create Redstone Link frequency instead of wired redstone. Pick the two items from your inventory or search any item.
- **Warnings** for combinations that make no sense (two different track states on one light, repeated functions...). The config is saved anyway.
- **Automatic link stays put:** "Auto" picks the nearest signal ahead once and keeps it, even if another signal is placed closer later. It only searches again if that signal is broken or you choose Auto again.
- **Separate 4th light:** with 4 lights, the 4th one can sit apart below the head, on its own octagonal plate held forward of the post by a short arm. It keeps the signal's colors and works like any other light. Its height can be adjusted by a few pixels.
- **Signal Post with Plate:** the plate can be moved up or down pixel by pixel with a slider in its editor (or the arrow keys), and may stick out a little above or below the block. Handy to make room for the separate 4th light.
- **Style tab redesigned:** model dropdown and every setting on the left, a big 3D preview on the right.
- **Bigger signal window:** each light has its own card, and its number is shown inside its color box.
- **Control Centre Tablet:** your marker on the map shows your own skin.

### Fixes
- NeoForge: opening a Ponder scene from the signal window could crash the game.
- Z-fighting under the signal head and where the high speed head meets the post.
- Ponder scenes: centered base, no odd shadow over the buttons.
- Track marker tab: the sideways offset control no longer overlaps the bottom bar.

Signals placed with 0.1.0-beta keep their settings. As always with a beta, back up your worlds before updating.
