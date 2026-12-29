package ru.gmr;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.math.*;
final class WorldMarker {
 static final RenderLayer LAYER=RenderLayer.getEntitySolid(Gmr.id("textures/beam.png"));
 static void draw(MatrixStack m,VertexConsumerProvider b,int color,long time){
  var c=b.getBuffer(LAYER);
  for(int j=0;j<4;j++){
   var e=m.peek();
   side(e,c,.103f,0,124,color);
   float t=(time%60)/15f;
   side(e,c,.138f,t,t+.23f,0xfffff6dc);
   m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));
  }
 }
 static void side(MatrixStack.Entry e,VertexConsumer c,float r,float y,float end,int col){
  for(int i=0;i<4;i++)c.vertex(e,i==0||i==3?-r:r,i<=1?y:end,r).color(col).texture(.5f,.5f)
   .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(e,0,0,1);
 }
}
