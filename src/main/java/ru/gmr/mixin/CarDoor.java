package ru.gmr.mixin;
import net.minecraft.client.MinecraftClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import ru.gmr.GmrClient;

@Mixin(MinecraftClient.class)
abstract class CarDoor {
 @Inject(method={"doItemUse()V","method_1583()V"},at=@At("HEAD"),cancellable=true,remap=false)
 private void gmr$parkedDoor(CallbackInfo ci){
  if(GmrClient.useParked())ci.cancel();
 }
}
