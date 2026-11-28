# Optional physics and shared portal preparation

Status: Accepted

## Context

Prop physics needs to be optional without disabling decorative surfaces or gels. Its simulation runs on the server, while rendering and ray compatibility also run on clients. Independently enabling it per client would give different collision interpretations of the same prop.

Portal rendering already has view culling and recursion controls. The installed PortalMod opening test samples an 8×16 ray grid. It allocates opening points on each call and visits edge samples first. Recursive views also scan the same entity list and repeatedly prepare identical Sculpture geometry.

## Decision

Register a Forge Mods configuration screen. Store portal optimization as a live client preference, and prop physics as a common server preference latched for a server session. Synchronize the latter at login. Defer physics changes to the next world/server start to avoid replacing live rigid bodies during a carry or portal crossing. Preserve stored prop poses/coatings while physics is off and keep surface collision and gel systems enabled.

Reorder the existing visibility sample set from the center outward and lazily cache immutable world-space points. Invalidate on position/basis changes and keep every original ray available for fully occluded cases. Preserve the native profiler's diagnostic path. Leave nested World Portal occlusion exceptions intact. Optional injection points allow unpatched PortalMod builds to retain their native behavior.

Cache the portal entity list for one rendered frame. Share transformed Sculpture surfaces for a frame when world, partial tick, tile identities/revisions and block-change epoch match. Apply each view's culling separately. Keep lightmap sampling per view and reset prepared geometry at frame boundaries/disconnect. These optimizations do not reuse previous-frame visibility or lower image quality.

## Consequences

Hidden portals still require the full CPU sample set; central openings can terminate much earlier. Shared preparation reduces repeated work in nested views, including World Portals and reflective liquids containing Sculptures. Gains depend on the scene; this does not replace the full world-rendering pipeline or guarantee a particular FPS increase. Tests compare visibility with the original implementation, count repeated preparation, verify pixel equality, and start a separate world with prop physics disabled.
