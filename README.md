# PortalMod: Middleman & Physics



Forge 1.16.5 add-on for PortalMod 1.3.2 or newer. Install PortalMod: Middleman & Physics and PortalMod on both sides. This mod includes Box3D4j and its native runtime. Supported add-ons activate their integrations when installed. The server simulates collisions, rotation and momentum and uses PortalMod to cross linked portals.



| Mod | Props |

| --- | --- |

| PortalMod | Storage, companion and vintage cubes, Gabe, and sentry turret |

| ApertureProps | Redirection and Schrödinger cubes |

| PortalMod Extra | Cube, dirty storage, companion and reflection cubes, plus radio |

| PortalMod Mod | Detachable camera, chair, and bomb turret |

| PortalMod Glacier | Cubes, including Hopping and Resize Cubes |

| PortalMod Additions | Cubes, cores, and radio |



PortalMod add-ons and Pehkui are optional. If ApertureProps is installed, use 1.2.1 or later. Entities that extend PortalMod's `Cube` class get physics automatically, with Glacier's Orbit Cube excluded. Other `TestElementEntity` props can opt in through `PhysicsProps.register(new ResourceLocation("modid", "prop"))` on both sides during setup. Physics hulls follow live entity dimensions, including Pehkui's hitbox scaling.



When Glacier is installed, player pose queries clean up collision contexts even when another mod returns early. This prevents a growing context stack from slowing later collision checks. Existing outer platform contexts and normal pose-fit results are preserved. The compatibility wrapper is omitted when Glacier's pose hooks are absent.



## Build



Use Python 3 and a JDK with `javac --release 8` support. Building all integrations uses the local SKlauncher jars for Forge 36.2.34, PortalMod, ApertureProps 1.2.1, PortalMod Mod and GeckoLib 3.0.106. The first build downloads the pinned Box3D4j runtime from ModLabs and verifies its SHA-256.



```powershell

python build.py

```



The output is `build/libs/sableprops-0.15.79.jar`. Use `--launcher` or `--instance` to select another SKlauncher directory or instance. Install the same version in `mods` on the client and server.



Run `python build.py --test` for the native regression checks. Run `python src/test/game/run.py` for the real-client Sculpture contact checks, using this workspace's cached Forge runtime and native libraries in `build/verify/game`. The latter creates disposable worlds in `build/sculpture-game`, keeps its window hidden, and never captures the desktop pointer or sends keyboard/mouse input. Results appear in `build/sculpture-game/console.log`. It still uses local CPU, memory and GPU resources.



Run `python src/test/game/run.py --orbit --base-only` for repeated pose-query scope checks with PortalMod and Glacier. Add `--compat` to include the supported test add-ons. The probe checks client/server cleanup, nested platform contexts, exceptional returns, blocked poses and nearby Sculptures.



Find Gel Helper in the PortalMod: Middleman & Physics Creative tab or use `/give @s sableprops:gel_helper`. Hold the item or the PortalMod wrench to reveal and edit placed helpers. Right-click to set the width, height, depth, and offsets from the helper block's lower corner. The offsets move the entire volume. Gradual effect is optional. With a face selected, settings fade toward the opposite face. With Center selected, settings fade toward every face. The small amber box marks the selected source. The closest helper with an effect applies where volumes overlap.



Use Ctrl + Pick Block in Creative to copy the complete configuration, including bounds and falloff. Place the copied item to reuse those settings relative to its new location.



Propulsion Gel acceleration controls how quickly movement builds under input. The helper defaults to 20 blocks/s² when it has a custom top speed. Enter 0–240 blocks/s² to override it. Leave both fields blank to use the gel's normal movement. The helper's top speed limits added acceleration and preserves incoming momentum. Flat and angled surfaces use the same propulsion acceleration, drag and speed rules; inclines redirect launches without an extra uphill boost or ramp speed cap.



Run `python build.py --test` to check native contacts, portal filtering, carry, and gel behavior against the packaged jar with PortalMod alone and with the supported add-ons.



Run `python src/test/game/run.py --compat --heap 5G` for the isolated, hidden-client checks of Sculpture rays, camera obstruction, piston anchoring, Pehkui rendering, Glacier fields, FrankenTurret hopping and native hardlight bridge contacts. This requires the corresponding add-ons in the testing instance and does not control desktop input.



Glacier fields retain their entity-specific collision and fizzler exemptions. ApertureProps beams reflect from Refractive Smokescreen Fields and stop at Light Disruption Fields. Additions hardlight bridges use their thin, oriented plate for physics props; entities can still push props normally. Physical prop rotation is applied in the dispatcher's feet frame before Pehkui and renderer-specific scaling, including Glacier's big/small cube renderers. This keeps the pivot aligned while preserving model size and scale interpolation. Fabulous graphics is unavailable; its crossed-out option retains the previous Fast or Fancy setting and explains the restriction on hover.

Run `python src/test/game/run.py --pehkui --base-only` for the real-renderer vertex regression with Pehkui and Glacier. It covers storage, resizing, big and small cubes at several sizes, rotations and render fractions, including resizing transitions.



Select Hydraulic Piston in the PortalMod: Middleman & Physics Creative tab. The blue outline shows the foot and the amber outline shows the head. Right-click each surface to mount it. Crouch to center either end on the block face or Sculpture tile. Crouch and right-click the air to cancel. The piston follows Sculpture anchors when they transform. Break the visible piston to remove it. Mounting through water or lava uses grid-free storage and leaves the liquid intact.



Right-click any piston part with the PortalMod wrench to open its side panel. Set thickness from 1–20 pixels, enable physical collisions, toggle **Occupy block space**, or cycle between foot/head, head/foot, two feet and two heads. Each foot uses an `r1` sleeve; each head uses an `r2` rod. Matching ends telescope symmetrically and the opposite-end section is inverted. The **r1 stretch** slider sets 0–16 pixels per block in 0.25-pixel steps (default 1); two-foot layouts retain r1 at both ends with an r2 connector covering the remaining span. The rate saves and copies through NBT. Thickness defaults to 10 pixels; all parts resize together. Collisions are off by default and use the oriented foot, head and telescoping rods when enabled. Solid parts play metal footsteps; breaking a piston plays its block break sound. Ctrl + Pick Block copies its settings, including block-space preference; mount the copied item at two new points.



The piston uses `piston2.bbmodel` and PortalMod's `block/platform_beam` texture from the block atlas. Resource-pack replacements, including higher-resolution and animated textures, apply to the piston too. Plate corners and borders stay pinned while the center repeats; mirrored rod UVs keep their top and bottom details pinned while the middle repeats upward from its bottom edge. Small parts clip the fixed details rather than compressing them. The outer rod (`r1`) starts at its modeled one-block length and gains one model pixel per block of additional span beyond the two-block model. The inner rod (`r2`) telescopes to cover the rest. Both retract smoothly at short spans.



Run `python src/test/game/run.py --piston --base-only` for an offscreen GPU preview of the baked item and three piston widths/lengths. Add `--piston-pack` to check a 32px beam replacement. Captures are saved under `build/sculpture-game`.



The Sculpture uses its own top, side and bottom textures until a tile is assigned a material. Its inventory/hand model is a 3D cube with fixed modeled axes. Crouch while placing the Sculpture item to spawn a Sculpture Cube; ordinary placement still creates a Sculpture block. The cube inherits PortalMod holding, portals and gel behavior. Only the solid cube body has collision. Its crossed markers remain along world X/Y/Z, roll only about their own axis toward the active camera, and follow the cube center at fixed offsets as the body rotates. The item and prop markers remain fully bright without directional shading and retain their own colors when the body is gel-coated.

Open a Sculpture with the wrench to edit it in the live world. The camera starts at your current view; your body remains in the world and fades within two blocks using a fine screen-space coverage pattern, preserving native depth and material lighting. Right-drag to look, use WASD to fly, E/Q for up/down movement, Shift for faster travel, the mouse wheel to move forward/back, and middle-drag to orbit the Sculpture’s center, and Shift + middle-drag to pan. Camera travel is bounded by the current render distance around the player. **Frame** centers the Sculpture for orbiting from the current viewing direction; **Player view** returns to the player's eyes.

The left toolbar independently toggles Move, Rotate, Scale and Pivot gizmos; several may be visible together. Numeric settings stay on the right. Ctrl/Shift keeps whole-block and angle snapping while dragging. Changes remain a local preview until **Done**; Cancel/Escape restores the saved Sculpture and the original camera. Undo/redo and the animation timeline remain available.

Run `python src/test/game/run.py --editor --base-only` for hidden-client checks of camera entry/restoration, world/player rendering, combined tools, numeric input, projected gizmo dragging, transparency and the distance limit.

Select **Animate** in the editor. Set the time in seconds, edit the pose, then choose **Add Key** to capture only the Position, Rotation, Scale, or Pivot tracks changed at that time. An unchanged pose adds no keys; capturing another edited track at the same time preserves the existing keys. Click a key in one track and choose **Delete Key** to remove it. Drag a key to retime it, or drag a key on the **All** row to move everything keyed at that time. Choose a curve and direction on the destination key to control motion into it. Shift-click either setting to cycle backward. Drag an empty part of the timeline or press **Play** to preview the motion with attached pistons.



Redstone or an active antline indicator beside the Sculpture's original block powers the animation. For wireless control, right-click the Sculpture with PortalMod Mod's Panel Linkage Indicator item, then place and power the marked indicator. The Sculpture holds the last pose while powered and reverses from its current pose after all inputs turn off.



Crouch-right-click a Sculpture with a block item to place it into the nearest available world grid cell within reach. Crouch-right-click a Sculpture tile with the wrench to open its texture controls. Cycle the source face, rotate it by 90°, or choose a connected layout for compatible blocks such as Lunecast, Blackplate, and Stormcast. The layout button cycles through the vertical pair, horizontal pair, and 2×2 panel where they fit. Crouch while using Pick Block to copy the tile's material.



Sculpture tiles inherit the assigned block's portal-projectile transparency and each laser mod's pass-through rules. Energy pellets use the assigned material's collision solidity. These checks apply only to the hit tile; coatings that reflect lasers keep their reflection behavior. Picking and camera obstruction still use the Sculpture geometry.



Reflection Gel coatings, reflective glass and materials tagged/configured as reflective mirror ApertureProps and Glacier beams off each Sculpture tile's exact normal, including angled tiles and More Gels' film compatibility. More Gels' Deflection Gel keeps its metal-deflection behavior and does not mirror lasers. Sculptures and hydraulic pistons use Minecraft's standard atlas batches so foreground transparent effects blend over them in the normal rendering phases.

The live editor temporarily uses GUI scale 3, or a smaller scale when needed to fit the window, and restores the previous setting on exit. Position handles are shorter, scale handles are separate squares, and pivot handles are smaller axes with round tips. Rotation rings keep their existing size. Enabled gizmos share one X/Y/Z label set, placed on the outermost visible handles.

The **Fill material** bucket opens a picker containing the player's inventory blocks before painting is enabled. Choose **Fill face** for the current face's existing tiles, **Connected area** for the clicked contiguous material region, **Face default** for a face that keeps its material when scaled, or **All-face defaults** for all six expandable faces. The default modes clear individual material overrides on the affected faces; coatings remain unchanged. Click the material button to choose another inventory block. Fill previews are saved with **Done** and discarded with **Cancel**. Up to 64 fills can be saved per editor session.

Crouch-place the Sculpture item on any part of a PortalMod cube dropper to assign the Sculpture cube instead of placing it in the world. The dropper returns the Sculpture item when its configuration is removed or replaced.

The Sculpture texture side panel has an **Old shading** toggle. It defaults off for new and existing Sculptures. Enabling it restores simple uniform lighting and disables custom AO and shadow casting/receiving for that Sculpture; the choice saves and copies through NBT.

Sculpture lighting interpolates per vertex within each tile. Short-range contact AO affects nearby real block faces and other Sculptures in all directions; cast shadows use a separate skylight pass. Disabling **Occupy block space** changes storage, not lighting: a real block placed at the old address still shades nearby visible geometry. Finishing a real-block break imposes a five-tick decoration-break cooldown, and holding that mining click cannot break a newly exposed Sculpture or piston.



## Try it in a chamber

Open **Mods → PortalMod: Middleman & Physics → Config** for the mod's settings. **Optimized portals** is a live client toggle. It reorders the same portal visibility samples, caches stable opening geometry, scans portal entities once per frame, and shares Sculpture geometry preparation across portal/reflection views. It preserves resolution, recursion limits and view-specific visibility. Ordinary portals use their renderer hooks; World Portals and reflective liquids benefit from the shared Sculpture preparation when Sculptures are present.

Nested portal/reflection views also reuse temporary visible-chunk snapshot storage. Each snapshot remains independent for its whole frame; only its backing capacity is reused next frame. Copies and the native restore order remain intact. The pool retains at most 32 buffers and releases chunk references each frame, with a native allocation fallback beyond that limit or when optimization is off. World Portal security-camera captures use the same pool.

Enable **Portal profiler (F3)** in the same Config screen to diagnose a scene. It is off by default. F3 shows the busiest view groups; the log records all measured groups every five seconds. CPU time is split into setup, terrain, entities, block entities and other work; CPU self time excludes nested children. GPU times include children and must not be added together. GPU results are collected asynchronously when supported, without waiting for the GPU. Turn profiling off after collecting a comparison with **Optimized portals** on and off.

**Physics props** defaults on and applies at the next world/server start. Turning it off restores native prop movement, collision/rendering, carrying and turret behavior, disables our prop coatings and rigid-body simulation, and leaves Sculpture/panel collisions and surface gels enabled. The server's policy is sent to clients; a remote client cannot change it. Preferences live in `config/sableprops-client.toml` and `config/sableprops-common.toml`. Install this version on both client and server.

Run `python src/test/game/run.py --settings --physics-off --base-only` to check the disabled-physics policy and retained surface behavior in an isolated client. The normal `--objects --base-only` suite also compares portal visibility with optimization on/off and verifies identical shadow pixels with shared preparation.

Run `python src/test/game/run.py --portal-work --compat` for native nested capture restoration, exception cleanup, pooled storage reuse, real world-render CPU phase hooks, and GPU timestamp coexistence with an elapsed-time query, followed by the full compatibility suite.



Drop two cubes onto one another or onto a ledge to see stacking and tumbling. Send a loose cube through a linked portal pair and check that it exits moving in the new direction. Test a floor button, faith plate and fizzler with a stock cube and with an add-on cube.



Press **F3 + B** to see the oriented physics box in cyan. Props snap upright on pickup and can tilt against obstacles. On a portal crossing the entry-to-exit rotation preserves the prop's angle relative to the portal. Fizzled props keep their vertical and horizontal drift without gravity until they disappear. PortalMod Mod controls a cube's movement while it rides a vacuum tube and uses the grate's **Cube Rolling** wrench setting.

With More Gels installed, Adhesion Gel turns free props' physics gravity toward its exposed surface within one block of their rotated bounds. Adhesion-coated props detect nearby solid surfaces over the same distance, including transformed plate/tile ray hits. Leaving the surface's range restores their underlying gravity; pickup and disintegration retain their normal suspension behavior. Native cube/coat freezing is bypassed only for active physics props. Attraction Gel targets its exposed face and fades into contact without reverting to center-seeking or tangential pull.

PortalMod Additions' Paint Gun and More Gels' Gel Gun paint visible Sculpture tiles, including rotated and clipped faces, using the projectile's splash radius. Water/cleansing shots wash those tiles. The guns retain their native gel choices and ordinary block/prop hit paths. Cleansing Gel washes prop coatings instead of becoming a coating; existing cleansing coats are removed when physics props update.

Gun-applied Repulsion Gel uses the same five-block physics bounce as tube coatings. Native coat data is read from More Gels and Additions, and their separate entity bounce impulses are skipped for simulated props using that response. Native coat synchronization does not erase independent physics coatings; explicit wash requests and cleaner projectiles still wash them. Propulsion ramp exits retain the upward velocity of climbing the incline instead of reducing the complete launch vector to its horizontal speed. Gravity and airborne drag remain unchanged.



At three blocks from the player, a held prop briefly pulls toward a closer point in front of them or nudges toward the aperture it needs to cross. At four blocks it releases, with up to two extra blocks of range during fast separation. Distance follows the linked portal route from the player's eyes to the physical prop. Normal carry follows the crosshair through the openings it actually intersects. You can walk through a linked portal while holding a prop, or back up while aiming through the same portal to pull it back. The turret lens, laser and firing cone follow its physics pose. At 60 degrees of tilt, turrets fire in different directions within their view cone for three seconds before shutting down. ApertureProps beams trace through linked apertures and clip against rotated prop bodies. The radio and camera use boxes fitted to their models. Moving plates on PortalMod Mod panels and tall panels collide with normal entities and physics props during their animations.



Both panel sizes carry standing entities during motion. Aim a gel container at the moving plate or let gel from a vacuum tube hit it. Collect the coating with a gel container, break it with left-click, or wash it off with vacuum-tube water. A tall plate can hold a different coating on each half. Gel attached with the Panel Linker returns to a world block when the panel reaches a pose where the linked block can land.



Absorbable leaning panels take gel too. Portals sit at the outer surface of the coating and close if washing off Conversion Gel leaves their surface unportalable. Running uphill off a Propulsion Gel ramp carries speed into the air along the incline, using normal gravity and drag after takeoff. Repulsion Gel boosts the first jump and can also launch entities running from Propulsion Gel once they build up speed.



Propulsion Gel reduces contact friction. Flat Repulsion Gel surfaces launch props about five blocks on their first bounce and preserve the energy of higher drops. Props hitting glass at 12 blocks/s or faster break a 3-by-3-by-3 glass area around the prop. PortalMod Extra Aperture Glass is protected. A resting prop launches as soon as it acquires Repulsion Gel coating and rebounds about five blocks high on flat ground. Both kinds of Repulsion Gel rebound play PortalMod's bounce sound. Enable **Gel Leaves Tube** on a PortalMod Mod vacuum grate to coat props with discharged gel. A fresh tube splat also coats turrets within its footprint. Water blocks and discharged tube water wash the coating off. Linked Schrödinger cubes share both coating and washing.



The rigid-body simulation supports PortalMod portal pairs in the same dimension.



The Sculpture texture side panel also has **Ghost** and **Occupy block space** controls. Ghost keeps the model visible while collisions, gel contacts, camera obstruction, projectiles and lasers pass through. The wrench and non-crouched block material assignment still select it. Ghost Sculptures do not cast shadows.



Turning off **Occupy block space** saves the object independently of the block grid. Ordinary blocks, block entities and liquids can then occupy its original cell. Settings, animation, gel, portal support, piston anchors and antline/wireless link coordinates stay attached to the decoration. Existing objects keep block storage until you switch it off. To turn block storage back on, clear the original cell first; the toggle never replaces a block or drains liquid. Each decoration keeps one original link address, so another decoration must start in another cell before being transformed to overlap it.

Grid-free Sculptures and pistons use persistent backing entities saved with their anchor chunk. Persistence checks exercise Minecraft's entity-save gate, compressed chunk NBT and native entity loader, preserving decoration configuration and real blocks sharing the anchor cell.



Sculptures use transformed face normals, per-vertex world light and outward ambient occlusion. Coplanar real blocks behind a face do not create an artificial AO seam. Soft, geometry-clipped skylight shadows move with the Sculpture and conform to visible block outlines and other Sculptures. Native block shading on Sculptures comes from Minecraft’s world-light grid and contact AO, without a second projected overlay. Contact AO fades across a gap, including on half-block-thick Sculptures. Sculpture-cast shadows use broader falloff and the current native lightmap contrast, so brightness settings, daylight and nearby lamps affect their strength. Shadows render in a separate pass before translucent effects, so an offscreen caster does not remove its visible shadow. Ambient occlusion supplies only ambient shading; Minecraft keeps its existing directional lighting. These are vertical ambient/skylight shadows within 16 blocks below the object, not directional shadows from every torch or the sun. Receiver geometry is cached briefly; animation history is not retained.



Run `python src/test/game/run.py --objects --base-only` for grid-free storage, liquid mounting, Ghost, live networking, AO and offscreen shadow checks with only the required mods. Omit `--base-only` to check optional wireless indicators too.



While holding PortalMod Mod's wireless indicator in either hand, marked Sculptures use its native blue outline around their transformed shape. The outline follows animation and grid-free storage. Unmarked targets and ordinary block outlines keep the add-on's normal behavior.



Sculpture lighting is sampled at each tile vertex. Neighbouring tiles share world-cell data, not one brightness value. Zero-light samples from inside opaque neighbours use the face-light fallback used by Minecraft’s AO mixer, so a tall Sculpture’s bottom row does not inherit darkness from inside the floor.



PortalMod Mod light integration: enable **Lights** in a Sculpture or hydraulic piston's side panel to make it intercept light shafts and cones. Lighting traces transformed Sculpture faces and the piston's rendered plate/rod mesh. It does not insert placeholder blocks or voxelize the surrounding world. Shafts reuse PortalMod Mod's fine shadow mask with exact hit depths and face normals; the mask silhouette still has the native texture resolution. Geometry is cached per world and invalidates intersecting emitters when moved, removed, ghosted, or disabled. **Lights** defaults off and remains independent of physical collisions.

The **PortalMod Mod Raycast** switch controls both receiving beam light and intercepting it, independently for each Sculpture and piston. Cone lights submit the actual faces to PortalMod Mod's cone renderer, including its normal light/shadow clipping. Shaft shadows keep their native pixel mask; light projected onto decorations is clipped to the exact face outlines, with boundary fragments completed where one pixel touches two faces. This avoids the jagged overhang on rotated objects without increasing the shadow texture resolution. Run `python src/test/game/run.py --beams` for the isolated native-light regression check.

Raycast receivers use PortalMod Mod's cached shaft/cone overlays. Their base models retain the same vertex count with Raycast on or off; base-model drawing does not rescan emitters or trace lighting per vertex. Ordinary world lighting, AO, and textures retain their usual rendering path. Static receiver updates preserve native light mesh identities; movement and settings changes still invalidate the affected caches.

PortalMod 1.3.2 is the minimum runtime version; newer versions are allowed without version-specific adapters. Validation and compilation currently target 1.3.2. Its native multiplayer gel reporting replaces the old whole-tick propulsion workaround; custom panel/Sculpture bounce reports are likewise restricted to the local player. The build and hidden-client runner select the 1.3.2 core explicitly and exclude stale core copies. Run `python src/test/game/run.py --migration --compat` to check the updated core, packet ownership, solid portal shader/VBO, installed skin mixins, portal preparation, add-on surfaces, and raycast receivers in an isolated client.

Turning off **Physics props** disables rigid-body simulation while keeping prop coatings, their texture overlay, NBT persistence, and linked-cube synchronization. Vacuum impacts and turret splashes use the normal entity bounds in this mode; Paint Gun/Gel Gun coating and water/cleansing still work. Repulsion-coated props bounce using Minecraft travel, with a five-block first hop and preserved fall height on later landings. Propulsion/frictionless coatings retain sliding momentum without pushing through walls. Special More Gels coats continue using their native behavior. Held, fizzling, and tube-carried props do not receive the Minecraft coating movement response. Run `python src/test/game/run.py --settings --physics-off --compat` for the disabled-physics coating regression.

Glacier 0.1.8 integration reads its cube weight and model collision profiles, keeps Air/Ascension gravity and Ice Pick frozen/zero-gravity/frictionless settings, and delegates Water/Wire Mesh pass-through rules to Glacier. Middleman's active bodies replace the duplicate Glacier model solver; disabling prop physics restores native Glacier behavior. Held tri-shot props use the true inverse entrance transform for targeting and range checks, with recovery following the directed portal cycle. The full native regression suite and hidden probes cover these integrations; see [the compatibility notes](docs/compatibility/glacier-0.1.8.md).

Super buttons use low friction for physics props. Resting cubes move toward the shared center of the entire 2×2 button, including Glacier's cube super button. Once a cube presses the button, centering assistance stays with that cube until it leaves; other contacting cubes keep their own motion. The assistance does not teleport props, catch fast-moving cubes, or change player friction. Run `python src/test/game/run.py --glacier --base-only` for Glacier without other add-ons, or `python src/test/game/run.py --settings --base-only` to verify the core button with PortalMod alone.

More Gels 1.3.5 integration uses its public coating, color, adhesion and gravity lookups and adapts the changed magnetic-force entry point. See [compatibility details and limitations](docs/compatibility/moregels-1.3.5.md), including the new gels and why the global movement handoff is not enabled.

Held props use bounded local visual prediction while the server keeps simulating collisions and release momentum. Prediction yields near portals and during recovery. Static Sculpture edits settle before further physics ticks. Bare Sculpture floors give dropped items normal ground friction, and wall rubbing preserves jump/fall velocity. Sculpture faces below 80 degrees from horizontal are walkable; faces at 80–90 degrees remain solid walls and preserve sliding motion along the face. Glacier Clipbrush object filters apply to physics hulls, selected-fluid buoyancy uses the rotated hull, and super buttons align cubes to their closest equivalent cardinal orientation. A gentle physical lift lets a tilted cube clear a button's raised rim before gravity seats it. ApertureProps piston panels, heavy-duty platforms and elevator cabins use their published collision shells for prop contacts, including moving decks and cabin doors.


## License

This project's original code and assets use the MIT License; see [LICENSE](LICENSE). The built jar includes this license alongside the Box3D4j/Box3D/JavaCPP license and notice files. Third-party components retain their respective licenses. Minecraft, Forge, PortalMod, and supported add-ons are separate projects and are not relicensed by this project.
