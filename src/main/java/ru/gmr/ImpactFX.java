package ru.gmr;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

// Small red combat pixels and ground marks, rendered locally without changing save blocks.
final class ImpactFX {
 static final int CAP=224,LIFE=2400;
 static final ArrayDeque<Drop> dots=new ArrayDeque<>();
 static final class Drop {
  Vec3d pos,last,motion;
  float width;
  int color,age;
  boolean fixed;
 }
 static void start(Gmr.Splash msg){
  var c=MinecraftClient.getInstance();
  if(c.world==null||c.player==null||GmrClient.f==null)return;
  var entity=c.world.getEntityById(msg.actor());if(entity==null)return;
  var rand=new Random(msg.seed());
  for(int j=0;j<9;j++){
   var d=new Drop();double angle=rand.nextDouble()*2*Math.PI;
   d.pos=new Vec3d(entity.getX(),entity.getY()+.94+rand.nextDouble()*.42,entity.getZ());
   d.last=d.pos;
   double speed=.058+.122*rand.nextDouble();
   d.motion=new Vec3d(Math.sin(angle)*speed,.033+rand.nextDouble()*.131,Math.cos(angle)*speed);
   d.width=.017f+.026f*rand.nextFloat();
   d.color=switch(rand.nextInt(3)){case 0->0xffab2936;case 1->0xff80202c;default->0xff922331;};
   if(dots.size()>=CAP)dots.removeFirst();dots.addLast(d);
  }
 }
 static void tick(){
  var c=MinecraftClient.getInstance();
  if(c.world==null||c.player==null||c.isPaused())return;
  for(var it=dots.iterator();it.hasNext();){
   var d=it.next();
   if(++d.age>LIFE||(!d.fixed&&d.age>50)||!c.world.isChunkLoaded(BlockPos.ofFloored(d.pos))){it.remove();continue;}
   if(d.fixed)continue;
   d.last=d.pos;
   d.motion=d.motion.multiply(.965).add(0,-.035,0);
   var next=d.pos.add(d.motion);
   var hit=c.world.raycast(new RaycastContext(d.pos,next,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.ANY,c.player));
   if(hit.getType()==HitResult.Type.MISS){d.pos=next;continue;}
   if(hit.getSide()!=Direction.UP||!c.world.getFluidState(hit.getBlockPos()).isEmpty()){it.remove();continue;}
   d.fixed=true;d.pos=hit.getPos().add(0,.006+d.width*.025,0);d.last=d.pos;d.width*=1.53f;
  }
 }
 static void render(WorldRenderContext ctx){
  var c=MinecraftClient.getInstance();
  if(c.world==null||dots.isEmpty()||ctx.consumers()==null||ctx.matrixStack()==null)return;
  var entry=ctx.matrixStack().peek();var camera=ctx.camera().getPos();
  float dt=c.getRenderTickCounter().getTickDelta(false);
  VertexConsumer v=null;
  for(var d:dots){
   if(camera.squaredDistanceTo(d.pos)>43*43)continue;
   Vec3d p=d.last.lerp(d.pos,dt).subtract(camera);
   float size=d.width*Math.min(1f,(LIFE-d.age)/160f);
   var where=BlockPos.ofFloored(d.pos);
   int light=WorldRenderer.getLightmapCoordinates(c.world,where);
   if(v==null)v=ctx.consumers().getBuffer(StreetProps.LAYER);
   for(int axis=0;axis<(d.fixed?1:3);axis++)for(int k=0;k<4;k++){
    float a=(k==0||k==3)?-size:size,b=k<2?size:-size;
    v.vertex(entry,(float)p.x+(axis==2?0:a),(float)p.y+(axis==0?0:b),(float)p.z+(axis==0?b:axis==2?a:0))
     .color(d.color).texture(.00002f,.00002f).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(entry,0,1,0);
   }
  }
 }
}
