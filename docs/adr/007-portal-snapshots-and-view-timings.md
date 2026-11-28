# Portal snapshot storage and per-view timings

Status: Accepted

## Context

PortalMod allocates a visible-chunk snapshot before each recursive world render. PortalMod Mod allocates equivalent snapshots for World Portals, reflections and security-camera captures. Replacing or sharing live chunk lists risks corrupting parent views. Existing total-frame timings do not identify the cost of each nested view.

## Decision

Reuse snapshot storage only at frame boundaries. Give each request a unique buffer for the entire frame, retaining at most 32 buffers; overflow and disabled optimization use native allocations. Keep every copy and native restoration, including finally blocks. Clear chunk references at the next frame and release retained arrays on disconnect. Optional constructor redirects cover installed renderer variants without requiring PortalMod Mod.

Provide an opt-in client profiler in the Mods Config screen. Track CPU phases per WorldRenderer view and pause the parent's CPU accounting during children. Label ordinary portal, World Portal, reflection and camera-capture contexts separately. Keep the F3 display short and log all measured groups periodically.

Use pairs of asynchronous GPU timestamp queries rather than nested elapsed-time queries. Poll availability once per frame; skip GPU samples if the bounded pool is full or hardware lacks support. GPU durations are inclusive of nested views; CPU self durations are exclusive. Aborted scopes are discarded at frame boundaries and queries are released on disable/disconnect. Timestamp queries can coexist with an existing elapsed-time query: [Khronos ARB_timer_query specification](https://github.com/KhronosGroup/OpenGL-Registry/blob/main/extensions/ARB/ARB_timer_query.txt).

Create query IDs at frame boundaries outside active elapsed-time queries. The local Intel HD Graphics 630 driver returned zero IDs when generating them inside such a query, despite valid timestamp calls working with IDs generated beforehand. Keep CPU measurements available and skip GPU sampling until the pool can be prepared safely.

## Consequences

This reduces recurring snapshot allocations, not chunk traversal or the number/quality of world renders. Per-view data makes later culling and quality decisions evidence-based. Tests check bounded storage, no within-frame aliasing, parent restoration after nested calls and exceptions, optimization-off behavior, exact CPU accounting, native phase hooks, and GPU-query coexistence. These counts are not a promise of an FPS gain in every chamber.
