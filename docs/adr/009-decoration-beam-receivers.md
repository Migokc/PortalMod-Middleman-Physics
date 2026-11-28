# Exact light receivers with native pixel shadows

Status: Accepted

## Context

Native light shafts projected whole shadow texels beyond a rotated receiver. Their single-normal pixels also omit small fragments when a pixel straddles two faces. Cone ray interception alone did not add any receiver geometry to the cone renderer. The Raycast switch gated occlusion registration but did not gate vertex illumination.

## Decision

Retain the shaft's native shadow texture resolution. Use conservative face coverage in that mask, preserving the true centre-ray depth whenever it exists. Clip projected light polygons to actual Sculpture and piston faces, interpolating light attributes along the cuts. Complete the visible fragment of the second face at shared pixel boundaries. This keeps straight receiver outlines separate from deliberately pixelated cast shadows.

Supply exact, outward-facing decoration polygons to the native cone survey. Reuse its plane, outline, light falloff, cone clipping and rendering stages. Mark these patches for the native block-entity pass so opaque decoration rendering cannot overwrite them. Merge decoration intersections into the survey's own visibility rays as well as the common cone ray method. Keep helper reflection isolated to the optional add-on renderer.

Gate native receiver/occluder registration with the saved per-object Raycast flag. Base-model lighting is independent of this flag (ADR 010). Preserve the independent Sculpture Old shading control.

## Consequences

Rotated receivers do not need synthetic world blocks or larger shadow textures. Geometry caches are still invalidated by the existing movement/settings path. Fine face-boundary processing happens during native mesh preparation and retains current geometry only. Regression checks cover cone output, light vertices staying within rotated faces, complete face coverage, shared pixel boundaries, and disabled receivers in both renderers.
