package dev.sableprops;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.mcreator.portalmodmod.block.AnimatedPanelTileEntity;
import net.mcreator.portalmodmod.block.AnimatedPanelBlock;
import net.mcreator.portalmodmod.block.PanelPlateSupportBlock;
import net.mcreator.portalmodmod.block.PanelLinkedBlocks.Link;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.BlockItem;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ActionResultType;
import net.minecraft.util.Hand;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.BlockRayTraceResult;
import net.minecraft.util.math.RayTraceContext;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.registries.ForgeRegistries;
import net.portalmod.common.sorted.gel.AbstractGelBlock;
import net.portalmod.common.sorted.gel.container.EmptyGelContainer;
import net.portalmod.common.sorted.gel.container.GelContainer;
import net.portalmod.core.init.SoundInit;
import net.portalmod.core.util.ModUtil;

public final class PanelGel {
    public interface Carrier {
        PanelGel sableprops$gel();
    }

    public static AxisAlignedBB modelBounds(TileEntity panel) {
        return Panels.modelBounds(panel);
    }

    public static boolean ownsSplashFace(World world, BlockPos cell, Direction face) {
        return AddonSupport.portalModMod() && Panels.ownsSplashFace(world, cell, face);
    }

    public static Hit atSplashFace(World world, BlockPos support, Direction face) {
        return AddonSupport.portalModMod() ? Panels.atSplashFace(world, support, face) : null;
    }

    static final double THICKNESS = 1.0 / 16;
    private final Map<Integer, Block> coatings = new HashMap<>();
    final ReactiveCoatings reactive=new ReactiveCoatings();
    long revision;
    private PanelFrame visualFrame;

    public static PanelGel of(TileEntity panel) {
        return ((Carrier) panel).sableprops$gel();
    }

    static PanelGel at(World world, BlockPos pos) {
        TileEntity tile = world.func_175625_s(pos);
        return tile instanceof Carrier ? of(tile) : null;
    }

    Block block(int slot) {
        return reactive.effective(coatings.get(slot),slot);
    }

    public void forEach(BiConsumer<Integer, Block> consumer) {
        coatings.forEach((slot,raw)->consumer.accept(slot,reactive.effective(raw,slot)));
    }

    public boolean isEmpty() {
        return coatings.isEmpty();
    }
    boolean hasReactive() {return coatings.values().stream().anyMatch(ReactiveCoatings::reactive);}

    public void write(CompoundNBT data) {
        reactive.write(data);
        if (!coatings.isEmpty()) {
            CompoundNBT gel = new CompoundNBT();
            coatings.forEach((slot, block) -> gel.func_74778_a(Integer.toString(slot), block.getRegistryName().toString()));
            data.func_218657_a("SablePropsPanelGel", gel);
        }
    }

    public void read(CompoundNBT data) {
        reactive.read(data);
        revision++;
        coatings.clear();
        CompoundNBT gel = data.func_74775_l("SablePropsPanelGel");
        for (int slot = 0; slot < 8; slot++) {
            ResourceLocation id = ResourceLocation.func_208304_a(gel.func_74779_i(Integer.toString(slot)));
            Block block = id == null ? null : ForgeRegistries.BLOCKS.getValue(id);
            if (block instanceof AbstractGelBlock) {
                coatings.put(slot, block);
            }
        }
    }

    public static AxisAlignedBB patch(AxisAlignedBB box, int slot) {
        double left = box.field_72340_a + (slot >> 2);
        double right = Math.min(left + 1, box.field_72336_d);
        double low = box.field_72339_c + (slot & 1);
        double high = Math.min(low + 1, box.field_72334_f);
        if (high - low < .01 || right - left < .01) {
            return null;
        }
        boolean front = front(slot);
        double face = front ? box.field_72337_e : box.field_72338_b;
        return new AxisAlignedBB(left, front ? face : face - THICKNESS, low,
            right, front ? face + THICKNESS : face, high);
    }

    public static boolean front(int slot) {
        return (slot & 2) == 0;
    }

    static int slot(AxisAlignedBB box, Vector3d local, boolean front) {
        int along = Math.max(0, Math.min(1, (int) Math.floor(local.field_72449_c - box.field_72339_c)));
        int across = Math.max(0, Math.min(1, (int) Math.floor(local.field_72450_a - box.field_72340_a)));
        return across * 4 + along + (front ? 0 : 2);
    }

    public static Hit trace(World world, Vector3d from, Vector3d to, double limit) {
        return trace(world, from, to, limit, false);
    }

    public static Hit traceImpact(World world, Vector3d from, Vector3d to, BlockPos cell, Direction face, double fraction) {
        if (!ownsSplashFace(world, cell, face)) {
            return trace(world, from, to, fraction + .0001);
        }
        Vector3d movement = to.func_178788_d(from);
        double length = movement.func_72433_c();
        if (length < 1e-8) {
            return null;
        }
        double extra = .22;
        Hit hit = trace(world, from, to.func_178787_e(movement.func_186678_a(extra / length)),
            Math.min(length + extra, fraction * length + extra) / (length + extra));
        if (hit == null) {
            return null;
        }
        double actual = from.func_72438_d(hit.point) / length;
        return hit.atFraction(Math.min(fraction, actual));
    }

    public static Direction splashDirection(World world, Hit hit, Vector3d movement) {
        Vector3d normal = splashNormal(world, hit);
        if (normal.field_72448_b > .35 && movement.field_72448_b < -.7 * movement.func_72433_c()) {
            return Direction.UP;
        }
        return Direction.func_210769_a(normal.field_72450_a, normal.field_72448_b, normal.field_72449_c);
    }

    public static BlockPos splashCell(World world, Hit hit) {
        Vector3d normal = splashNormal(world, hit);
        double inset = .015;
        if (hit.sculpture) {
            TileEntity tile = hit.sculpture ? Sculpture.at(world, hit.pos) : world.func_175625_s(hit.pos);
            if (tile instanceof Sculpture.Tile) {
                PanelFrame frame = ((Sculpture.Tile) tile).frame();
                AxisAlignedBB square = SculptureSquare.fromKey(hit.slot).bounds(frame.localBox, 0);
                Vector3d backing = frame.center.func_178787_e(PropGeometry.rotate(frame.rotation, square.func_189972_c()));
                inset += Math.max(0, hit.point.func_178788_d(backing).func_72430_b(normal));
            }
        }
        return new BlockPos(hit.point.func_178788_d(normal.func_186678_a(inset)));
    }

    private static Vector3d splashNormal(World world, Hit hit) {
        if (hit.normal != null) {
            return hit.normal;
        }
        PanelMotion.Sweep sweep = PanelMotion.sweeps(world).get(hit.pos);
        Vector3d side = new Vector3d(0, front(hit.slot) ? 1 : -1, 0);
        return sweep == null ? side : PropGeometry.rotate(sweep.after.rotation, side);
    }

    private static Hit trace(World world, Vector3d from, Vector3d to, double limit, boolean visible) {
        double distance = from.func_72438_d(to);
        if (distance < 1e-6) {
            return null;
        }
        Sculpture.Hit sculpture = Sculpture.trace(world, from, to, limit);
        Hit best = sculpture == null ? null : sculpture.gelHit(from.func_72438_d(sculpture.func_216347_e()) / distance);
        if (best != null) {
            limit = best.fraction;
        }
        return AddonSupport.portalModMod() ? Panels.trace(world, from, to, limit, visible, distance, best) : best;
    }

    public static Hit aimed(PlayerEntity player) {
        Vector3d eye = player.func_174824_e(1);
        net.minecraft.entity.ai.attributes.ModifiableAttributeInstance attribute = player.func_110148_a(ForgeMod.REACH_DISTANCE.get());
        double reach = attribute == null ? 5 : attribute.func_111126_e();
        Vector3d end = eye.func_178787_e(player.func_70676_i(1).func_186678_a(reach));
        World world = player.field_70170_p;
        BlockRayTraceResult wall = world.func_217299_a(new RayTraceContext(eye, end, RayTraceContext.BlockMode.OUTLINE,
            RayTraceContext.FluidMode.NONE, player));
        Hit hit = trace(world, eye, end, 1.000001, world.field_72995_K);
        if (hit == null || wall.func_216346_c() == RayTraceResult.Type.MISS) {
            return hit;
        }
        if (eye.func_72438_d(wall.func_216347_e()) + .06 >= hit.fraction * reach) {
            return hit;
        }
        return AddonSupport.portalModMod() ? Panels.blockedByPanel(world, hit, wall, eye, reach) : null;
    }

    public static boolean handles(ItemStack stack) {
        return stack.func_77973_b() instanceof EmptyGelContainer || gelBlock(stack) != null;
    }

    private static Block gelBlock(ItemStack stack) {
        if (stack.func_77973_b() instanceof BlockItem) {
            Block block = ((BlockItem) stack.func_77973_b()).func_179223_d();
            return block instanceof AbstractGelBlock ? block : null;
        }
        return null;
    }

    public static ActionResultType use(PlayerEntity player, Hand hand) {
        ItemStack stack = player.func_184586_b(hand);
        if (player.func_175149_v() || !handles(stack)) {
            return ActionResultType.PASS;
        }
        Hit hit = aimed(player);
        if (hit == null) {
            return ActionResultType.PASS;
        }
        return useAt(player, hand, hit);
    }

    static ActionResultType useAt(PlayerEntity player, Hand hand, Hit hit) {
        ItemStack stack = player.func_184586_b(hand);
        World world = player.field_70170_p;
        if (world.field_72995_K) {
            return ActionResultType.SUCCESS;
        }
        BlockPos target = new BlockPos(hit.point);
        if (!world.func_175660_a(player, hit.pos) || !world.func_175660_a(player, target)
            || !player.func_175151_a(target, player.func_174811_aO(), stack)) {
            return ActionResultType.FAIL;
        }
        Block current = current(world, hit);
        Block requested=gelBlock(stack);
        if(stack.func_77973_b() instanceof GelContainer&&requested!=null&&configureReactive(player,hit,requested)) {
            playChange(world,hit,SoundInit.GEL_PLACE.get());return ActionResultType.SUCCESS;
        }
        boolean creative = player.field_71075_bZ.field_75098_d;
        if (stack.func_77973_b() instanceof EmptyGelContainer) {
            if (current != null && change(world, hit, null) && !creative) {
                ItemStack filled = new ItemStack(current.func_199767_j());
                filled.func_77982_d(stack.func_77978_p());
                if (filled.func_77973_b() instanceof GelContainer) {
                    GelContainer.setAmount(filled, 1);
                }
                player.func_184611_a(hand, filled);
            }
        } else if (stack.func_77973_b() instanceof GelContainer) {
            Block block = gelBlock(stack);
            int amount = GelContainer.getAmount(stack);
            if (current == block && (creative || amount < 16)) {
                if (change(world, hit, null) && !creative) {
                    GelContainer.increaseAmount(stack);
                }
            } else if (current != block && (creative || amount > 0) && change(world, hit, block) && !creative) {
                GelContainer.decreaseAmount(stack);
                if (GelContainer.getAmount(stack) == 0) {
                    player.func_184611_a(hand, GelContainer.createEmptyContainer(stack));
                }
            }
        } else {
            Block block = gelBlock(stack);
            if (hit.sculpture && GunGel.cleanser(block)) {
                TileEntity tile = Sculpture.at(world, hit.pos);
                if (tile instanceof Sculpture.Tile
                    && GunGel.rinse((Sculpture.Tile) tile, SculptureSquare.fromKey(hit.slot), 1)) {
                    ((Sculpture.Tile) tile).changed();
                    playChange(world, hit, SoundInit.GEL_COLLECT.get());
                    if (!creative) stack.func_190918_g(1);
                }
            } else if (current != block && change(world, hit, block) && !creative) {
                stack.func_190918_g(1);
            }
        }
        return ActionResultType.SUCCESS;
    }

    private static boolean configureReactive(PlayerEntity player,Hit hit,Block requested) {
        World world=player.field_70170_p;
        if(hit.sculpture) {
            Sculpture.Tile tile=Sculpture.at(world,hit.pos);
            return tile!=null&&tile.configureReactive(SculptureSquare.fromKey(hit.slot),requested,player.func_225608_bj_());
        }
        if(hit.link!=null) return false;
        TileEntity tile=world.func_175625_s(hit.pos);
        if(!(tile instanceof Carrier)) return false;
        PanelGel gel=of(tile);
        if(!gel.reactive.configure(gel.coatings.get(hit.slot),hit.slot,requested,player.func_225608_bj_())) return false;
        gel.revision++;tile.func_70296_d();LeaningPanels.track(world,hit.pos,gel);
        world.func_184138_a(hit.pos,tile.func_195044_w(),tile.func_195044_w(),3);
        return true;
    }

    public static boolean change(World world, Hit hit, Block block) {
        return change(world, hit, block, block == null ? SoundInit.GEL_COLLECT.get() : SoundInit.GEL_PLACE.get());
    }

    public static boolean washFromTube(World world, Hit hit) {
        return change(world, hit, null, null);
    }

    public static boolean splashLinked(World world, Hit hit, Block gel) {
        return AddonSupport.portalModMod() && Panels.splashLinked(world, hit, gel);
    }

    private static boolean change(World world, Hit hit, Block block, SoundEvent sound) {
        TileEntity panel = hit.sculpture ? Sculpture.at(world, hit.pos) : world.func_175625_s(hit.pos);
        if (hit.sculpture) {
            if (world.field_72995_K || !(panel instanceof Sculpture.Tile)
                || !((Sculpture.Tile) panel).coat(SculptureSquare.fromKey(hit.slot), block)) {
                return false;
            }
            playChange(world, hit, sound);
            return true;
        }
        return AddonSupport.portalModMod() && Panels.change(world, hit, block, sound, panel);
    }

    private static void playChange(World world, Hit hit, SoundEvent sound) {
        if (sound != null) {
            world.func_184148_a(null, hit.point.field_72450_a, hit.point.field_72448_b, hit.point.field_72449_c,
                sound, SoundCategory.BLOCKS, 1, ModUtil.randomSlightSoundPitch());
        }
    }

    public static boolean isCoated(World world, Hit hit) {
        return current(world, hit) != null;
    }

    static Block current(World world, Hit hit) {
        if (hit.sculpture) {
            TileEntity tile = hit.sculpture ? Sculpture.at(world, hit.pos) : world.func_175625_s(hit.pos);
            return tile instanceof Sculpture.Tile ? ((Sculpture.Tile) tile).gel(SculptureSquare.fromKey(hit.slot)) : null;
        }
        if (hit.link != null) {
            return AddonSupport.portalModMod() ? Panels.linkedCoating(world, hit) : null;
        }
        PanelGel gel = at(world, hit.pos);
        return gel == null ? null : gel.block(hit.slot);
    }

    public void setVisualFrame(TileEntity panel, double[] frame) {
        PanelFrame pose = PanelFrame.linkPose(panel.func_174877_v(), frame);
        visualFrame = pose == null ? null : pose.patch(modelBounds(panel));
    }

    public static void breakCoating(PlayerEntity player) {
        World world = player.field_70170_p;
        Hit hit = aimed(player);
        if (hit != null && world.func_175660_a(player, hit.pos) && world.func_175660_a(player, new BlockPos(hit.point))
            && player.func_175151_a(new BlockPos(hit.point), player.func_174811_aO(), player.func_184586_b(Hand.MAIN_HAND))) {
            change(world, hit, null, SoundInit.GEL_BREAK.get());
        }
    }

    public static final class Hit {
        public final BlockPos pos;
        public final int slot;
        public final Vector3d point;
        public final double fraction;
        final Object link;
        final Direction face;
        final Vector3d normal;
        final boolean sculpture;

        Hit(BlockPos pos, int slot, Vector3d point, double fraction) {
            this(pos, slot, point, fraction, null, null, null, false);
        }

        Hit(BlockPos pos, Vector3d point, double fraction, Object link, Direction face, Vector3d normal) {
            this(pos, -1, point, fraction, link, face, normal, false);
        }

        static Hit sculpture(BlockPos pos, SculptureSquare square, Vector3d point, double fraction, Vector3d normal) {
            return new Hit(pos, square.key(), point, fraction, null, square.side, normal, true);
        }

        private Hit(BlockPos pos, int slot, Vector3d point, double fraction, Object link, Direction face, Vector3d normal, boolean sculpture) {
            this.pos = pos;
            this.slot = slot;
            this.point = point;
            this.fraction = fraction;
            this.link = link;
            this.face = face;
            this.normal = normal;
            this.sculpture = sculpture;
        }

        Hit atFraction(double fraction) {
            return new Hit(pos, slot, point, fraction, link, face, normal, sculpture);
        }

        public boolean isLinked() {
            return link != null || sculpture;
        }
    }

    private static final class Panels {
        static AxisAlignedBB modelBounds(TileEntity tile) {
            boolean tall = ((AnimatedPanelTileEntity) tile).getAnimationMode().getFamily() == net.mcreator.portalmodmod.block.PanelFamily.TALL;
            return new AxisAlignedBB(-.5, tall ? 30.0 / 16 : 14.0 / 16, tall ? -2.5 : -1.5,
                .5, tall ? 2 : 1, -.5);
        }

        static boolean ownsSplashFace(World world, BlockPos cell, Direction face) {
            BlockState state = world.func_180495_p(cell);
            if (state.func_177230_c() instanceof AnimatedPanelBlock) {
                return state.func_177229_b(AnimatedPanelBlock.FACING) == face;
            }
            return state.func_177230_c() instanceof PanelPlateSupportBlock || LeaningPanels.owner(state, cell) != null;
        }

        static Hit atSplashFace(World world, BlockPos support, Direction face) {
            BlockState state = world.func_180495_p(support);
            if (state.func_177230_c() instanceof AnimatedPanelBlock && !ownsSplashFace(world, support, face)) {
                return null;
            }
            Vector3d center = Vector3d.func_237489_a_(support);
            Vector3d normal = Vector3d.func_237491_b_(face.func_176730_m());
            Hit direct = PanelGel.trace(world, center.func_178787_e(normal.func_186678_a(.8)), center, 1.000001);
            if (direct != null && new AxisAlignedBB(support).func_186662_g(.06).func_72318_a(direct.point)) {
                return direct;
            }
            BlockPos owner = LeaningPanels.owner(state, support);
            if (state.func_177230_c() instanceof AnimatedPanelBlock) {
                owner = ((AnimatedPanelBlock) state.func_177230_c()).getPanelOrigin(state, support);
            } else if (state.func_177230_c() instanceof PanelPlateSupportBlock) {
                int offset = PanelPlateSupportBlock.MAX_OFFSET;
                owner = support.func_177982_a(state.func_177229_b(PanelPlateSupportBlock.PANEL_X) - offset,
                    state.func_177229_b(PanelPlateSupportBlock.PANEL_Y) - offset,
                    state.func_177229_b(PanelPlateSupportBlock.PANEL_Z) - offset);
            }
            PanelMotion.Sweep sweep = owner == null ? null : PanelMotion.sweeps(world).get(owner);
            if (sweep == null || !sweep.bounds.func_72326_a(new AxisAlignedBB(support).func_186662_g(.12))) {
                return null;
            }
            PanelFrame frame = sweep.after;
            Vector3d up = PropGeometry.rotate(frame.rotation, new Vector3d(0, 1, 0));
            if (Math.abs(up.func_72430_b(normal)) < .35 || frame.localBox.func_216364_b() == 0) {
                return null;
            }
            Vector3d point = frame.closestPoint(center.func_178787_e(normal.func_186678_a(.55)));
            return new Hit(owner, slot(frame.localBox, frame.localPoint(point), up.func_72430_b(normal) > 0), point, 1);
        }

        static Hit trace(World world, Vector3d from, Vector3d to, double limit, boolean visible, double distance, Hit best) {
            AxisAlignedBB ray = new AxisAlignedBB(from, to).func_186662_g(.001);
            for (Map.Entry<BlockPos, PanelMotion.Sweep> entry : PanelMotion.sweeps(world).entrySet()) {
                if (entry.getValue().sculpture) {
                    continue;
                }
                PanelFrame frame = entry.getValue().after;
                if (visible && world.func_175625_s(entry.getKey()) instanceof AnimatedPanelTileEntity) {
                    AnimatedPanelTileEntity panel = (AnimatedPanelTileEntity) world.func_175625_s(entry.getKey());
                    if (of(panel).visualFrame != null) {
                        frame = of(panel).visualFrame;
                    }
                }
                Hit linked = LinkedPanelGel.trace(world, entry, frame, from, to, limit, ray);
                if (linked != null) {
                    best = linked;
                    limit = linked.fraction;
                }
                if (frame.localBox.func_216364_b() == 0 || !frame.bounds().func_186662_g(.03)
                    .func_72326_a(ray)) {
                    continue;
                }
                Vector3d point = PropGeometry.clip(frame.localBox, frame.center, frame.rotation, from, to).orElse(null);
                if (point == null) {
                    continue;
                }
                Vector3d local = frame.localPoint(point);
                AxisAlignedBB box = frame.localBox;
                double front = Math.abs(local.field_72448_b - box.field_72337_e);
                double back = Math.abs(local.field_72448_b - box.field_72338_b);
                double fraction = from.func_72438_d(point) / distance;
                if (Math.min(front, back) < .002 && fraction < limit) {
                    best = new Hit(entry.getKey(), slot(box, local, front < back), point, fraction);
                    limit = fraction;
                }
            }
            return best;
        }

        static Hit blockedByPanel(World world, Hit hit, BlockRayTraceResult wall, Vector3d eye, double reach) {
            BlockPos blocked = wall.func_216350_a();
            BlockState state = world.func_180495_p(blocked);
            if (hit.pos.equals(LeaningPanels.owner(state, blocked))
                && eye.func_72438_d(wall.func_216347_e()) + .23 >= hit.fraction * reach) {
                return hit;
            }
            if (state.func_177230_c() instanceof AnimatedPanelBlock) {
                AnimatedPanelBlock block = (AnimatedPanelBlock) state.func_177230_c();
                if (ownsSplashFace(world, blocked, wall.func_216354_b()) && block.getPanelOrigin(state, blocked).equals(hit.pos)
                    && eye.func_72438_d(wall.func_216347_e()) + .22 >= hit.fraction * reach) {
                    return hit;
                }
            }
            return null;
        }

        static boolean splashLinked(World world, Hit hit, Block gel) {
            if (world.field_72995_K || hit == null || !hit.isLinked()) {
                return false;
            }
            TileEntity tile = hit.sculpture ? Sculpture.at(world, hit.pos) : world.func_175625_s(hit.pos);
            if (hit.sculpture) {
                return tile instanceof Sculpture.Tile && SculptureSplash.coat((Sculpture.Tile) tile, SculptureSquare.fromKey(hit.slot), gel);
            }
            return tile instanceof AnimatedPanelTileEntity && LinkedPanelGel.splash((AnimatedPanelTileEntity) tile, (Link) hit.link, hit.face, gel);
        }

        static boolean change(World world, Hit hit, Block block, SoundEvent sound, TileEntity panel) {
            if (world.field_72995_K || !(panel instanceof Carrier)
                || !(panel instanceof AnimatedPanelTileEntity) && LeaningPanels.owner(world.func_180495_p(hit.pos), hit.pos) == null
                || (block != null && !(block instanceof AbstractGelBlock))) {
                return false;
            }
            if (hit.link != null) {
                if (!(panel instanceof AnimatedPanelTileEntity)
                    || !LinkedPanelGel.change((AnimatedPanelTileEntity) panel, (Link) hit.link, hit.face, block)) {
                    return false;
                }
                playChange(world, hit, sound);
                return true;
            }
            PanelGel gel = of(panel);
            Block previous = gel.coatings.get(hit.slot);
            if (previous == block) {
                return false;
            }
            gel.reactive.clear(hit.slot);
            gel.revision++;
            if (block == null) {
                gel.coatings.remove(hit.slot);
            } else {
                gel.coatings.put(hit.slot, block);
            }
            panel.func_70296_d();
            LeaningPanels.track(world, hit.pos, gel);
            PanelGelPortals.coatingChanged(world, hit);
            world.func_184138_a(hit.pos, panel.func_195044_w(), panel.func_195044_w(), 3);
            playChange(world, hit, sound);
            return true;
        }

        static Block linkedCoating(World world, Hit hit) {
            TileEntity tile = hit.sculpture ? Sculpture.at(world, hit.pos) : world.func_175625_s(hit.pos);
            return tile instanceof AnimatedPanelTileEntity
                ? LinkedPanelGel.current((AnimatedPanelTileEntity) tile, (Link) hit.link, hit.face) : null;
        }
    }
}
