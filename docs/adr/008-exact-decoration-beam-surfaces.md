# Exact decoration surfaces for PortalMod Mod lights

Status: Accepted

## Context

Voxelized decoration blockers made thin, rotated faces occupy nearby cells. Shaft shading inherited axis-aligned normals. The registry also mixed client/server worlds at matching block coordinates. Beam illumination used absolute positions where native emitters expect relative coordinates, and mistook tint-event depths for colours.

## Decision

Cache immutable surfaces per world. Trace Sculpture planes in their local frame and use the same plate/rod mesh as the piston renderer. Merge adjacent coplanar texture repeats without filling holes. Native block tracing remains responsible for real blocks. Decoration anchors do not supply a second block-shaped obstruction.

Reuse the native shaft fine mask, supplying analytic hit depths and transformed normals. Clip shaft volume rays against the same geometry. During native merged surface projection, skip duplicate decoration-depth rejection: its comparison uses the first pixel depth at the merged patch centre and can reject a valid slope. The native patch receiver check also recognizes actual decoration planes, without requiring a solid world block behind them. Cones merge their native first-hit result with exact decoration intersections.

Invalidate overlapping emitter caches when registered geometry changes. Keep registries isolated by world and release them on unload. Register after tile loading rather than recursively querying world data while reading chunk NBT. Receiver illumination is supplied by the native cached light overlays; the duplicate per-frame vertex lighting and subdivisions were removed by ADR 010.

## Consequences

No synthetic blocks or eighth-block collision grid are needed for light occlusion. Thin tilted surfaces retain their depth and normal. Shadow silhouettes still use the native fine-mask resolution, and Minecraft world-light propagation remains block based. This is CPU surface intersection integrated with the existing renderer, not hardware ray tracing. The existing Lights toggle remains opt-in, saved and independent of physical collisions.

Regression coverage includes one-pixel rotated surfaces, piston mesh faces across UV seams, translation invariance, native shaft mask depths/normals, cone first hits, world isolation, movement, ghosting and disabling Lights.
