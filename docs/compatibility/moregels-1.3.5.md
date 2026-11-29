# More Gels 1.3.5 integration

Compared with the official 1.3.4 jar, 1.3.5 expands `GelApi` to version 3. The
[release changelog](https://modrinth.com/mod/portal-mod-more-gels/version/1.3.5)
announces public compatibility hooks and four gels. Its registry also adds a
Reactive Gel block alongside Expansion, Compression, Reaction and Retention.

Middleman 0.15.69 reads coatings, mixes, canonical colors, adhesion traits and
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

The new paint, splash, wash, panel and landing events offer future extension
points. Full support for the new gels on transformed surfaces is not implied:
Reaction needs a transformed contact and signal source; size gels have their
own scaling system; Retention needs pickup restrictions as well as adhesion.
`GelContext.underfootAll` also needs transformed contacts when integrating
effects that consume it instead of `standing` or singular `underfoot`.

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
