package ru.gmr.mixin;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gmr.*;
@Mixin(PlayerEntityModel.class)
abstract class RidePose {
 @Inject(method={"setAngles(Lnet/minecraft/entity/LivingEntity;FFFFF)V","method_17087(Lnet/minecraft/class_1309;FFFFF)V"},at=@At("TAIL"),remap=false)
 private void gmr$ride(LivingEntity who,float f,float g,float time,float yaw,float pitch,CallbackInfo info){
  if(!(who.getVehicle() instanceof Actor a)||a.getType()!=Gmr.CYCLE)return;
  var model=(PlayerEntityModel<?>)(Object)this;
  boolean stand=a.style()>=26;
  float phase=stand?0:.32f*(float)Math.sin(a.travelMeters()/.78);
  model.leftLeg.pitch=stand?.11f:-.56f-phase;model.rightLeg.pitch=stand?-.14f:-.56f+phase;
  model.leftLeg.yaw=stand?.12f:-.16f;model.rightLeg.yaw=stand?.02f:.16f;
  model.leftLeg.roll=model.rightLeg.roll=0;
  model.leftArm.pitch=model.rightArm.pitch=stand?-1.28f:-1.15f;
  model.leftArm.roll=model.rightArm.roll=0;
  model.leftArm.yaw=-.07f;model.rightArm.yaw=.07f;
  model.leftSleeve.copyTransform(model.leftArm);model.rightSleeve.copyTransform(model.rightArm);
  model.leftPants.copyTransform(model.leftLeg);model.rightPants.copyTransform(model.rightLeg);
 }
}
