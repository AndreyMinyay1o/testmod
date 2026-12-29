package ru.gmr.mixin;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.world.EntityView;
import net.minecraft.util.math.Box;
import net.minecraft.util.shape.VoxelShape;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.gmr.VehicleCollision;
@Mixin(EntityView.class)
public interface RoadCollision {
 @Inject(method={"getEntityCollisions","method_20743"},at=@At("RETURN"),cancellable=true,remap=false)
 private void gmr$roadBodies(Entity actor,Box box,CallbackInfoReturnable<List<VoxelShape>> result){
  var old=result.getReturnValue();var changed=VehicleCollision.include(actor,box,old);if(old!=changed)result.setReturnValue(changed);
 }
}
