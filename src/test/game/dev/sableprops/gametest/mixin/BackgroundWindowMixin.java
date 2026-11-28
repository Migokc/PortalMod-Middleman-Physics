package dev.sableprops.gametest.mixin;

import net.minecraft.client.MainWindow;
import net.minecraftforge.fml.loading.progress.EarlyProgressVisualization;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Test-only window: never shown or focused. */
@Mixin(value = MainWindow.class, remap = false)
abstract class BackgroundWindowMixin {
    @Redirect(method = "<init>", at = @At(value = "INVOKE",
        target = "Lnet/minecraftforge/fml/loading/progress/EarlyProgressVisualization;handOffWindow(Ljava/util/function/IntSupplier;Ljava/util/function/IntSupplier;Ljava/util/function/Supplier;Ljava/util/function/LongSupplier;)J"))
    private long hidden(EarlyProgressVisualization ignored, IntSupplier width, IntSupplier height,
        Supplier<String> title, LongSupplier monitor) {
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUSED, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_FOCUS_ON_SHOW, GLFW.GLFW_FALSE);
        return GLFW.glfwCreateWindow(width.getAsInt(), height.getAsInt(), title.get(), 0, 0);
    }
}
