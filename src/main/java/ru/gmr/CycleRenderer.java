package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
public final class CycleRenderer extends EntityRenderer<Actor> {
 static final Identifier TEXTURE=Gmr.id("textures/props.png");
 record Part(int mesh,float y,float z,float radius){}
 static final Part[][] PARTS=new Part[8][];
 static {
  try(var f=new BufferedReader(new InputStreamReader(CycleRenderer.class.getResourceAsStream("/cycles.csv")))){
   for(int i=0;i<8;i++){
    String[] row=f.readLine().split(";");
    PARTS[i]=new Part[row.length];
    for(int j=0;j<row.length;j++){
     String[] v=row[j].split(",");
     PARTS[i][j]=new Part(Integer.parseInt(v[0]),Float.parseFloat(v[1]),Float.parseFloat(v[2]),Float.parseFloat(v[3]));
    }
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 public CycleRenderer(EntityRendererFactory.Context ctx){super(ctx);shadowRadius=.44f;}
 public Identifier getTexture(Actor a){return TEXTURE;}
 static int lastId=-1,previousFlags=-1;static float lastHeading;
 static void controls(MinecraftClient c){
  var p=c.player;
  if(!(p.getVehicle() instanceof Actor a)||a.getType()!=Gmr.CYCLE&&a.getType()!=Gmr.CAR){lastId=-1;return;}
  if(lastId==a.getId()){
   float turn=MathHelper.wrapDegrees(a.getYaw()-lastHeading);
   if(Math.abs(turn)<65){p.setYaw(p.getYaw()+turn);p.prevYaw+=turn;}
  }else previousFlags=-1;
  lastId=a.getId();lastHeading=a.getYaw();
  var o=c.options;
  int flags=c.currentScreen!=null?16:(o.forwardKey.isPressed()?1:0)|(o.backKey.isPressed()?2:0)|(o.leftKey.isPressed()?4:0)|(o.rightKey.isPressed()?8:0)|(o.jumpKey.isPressed()?16:0);
  if(flags!=previousFlags||p.age%3==0){Handset.send("pedal "+flags);previousFlags=flags;}
 }
 @Override public void render(Actor actor,float yaw,float dt,MatrixStack m,VertexConsumerProvider b,int light){
  if(actor.style()==IslandRun.PROP||actor.style()==99){
   m.push();m.translate(0,.41,0);m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-24));
   MinecraftClient.getInstance().getItemRenderer().renderItem(actor.style()==99?Chapter.toy(69072,"Кости"):IslandRun.bagStack(),
    net.minecraft.client.render.model.json.ModelTransformationMode.NONE,light,OverlayTexture.DEFAULT_UV,m,b,actor.getWorld(),actor.getId());
   m.pop();super.render(actor,yaw,dt,m,b,light);return;
  }
  var vc=b.getBuffer(StreetProps.LAYER);
  float distance=actor.wheelTravel+(float)Math.hypot(actor.getX()-actor.prevX,actor.getZ()-actor.prevZ)*dt;
  m.push();m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));
  for(Part part:PARTS[MathHelper.clamp(actor.style()-21,0,7)]){
   m.push();
   if(part.radius>0){
    m.translate(0,part.y,part.z);
    m.multiply(RotationAxis.POSITIVE_X.rotation(distance/part.radius));
    m.translate(0,-part.y,-part.z);
   }
   var mesh=StreetProps.objects.get(part.mesh);var a=mesh.vertices();var e=m.peek();
   for(int j=0,i=0;j<mesh.colors().length;j++,i+=8){
    int c=mesh.colors()[j];
    vc.vertex(e,a[i],a[i+1],a[i+2]).color(c|0xff000000).texture(a[i+3],a[i+4]).overlay(OverlayTexture.DEFAULT_UV)
     .light((c>>>24)==254?LightmapTextureManager.MAX_LIGHT_COORDINATE:light).normal(e,a[i+5],a[i+6],a[i+7]);
   }
   m.pop();
  }
  if(actor.style()==26&&actor.hasCustomName()){
   StreetSound geo=new StreetSound();geo.v=b.getBuffer(WorldMarker.LAYER);geo.m=m;geo.light=light;
   geo.block(0,.084,-.044,.194,.058,.61,0xff293135);
   for(int sign:new int[]{-1,1})geo.block(.098*sign,.093,-.035,.012,.017,.56,0xfef5c51f);
   geo.block(0,1.063,.292,.106,.045,.086,0xff293135);geo.block(0,1.088,.29,.085,.007,.06,0xfe87dcea);
   m.push();m.translate(0,.644,.362);m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-8.8f));
   geo.block(0,0,0,.118,.566,.097,0xffffd331);
   geo.block(0,-.254,0,.121,.037,.103,StreetSound.NIGHT);
   geo.block(0,.194,0,.121,.08,.105,StreetSound.NIGHT);
   String[] glyph={"01111","10001","10001","01111","00101","01001","10001"};
   for(int r=0;r<7;r++)for(int x=0;x<5;x++)if(glyph[r].charAt(x)=='1')
    geo.block((2-x)*.019,.063-r*.022,.051,.019,.022,.009,StreetSound.NIGHT);
   m.pop();
  }
  m.pop();
 }
}
