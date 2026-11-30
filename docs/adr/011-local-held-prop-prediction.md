# Local held-prop prediction with continuous server authority

Status: Accepted.

## Context

Held prop snapshots arrive after the holding player's local camera and movement
inputs. Waiting for those snapshots makes carrying feel delayed. Handing the
rigid body to the client would require ownership transfer, collision validation
and momentum reconciliation at each grab/drop, including portal transitions.

## Decision

The server continuously simulates every prop and retains collision, damage and
release momentum authority. The local holder predicts presentation from the
current local carry anchor and the authoritative body-to-anchor offset. The
visual correction is capped at 1.5 blocks and clipped against world geometry,
Sculptures and applicable Clipbrush walls.

Corrections follow a spring response. Release blends back over at most 0.2
seconds without sending client velocity or body transforms to the server.
Portal epochs reset the prediction. Prediction yields near open portals and
during carry recovery until the server confirms the coordinate frame. Other
players continue to see server snapshots.

The position is sampled once per render frame with one shared partial tick,
so culling, lighting and portal render passes cannot advance it independently.

## Consequences

Local held movement can respond before the next server update without a new
ownership protocol. This is bounded presentation prediction, not a second
authoritative rigid-body simulation. It cannot remove network delay from remote
observers or gameplay impacts. Portal transitions intentionally retain server
timing.

Native regressions exercise delayed snapshots, the lead bound, collision
clamping, release convergence and epoch changes. These are deterministic
snapshot tests; they do not substitute for a multiplayer latency playtest.

The distinction between prediction and server authority follows the
[networked physics model described by Glenn Fiedler](https://gafferongames.com/post/networked_physics_2004/).
