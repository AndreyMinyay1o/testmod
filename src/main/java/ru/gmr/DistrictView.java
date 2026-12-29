package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import org.joml.Quaternionf;
import org.joml.Vector3f;

final class DistrictView extends EntityRenderer<Actor> {
 static final Identifier SHEET=Gmr.id("textures/district.png");
 static final RenderLayer LAYER=RenderLayer.getEntityCutoutNoCull(SHEET);
 DistrictView(EntityRendererFactory.Context ctx){super(ctx);shadowRadius=0;}
 public Identifier getTexture(Actor p){return SHEET;}
 record Model(float[] points,int[] colors){
  void draw(MatrixStack m,VertexConsumer out,int light){
   var e=m.peek();float[] a=points;
   for(int j=0,i=0;j<colors.length;j++,i+=8){
    int c=colors[j];out.vertex(e,a[i],a[i+1],a[i+2]).color(c|0xff000000).texture(a[i+3],a[i+4]).overlay(OverlayTexture.DEFAULT_UV)
    .light(c>>>24==254?LightmapTextureManager.MAX_LIGHT_COORDINATE:light).normal(e,a[i+5],a[i+6],a[i+7]);
   }
  }
 }
 static Model[] read(String file){
  try(var f=new DataInputStream(new BufferedInputStream(DistrictView.class.getResourceAsStream(file)))){
   Model[] models=new Model[f.readInt()];
   for(int n=0;n<models.length;n++){
    int k=f.readInt();if(k%4!=0)throw new IOException("Broken quad");
    float[] a=new float[8*k];int[] c=new int[k];
    for(int i=0;i<k;i++){for(int j=0;j<8;j++)a[i*8+j]=f.readFloat();c[i]=f.readInt();}
    models[n]=new Model(a,c);
   }
   if(f.read()!=-1)throw new IOException("Trailing vertices");return models;
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static final Model[] avenue=read("/avenue.bin"),park=read("/park.bin");
 record Placement(double x,double y,double z,float yaw,BlockPos sample,Box bounds){}
 static final List<Placement> loc=new ArrayList<>();
 static {
  try(var f=new BufferedReader(new InputStreamReader(DistrictView.class.getResourceAsStream("/avenue.csv")))){
   for(String line:f.lines().toList()){
    var a=line.split(",");double x=Double.parseDouble(a[0]),y=Double.parseDouble(a[1]),z=Double.parseDouble(a[2]);
    float angle=Float.parseFloat(a[3]);double t=Math.toRadians(angle),cs=Math.cos(t),sn=Math.sin(t);
    float[] pts=avenue[loc.size()].points();double left=x,right=x,top=y,bottom=y,north=z,south=z;
    for(int k=0;k<pts.length;k+=8){
     double u=x+cs*pts[k]+sn*pts[k+2],h=y+pts[k+1],v=z-sn*pts[k]+cs*pts[k+2];
     left=Math.min(left,u);right=Math.max(right,u);bottom=Math.min(bottom,h);top=Math.max(top,h);
     north=Math.min(north,v);south=Math.max(south,v);
    }
    loc.add(new Placement(x,y,z,angle,BlockPos.ofFloored(x,y+3,z),new Box(left,bottom,north,right,top,south).expand(.2)));
   }
   if(loc.size()!=avenue.length||park.length!=Park.sites.size()*4)throw new IOException("Placement mismatch");
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static void arm(MatrixStack m,VertexConsumer vc,int light,double u,double v,double w,double x,double y,double z){
  var delta=new Vector3f((float)(x-u),(float)(y-v),(float)(z-w));float len=delta.length();if(len<.01f)return;
  m.push();m.translate(u,v,w);m.multiply(new Quaternionf().rotationTo(new Vector3f(0,1,0),delta.normalize()));
  var e=m.peek();
  for(int j=0;j<4;j++)for(int k=0;k<4;k++){
   double a=(j+(k==1||k==2?1:0))*Math.PI*.5;
   vc.vertex(e,(float)Math.cos(a)*.078f,k>1?len:0,(float)Math.sin(a)*.078f).color(0xfff1ca64).texture(0,0).overlay(OverlayTexture.DEFAULT_UV).light(light).normal(e,0,1,0);
  }
  m.pop();
 }
 static void render(WorldRenderContext ctx){
  var w=ctx.world();var m=ctx.matrixStack();var view=ctx.frustum();
  if(w==null||m==null||ctx.consumers()==null||view==null)return;
  Vec3d eye=ctx.camera().getPos();VertexConsumer vc=null;
  for(int i=0;i<loc.size();i++){
   Placement p=loc.get(i);
   if(eye.squaredDistanceTo(p.x,p.y,p.z)>CityView.FAR*CityView.FAR||!view.isVisible(p.bounds)||!w.isChunkLoaded(p.sample))continue;
   if(vc==null)vc=ctx.consumers().getBuffer(LAYER);
   m.push();m.translate(p.x-eye.x,p.y-eye.y,p.z-eye.z);m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(p.yaw));
   avenue[i].draw(m,vc,WorldRenderer.getLightmapCoordinates(w,p.sample));m.pop();
  }
  if(Math.abs(eye.x+1670)>CityView.FAR+200||Math.abs(eye.z-130)>CityView.FAR+160)return;
  float dt=ctx.tickCounter().getTickDelta(false);double time=w.getTime()+dt;
  Map<Integer,Actor> taken=new HashMap<>();
  for(var actor:w.getEntitiesByClass(Actor.class,new Box(-1860,51,0,-1470,125,263),q->q.getType()==Gmr.RIDE))taken.put(actor.style(),actor);
  for(Park.Ride r:Park.sites){
   double x=r.x()+.5,y=r.y(),z=r.z()+.5;var sample=BlockPos.ofFloored(x,y+2,z);
   if(eye.squaredDistanceTo(x,y,z)>CityView.FAR*CityView.FAR||!w.isChunkLoaded(sample)||!view.isVisible(new Box(x-22,y-1,z-22,x+22,y+40,z+22)))continue;
   if(vc==null)vc=ctx.consumers().getBuffer(LAYER);
   int light=WorldRenderer.getLightmapCoordinates(w,sample),base=r.id()*4;
   m.push();m.translate(x-eye.x,y-eye.y,z-eye.z);
   park[base].draw(m,vc,light);
   float phase=(float)r.angle(time);m.push();
   switch(r.kind()){
    case "wheel","loop","sky"->{m.translate(0,r.kind().equals("wheel")?17.7:r.radius()+.4,0);m.multiply(RotationAxis.POSITIVE_Z.rotation(phase));}
    default->m.multiply(RotationAxis.NEGATIVE_Y.rotation(phase));
   }
   park[base+1].draw(m,vc,light);m.pop();
   for(int j=0;j<r.seats();j++){
    var p=r.at(time,j);Actor a=taken.get(r.id()*32+j);
    Vec3d pos=a==null?new Vec3d(p.x(),p.y(),p.z()):a.getLerpedPos(dt);
    double u=pos.x-x,v=pos.y-y,wz=pos.z-z;
    switch(r.kind()){
     case "jet","orbit","air","elephant","fish","sun","space","bell"->arm(m,vc,light,0,1.4,0,u,v-.17,wz);
     case "swing"->{for(double off:new double[]{-.42,.42})arm(m,vc,light,off,.73+r.radius()*.76,0,off,v,wz);}
    }
    m.push();m.translate(u,v,wz);m.multiply(RotationAxis.NEGATIVE_Y.rotationDegrees(p.yaw()));
    park[base+2+(j%2)].draw(m,vc,light);m.pop();
   }
   m.pop();
  }
 }
}
