package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
final class TramRenderer extends EntityRenderer<Actor> {
 static final int[] ids;static final int roadBase;
 static{
  try(var s=TramRenderer.class.getResourceAsStream("/tram_models.csv")){
   try(var f=TramRenderer.class.getResourceAsStream("/road_models.txt")){roadBase=Integer.parseInt(new String(f.readAllBytes()).strip());}
   ids=Arrays.stream(new String(s.readAllBytes()).strip().split(",")).mapToInt(Integer::parseInt).toArray();
   if(ids.length!=5)throw new IOException();
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 TramRenderer(EntityRendererFactory.Context ctx){super(ctx);shadowRadius=1.75f;}
 public Identifier getTexture(Actor p){return Gmr.id("textures/props.png");}
 @Override public boolean shouldRender(Actor a,Frustum frustum,double x,double y,double z){
  return a.squaredDistanceTo(x,y,z)<CityView.VEHICLE*CityView.VEHICLE&&frustum.isVisible(a.getBoundingBox().expand(7.5,2.4,7.5));
 }
 @Override public void render(Actor actor,float yaw,float tick,MatrixStack m,VertexConsumerProvider b,int light){
  var vc=b.getBuffer(StreetProps.LAYER);
  m.push();m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(actor.getPitch(tick)));
  RoadLine service=actor.style()>=200?RoadLine.of(actor.style()):null;
  int index;
  if(service==null)index=ids[actor.style()==98?4:MathHelper.clamp(actor.style()-90,0,3)];
  else{
   int k=switch(service.kind){case 0->service.number.equals("12")?0:1;case 1->2;default->3+((service.id/2)&1);};
   index=roadBase+2*k+(actor.style()&1);
  }
  var mesh=StreetProps.objects.get(index);
  var a=mesh.vertices();var e=m.peek();
  for(int j=0,i=0;j<mesh.colors().length;j++,i+=8){
   int c=mesh.colors()[j];
   vc.vertex(e,a[i],a[i+1],a[i+2]).color(c|0xff000000).texture(a[i+3],a[i+4]).overlay(OverlayTexture.DEFAULT_UV)
    .light((c>>>24)==254?LightmapTextureManager.MAX_LIGHT_COORDINATE:light).normal(e,a[i+5],a[i+6],a[i+7]);
  }
  if(service!=null&&dispatcher.getSquaredDistanceToCamera(actor)<96*96){
   boolean small=service.kind==2;double len=small?3.47:5.82,height=small?2.67:3.10;
   var font=net.minecraft.client.MinecraftClient.getInstance().textRenderer;
   for(int end=0;end<2;end++){
    m.push();if(end==1)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(180));
    m.translate(0,height-.462,len+.023);
    String number=service.number;
    String title=font.trimToWidth(service.end(),132);
    float h=.027f,scale=1.74f/Math.max(1,font.getWidth(title));
    m.push();m.scale(.032f,-h,.032f);font.draw(number,-font.getWidth(number)*.5f,0,0xffffba47,false,m.peek().getPositionMatrix(),b,net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL,0,LightmapTextureManager.MAX_LIGHT_COORDINATE);m.pop();
    m.translate(0,.184,0);m.scale(Math.min(.018f,scale),-.015f,.015f);
    font.draw(title,-font.getWidth(title)*.5f,0,0xffffda8e,false,m.peek().getPositionMatrix(),b,net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL,0,LightmapTextureManager.MAX_LIGHT_COORDINATE);
    m.pop();
   }
   for(int side:new int[]{1,-1}){
    m.push();m.translate(side*(small?1.12:1.28),height-.405,small?.38:2.08);
    m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(side*90));m.scale(.026f,-.026f,.026f);
    font.draw(service.number,-font.getWidth(service.number)*.5f,0,0xffffbf46,false,m.peek().getPositionMatrix(),b,net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL,0,LightmapTextureManager.MAX_LIGHT_COORDINATE);
    m.pop();
   }
  }
  m.pop();
 }
}
