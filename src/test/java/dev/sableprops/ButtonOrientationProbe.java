package dev.sableprops;
import net.minecraft.util.Direction;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.vector.Quaternion;
import net.minecraft.util.math.vector.Vector3d;
final class ButtonOrientationProbe {
    static void check() {
        try(NativeSpace space=new NativeSpace();org.bytedeco.javacpp.PointerScope scope=new org.bytedeco.javacpp.PointerScope()) {
            NativeSpace.Body cube=space.createProp(Vector3d.field_186680_a,new AxisAlignedBB(-.4,-.4,-.4,.4,.4,.4),Rotations.upright(15),Vector3d.field_186680_a);
            cube.gravity(Direction.DOWN,0);cube.buttonNormal=new Vector3d(0,1,0);
            double travel=0;
            for(int i=0;i<180;i++) {space.step();travel+=cube.spin().func_72433_c()/60;}
            Vector3d x=PropGeometry.rotate(cube.rotation(),new Vector3d(1,0,0));
            if(x.field_72450_a>-.998||travel>.5) throw new AssertionError("Button orientation took a long turn instead of the nearest cube symmetry: x="+x+" travel="+travel);
            cube.snapRotation(Rotations.upright(0));
            Quaternion before=cube.rotation();space.step();
            if(cube.spin().func_189985_c()>1e-6||Math.abs(before.func_195894_d()-cube.rotation().func_195894_d())>1e-5)
                throw new AssertionError("An already-aligned 180-degree cube must not rotate to zero");
        }
        System.out.println("BUTTON_ORIENTATION_PASS nearest symmetry, short angular path, 180-degree orientation retained");
    }
}
