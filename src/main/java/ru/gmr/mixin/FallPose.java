package ru.gmr.mixin;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gmr.GmrClient;
@Mixin(PlayerEntityRenderer.class)
abstract class FallPose {
 @Inject(method={"setupTransforms(Lnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/util/math/MatrixStack;FFFF)V","method_4212(Lnet/minecraft/class_742;Lnet/minecraft/class_4587;FFFF)V"},at=@At("HEAD"),cancellable=true,remap=false)
 private void gmr$lieDown(AbstractClientPlayerEntity p,MatrixStack m,float progress,float yaw,float dt,float scale,CallbackInfo info){
  if(p.getVehicle()!=null&&p.getVehicle().getType()==ru.gmr.Gmr.CAR){m.scale(.001f,.001f,.001f);info.cancel();return;}
  if(!GmrClient.knocked(p.getUuidAsString()))return;
  m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180-yaw));
  m.translate(0,.29f,-.89f);
  m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(90));
  info.cancel();
 }
 @Inject(method={"renderArm(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/network/AbstractClientPlayerEntity;Lnet/minecraft/client/model/ModelPart;Lnet/minecraft/client/model/ModelPart;)V","method_23205(Lnet/minecraft/class_4587;Lnet/minecraft/class_4597;ILnet/minecraft/class_742;Lnet/minecraft/class_630;Lnet/minecraft/class_630;)V"},at=@At("TAIL"),remap=false)
 private void gmr$courierArm(MatrixStack m,net.minecraft.client.render.VertexConsumerProvider b,int light,AbstractClientPlayerEntity player,net.minecraft.client.model.ModelPart arm,net.minecraft.client.model.ModelPart sleeve,CallbackInfo info){
  var model=((PlayerEntityRenderer)(Object)this).getModel();
  ru.gmr.CourierOutfit.sleeve(player,arm,arm==model.leftArm,m,b,light);
 }
}
