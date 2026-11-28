# Independent Sculpture shadows

Status: Accepted

## Context

The atlas render type already provides directional lighting. Multiplying vertex colour by another directional factor darkened Sculpture faces twice. Drawing cast shadows from the model renderer also made visible shadows depend on the caster's visibility. The original constant-opacity polygons produced hard edges and used collision boxes which could extend beyond visible block geometry.

## Decision

Keep per-vertex world light and outward ambient occlusion, with no extra directional multiplier. Render cast shadows once per world/portal view after opaque geometry and before translucent atlas effects. Cull each shadow's influence independently of the model.

Use continuously feathered projected geometry. Feather the silhouette in world space before clipping to each receiver, so tile boundaries cannot become shadow borders. Read visible block outlines for ordinary block receivers and transformed faces for Sculptures. Ordinary blocks contribute through the native light grid and contact AO; do not add a second projected shadow for them. Fade contact AO with surface separation instead of normalizing distant occluders to full contact strength. Calibrate Sculpture-cast contrast against the current native lightmap instead of fixed alpha. Keep colour writes enabled and depth writes disabled; low-alpha edges must not be discarded. Keep native block lighting on Sculptures independent of the cast-shadow overlay.

Cache only the current mesh per Sculpture, refresh moving transforms, and invalidate nearby cached geometry on block changes. Ghost Sculptures participate in neither casting nor receiving. Shadows remain vertical skylight/ambient projections, not a point-light or sun-angle renderer.

## Consequences

Offscreen models retain visible shadows. Translucent foreground effects keep their normal ordering and shadows do not change receiver depth. Regression checks cover duplicate directional shading, continuous edge falloff, angled clipping, offscreen casters, block and Sculpture receivers, geometry removal, and unchanged depth buffers.
