# One cached beam-lighting path

Status: Accepted

## Context

The initial integration used dense base-model subdivisions and vertex lighting while native receivers were incomplete. Once shaft and cone receivers worked, this fallback still scanned all emitters, built temporary scenes, traced rays, and sampled AO at the extra vertices on every visible render. In the instrumented hidden-client probe, 144 renders of a stationary, thin rotated Sculpture emitted 92,160 base vertices with Raycast on versus 3,456 with it off (451 ms versus 17 ms). This is CPU probe timing with a recording vertex sink, not a measured in-world FPS result.

## Decision

Use the native cached receiver overlays as the sole beam-lighting path. Remove the per-frame emitter scan, vertex raycasts, and beam-specific base-mesh subdivisions. Keep ordinary world lighting and AO in the base renderer. Preserve exact receiver polygons, pixelated shadows, block-entity draw phases, and per-object Raycast flags in the native integration.

## Consequences

Raycast no longer increases base-model vertex count for Sculptures or pistons. Native overlay drawing still has a cost proportional to visible light geometry. Regressions verify matching enabled/disabled base counts, unchanged static native mesh identities, and invalidation on movement/settings changes, alongside receiver coverage and cone/shaft output.
