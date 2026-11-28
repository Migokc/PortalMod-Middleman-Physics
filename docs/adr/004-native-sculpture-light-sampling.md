# Native-style Sculpture light sampling

Status: Accepted

## Context

On a 5 × 0.5 × 5 Sculpture, hemisphere normalization assigned the same AO to floating blocks as to touching blocks. The three-block-tall case also exposed zero-light samples from inside the floor: the bottom row received skylight 120 while the next row received 240.

Minecraft 1.16.5 distinguishes inset faces when selecting AO samples. Its AO brightness mixer also substitutes face light for zero neighbour samples. The relevant renderer and skylight classes were inspected from the installed, mapped game jar; decompiled inspection files stay in the ignored build directory.

## Decision

Retain tile-vertex sampling and a render-local world-cell cache. Fade AO using the gap between the surface and the occluder's extent along its normal. Substitute face light for zero packed-light samples before interpolation, as the native AO mixer does. The canonical entity atlas batches default to flat shading: enable smooth interpolation only during their upload/draw and restore their previous shade model immediately afterward. Preserve their batching and transparency order. A GPU gradient test guards against entire tiles inheriting a provoking vertex's AO.

Ordinary blocks contribute once through native world-light data and contact AO; do not paint another projected shadow over that lighting. Add a short-range, feathered contact pass from transformed Sculpture geometry onto all six directions of ordinary block and other Sculpture faces. Keep the pass depth-tested with depth writes disabled, respect the AO setting, reject coplanar backing, and cache only current geometry. This avoids rebuilding terrain chunks every animation frame. These are local ambient contact shades, not modifications to the world's light-propagation engine.

For Sculpture-cast shadows, derive contrast from the live native lightmap and use broader falloff. Subtract the caster's loss from the receiver's current skylight rather than clamping it against full daylight: otherwise a naturally shaded cell can cancel the added shadow and punch a hole. This follows brightness, daylight and block light rather than imposing fixed opacity. Keep geometry caching separate from the changing lightmap.

## Consequences

The per-Sculpture **Old shading** option bypasses vertex AO/world-volume sampling and custom shadow casting/receiving, using the original uniform renderer light with existing directional lighting. Its NBT boolean defaults to false when absent, so existing saves retain current shading. The flag travels through the same save, copy, storage-conversion and multiplayer update paths as the other Sculpture settings.

Fractional-height faces no longer turn separated blocks into full-contact occluders. Bottom-row lighting does not inherit darkness from inside the floor. Adjacent tiles still sample shared world data consistently; neither light nor AO is one value for the entire Sculpture. Tests cover the reported dimensions, floating L-shaped blocks, three-block wall rows, retained contact AO, and native brightness response.
