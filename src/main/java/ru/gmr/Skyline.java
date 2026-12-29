package ru.gmr;
import java.io.*;
import java.util.*;
import java.nio.ByteBuffer;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4f;
import org.joml.FrustumIntersection;
import net.minecraft.block.enums.CameraSubmersionType;
import net.minecraft.client.*;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.*;
import net.minecraft.client.util.BufferAllocator;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.*;

final class Skyline {
 static int previous=-1,parkRadius2=CityView.PARK*CityView.PARK,coverage=48;
 static boolean gpuPaint;
 static final Set<Integer> drawn=new HashSet<>();
 static long lastCheck=-1;
 static ShaderProgram shader;
 record Tile(VertexBuffer v,float x,float z){}
 static final List<Tile> tiles=new ArrayList<>();
 static VertexBuffer streets,moving,parkBuffer;
 static Set<Integer> parkedMask=Set.of();
 static int makePark(boolean test){
  if(parkBuffer!=null){parkBuffer.close();parkBuffer=null;}
  parkedMask=VehicleCollision.clientMissing;
  int count=0;
  try(var a=new BufferAllocator(2<<20)){
   var b=start(a);
   for(var group:StreetCar.PARKING.values())for(var p:group){
    count++;if(parkedMask.contains(p.slot()))continue;
    car(b,(float)p.x(),(float)p.y(),(float)p.z(),p.yaw(),p.model(),StreetCar.parkingSeed(p.x(),p.z()),0xfd000000);
   }
   var data=b.endNullable();if(data!=null)parkBuffer=upload(data,test);
  }
  return count;
 }
 static boolean loaded,failed;
 static final int[] colors={0xecece7,0x30333c,0x969fa7,0x3b5f82,0x8c3135,0xcacfd3,0x345458,0x485564,0x927e70,0xd8dad1,0x4d4949,0x8c9393,0x263c61,0x9c4532,0x566954,0x49394b};
 record Car(int id,int model,int seed,Vec3d pos,float yaw){}
 static Map<Integer,Car> last=Map.of(),now=Map.of();
 static long received;
 static void receive(byte[] bytes){
  var w=MinecraftClient.getInstance().world;
  if(w==null||bytes.length%DistantTraffic.SIZE!=0||bytes.length>512*DistantTraffic.SIZE)return;
  var b=ByteBuffer.wrap(bytes);last=now;now=new HashMap<>();received=w.getTime();
  while(b.hasRemaining()){
   int id=b.getInt(),k=b.getInt(),seed=b.getInt();var pos=new Vec3d(b.getFloat(),b.getFloat(),b.getFloat());float yaw=b.getFloat();
   if(k>=0&&k<9)now.put(id,new Car(id,k,seed,pos,yaw));
  }
 }
 static void init(){
  ClientLifecycleEvents.CLIENT_STOPPING.register(Skyline::leave);
  if(!CityView.ULTRA)return;
  CoreShaderRegistrationCallback.EVENT.register(reg->reg.register(Gmr.id("skyline"),VertexFormats.POSITION_COLOR,p->shader=p));
  WorldRenderEvents.BEFORE_ENTITIES.register(Skyline::draw);
 }
 static void enter(MinecraftClient c){
  if(previous>=0)return;
  var distance=c.options.getViewDistance();previous=distance.getValue();
  if(previous<CityView.CHUNKS){distance.setValue(CityView.CHUNKS);c.options.sendClientSettings();}
 }
 static void leave(MinecraftClient c){
  if(!c.isOnThread()){c.execute(()->leave(c));return;}
  if(previous>=0&&previous<CityView.CHUNKS&&c.options.getViewDistance().getValue()==CityView.CHUNKS){
   c.options.getViewDistance().setValue(previous);c.options.write();
  }
  previous=-1;last=now=Map.of();coverage=48;lastCheck=-1;gpuPaint=false;drawn.clear();
  if(CityView.ULTRA)release();
 }
 static void release(){
  for(Tile t:tiles)t.v.close();tiles.clear();
  if(streets!=null)streets.close();if(moving!=null)moving.close();
  if(parkBuffer!=null)parkBuffer.close();parkBuffer=null;streets=moving=null;loaded=false;
 }
 static void v(BufferBuilder b,float x,float y,float z,int c){b.vertex(x,y,z).color(c);}
 static int color(byte[] a,int i){return 0xff000000|((a[i]&255)<<16)|((a[i+1]&255)<<8)|(a[i+2]&255);}
 static float height(byte[] a,int i){return i<0||i>=a.length?0:(a[i]&255)+a[i+1]*.5f;}
 static void edge(BufferBuilder b,float x,float z,float u,float w,float y,float other,int c){
  if(other>=y)return;
  float bottom=other==0?43:other;
  v(b,x,y,z,c);v(b,u,y,w,c);v(b,u,bottom,w,c);v(b,x,bottom,z,c);
 }
 static BufferBuilder start(BufferAllocator a){return new BufferBuilder(a,VertexFormat.DrawMode.QUADS,VertexFormats.POSITION_COLOR);}
 static VertexBuffer upload(BuiltBuffer data,boolean test){
  if(test){data.close();return null;}
  var vb=new VertexBuffer(VertexBuffer.Usage.STATIC);vb.bind();vb.upload(data);return vb;
 }
 static void build(boolean test)throws IOException{
  try(var f=new DataInputStream(new BufferedInputStream(Skyline.class.getResourceAsStream("/gmr-distance.bin")));
      var a=new BufferAllocator(4<<20)){
   if(f.readInt()!=0x474d5256)throw new IOException("Unknown map LOD");
   int W=f.readInt(),D=f.readInt();if(W!=1304||D!=1208)throw new IOException("Invalid extent");
   byte[] h=new byte[W*D*8];f.readFully(h);int cells=0,paint=0,cars=0;
   for(int row=0;row<D;row+=64)for(int col=0;col<W;col+=64){
    var b=start(a);
    for(int j=row;j<Math.min(row+64,D);j++)for(int k=col;k<Math.min(col+64,W);k++){
     int i=(j*W+k)*8;float x=k*4-3552,z=j*4-1376,y=height(h,i);if(y==0)continue;cells++;
     int c=color(h,i+2),side=color(h,i+5);
     v(b,x,y,z,c);v(b,x+4,y,z,c);v(b,x+4,y,z+4,c);v(b,x,y,z+4,c);
     edge(b,x,z,x+4,z,y,height(h,i-W*8),side);edge(b,x,z+4,x+4,z+4,y,height(h,i+W*8),side);
     int shade=0xff000000|((side&0xfefefe)>>>1)+((side&0xfcfcfc)>>>2)+((side&0xf8f8f8)>>>3);
     edge(b,x,z,x,z+4,y,k==0?0:height(h,i-8),shade);edge(b,x+4,z,x+4,z+4,y,k+1==W?0:height(h,i+8),shade);
    }
    var built=b.endNullable();if(built==null)continue;
    var vb=upload(built,test);if(!test)tiles.add(new Tile(vb,col*4-3552,row*4-1376));
   }
   var b=start(a);
   // Exact existing survey geometry. Widen only the short axis of a thin painted line beyond the full mesh.
   for(var group:StreetProps.districts.values())for(var q:group){
    var mesh=q.mesh();if(mesh.range2()!=352*352||q.yaw()!=0)continue;
    float[] p=mesh.vertices();
    for(int i=0;i<p.length;i+=32){
     float dx=0,dz=0,len=1e8f;
     for(int j=0;j<4;j++){
      int l=i+8*j,r=i+8*((j+1)%4);float u=p[r]-p[l],w=p[r+2]-p[l+2],d=u*u+w*w;
      if(d>.00001&&d<len){dx=u;dz=w;len=d;}
     }
     float cx=0,cz=0;for(int j=i;j<i+32;j+=8){cx+=p[j]*.25;cz+=p[j+2]*.25;}
     float gain=len<.0576f?Math.min(1.1f,(.24f/MathHelper.sqrt(len)-1)*.5f):0;
     for(int j=i;j<i+32;j+=8){
      float sign=(p[j]-cx)*dx+(p[j+2]-cz)*dz>0?gain:-gain;
      // Short-axis expansion is encoded separately. The shader does a continuous
      // transition on one set of triangles with the original endpoints at street level.
      int ux=MathHelper.clamp(Math.round(sign*dx*900)+128,0,255),uz=MathHelper.clamp(Math.round(sign*dz*900)+128,0,255);
      int tone=(mesh.colors()[j/8]&255)==222?0:255;
      v(b,q.x()+p[j],q.y()+p[j+1],q.z()+p[j+2],0xfe000000|(ux<<16)|(uz<<8)|tone);
     }
     paint++;
    }
   }
   cars=makePark(test);
   streets=upload(b.end(),test);
   System.out.println("[GMR] Ultra skyline "+cells+" cells / "+paint+" paint quads / "+cars+" parked");
   if(cars!=1763||paint!=26471||cells!=912323)throw new IOException("Incomplete LOD layers");
   if(!test){moving=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);loaded=true;}
  }finally{if(!test)VertexBuffer.unbind();}
 }
 static void car(BufferBuilder b,float x,float y,float z,float yaw,int k,int seed,int mask){
  int paint=k==5?0:k==6?((seed&3)==0?5:0):seed&15;
  float r=(float)Math.toRadians(yaw),c=MathHelper.cos(r),s=MathHelper.sin(r);
  float l=(float)VehicleCollision.L[k]/2,w=(float)VehicleCollision.W[k]/2,h=(float)VehicleCollision.H[k];
  float[] widths={w*.94f,w,w*.79f},lens={l,l,l*.59f},ys={.12f,h*.52f,h};
  for(int j=0;j<3;j++)for(int face=0;face<(j==2?1:4);face++){
   for(int corner=0;corner<4;corner++){
    int f=j==2?corner:(face+(corner==1||corner==2?1:0))%4;
    int a=j==2?2:j+(corner>=2?1:0);
    float u=widths[a]*(f==0||f==3?1:-1),q=lens[a]*(f<2?1:-1)-(a==2?.18f:0);
    v(b,x+u*c-q*s,y+ys[a],z+q*c+u*s,mask|(j==1?0x273440:colors[paint]));
   }
  }
 }
 static void draw(WorldRenderContext ctx){
  var c=MinecraftClient.getInstance();
  gpuPaint=false;drawn.clear();
  if(GmrClient.f==null||failed||shader==null||ctx.world()==null||ctx.world().getRegistryKey()!=net.minecraft.world.World.OVERWORLD||ctx.camera().getSubmersionType()!=CameraSubmersionType.NONE)return;
  if(!loaded){
   try{build(false);}catch(Exception e){failed=true;release();System.err.println("[GMR] Skyline disabled: "+e);return;}
  }
  var w=ctx.world();var eye=ctx.camera().getPos();float dt=ctx.tickCounter().getTickDelta(false);
  int radius=c.options.getClampedViewDistance()*16;
  if(w.getTime()!=lastCheck&&w.getTime()%4==0){
   lastCheck=w.getTime();int usable=40;
   for(int ring=56;ring<=radius-32;ring+=24){
    int seen=0;
    for(int q=0;q<12;q++){
     double rad=q*Math.PI/6;
     var at=BlockPos.ofFloored(eye.x+ring*Math.cos(rad),74,eye.z+ring*Math.sin(rad));
     if(w.isChunkLoaded(at)&&ctx.worldRenderer().isRenderingReady(at))seen++;
    }
    if(seen<8)break;usable=ring;
   }
   coverage=usable;
  }
  int fine=Math.max(40,Math.min(coverage,radius-64));int park=Math.min(320,fine);
  parkRadius2=park*park;gpuPaint=true;
  var model=new Matrix4f(ctx.positionMatrix()).translate((float)-eye.x,(float)-eye.y,(float)-eye.z);
  var proj=new Matrix4f(ctx.projectionMatrix());
  var visible=new FrustumIntersection(new Matrix4f(proj).m22(-1.000012f).m32(-.10f).mul(model));
  float[] fog=RenderSystem.getShaderFogColor();
  shader.getUniformOrDefault("Mist").set(fog[0],fog[1],fog[2],1f);
  shader.getUniformOrDefault("Params").set((float)Math.min(fine,Math.max(52,radius-100)),.18f+.82f*w.getSkyBrightness(dt),(float)park,1f);
  RenderSystem.enableDepthTest();RenderSystem.depthMask(true);RenderSystem.disableCull();
  try{
   for(var t:tiles)if(visible.testAab(t.x,42,t.z,t.x+256,178,t.z+256)){t.v.bind();t.v.draw(model,proj,shader);}
   streets.bind();streets.draw(model,proj,shader);
   if(!parkedMask.equals(VehicleCollision.clientMissing))makePark(false);
   if(parkBuffer!=null){parkBuffer.bind();parkBuffer.draw(model,proj,shader);}
   if(!now.isEmpty()&&w.getTime()-received<40)try(var alloc=new BufferAllocator(1<<17)){
    var b=start(alloc);
    float f=MathHelper.clamp((w.getTime()-received+dt)/4f,0,1);
    for(var r:now.values()){
     if(w.getEntityById(r.id)!=null&&eye.squaredDistanceTo(r.pos)<Math.min(CityView.VEHICLE*CityView.VEHICLE,radius*radius*.68))continue;
     drawn.add(r.id);var prev=last.getOrDefault(r.id,r);var pos=prev.pos.lerp(r.pos,f);
     car(b,(float)pos.x,(float)pos.y,(float)pos.z,MathHelper.lerpAngleDegrees(f,prev.yaw,r.yaw),r.model,r.seed,0xfc000000);
    }
    var built=b.endNullable();if(built!=null){moving.bind();moving.upload(built);moving.draw(model,proj,shader);}
   }
  }finally{VertexBuffer.unbind();RenderSystem.enableCull();}
 }
}
