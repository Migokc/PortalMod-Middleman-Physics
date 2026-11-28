# PortalMod 1.3.2 migration audit

Audited 2026-11-27 against Sable Props 0.15.61. Status: implemented in Sable Props 0.15.62; validation results below supersede the original audit status.

## Evidence

- Installed core: `portalmod-1.3.2-forge-1.16.5.jar`; add-on PortalMod Mod remains 2.3.1.
- Source revision: [c2121f8](https://github.com/snowy-shack/PortalMod/commit/c2121f8f6e9692f3cce3b930dba9883c7905eb8e), compared with the 1.3.1 version commit [1a7f6e2](https://github.com/snowy-shack/PortalMod/compare/1a7f6e2b36d82bce55b0ae09207eccee412a0da0...c2121f8f6e9692f3cce3b930dba9883c7905eb8e). All 14 intervening commits and the 31-file source diff were inspected.
- Both upstream changelog files still describe 1.3.1. The migration findings use the actual source and installed binary changes.
- All current main Java sources compile against 1.3.2 with the project's Forge-patched classpath. Compilation output is in `build/upstream-review/compile.log`.
- The migration targets exactly PortalMod 1.3.2. Support for 1.3.1 is retired with the upstream workaround.

## Migration changes (implemented)

| Priority | Location | Action and reason |
| --- | --- | --- |
| Blocking | `src/main/resources/META-INF/mods.toml:21` | Core support is now exactly `[1.3.2]`. 1.3.1 support is retired for this release. |
| Blocking for normal builds | `build.py:107` | The build selects the required 1.3.2 core, removes stale core copies from its cache, and the probe filters its compilation classpath to that version. README compatibility text is updated. |
| Important | `PanelMotion.bounceUp`, packet send near line 404 | The custom sender now checks the native local-player predicate. A real remote-player bounce was reproduced sending one packet before the fix; the regression also requires a positive local report. |

## Removed workaround

`LocalPropulsionTickMixin` duplicates the upstream local-player propulsion guard added in [38e6004](https://github.com/snowy-shack/PortalMod/commit/38e600475c46a39edced903836d2aab3e8cd7c19). It and its mixin-list entry are removed in 0.15.62. Reintroducing 1.3.1 support would require gating this workaround to the older implementation.

Our workaround cancels the entire remote player's pre-tick. Upstream now guards only client simulation/packet emission while retaining the remainder of attribute maintenance, so leaving the cancellation enabled also bypasses work upstream intends to keep.

Keep `PropulsionGelMixin`: its redirects add moving-surface gel contacts. Keep `RepulsionGelMixin`: its hooks add physical prop contacts and Gel Helper multipliers. Those are different responsibilities from the native networking fix.

## Keep, with regression verification

- Prop physics, portal carrying/rotation, turret behavior, coatings, sculpture/panel collisions and gels: the relevant native prop implementations did not change in this update.
- Shaft/cone receiver geometry, raycast flags and cached overlays: those integrate PortalMod Mod 2.3.1, which was not updated here.
- Portal visibility/chunk snapshot optimizations and mounted-surface rendering: their targeted signatures remain available. Native `renderDepth` now takes three matrices instead of one, but our current code does not target that private method or reference the removed `VertexRenderer` class. Mounted clipping should be exercised in the new solid/depth pass.
- The Fabulous setting restriction: upstream's AMD vertex-attribute fixes do not establish that the separate Fabulous/add-on transparency problems are fixed.

The native update also fixes Create frame/beam stickiness, goo replacing waterlogged blocks, crosshair alignment, armor-stand right-click handling, teleport hunger exhaustion, and the lifetime of the just-portaled movement flag. No matching Sable Props workaround was found to remove for these changes. Goo/waterlogging is separate from washing gel coatings off our objects.

## Installed add-ons

No installed jar directly references the removed `net.portalmod.core.util.VertexRenderer` class. Other installed PortalMod add-ons' declared core version ranges allow 1.3.2; Sable Props is the exact-version blocker. Targeted crosshair/color-picker hooks retain their target signatures. These static checks do not replace launch and rendering tests for the complete mod set.

## Migration verification

Run compilation and native regression configurations with the new core selected. Then use an isolated client for ordinary and floor/ceiling portal views, portal carrying and survival exhaustion, portals on transformed surfaces, stationary and animated raycast receivers, and skins/color-picker/crosshair interactions. Check two-player propulsion FOV and custom-surface bounce reporting separately.

## Implementation

0.15.62 updates the core dependency and build selection, removes stale cached core jars, removes LocalPropulsionTickMixin and its registration, and guards the custom bounce report with the native local-player predicate. The remote-player packet regression was reproduced before the guard changed. The game probe also checks remote propulsion attribute maintenance, a positive local packet report, new shader/VBO drawing, and relevant shader/GUI mixin class loading. Existing physics, surfaces, portal optimization and cached raycast integration are retained.

## Validation completed 2026-11-28

- `python build.py --test`: passed all five dependency configurations using the selected 1.3.2 core.
- `python src/test/game/run.py --migration --compat`: passed in an isolated client with the supported add-ons and installed skin mod. Local custom bounce sent exactly one packet; the remote bounce sent none. Positive synced remote propulsion ticks retained their speed attribute.
- The new solid portal shader and modern vertex attribute/VBO path drew the expected pixels in an offscreen GPU check; relevant shader, GUI and crosshair mixin classes loaded.
- Portal visibility/preparation, receiver geometry/toggles/static cache behavior, surface lighting/shadows, laser/material compatibility, gel guns, gravity gels, fizzlers, hardlight collision, persistence and multiplayer object synchronization checks passed.
- The packaged jar requires exactly PortalMod 1.3.2; the retired mixin is absent. The old core is absent from the compile/probe cache. Gameplay classes changed only in PanelMotion plus removal of the retired mixin.

## Runtime version policy from 0.15.63

The loader range is `[1.3.2,)`: 1.3.2 is the minimum and future versions have no upper version cap. No per-version adapters or runtime version branches are added. The build and regression baseline remains 1.3.2; allowing a later version is distinct from having tested it.
