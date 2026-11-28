# Prop rotation in the unscaled render frame

Status: Accepted

## Context

Pehkui scales the dispatcher stack before invoking the entity renderer. Some renderers scale it again: Glacier's big and small cubes apply fixed model scales. Compensating only for Pehkui inside LivingRenderer leaves the extra scale around the physics pivot. The previous test simulated one scaled matrix and missed this actual rendering path.

## Decision

Capture the entity's feet frame after dispatcher translation and before Pehkui's model scale. At the existing model-rotation hook, factor the renderer's local transforms out using that frame, apply physical rotation around the physics center, and restore the local transforms afterward. Keep Pehkui's model-height interpolation adjustment. Transform normals through the same frame. This preserves each renderer's own model transforms without scaling the physical pivot again.

Keep the frame in a render-thread stack to support nested/duplicate entity rendering. Close it in the renderer's existing finally block and clear stale frames at render boundaries. Direct callers without a dispatcher frame retain the previous Pehkui fallback. Manual turret beams remain outside the model-rotation scope.

## Consequences

The fix covers fixed renderer scales as well as Pehkui scales without importing Glacier or Pehkui classes. Physics dimensions and simulation are unchanged. Regression tests capture actual dispatcher/model vertices for storage, resizing, big and small cubes, compare rotations with the physics pivot, and exercise settled and changing sizes at multiple render fractions.
