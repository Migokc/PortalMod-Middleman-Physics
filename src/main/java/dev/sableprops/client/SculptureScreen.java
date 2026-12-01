package dev.sableprops.client;

import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.sableprops.GelHelperNetwork;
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
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.util.text.TranslationTextComponent;
import org.lwjgl.glfw.GLFW;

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
    private int sidebar = 154;
    private int toolStep=28,toolHeight=24;
    private static final int LEFT = 8, TOP = 30;
    private static final int ROW_HEIGHT = 10;
    private static final int[] TRACKS = {ALL_TRACKS, POSITION, ROTATION, SIZE, PIVOT};
    private static final String[] TRACK_LABELS = {"all", "position", "rotation", "scale", "pivot"};

    private final Sculpture.Tile tile;
    private final int previousGuiScale;
    private final net.minecraft.nbt.CompoundNBT originalMaterials;
    private final java.util.List<SculptureNetwork.Fill> fills=new java.util.ArrayList<>();
    private boolean bucket, pickingMaterial;
    private int fillMode, materialSlot=-1;
    private Button bucketButton,fillButton,materialButton;
    private final UUID token;
    private final Vector3d anchor;
    private final dev.sableprops.SculptureCamera flight;
    private final net.minecraft.entity.Entity previousCamera;
    private final net.minecraft.entity.item.ArmorStandEntity viewEntity;
    private final java.util.Set<Integer> movement=new java.util.HashSet<>();
    private net.minecraft.util.math.vector.Matrix4f viewMatrix,projectionMatrix;
    private Vector3d renderedCamera;
    private Vector3d orbitOffset=Vector3d.field_186680_a;
    private long lastFrame;
    private boolean closed;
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
    private int right, bottom, controls;
    private int mode = POSITION;
    private int draggingButton = -1;
    private Handle dragHandle;
    private double dragValue, originalValue;
    private boolean syncing;
    private Button save;

    private SculptureScreen(Sculpture.Tile tile, UUID token, SculptureTransform pose, SculptureAnimation animation) {
        super(new TranslationTextComponent("block.sableprops.sculpture"));
        this.tile = tile;
        this.token = token;
        this.pose = pose;
        this.animation = animation;
        anchor = Vector3d.func_237491_b_(tile.func_174877_v());
        Minecraft game=Minecraft.func_71410_x();
        previousGuiScale=game.field_71474_y.field_74335_Z;
        originalMaterials=tile.func_189517_E_().func_74737_b();
        applyGuiScale(game);
        net.minecraft.client.renderer.ActiveRenderInfo camera=game.field_71460_t.func_215316_n();
        previousCamera=game.func_175606_aa();
        flight=new dev.sableprops.SculptureCamera(camera.func_216785_c(),camera.func_216778_f(),camera.func_216777_e());
        viewEntity=new net.minecraft.entity.item.ArmorStandEntity(game.field_71441_e,0,0,0);
        updateViewEntity();
        game.func_175607_a(viewEntity);
        tile.editorPreview(pose);
    }

    public static void open(ResourceLocation dimension, BlockPos pos, UUID token, SculptureTransform pose, SculptureAnimation animation) {
        Minecraft game = Minecraft.func_71410_x();
        if (game.field_71441_e != null && dimension.equals(GelHelperNetwork.worldId(game.field_71441_e))) {
            TileEntity tile = Sculpture.at(game.field_71441_e, pos);
            if (tile instanceof Sculpture.Tile) {
                if(game.field_71462_r instanceof SculptureScreen) game.func_147108_a(null);
                game.func_147108_a(new SculptureScreen((Sculpture.Tile) tile, token, pose, animation));
            }
        }
    }

    @Override
    protected void func_231160_c_() {
        applyGuiScale(field_230706_i_);
        field_230708_k_=field_230706_i_.func_228018_at_().func_198107_o();
        field_230709_l_=field_230706_i_.func_228018_at_().func_198087_p();
        finishEdit();
        draggingButton = -1;
        dragHandle = null;
        draggingTimeline = false;
        movingKey = -1;
        sidebar=Math.max(112,Math.min(154,field_230708_k_/4));
        right = field_230708_k_ - sidebar - 17;
        bottom = field_230709_l_ - (animate ? 145 : 31);
        controls = right + 8;
        toolStep=Math.min(28,Math.max(16,(bottom-TOP)/5));toolHeight=Math.min(24,toolStep-2);
        int row = Math.max(32, Math.min(43, (field_230709_l_ - 31 - TOP) / 4));
        func_230480_a_(new Button(controls, 7, sidebar, 16, label(animate ? "transform_tab" : "animate_tab"), button -> toggleAnimation()));
        for (int kind = 0; kind < MODES.length; kind++) {
            final int fieldMode = kind;
            int y = TOP + kind * row;

            selectors[kind] = func_230480_a_(new Button(LEFT, TOP+kind*toolStep, 28, toolHeight, modeLabel(kind), button -> {
                finishEdit();bucket=false;flight.toggle(fieldMode);select(fieldMode);
            }) {
                @Override public void func_230431_b_(MatrixStack stack,int mouseX,int mouseY,float partial) {
                    int x=field_230690_l_,y=field_230691_m_;
                    int color=func_231047_b_(mouseX,mouseY)?0xff3b4d63:flight.tool(fieldMode)?0xff30465f:0xff263140;
                    func_238467_a_(stack,x,y,x+28,y+toolHeight,0xff59697c);
                    func_238467_a_(stack,x+1,y+1,x+27,y+toolHeight-1,color);
                }
            });
            for (int axis = 0; axis < 3; axis++) {
                final int fieldAxis = axis;
                TextFieldWidget field = new TextFieldWidget(field_230712_o_, controls + axis * (sidebar/3) + 9, y + 17, sidebar/3-11, 15,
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
        bucketButton=func_230480_a_(new Button(LEFT,TOP+4*toolStep,28,toolHeight,new StringTextComponent(""),button->{
            finishEdit();movement.clear();
            if(materialSlot<0) pickingMaterial=true;
            else bucket=!bucket;
        }) {
            @Override public void func_230431_b_(MatrixStack stack,int mouseX,int mouseY,float partial) {
                int x=field_230690_l_,y=field_230691_m_;
                int color=func_231047_b_(mouseX,mouseY)?0xff3b4d63:bucket||pickingMaterial?0xff30465f:0xff263140;
                func_238467_a_(stack,x,y,x+28,y+toolHeight,0xff59697c);
                func_238467_a_(stack,x+1,y+1,x+27,y+toolHeight-1,color);
            }
        });
        fillButton=func_230480_a_(new Button(LEFT+36,TOP,130,18,label("fill_"+fillMode),button->{
            fillMode=(fillMode+1)%4;button.func_238482_a_(label("fill_"+fillMode));
        }));
        materialButton=func_230480_a_(new Button(LEFT+36,TOP+21,130,18,label("choose_material"),button->{pickingMaterial=true;movement.clear();}));
        fillButton.field_230694_p_=materialButton.field_230694_p_=bucket;
        int buttons = field_230709_l_ - 23;
        func_230480_a_(new Button(LEFT, buttons, 48, 18, label("frame"), button -> {
            orbitOffset=Vector3d.field_186680_a;
            Vector3d target=center();
            double distance=Math.max(3,pose.vector(SIZE).func_72433_c()*1.15);
            flight.frame(target,distance,playerOrigin(),cameraRadius());
            updateViewEntity();
        }));
        func_230480_a_(new Button(LEFT+52,buttons,62,18,label("reset_view"),button->{
            orbitOffset=Vector3d.field_186680_a;
            flight.position=playerOrigin();flight.yaw=field_230706_i_.field_71439_g.field_70177_z;flight.pitch=field_230706_i_.field_71439_g.field_70125_A;
            updateViewEntity();
        }));
        save = func_230480_a_(new Button(controls, buttons, (sidebar-4)/2, 18, new TranslationTextComponent("gui.done"), button -> {
            if (animate) {
                captureChanges();
            } else if (animation != null) {
                animation = animation.withRest(pose);
            }
            SculptureTransform rest = animation == null ? pose : animation.sample(0);
            SculptureNetwork.save(token, rest, animation, fills);
            func_231175_as__();
        }));
        func_230480_a_(new Button(controls + (sidebar+4)/2, buttons, (sidebar-4)/2, 18,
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
            captureChanges();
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

    private ITextComponent modeLabel(int kind) {return new StringTextComponent("");}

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
        if(pickingMaterial) {if(key==GLFW.GLFW_KEY_ESCAPE) pickingMaterial=false;return true;}
        if (func_231172_r_() && !func_231174_t_() && (key == GLFW.GLFW_KEY_Z || key == GLFW.GLFW_KEY_Y)) {
            stopPlayback();
            finishEdit();
            draggingButton = -1;
            dragHandle = null;
            showPose(key == GLFW.GLFW_KEY_Z && !func_231173_s_() ? history.undo(pose) : history.redo(pose));
            return true;
        }
        if(!(func_241217_q_() instanceof TextFieldWidget)&&cameraKey(key)) {movement.add(key);return true;}
        if (key == GLFW.GLFW_KEY_TAB && dragHandle == null) {
            finishEdit();
        }
        return super.func_231046_a_(key, scanCode, modifiers);
    }

    private static boolean cameraKey(int key) {
        return key == GLFW.GLFW_KEY_W || key == GLFW.GLFW_KEY_A || key == GLFW.GLFW_KEY_S || key == GLFW.GLFW_KEY_D
             || key == GLFW.GLFW_KEY_E || key == GLFW.GLFW_KEY_Q || key == GLFW.GLFW_KEY_LEFT_SHIFT || key == GLFW.GLFW_KEY_RIGHT_SHIFT;
    }
    @Override public boolean func_223281_a_(int key,int scan,int modifiers) {movement.remove(key);return super.func_223281_a_(key,scan,modifiers);}

    private Vector3d center() {
        return pose.worldPoint(anchor, pose.box().func_189972_c());
    }

    private double pixelsPerBlock() {
        double distance=Math.max(.1,flight.position.func_72438_d(gizmoOrigin()));
        double fov=field_230706_i_.field_71474_y.field_74334_X;
        return field_230709_l_/(2*Math.tan(Math.toRadians(fov)*.5)*distance);
    }

    private Vector3d projection(Vector3d point) {
        if(viewMatrix==null||projectionMatrix==null||renderedCamera==null) return new Vector3d(0,0,-1);
        Vector3d offset=point.func_178788_d(renderedCamera);
        net.minecraft.util.math.vector.Vector4f v=new net.minecraft.util.math.vector.Vector4f((float)offset.field_72450_a,(float)offset.field_72448_b,(float)offset.field_72449_c,1);
        v.func_229372_a_(viewMatrix);v.func_229372_a_(projectionMatrix);
        if(v.func_195915_d()<=.01) return new Vector3d(0,0,-1);
        return new Vector3d((v.func_195910_a()/v.func_195915_d()+1)*field_230708_k_*.5,
            (1-v.func_195913_b()/v.func_195915_d())*field_230709_l_*.5,v.func_195915_d());
    }
    void captureView(net.minecraft.util.math.vector.Matrix4f view,net.minecraft.util.math.vector.Matrix4f projection,Vector3d position) {
        viewMatrix=new net.minecraft.util.math.vector.Matrix4f(view);projectionMatrix=new net.minecraft.util.math.vector.Matrix4f(projection);renderedCamera=position;
    }
    public boolean ownsCamera(net.minecraft.entity.Entity entity) {return !closed&&entity==viewEntity;}
    public dev.sableprops.SculptureCamera cameraState() {return flight;}
    private Vector3d playerOrigin() {return field_230706_i_.field_71439_g.func_174824_e(1);}
    private double cameraRadius() {return Math.max(2,field_230706_i_.field_71474_y.field_151451_c)*16d;}
    private void updateViewEntity() {
        viewEntity.func_70107_b(flight.position.field_72450_a,flight.position.field_72448_b,flight.position.field_72449_c);
        viewEntity.field_70142_S=viewEntity.field_70169_q=flight.position.field_72450_a;
        viewEntity.field_70137_T=viewEntity.field_70167_r=flight.position.field_72448_b;
        viewEntity.field_70136_U=viewEntity.field_70166_s=flight.position.field_72449_c;
        viewEntity.field_70177_z=viewEntity.field_70126_B=flight.yaw;viewEntity.field_70125_A=viewEntity.field_70127_C=flight.pitch;
    }
    void advance() {
        if(closed||field_230706_i_.field_71439_g==null||field_230706_i_.field_71441_e!=tile.func_145831_w()||!field_230706_i_.field_71439_g.func_70089_S()||Sculpture.at(tile.func_145831_w(),tile.func_174877_v())!=tile) {
            field_230706_i_.func_147108_a(null);return;
        }
        if(func_241217_q_() instanceof TextFieldWidget) movement.clear();
        long now=System.nanoTime();double dt=lastFrame==0?0:(now-lastFrame)*1e-9;lastFrame=now;
        flight.move(dt,(movement.contains(GLFW.GLFW_KEY_W)?1:0)-(movement.contains(GLFW.GLFW_KEY_S)?1:0),
            (movement.contains(GLFW.GLFW_KEY_D)?1:0)-(movement.contains(GLFW.GLFW_KEY_A)?1:0),
            (movement.contains(GLFW.GLFW_KEY_E)?1:0)-(movement.contains(GLFW.GLFW_KEY_Q)?1:0),
            movement.contains(GLFW.GLFW_KEY_LEFT_SHIFT)||movement.contains(GLFW.GLFW_KEY_RIGHT_SHIFT)?24:7,playerOrigin(),cameraRadius());
        updateViewEntity();tile.editorPreview(playbackStart==0?pose:animation.sample(shownTime()));
    }

    private static void applyGuiScale(Minecraft game) {
        MainWindow window=game.func_228018_at_();
        int scale=dev.sableprops.SculptureCamera.guiScale(window.func_198109_k(),window.func_198091_l());
        int actual=window.func_216521_a(scale,game.func_211821_e());
        if(actual>scale) {scale=Math.max(1,scale-1);actual=window.func_216521_a(scale,game.func_211821_e());}
        game.field_71474_y.field_74335_Z=scale;
        window.func_216525_a(actual);
    }

    private boolean inViewport(double x, double y) {
        return x >= LEFT+36 && x < right && y >= TOP && y < bottom;
    }

    @Override
    public void func_230430_a_(MatrixStack stack, int mouseX, int mouseY, float partial) {
        if(playbackStart==0&&!bucket) drawGizmos(stack);
        fillButton.field_230694_p_=materialButton.field_230694_p_=bucket;
        func_238467_a_(stack,controls-5,0,field_230708_k_,field_230709_l_,0xd9161b23);
        func_238467_a_(stack,LEFT-3,TOP-4,LEFT+32,TOP+toolStep*5,0xb5161b23);
        if(animate) func_238467_a_(stack,LEFT-3,bottom, right+3,field_230709_l_-26,0xd9161b23);
        func_238476_c_(stack,field_230712_o_,label("free_controls").getString(),LEFT,8,0xffd0dbe8);
        func_238476_c_(stack,field_230712_o_,label("free_vertical").getString(),LEFT,19,0xffaabbd0);

        super.func_230430_a_(stack, mouseX, mouseY, partial);
        if (animate) {
            renderTimeline(stack, mouseX, mouseY, partial);
        }
        for(int kind=0;kind<5;kind++) drawToolIcon(stack,kind);
        for(int kind=0;kind<MODES.length;kind++) func_238476_c_(stack,field_230712_o_,label(MODES[kind]).getString(),controls,fields[kind][0].field_230691_m_-14,0xffd0dbe8);
        for (TextFieldWidget[] triplet : fields) {
            for (int axis = 0; axis < 3; axis++) {
                TextFieldWidget field = triplet[axis];
                func_238476_c_(stack, field_230712_o_, AXES[axis], field.field_230690_l_ - 9, field.field_230691_m_ + 4,
                    AXIS_COLORS[axis]);
                field.func_230430_a_(stack, mouseX, mouseY, partial);
            }
        }
        if(bucketButton.func_231047_b_(mouseX,mouseY)) func_238652_a_(stack,label("bucket"),mouseX,mouseY);
        if(pickingMaterial) drawMaterialPicker(stack,mouseX,mouseY);
        for(int kind=0;kind<4;kind++) if(selectors[kind].func_231047_b_(mouseX,mouseY)) func_238652_a_(stack,label("tool_"+MODES[kind]),mouseX,mouseY);
    }

    private void drawToolIcon(MatrixStack stack,int kind) {
        int y=TOP+kind*toolStep,size=Math.min(20,toolHeight-2);
        boolean active=kind==4?bucket:flight.tool(kind);
        if(active) func_238467_a_(stack,LEFT,y,LEFT+2,y+toolHeight,0xff59b8ff);
        String[] names={"scale","position","rotation","pivot","bucket"};
        field_230706_i_.func_110434_K().func_110577_a(new ResourceLocation("sableprops","textures/gui/sculpture/"+names[kind]+".png"));
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();RenderSystem.color4f(1,1,1,active?1:.55f);
        stack.func_227860_a_();stack.func_227861_a_(LEFT+(28-size)*.5,y+(toolHeight-size)*.5,0);stack.func_227862_a_(size/20f,size/20f,1);
        func_238463_a_(stack,0,0,0,0,20,20,20,20);stack.func_227865_b_();RenderSystem.color4f(1,1,1,1);
    }

    private int inventoryX() {return Math.max(LEFT+38,(right-162)/2);}
    private int inventoryY() {return Math.max(TOP+20,(bottom-104)/2);}
    private void drawMaterialPicker(MatrixStack stack,int mouseX,int mouseY) {
        func_238467_a_(stack,0,0,field_230708_k_,field_230709_l_,0x99000000);
        int x=inventoryX(),y=inventoryY();
        func_238467_a_(stack,x-7,y-19,x+169,y+83,0xff263140);
        func_238476_c_(stack,field_230712_o_,label("choose_material").getString(),x,y-14,0xffffffff);
        for(int cell=0;cell<36;cell++) {
            int slot=cell<27?cell+9:cell-27;
            int sx=x+cell%9*18,sy=y+cell/9*18+(cell>=27?5:0);
            net.minecraft.item.ItemStack item=field_230706_i_.field_71439_g.field_71071_by.func_70301_a(slot);
            boolean valid=item.func_77973_b() instanceof net.minecraft.item.BlockItem;
            func_238467_a_(stack,sx,sy,sx+18,sy+18,valid?0xff64748a:0xff344052);
            field_230706_i_.func_175599_af().func_180450_b(item,sx+1,sy+1);
            if(valid&&mouseX>=sx&&mouseX<sx+18&&mouseY>=sy&&mouseY<sy+18) func_238652_a_(stack,item.func_200301_q(),mouseX,mouseY);
        }
    }
    private boolean pickMaterial(double x,double y,int button) {
        if(button!=0) return true;
        int ix=inventoryX(),iy=inventoryY();
        for(int cell=0;cell<36;cell++) {
            int sx=ix+cell%9*18,sy=iy+cell/9*18+(cell>=27?5:0);
            if(x<sx||x>=sx+18||y<sy||y>=sy+18) continue;
            int slot=cell<27?cell+9:cell-27;
            net.minecraft.item.ItemStack item=field_230706_i_.field_71439_g.field_71071_by.func_70301_a(slot);
            if(item.func_77973_b() instanceof net.minecraft.item.BlockItem) {
                materialSlot=slot;pickingMaterial=false;bucket=true;
                materialButton.func_238482_a_(item.func_200301_q());
            }
            return true;
        }
        pickingMaterial=false;return true;
    }
    private void paint(double x,double y) {
        if(materialSlot<0||fills.size()>=64||viewMatrix==null||projectionMatrix==null) return;
        net.minecraft.item.ItemStack item=field_230706_i_.field_71439_g.field_71071_by.func_70301_a(materialSlot);
        if(!(item.func_77973_b() instanceof net.minecraft.item.BlockItem)) {pickingMaterial=true;return;}
        net.minecraft.util.math.vector.Matrix4f inverse=new net.minecraft.util.math.vector.Matrix4f(projectionMatrix);
        inverse.func_226595_a_(viewMatrix);
        if(!inverse.func_226600_c_()) return;
        net.minecraft.util.math.vector.Vector4f ray=new net.minecraft.util.math.vector.Vector4f((float)(2*x/field_230708_k_-1),(float)(1-2*y/field_230709_l_),1,1);
        ray.func_229372_a_(inverse);
        if(Math.abs(ray.func_195915_d())<1e-8) return;
        Vector3d direction=new Vector3d(ray.func_195910_a()/ray.func_195915_d(),ray.func_195913_b()/ray.func_195915_d(),ray.func_195914_c()/ray.func_195915_d()).func_72432_b();
        Vector3d end=flight.position.func_178787_e(direction.func_186678_a(cameraRadius()*2));
        Sculpture.Hit hit=Sculpture.traceEditable(field_230706_i_.field_71439_g,flight.position,end,1);
        if(hit==null||hit.tile!=tile) return;
        net.minecraft.block.BlockState state=Sculpture.materialState(((net.minecraft.item.BlockItem)item.func_77973_b()).func_179223_d(),item);
        if(tile.fill(hit.square,state,fillMode,square->true)) {
            fills.add(new SculptureNetwork.Fill(hit.square.key(),fillMode,materialSlot));
            net.minecraft.block.SoundType sound=state.getSoundType(tile.func_145831_w(),new BlockPos(hit.func_216347_e()),field_230706_i_.field_71439_g);
            field_230706_i_.field_71439_g.func_184185_a(sound.func_185841_e(),.6f,1);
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

    private void drawGizmos(MatrixStack stack) {
        int selected=mode;
        int[] labels=gizmoLabelOwners();
        try {for(int kind=0;kind<4;kind++) if(flight.tool(kind)) {mode=kind;drawGizmo(stack,labels);}}
        finally {mode=selected;}
    }

    private int[] gizmoLabelOwners() {
        int[] owners={-1,-1,-1};double[] farthest={-1,-1,-1};int selected=mode;
        Vector3d center=projection(center());
        try {for(int kind=0;kind<4;kind++) if(kind!=ROTATION&&flight.tool(kind)) {
            mode=kind;
            for(int axis=0;axis<3;axis++) {
                Vector3d end=handleEnd(axis);
                if(end.field_72449_c<=0) continue;
                double distance=Math.hypot(end.field_72450_a-center.field_72450_a,end.field_72448_b-center.field_72448_b);
                if(distance>farthest[axis]) {owners[axis]=kind;farthest[axis]=distance;}
            }
        }} finally {mode=selected;}
        return owners;
    }

    private void drawGizmo(MatrixStack stack,int[] labels) {
        Vector3d origin = projection(gizmoOrigin());
        if(origin.field_72449_c<0) return;
        int x = (int) Math.round(origin.field_72450_a), y = (int) Math.round(origin.field_72448_b);
        if(mode!=SIZE) func_238467_a_(stack, x - 2, y - 2, x + 3, y + 3, 0xffffe09e);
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
                if(mode!=SIZE) line(stack, origin, end, AXIS_COLORS[axis]);
                if(end.field_72449_c<=0) continue;
                int ex = (int) Math.round(end.field_72450_a), ey = (int) Math.round(end.field_72448_b);
                if(mode==PIVOT) {
                    for(int cy=-3;cy<=3;cy++) for(int cx=-3;cx<=3;cx++) if(cx*cx+cy*cy<=9)
                        func_238467_a_(stack,ex+cx,ey+cy,ex+cx+1,ey+cy+1,AXIS_COLORS[axis]);
                } else func_238467_a_(stack, ex - 3, ey - 3, ex + 4, ey + 4, AXIS_COLORS[axis]);
                if(labels[axis]==mode) func_238476_c_(stack, field_230712_o_, AXES[axis], ex + 5, ey - 4, AXIS_COLORS[axis]);
            }
        }
    }

    private static void line(MatrixStack stack, Vector3d a, Vector3d b, int color) {
        if(a.field_72449_c<=0||b.field_72449_c<=0) return;
        int steps = Math.min(2048,Math.max(1, (int) Math.ceil(Math.hypot(b.field_72450_a - a.field_72450_a, b.field_72448_b - a.field_72448_b) / 2)));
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
        return projection(gizmoOrigin().func_178787_e(pose.worldAxis(mode, axis).func_186678_a((mode==POSITION?42:mode==SIZE?58:25) / pixelsPerBlock())));
    }

    private Vector3d ringPoint(int axis, double angle) {
        Vector3d normal = pose.worldAxis(ROTATION, axis);
        Vector3d seed = Math.abs(normal.field_72448_b) > .8 ? new Vector3d(1, 0, 0) : new Vector3d(0, 1, 0);
        Vector3d start = normal.func_72431_c(seed).func_72432_b();
        Vector3d next = normal.func_72431_c(start).func_72432_b();
        Vector3d ring = start.func_186678_a(Math.cos(angle)).func_178787_e(next.func_186678_a(Math.sin(angle)));
        return projection(gizmoOrigin().func_178787_e(ring.func_186678_a((28 + axis * 9) / pixelsPerBlock())));
    }

    private Handle pickHandle(double x,double y) {
        Handle closest=null;double distance=9;int selected=mode;
        for(int kind=0;kind<4;kind++) if(flight.tool(kind)) {
            mode=kind;Handle hit=pickModeHandle(x,y);
            if(hit!=null&&hit.distance<distance) {closest=hit;distance=hit.distance;}
        }
        mode=selected;return closest;
    }
    private Handle pickModeHandle(double x, double y) {
        Handle best = null;
        double distance = 8;
        Vector3d origin = projection(gizmoOrigin());
        if(origin.field_72449_c<=0) return null;
        for (int axis = 0; axis < 3; axis++) {
            if (mode != ROTATION) {
                Vector3d end = handleEnd(axis);
                double gap = Math.hypot(x - end.field_72450_a, y - end.field_72448_b);
                if (gap < distance) {
                    Vector3d axisEnd = projection(gizmoOrigin().func_178787_e(pose.worldAxis(mode, axis)));
                    double dx = axisEnd.field_72450_a - origin.field_72450_a, dy = axisEnd.field_72448_b - origin.field_72448_b;
                    if (dx * dx + dy * dy > 1) {
                        best = new Handle(mode,axis,dx/16,dy/16,gap);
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
                        best = new Handle(mode,axis,tangent.field_72450_a,tangent.field_72448_b,gap);
                        distance = gap;
                    }
                }
            }
        }
        return best;
    }

    @Override
    public boolean func_231044_a_(double x, double y, int button) {
        if(pickingMaterial) return pickMaterial(x,y,button);
        if(bucket && button==0 && ((fillButton.field_230694_p_&&fillButton.func_231047_b_(x,y))
            ||(materialButton.field_230694_p_&&materialButton.func_231047_b_(x,y)))) return super.func_231044_a_(x,y,button);
        if(bucket && button==0 && inViewport(x,y) && !(x>=LEFT+36 && x<LEFT+166 && y<TOP+40)) {
            paint(x,y);return true;
        }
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
            mode=dragHandle.mode;select(mode);editStart = pose;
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
            if(func_231172_r_()||movement.contains(GLFW.GLFW_KEY_LEFT_SHIFT)||movement.contains(GLFW.GLFW_KEY_RIGHT_SHIFT)) {
                orbitOffset=orbitOffset.func_178787_e(flight.pan(dx,dy,playerOrigin(),cameraRadius()));
            } else flight.orbit(center().func_178787_e(orbitOffset),dx,dy,playerOrigin(),cameraRadius());
            updateViewEntity();
        } else if(button==1) {
            flight.look(dx,dy);updateViewEntity();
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
        if(pickingMaterial) return true;
        if (!inViewport(x, y)) {
            return super.func_231043_a_(x, y, amount);
        }
        flight.position=dev.sableprops.SculptureCamera.limit(flight.position.func_178787_e(flight.forward().func_186678_a(amount)),playerOrigin(),cameraRadius());updateViewEntity();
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
        if(!closed) {
            closed=true;movement.clear();tile.restoreMaterials(originalMaterials);tile.editorPreview(null);EditorFadeBuffer.clear();
            field_230706_i_.field_71474_y.field_74335_Z=previousGuiScale;
            field_230706_i_.func_228018_at_().func_216525_a(field_230706_i_.func_228018_at_().func_216521_a(previousGuiScale,field_230706_i_.func_211821_e()));
            if(field_230706_i_.func_175606_aa()==viewEntity) field_230706_i_.func_175607_a(previousCamera!=null&&previousCamera.field_70170_p==field_230706_i_.field_71441_e?previousCamera:field_230706_i_.field_71439_g);
        }
        super.func_231164_f_();
    }

    @Override
    public boolean func_231177_au__() {
        return false;
    }

    private static final class Handle {
        final int mode,axis;
        final double x,y,distance;
        Handle(int mode,int axis,double x,double y,double distance) {
            this.mode=mode;this.axis=axis;this.x=x;this.y=y;this.distance=distance;
        }

        double delta(double dx, double dy) {
            return (x * dx + y * dy) / (x * x + y * y);
        }
    }
}
