# More Gels 1.3.5 integration

Compared with the official 1.3.4 jar, 1.3.5 expands `GelApi` to version 3. The
[release changelog](https://modrinth.com/mod/portal-mod-more-gels/version/1.3.5)
announces public compatibility hooks and four gels. Its registry also adds a
Reactive Gel block alongside Expansion, Compression, Reaction and Retention.

Middleman 0.15.70 reads coatings, mixes, canonical colors, adhesion traits and
gravity through the public API when those methods exist. More Gels remains
optional; no More Gels types enter the public API adapter's signatures.

The magnetic-force implementation changed `pullOn(LivingEntity, AxisAlignedBB)`
to `pullOn(World, Vector3d, AxisAlignedBB, PortalEntity)`. A required Mixin shadow
of the old method prevented 0.15.68 from loading with 1.3.5. The adapter now
resolves these internal signatures lazily, and the updated redirect recovers the
entity from `GelContext`. Physics props retain face-aware attraction and native
coat forces feed their bodies. Ordinary entities retain the native force path.

`GelApi.handsOff(Predicate<Entity>)` is not registered globally. More Gels uses
it to skip motion effects, including the entire `coat` handler. That handler
also dispatches non-motion coating behaviors. Skipping it without splitting
those behaviors would risk losing existing gel properties. Targeted movement
hooks remain necessary.

Moving Sculpture and panel contacts are included in `GelContext.underfootAll`
and `CoatSurfaces.touching`. Expansion and Compression use More Gels' native
size controller. Retention uses its native adhesion, jump and pickup rules,
with transformed face contacts supplied by Middleman.

Reaction Gel detects pressure against the transformed patch and supplies
redstone and native antline sources without placing blocks or spawning proxy
entities. It retains the native ten-tick release hold and immediately removes
the source when the coating disappears. Signals are available at the patch's
world cell and its decoration/panel controller. Existing antline blocks and
active native sources keep their own state.

Painted Reactive Gel defaults to Repulsion while off and Propulsion while on.
A Gel Container sets the off choice; sneaking sets the on choice. Choices and
the effective state are serialized with the Sculpture tile or panel coating,
including NBT copies. Washing removes the coating and its per-tile choices.
Redstone and the controller's indicator input drive the selection.

The public paint, splash, wash, panel and landing events remain available for
future integrations. Global movement ownership is still deliberately not
enabled for physics props, for the coating-handler reason above.

Verification commands:

```text
python build.py --test
python src/test/game/run.py --compat
python src/test/game/run.py --settings --physics-off --compat
python src/test/game/run.py --settings --base-only
```

The compatibility suite exercises native magnetic updates and resting-body
stability, adhesion on all six faces, gun coating/washing, laser reflection,
Sculptures and portal carry. Core-only checks load without More Gels or other
add-ons. The hidden clients use disposable saves and no desktop input.
