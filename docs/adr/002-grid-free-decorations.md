# Grid-free decoration storage

Status: Accepted

## Context

Sculpture and hydraulic piston geometry can move away from its original block. Keeping an invisible block at the origin prevents placing liquids or ordinary blocks there. Animation inputs, piston attachments and portal support already use that original BlockPos as a stable address.

## Decision

Keep existing block storage by default. A per-object wrench toggle converts between block storage and a persistent, non-interactive `WorldObject` entity. The entity owns the same tile data and ticks the same animation/collision code. Forge entity tracking synchronizes its data; chunk entity persistence saves it. The renderer uses the existing atlas batches and transformed geometry.

Typed decoration registries resolve Sculptures and pistons independently of the real block entity at the address. Never override general World.getTileEntity: a chest and a virtual Sculpture must remain independently accessible. Keep original coordinates for native wireless/antline inputs, piston anchors and mounted portal support. Read wireless links explicitly through the optional integration.

To restore block storage, require an empty original cell. Spawn a persistent replacement before removing a block-backed object; roll back when spawning or block mutation fails. No automatic world conversion is performed. Liquid-filled piston mounts use virtual storage from placement.

## Consequences

Ordinary blocks and liquids can share the original address without affecting decoration data. One decoration retains each link address; placing another decoration there is refused, while ordinary block placement remains available. Conversion changes backing objects, so open controls and other references resolve the current typed registry entry. The same version is required on client and server.

Regression checks cover liquid mounts, data round-trips, real block-entity coexistence, reverse conversion, physical parts, Ghost behavior, native wireless signals and live entity tracking.
