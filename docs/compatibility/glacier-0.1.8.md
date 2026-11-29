# Glacier 0.1.8 compatibility

Compared the installed 0.1.8 jar with the cached 0.1.7 jar and the author's
[0.1.8 changelog](https://modrinth.com/mod/portalmod-glacier/version/0.1.8).
The project metadata does not link a public source repository. Inspection of
upstream bytecode/decompiled classes stays in the ignored build directory.

## Integration changes

- Glacier's model collision resolver and Middleman's rigid bodies must not
  both move the same cube. While prop physics is enabled, Middleman reads the
  native model profile for its hull and suppresses the duplicate resolver.
  Native Glacier collision behavior remains available with prop physics off.
- Model envelopes are cached per live entity size/profile and follow resizing.
  Native collision settings can change the hull without changing entity size.
- Glacier's weight API determines native mass; Air Cubes use quarter gravity
  and lower drag, and Ascension Cubes use upward gravity. Native held-cube
  weight controls remain in Glacier, avoiding a second carry-weight modifier.
- Frozen, zero-gravity, and frictionless Ice Pick settings reach the native
  body. Water/Wire Mesh cube block permeability delegates to Glacier's API.
- Glacier Adhesion Gel is recognized by the surface-gravity search even
  without More Gels. Glacier's native cube attachment controller yields to
  the rigid body. Ordinary/native behavior remains when physics is disabled.
- Existing laser/fizzler APIs and the orbit-pose cleanup wrapper remain.
  Orbit Cubes and rocket turrets remain excluded from prop physics.
- Held tri-shot targets and distance/velocity checks invert the entrance's
  actual transform instead of traversing the exit's next portal. Return paths
  follow the directed cycle. Ordinary paired portals retain their routes.

## Super buttons

Button terrain has low friction inside the prop solver only. Resting cubes
move smoothly toward the shared center of the full four-block button.
The assistance preserves normal velocity and does not catch fast-moving or
held cubes. Player friction and Minecraft block slipperiness are unchanged.
Both PortalMod's super button and Glacier's cube super button use this path.

## Verification commands

```powershell
python build.py --test
python src/test/game/run.py --glacier --base-only
python src/test/game/run.py --compat
python src/test/game/run.py --settings --base-only
```

The Glacier-specific regression covers new cube gravity, model envelopes,
solver ownership, configured mass, tags, and four-quadrant button centering.
It also checks held traversal and recovery on all three native tri-shot slots,
including mixed floor and wall orientations.
The base-only settings probe also checks the core button without Glacier.
All add-ons remain optional; no Glacier runtime dependency is declared.

The strict core-only run excludes GeckoLib and every add-on and verifies the
loaded mod list. It exercises cube/turret bodies, resting floor contact,
repulsion coating and washing, free and held wall/floor portal traversal and
return, and actual plain/coated cube/turret renderer vertices with physical
rotation. The helper probe code uses no optional API in this mode.

Version 0.15.68 passed the five native regression configurations, the complete
add-on compatibility suite, the Glacier-specific probe, and the strict
core-only gameplay/rendering probe. Button centering was checked against the
shared center from every quadrant, including a physical settling check.
