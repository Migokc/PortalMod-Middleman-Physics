# ApertureProps 1.2.1 compatibility

Compared the installed jar with cached ALPHA 1.2 and the author's
[1.2.1 changelog](https://modrinth.com/mod/apertureprops/version/FvvfoeBq).
The installed file matches the official release's SHA-512. Its SHA-256 is
`5d718393e6b1bc665ff2e48f2d7d6953e4548a2f87fb907ca438c159119d6553`.
Upstream bytecode inspection stays in the ignored build directory.

## Integration changes

- AP remains optional. If installed, version 1.2.1 or later is required;
  future versions still need testing. The former exact 1.2 requirement
  prevented Forge from starting with 1.2.1.
- AP removed its slanted-portal spawner and old physics implementation.
  Sculpture and linked-panel portals use Middleman's existing PortalMod
  mounted-frame path, including when AP is present. Middleman's bundled
  Box3D runtime supplies prop physics regardless of classpath order.
- Sculpture helpers use AP's entity mounting and three-argument snap API.
  Their saved local coordinates continue to follow transformed faces.
  Native mount validation delegates to that face for our attached helpers;
  normal AP helpers retain AP's block-face checks.
- The build selects the installed AP jar and removes stale cached AP jars.
  Game probes compile against the installed version, not the old cache.
- Laser traversal, rotated redirection, linked coatings, and platform-shell
  integrations remain. AP's linked Schrödinger laser behavior receives the
  original AP cubes; only external redirectors/reflectors use adapters.

The upstream update also adds cameras/monitors and building tools, reworks
cable boxes, renames plywood/insulation to plaster/backpanel, and changes
elevator braking and shaft checks. The jar additionally bundles Pneumatic
Diversity Vents. Its force controller writes entity velocity, which the
existing free-prop synchronization path reads; complete vent transport is
not covered by this compatibility audit.

## Verification commands

```powershell
python build.py --test
python src/test/game/run.py --compat --heap 5G
python src/test/game/run.py --settings --base-only
```

The AP update regression exercises angled Sculpture portal placement,
helper placement, lifetime, snapping, and NBT restoration. The compatibility
suite also exercises AP laser/material interactions and resting/moving
piston-panel, heavy-duty, and elevator shells. The strict core-only probe
checks that add-ons remain optional.
