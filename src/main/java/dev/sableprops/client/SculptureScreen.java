package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sableprops.GelHelperNetwork;
import dev.sableprops.HydraulicPiston;
import dev.sableprops.PropGeometry;
import dev.sableprops.Sculpture;
import dev.sableprops.SculptureAnimation;
import dev.sableprops.SculptureEasing;
import dev.sableprops.SculptureHistory;
import dev.sableprops.SculptureNetwork;
import dev.sableprops.SculptureTransform;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.MainWindow;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.button.Button;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.IRenderTypeBuffer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.math.vector.Vector3f;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL11;

import static dev.sableprops.SculptureAnimation.ALL_TRACKS;
import static dev.sableprops.SculptureTransform.PIVOT;
import static dev.sableprops.SculptureTransform.POSITION;
import static dev.sableprops.SculptureTransform.ROTATION;
import static dev.sableprops.SculptureTransform.SIZE;

public final class SculptureScreen extends Screen {
    private static final String[] MODES = {"size", "position", "rotation", "pivot"};
    private static final int[] AXIS_COLORS = {0xffff625f, 0xff66d876, 0xff63a9ff};
    private static final String[] AXES = {"X", "Y", "Z"};
    private static final int RING_SEGMENTS = 48;
    private static final int SIDEBAR = 154;
    private static final int LEFT = 8, TOP = 30;
    private static final int ROW_HEIGHT = 10;
    private static final int[] TRACKS = {ALL_TRACKS, POSITION, ROTATION, SIZE, PIVOT};
    private static final String[] TRACK_LABELS = {"all", "position", "rotation", "scale", "pivot"};

    private final Sculpture.Tile tile;
    private final UUID token;
    private final Vector3d anchor;
    private final SculptureScene scene;
    private final IRenderTypeBuffer.Impl buffers = IRenderTypeBuffer.func_228455_a_(new BufferBuilder(65536));
    private final TextFieldWidget[][] fields = new TextFieldWidget[4][3];
    private final Button[] selectors = new Button[4];
    private SculptureHistory history = new SculptureHistory();
    private SculptureTransform pose;
    private SculptureAnimation animation;
    private boolean animate, draggingTimeline, updatingTime;
    private int dragRange;
    private int time;
    private int track = ALL_TRACKS;
    private int movingKey = -1, moveTarget;
    private long playbackStart;
    private TextFieldWidget timeField;
    private Button play, capture, remove, curveButton, directionButton;
    private SculptureTransform editStart;
    private TextFieldWidget editingField;
    private Vector3d focus;
    private float yaw = -38, pitch = 28;
    private double zoom = 1;
    private int right, bottom, controls;
    private int mode = POSITION;
    private int draggingButton = -1;
    private Handle dragHandle;
    private double dragValue, originalValue;
    private boolean syncing;
    private boolean contextVisible = true;
    private Button save;

    private SculptureScreen(Sculpture.Tile tile, UUID token, SculptureTransform pose, SculptureAnimation animation) {
        super(new TranslationTextComponent("block.sableprops.sculpture"));
        this.tile = tile;
        this.token = token;
        this.pose = pose;
        this.animation = animation;
        anchor = Vector3d.func_237491_b_(tile.func_174877_v());
        focus = center();
        scene = new SculptureScene(tile.func_145831_w(), tile.func_174877_v());
    }

    public static void open(ResourceLocation dimension, BlockPos pos, UUID token, SculptureTransform pose, SculptureAnimation animation) {
        Minecraft game = Minecraft.func_71410_x();
        if (game.field_71441_e != null && dimension.equals(GelHelperNetwork.worldId(game.field_71441_e))) {
            TileEntity tile = Sculpture.at(game.field_71441_e, pos);
            if (tile instanceof Sculpture.Tile) {
                game.func_147108_a(new SculptureScreen((Sculpture.Tile) tile, token, pose, animation));
            }
        }
    }

    @Override
    protected void func_231160_c_() {
        finishEdit();
        draggingButton = -1;
        dragHandle = null;
        draggingTimeline = false;
        movingKey = -1;
        right = field_230708_k_ - SIDEBAR - 17;
        bottom = field_230709_l_ - (animate ? 145 : 31);
        controls = right + 8;
        int row = Math.max(32, Math.min(43, (field_230709_l_ - 31 - TOP) / 4));
        func_230480_a_(new Button(controls, 7, SIDEBAR, 16, label(animate ? "transform_tab" : "animate_tab"), button -> toggleAnimation()));
        for (int kind = 0; kind < MODES.length; kind++) {
            final int fieldMode = kind;
            int y = TOP + kind * row;
            selectors[kind] = func_230480_a_(new Button(controls, y, SIDEBAR, 15, modeLabel(kind), button -> select(fieldMode)));
            for (int axis = 0; axis < 3; axis++) {
                final int fieldAxis = axis;
                TextFieldWidget field = new TextFieldWidget(field_230712_o_, controls + axis * 52 + 10, y + 17, 40, 15,
                    label(MODES[kind] + "_" + AXES[axis].toLowerCase(Locale.ROOT)));
                field.func_146203_f(11);
                field.func_200675_a(value -> value.matches(fieldMode == ROTATION ? "-?[0-9]*(\\.[0-9]*)?" : "-?[0-9]*"));
                field.func_146180_a(format(kind, pose.component(kind, axis)));
                field.func_212954_a(value -> {
                    if (!syncing) {
                        stopPlayback();
                        if (numeric(value)) {
                            if (editingField != field) {
                                finishEdit();
                                editingField = field;
                                editStart = pose;
                            }
                            pose = pose.with(fieldMode, fieldAxis, Double.parseDouble(value));
                        }
                        select(fieldMode);
                        validate();
                    }
                });
                fields[kind][axis] = func_230481_d_(field);
            }
        }
        int buttons = field_230709_l_ - 23;
        func_230480_a_(new Button(LEFT, buttons, 48, 18, label("frame"), button -> {
            focus = center();
            zoom = 1;
        }));
        func_230480_a_(new Button(LEFT + 52, buttons, 73, 18, label(contextVisible ? "context_on" : "context_off"), button -> {
            contextVisible = !contextVisible;
            button.func_238482_a_(label(contextVisible ? "context_on" : "context_off"));
        }));
        save = func_230480_a_(new Button(controls, buttons, 75, 18, new TranslationTextComponent("gui.done"), button -> {
            if (animate) {
                captureChanges();
            } else if (animation != null) {
                animation = animation.withRest(pose);
            }
            SculptureTransform rest = animation == null ? pose : animation.sample(0);
            SculptureNetwork.save(token, rest, animation);
            func_231175_as__();
        }));
        func_230480_a_(new Button(controls + 79, buttons, 75, 18,
            new TranslationTextComponent("gui.cancel"), button -> func_231175_as__()));
        select(mode);
        if (animate) {
            initTimeline();
        }
        validate();
    }

    private void toggleAnimation() {
        stopPlayback();
        if (animate) {
            if (save.field_230693_o_) {
                captureChanges();
            }
            pose = animation.sample(0);
        } else {
            animation = animation == null ? SculptureAnimation.start(pose) : animation.withRest(pose);
            pose = animation.sample(0);
        }
        animate = !animate;
        time = 0;
        track = ALL_TRACKS;
        draggingTimeline = false;
        movingKey = -1;
        finishEdit();
        history = new SculptureHistory();
        func_231158_b_(field_230706_i_, field_230708_k_, field_230709_l_);
    }

    private void initTimeline() {
        int width = Math.max(24, (right - LEFT) / 4);
        int y = bottom + TRACKS.length * ROW_HEIGHT + 8;
        play = func_230480_a_(new Button(LEFT, y, width - 2, 16, label("play"), button -> {
            if (playbackStart == 0) {
                playbackStart = System.nanoTime();
            } else {
                stopPlayback();
            }
            validate();
        }));
        func_230480_a_(new Button(LEFT + width, y, width - 2, 16, new StringTextComponent("‹"), button -> seekKey(false)));
        func_230480_a_(new Button(LEFT + 2 * width, y, width - 2, 16, new StringTextComponent("›"), button -> seekKey(true)));
        timeField = new TextFieldWidget(field_230712_o_, LEFT + 3 * width, y, width - 8, 16, label("time"));
        timeField.func_146203_f(7);
        timeField.func_200675_a(value -> value.matches("[0-9]*(\\.[0-9]*)?"));
        timeField.func_146180_a(Double.toString(time / 20.0));
        timeField.func_212954_a(value -> {
            if (!updatingTime && numeric(value) && Double.parseDouble(value) <= SculptureAnimation.MAX_TICKS / 20.0) {
                seek((int) Math.round(Double.parseDouble(value) * 20), false);
            }
            validate();
        });
        func_230481_d_(timeField);
        width = Math.max(24, (right - LEFT) / 2);
        capture = func_230480_a_(new Button(LEFT, y + 19, width - 2, 16, label("set_key"), button -> {
            stopPlayback();
            animation = animation.withKey(time, pose);
            finishEdit();
            showPose(animation.sample(time));
        }));
        remove = func_230480_a_(new Button(LEFT + width, y + 19, width - 2, 16, label("delete_key"), button -> {
            SculptureTransform edited = pose;
            animation = animation.withoutKey(time, track);
            SculptureTransform updated = animation.sample(time);
            history = new SculptureHistory();
            showPose(track == ALL_TRACKS ? updated : edited.withTrack(track, updated));
        }));
        curveButton = func_230480_a_(new Button(LEFT, y + 37, width - 2, 16, label("curve_linear"), button -> {
            SculptureEasing easing = animation.easing(time, track);
            changeEasing(easing == null ? SculptureEasing.LINEAR
                : new SculptureEasing(next(SculptureEasing.Curve.values(), easing.curve), easing.mode));
        }));
        directionButton = func_230480_a_(new Button(LEFT + width, y + 37, width - 2, 16, label("direction_in_out"), button -> {
            SculptureEasing easing = animation.easing(time, track);
            if (easing != null) {
                changeEasing(new SculptureEasing(easing.curve, next(SculptureEasing.Mode.values(), easing.mode)));
            }
        }));
    }

    private static <T extends Enum<T>> T next(T[] values, T current) {
        return values[Math.floorMod(current.ordinal() + (func_231173_s_() ? -1 : 1), values.length)];
    }

    private void changeEasing(SculptureEasing selected) {
        animation = animation.withEasing(time, track, selected);
        validate();
    }

    private void seekKey(boolean forward) {
        int next = forward ? time : 0;
        for (int key : animation.times()) {
            if (!animation.hasKey(key, track)) {
                continue;
            }
            if (forward && key > time) {
                next = key;
                break;
            }
            if (!forward && key < time) {
                next = key;
            }
        }
        seek(next, true);
    }

    private int timelineEnd() {
        int last = Math.max(time, animation.duration());
        return Math.min(SculptureAnimation.MAX_TICKS, last + Math.max(20, last / 5));
    }

    private void seek(int tick, boolean updateTime) {
        stopPlayback();
        finishEdit();
        history = new SculptureHistory();
        time = tick;
        if (updateTime) {
            updatingTime = true;
            timeField.func_146180_a(Double.toString(time / 20.0));
            updatingTime = false;
        }
        showPose(animation.sample(tick));
    }

    private void captureChanges() {
        animation = animation.withChangedKeys(time, pose);
    }

    private void stopPlayback() {
        playbackStart = 0;
        if (play != null) {
            play.func_238482_a_(label("play"));
        }
    }

    private double shownTime() {
        return playbackStart == 0 ? time : Math.min(animation.duration(), (System.nanoTime() - playbackStart) / 50_000_000.0);
    }

    private void select(int kind) {
        mode = kind;
        for (int index = 0; index < MODES.length; index++) {
            selectors[index].func_238482_a_(modeLabel(index));
        }
    }

    private ITextComponent modeLabel(int kind) {
        return new StringTextComponent((mode == kind ? "› " : "") + label(MODES[kind]).getString());
    }

    private static ITextComponent label(String key) {
        return new TranslationTextComponent("gui.sableprops.sculpture." + key);
    }

    private static String format(int mode, double value) {
        return mode == ROTATION ? String.format(Locale.ROOT, "%.4f", value).replaceFirst("\\.?0+$", "") : Integer.toString((int) value);
    }

    private static boolean numeric(String value) {
        try {
            return Double.isFinite(Double.parseDouble(value));
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private void validate() {
        boolean valid = true;
        for (int kind = 0; kind < fields.length; kind++) {
            for (TextFieldWidget field : fields[kind]) {
                String text = field.func_146179_b();
                if (!numeric(text) || kind != ROTATION && Double.parseDouble(text) !=
                    SculptureTransform.sanitize(kind, Double.parseDouble(text), 0)) {
                    valid = false;
                }
            }
        }
        if (animate) {
            String seconds = timeField.func_146179_b();
            boolean hasKey = animation.hasKey(time, track);
            valid &= numeric(seconds) && Double.parseDouble(seconds) <= SculptureAnimation.MAX_TICKS / 20.0;
            if (!animation.canAddKey(time)) {
                valid &= pose.quantized().write().equals(animation.sample(time).quantized().write());
            }
            play.field_230693_o_ = animation.duration() > 0;
            play.func_238482_a_(label(playbackStart == 0 ? "play" : "stop"));
            capture.field_230693_o_ = valid && playbackStart == 0 && animation.canAddKey(time);
            remove.field_230693_o_ = hasKey && playbackStart == 0;
            remove.func_238482_a_(label(track == ALL_TRACKS ? "delete_keys" : "delete_key"));
            curveButton.field_230693_o_ = hasKey && playbackStart == 0 && time > 0;
            SculptureEasing easing = animation.easing(time, track);
            directionButton.field_230693_o_ = curveButton.field_230693_o_ && easing != null && easing.curve.hasDirection();
            curveButton.func_238482_a_(label(easing == null ? "mixed" : "curve_" + easing.curve.name().toLowerCase(Locale.ROOT)));
            directionButton.func_238482_a_(label("direction_" + (easing == null ? "in_out" : easing.mode.name().toLowerCase(Locale.ROOT))));
        }
        save.field_230693_o_ = valid;
    }

    private void showPose(SculptureTransform value) {
        pose = value;
        syncing = true;
        for (int kind = 0; kind < fields.length; kind++) {
            for (int axis = 0; axis < fields[kind].length; axis++) {
                fields[kind][axis].func_146180_a(format(kind, pose.component(kind, axis)));
            }
        }
        syncing = false;
        validate();
    }

    private void finishEdit() {
        if (editStart != null) {
            history.record(editStart, pose);
            editStart = null;
        }
        editingField = null;
    }

    @Override
    public boolean func_231046_a_(int key, int scanCode, int modifiers) {
        if (func_231172_r_() && !func_231174_t_() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            stopPlayback();
            finishEdit();
            draggingButton = -1;
            dragHandle = null;
            showPose(key == GLFW.GLFW_KEY_Z && !func_231173_s_() ? history.undo(pose) : history.redo(pose));
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB && dragHandle == null) {
            finishEdit();
        }
        return super.func_231046_a_(key, scanCode, modifiers);
    }

    private Vector3d center() {
        return pose.worldPoint(anchor, pose.box().func_189972_c());
    }

    private double pixelsPerBlock() {
        double size = Math.max(1, pose.vector(SIZE).func_72433_c());
        return Math.max(6, Math.min(right - LEFT, bottom - TOP) / (size + 11)) * zoom;
    }

    private Quaternion camera() {
        Quaternion orbit = Vector3f.field_229179_b_.func_229187_a_(pitch);
        orbit.func_195890_a(Vector3f.field_229181_d_.func_229187_a_(yaw));
        return orbit;
    }

    private Vector3d projection(Vector3d point) {
        Vector3d offset = PropGeometry.rotate(camera(), point.func_178788_d(focus));
        double scale = pixelsPerBlock();
        return new Vector3d((LEFT + right) * .5 + offset.field_72450_a * scale,
            (TOP + bottom) * .5 - offset.field_72448_b * scale, offset.field_72449_c);
    }

    private boolean inViewport(double x, double y) {
        return x >= LEFT && x < right && y >= TOP && y < bottom;
    }

    @Override
    public void func_230430_a_(MatrixStack stack, int mouseX, int mouseY, float partial) {
        func_238467_a_(stack, 0, 0, field_230708_k_, field_230709_l_, 0xff161b23);
        func_238467_a_(stack, LEFT, TOP, right, bottom, 0xff2a3340);
        func_238476_c_(stack, field_230712_o_, func_231171_q_().getString(), LEFT, 9, 0xfff0f4f8);
        func_238476_c_(stack, field_230712_o_, label("controls").getString(), LEFT, 19, 0xffaabbd0);
        renderScene(stack);
        super.func_230430_a_(stack, mouseX, mouseY, partial);
        if (animate) {
            renderTimeline(stack, mouseX, mouseY, partial);
        }
        for (TextFieldWidget[] triplet : fields) {
            for (int axis = 0; axis < 3; axis++) {
                TextFieldWidget field = triplet[axis];
                func_238476_c_(stack, field_230712_o_, AXES[axis], field.field_230690_l_ - 9, field.field_230691_m_ + 4,
                    AXIS_COLORS[axis]);
                field.func_230430_a_(stack, mouseX, mouseY, partial);
            }
        }
    }

    private void renderTimeline(MatrixStack stack, int mouseX, int mouseY, float partial) {
        int start = timelineStart();
        int end = draggingTimeline || movingKey >= 0 ? dragRange : timelineEnd();
        for (int row = 0; row < TRACKS.length; row++) {
            int rowTrack = TRACKS[row];
            int y = bottom + 3 + row * ROW_HEIGHT;
            if (rowTrack == track) {
                func_238467_a_(stack, LEFT, y, right, y + ROW_HEIGHT, 0xff37475c);
            }
            func_238476_c_(stack, field_230712_o_, label("track_" + TRACK_LABELS[row]).getString(),
                LEFT + 2, y + 1, rowTrack == track ? 0xffeff5ff : 0xffaabbd0);
            func_238467_a_(stack, start, y + 5, right, y + 6, 0xff62758d);
            for (int key : animation.times()) {
                if (animation.hasKey(key, rowTrack)) {
                    int x = timelineX(key, end);
                    boolean moving = key == movingKey && (track == ALL_TRACKS || track == rowTrack);
                    int color = moving ? 0xffae8756 : rowTrack == track && key == time ? 0xffffdf9c : 0xffe4b46a;
                    func_238467_a_(stack, x - 1, y + 2, x + 2, y + 9, color);
                }
            }
            if (movingKey >= 0 && rowTrack == track) {
                int x = timelineX(moveTarget, end);
                func_238467_a_(stack, x - 1, y + 2, x + 2, y + 9, 0xffffdf9c);
            }
        }
        int playhead = timelineX(shownTime(), end);
        func_238467_a_(stack, playhead, bottom + 3, playhead + 1, bottom + 3 + TRACKS.length * ROW_HEIGHT, 0xffeff5ff);
        timeField.func_230430_a_(stack, mouseX, mouseY, partial);
        int suffix = timeField.field_230690_l_ + timeField.func_230998_h_() + 2;
        func_238476_c_(stack, field_230712_o_, "s", suffix, timeField.field_230691_m_ + 4, 0xffaabbd0);
    }

    private int timelineStart() {
        return LEFT + Math.min(60, Math.max(1, (right - LEFT) / 2));
    }

    private int timelineX(double tick, int end) {
        int start = timelineStart();
        return start + (int) Math.round(tick * Math.max(1, right - start - 2) / end);
    }

    private int timelineTick(double x) {
        int start = timelineStart();
        double fraction = Math.max(0, Math.min(1, (x - start) / Math.max(1, right - start - 2)));
        return (int) Math.round(fraction * dragRange);
    }

    private int timelineKey(double x) {
        int selected = -1;
        double nearest = 4;
        for (int key : animation.times()) {
            if (animation.hasKey(key, track)) {
                double gap = Math.abs(x - timelineX(key, dragRange));
                if (gap < nearest) {
                    selected = key;
                    nearest = gap;
                }
            }
        }
        return selected;
    }

    private void renderScene(MatrixStack stack) {
        if (right <= LEFT || bottom <= TOP) {
            return;
        }
        MainWindow window = Minecraft.func_71410_x().func_228018_at_();
        double guiScale = window.func_198100_s();
        RenderSystem.enableScissor((int) (LEFT * guiScale), window.func_198091_l() - (int) (bottom * guiScale),
            (int) ((right - LEFT) * guiScale), (int) ((bottom - TOP) * guiScale));
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.field_142025_a);
        stack.func_227860_a_();
        stack.func_227861_a_((LEFT + right) * .5, (TOP + bottom) * .5, 500);
        float scale = (float) pixelsPerBlock();
        stack.func_227862_a_(scale, -scale, scale);
        stack.func_227863_a_(camera());
        SculptureTransform visual = playbackStart == 0 ? pose : animation.sample(shownTime());
        if (contextVisible) {
            scene.update(visual.worldPoint(anchor, visual.box().func_189972_c()), visual.surroundingsRadius());
            scene.render(stack, focus);
        }
        Vector3d position = anchor.func_178788_d(focus);
        stack.func_227861_a_(position.field_72450_a, position.field_72448_b, position.field_72449_c);
        SculptureRenderer.render(tile, visual, stack, buffers, 15728880, OverlayTexture.field_229196_a_);
        HydraulicPiston.previewAttached(tile, visual, (piston, pistonPose) -> {
            Vector3d offset = Vector3d.func_237491_b_(piston.func_174877_v()).func_178788_d(anchor);
            stack.func_227860_a_();
            stack.func_227861_a_(offset.field_72450_a, offset.field_72448_b, offset.field_72449_c);
            HydraulicPistonRenderer.render(piston, pistonPose, stack, buffers, OverlayTexture.field_229196_a_);
            stack.func_227865_b_();
        });
        buffers.func_228461_a_();
        stack.func_227865_b_();
        RenderSystem.disableDepthTest();
        if (contextVisible && !scene.ready()) {
            func_238475_b_(stack, field_230712_o_, label("loading"), LEFT + 5, TOP + 5, 0xffb1bfce);
        }
        if (playbackStart == 0) {
            drawGizmo(stack);
        }
        RenderSystem.disableScissor();
    }

    private void drawGizmo(MatrixStack stack) {
        Vector3d origin = projection(gizmoOrigin());
        int x = (int) Math.round(origin.field_72450_a), y = (int) Math.round(origin.field_72448_b);
        func_238467_a_(stack, x - 2, y - 2, x + 3, y + 3, 0xffffe09e);
        for (int axis = 0; axis < 3; axis++) {
            if (mode == ROTATION) {
                Vector3d last = ringPoint(axis, 0);
                for (int i = 1; i <= RING_SEGMENTS; i++) {
                    Vector3d next = ringPoint(axis, 2 * Math.PI * i / RING_SEGMENTS);
                    line(stack, last, next, AXIS_COLORS[axis]);
                    last = next;
                }
            } else {
                Vector3d end = handleEnd(axis);
                line(stack, origin, end, AXIS_COLORS[axis]);
                int ex = (int) Math.round(end.field_72450_a), ey = (int) Math.round(end.field_72448_b);
                func_238467_a_(stack, ex - 3, ey - 3, ex + 4, ey + 4, AXIS_COLORS[axis]);
                func_238476_c_(stack, field_230712_o_, AXES[axis], ex + 5, ey - 4, AXIS_COLORS[axis]);
            }
        }
    }

    private static void line(MatrixStack stack, Vector3d a, Vector3d b, int color) {
        int steps = Math.max(1, (int) Math.ceil(Math.hypot(b.field_72450_a - a.field_72450_a, b.field_72448_b - a.field_72448_b) / 2));
        for (int i = 0; i <= steps; i++) {
            double t = i / (double) steps;
            int x = (int) Math.round(a.field_72450_a + (b.field_72450_a - a.field_72450_a) * t);
            int y = (int) Math.round(a.field_72448_b + (b.field_72448_b - a.field_72448_b) * t);
            func_238467_a_(stack, x - 1, y - 1, x + 1, y + 1, color);
        }
    }

    private Vector3d gizmoOrigin() {
        return mode == PIVOT || mode == ROTATION ? anchor.func_178787_e(pose.vector(POSITION)).func_178787_e(pose.vector(PIVOT)) : center();
    }

    private Vector3d handleEnd(int axis) {
        return projection(gizmoOrigin().func_178787_e(pose.worldAxis(mode, axis).func_186678_a(47 / pixelsPerBlock())));
    }

    private Vector3d ringPoint(int axis, double angle) {
        Vector3d normal = pose.worldAxis(ROTATION, axis);
        Vector3d seed = Math.abs(normal.field_72448_b) > .8 ? new Vector3d(1, 0, 0) : new Vector3d(0, 1, 0);
        Vector3d start = normal.func_72431_c(seed).func_72432_b();
        Vector3d next = normal.func_72431_c(start).func_72432_b();
        Vector3d ring = start.func_186678_a(Math.cos(angle)).func_178787_e(next.func_186678_a(Math.sin(angle)));
        return projection(gizmoOrigin().func_178787_e(ring.func_186678_a((28 + axis * 9) / pixelsPerBlock())));
    }

    private Handle pickHandle(double x, double y) {
        Handle best = null;
        double distance = 8;
        Vector3d origin = projection(gizmoOrigin());
        for (int axis = 0; axis < 3; axis++) {
            if (mode != ROTATION) {
                Vector3d end = handleEnd(axis);
                double gap = Math.hypot(x - end.field_72450_a, y - end.field_72448_b);
                if (gap < distance) {
                    Vector3d axisEnd = projection(gizmoOrigin().func_178787_e(pose.worldAxis(mode, axis)));
                    double dx = axisEnd.field_72450_a - origin.field_72450_a, dy = axisEnd.field_72448_b - origin.field_72448_b;
                    if (dx * dx + dy * dy > 1) {
                        best = new Handle(axis, dx / 16, dy / 16);
                        distance = gap;
                    }
                }
                continue;
            }
            for (int step = 0; step < RING_SEGMENTS; step++) {
                double angle = 2 * Math.PI * step / RING_SEGMENTS;
                Vector3d point = ringPoint(axis, angle);
                double gap = Math.hypot(x - point.field_72450_a, y - point.field_72448_b);
                if (gap < distance) {
                    Vector3d tangent = ringPoint(axis, angle + Math.PI / 180).func_178788_d(point);
                    if (tangent.field_72450_a * tangent.field_72450_a + tangent.field_72448_b * tangent.field_72448_b > .0025) {
                        best = new Handle(axis, tangent.field_72450_a, tangent.field_72448_b);
                        distance = gap;
                    }
                }
            }
        }
        return best;
    }

    @Override
    public boolean func_231044_a_(double x, double y, int button) {
        if (editingField != null && !editingField.func_231047_b_(x, y)) {
            editingField.func_146195_b(false);
            finishEdit();
        }
        if (draggingButton != -1) {
            return true;
        }
        if (animate && button == 0 && x >= LEFT && x < right && y >= bottom + 3
            && y < bottom + 3 + TRACKS.length * ROW_HEIGHT) {
            track = TRACKS[(int) (y - bottom - 3) / ROW_HEIGHT];
            dragRange = timelineEnd();
            if (x < timelineStart() - 2) {
                validate();
            } else {
                movingKey = timelineKey(x);
                if (movingKey >= 0) {
                    moveTarget = movingKey;
                    if (movingKey != time || playbackStart != 0) {
                        seek(movingKey, true);
                    } else {
                        validate();
                    }
                } else {
                    draggingTimeline = true;
                    scrub(x);
                }
            }
            return true;
        }
        if (!inViewport(x, y) || button < 0 || button > 2) {
            return super.func_231044_a_(x, y, button);
        }
        if (func_241217_q_() instanceof TextFieldWidget) {
            ((TextFieldWidget) func_241217_q_()).func_146195_b(false);
        }
        func_231035_a_(null);
        draggingButton = button;
        dragHandle = button == 0 && playbackStart == 0 ? pickHandle(x, y) : null;
        dragValue = 0;
        if (dragHandle != null) {
            editStart = pose;
            originalValue = pose.component(mode, dragHandle.axis);
        }
        return true;
    }

    @Override
    public boolean func_231045_a_(double x, double y, int button, double dx, double dy) {
        if (movingKey >= 0 && button == 0) {
            moveTarget = timelineTick(x);
            return true;
        }
        if (draggingTimeline && button == 0) {
            scrub(x);
            return true;
        }
        if (button != draggingButton) {
            return super.func_231045_a_(x, y, button, dx, dy);
        }
        if (dragHandle != null) {
            dragValue += dragHandle.delta(dx, dy);
            double value = originalValue + dragValue;
            if (func_231172_r_() || func_231173_s_()) {
                value = SculptureTransform.snap(mode, value);
            }
            pose = pose.with(mode, dragHandle.axis, value);
            syncing = true;
            fields[mode][dragHandle.axis].func_146180_a(format(mode, pose.component(mode, dragHandle.axis)));
            syncing = false;
            validate();
        } else if (button == 2) {
            Quaternion inverse = camera();
            inverse.func_195892_e();
            focus = focus.func_178788_d(PropGeometry.rotate(inverse, new Vector3d(dx, -dy, 0).func_186678_a(1 / pixelsPerBlock())));
        } else {
            yaw = (yaw + (float) dx * .65f) % 360;
            pitch = Math.max(-89, Math.min(89, pitch + (float) dy * .65f));
        }
        return true;
    }

    @Override
    public boolean func_231048_c_(double x, double y, int button) {
        if (movingKey >= 0 && button == 0) {
            SculptureAnimation moved = animation.moveKey(movingKey, moveTarget, track);
            movingKey = -1;
            if (moved != animation) {
                animation = moved;
                seek(moveTarget, true);
            }
            return true;
        }
        if (draggingTimeline && button == 0) {
            draggingTimeline = false;
            return true;
        }
        if (button == draggingButton) {
            finishEdit();
            draggingButton = -1;
            dragHandle = null;
            return true;
        }
        return super.func_231048_c_(x, y, button);
    }

    private void scrub(double x) {
        int key = timelineKey(x);
        seek(key >= 0 ? key : timelineTick(x), true);
    }

    @Override
    public boolean func_231043_a_(double x, double y, double amount) {
        if (!inViewport(x, y)) {
            return super.func_231043_a_(x, y, amount);
        }
        zoom = Math.max(.18, Math.min(8, zoom * Math.pow(1.16, amount)));
        return true;
    }

    @Override
    public void func_231023_e_() {
        if (animate) {
            timeField.func_146178_a();
            if (playbackStart != 0 && shownTime() >= animation.duration()) {
                seek(animation.duration(), true);
            }
        }
        for (TextFieldWidget[] row : fields) {
            for (TextFieldWidget field : row) {
                field.func_146178_a();
            }
        }
    }

    @Override
    public void func_231164_f_() {
        scene.close();
        super.func_231164_f_();
    }

    @Override
    public boolean func_231177_au__() {
        return false;
    }

    private static final class Handle {
        final int axis;
        final double x, y;

        Handle(int axis, double x, double y) {
            this.axis = axis;
            this.x = x;
            this.y = y;
        }

        double delta(double dx, double dy) {
            return (x * dx + y * dy) / (x * x + y * y);
        }
    }
}
