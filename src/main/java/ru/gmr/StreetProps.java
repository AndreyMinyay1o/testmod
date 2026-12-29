package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

/** Cosmetic street furniture, fixed to surveyed world coordinates. */
final class StreetProps {
 static final RenderLayer LAYER=RenderLayer.getEntityCutoutNoCull(Gmr.id("textures/props.png"));
 record Instance(float x,float y,float z,float yaw,Mesh mesh,Box bounds,BlockPos sample){}
 record Mesh(float[] vertices,int[] colors,float range2,float radius){}
 static final Map<Long,List<Instance>> districts=new HashMap<>();
 static final List<Mesh> objects=new ArrayList<>();
 static long area(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
 static {
  try(var f=new DataInputStream(new BufferedInputStream(StreetProps.class.getResourceAsStream("/city.bin")))){
   if(f.readInt()!=0x474d5232)throw new IOException("Wrong city data");
   int count=f.readInt();
   for(int i=0;i<count;i++){
    float range=f.readFloat(),radius=f.readFloat();int n=f.readInt();
    float[] points=new float[8*n];int[] colors=new int[n];
    for(int j=0;j<n;j++){
     for(int k=0;k<8;k++)points[j*8+k]=f.readFloat();
     colors[j]=f.readInt();
    }
    objects.add(new Mesh(points,colors,CityView.range(range)*CityView.range(range),radius));
   }
   count=f.readInt();
   for(int i=0;i<count;i++){
    float x=f.readFloat(),y=f.readFloat(),z=f.readFloat(),yaw=f.readFloat();
    var m=objects.get(f.readInt());float r=m.radius;
    long id=area(MathHelper.floor(x)>>5,MathHelper.floor(z)>>5);
    var box=new Box(x-r,y-r,z-r,x+r,y+r,z+r);
    districts.computeIfAbsent(id,k->new ArrayList<>()).add(new Instance(x,y,z,yaw,m,box,BlockPos.ofFloored(x,y+.22,z)));
   }
   if(f.read()!=-1)throw new IOException("Trailing city data");
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static void render(WorldRenderContext ctx){
  var w=MinecraftClient.getInstance().world;var mats=ctx.matrixStack();var view=ctx.frustum();
  if(w==null||mats==null||ctx.consumers()==null||view==null)return;
  var eye=ctx.camera().getPos();int x=MathHelper.floor(eye.x)>>5,z=MathHelper.floor(eye.z)>>5;
  VertexConsumer vc=null;
  int n=CityView.GROUP;
  for(int u=x-n;u<=x+n;u++)for(int v=z-n;v<=z+n;v++){
   if(!view.isVisible(new Box(u*32-8,43,v*32-8,u*32+40,185,v*32+40)))continue;
   var group=districts.get(area(u,v));if(group==null)continue;
   for(var obj:group){
    Mesh m=obj.mesh;
    if(Skyline.gpuPaint&&m.range2==352*352)continue;
    if(eye.squaredDistanceTo(obj.x,obj.y,obj.z)>m.range2||!view.isVisible(obj.bounds)||!w.isChunkLoaded(obj.sample))continue;
    int light=WorldRenderer.getLightmapCoordinates(w,obj.sample);
    if(vc==null)vc=ctx.consumers().getBuffer(LAYER);
    mats.push();mats.translate(obj.x-eye.x,obj.y-eye.y,obj.z-eye.z);
    if(obj.yaw!=0)mats.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(obj.yaw));
    var e=mats.peek();var a=m.vertices;
    for(int j=0,i=0;j<m.colors.length;j++,i+=8){
     int c=m.colors[j];boolean lit=(c>>>24)==254;
     vc.vertex(e,a[i],a[i+1],a[i+2]).color(c|0xff000000).texture(a[i+3],a[i+4]).overlay(OverlayTexture.DEFAULT_UV)
       .light(lit?LightmapTextureManager.MAX_LIGHT_COORDINATE:light).normal(e,a[i+5],a[i+6],a[i+7]);
    }
    mats.pop();
   }
  }
 }
}
