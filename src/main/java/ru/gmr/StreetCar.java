package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.client.*;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

// Original GMR meshes. See tools/fleet.py for UV bands, wheel pivots and LODs.
public final class StreetCar extends EntityRenderer<Actor> {
 static final Identifier PAINT=Gmr.id("textures/entity/vehicles.png");
 static final RenderLayer LAYER=RenderLayer.getEntityCutoutNoCull(PAINT);
 record Part(float y,float z,float[] vertices){}
 record StaticCar(double x,double y,double z,int yaw,int model,Box box,int slot){}
 static final Part[][][] PARTS=new Part[9][3][3];
 static final Map<Long,List<StaticCar>> PARKING=new HashMap<>();
 static long area(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
 static {
  try(var f=new DataInputStream(new BufferedInputStream(StreetCar.class.getResourceAsStream("/fleet.bin")));
      var r=new BufferedReader(new InputStreamReader(StreetCar.class.getResourceAsStream("/parked.csv")))){
   for(Part[][] family:PARTS)for(Part[] lod:family)for(int j=0;j<3;j++){
    float y=f.readFloat(),z=f.readFloat();float[] data=new float[f.readInt()*24];
    for(int k=0;k<data.length;k++)data[k]=f.readFloat();
    lod[j]=new Part(y,z,data);
   }
   if(f.read()!=-1)throw new IOException("Unexpected trailing fleet data");
   int slot=0;for(String line:r.lines().toList()){
    var a=line.split(",");double x=Double.parseDouble(a[0]),y=Double.parseDouble(a[1]),z=Double.parseDouble(a[2]);
    long id=area(MathHelper.floor(x)>>5,MathHelper.floor(z)>>5);
    PARKING.computeIfAbsent(id,k->new ArrayList<>()).add(new StaticCar(x,y,z,Integer.parseInt(a[3]),Integer.parseInt(a[4]),new Box(x-2.6,y-.4,z-2.6,x+2.6,y+2.6,z+2.6),slot++));
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 public StreetCar(EntityRendererFactory.Context ctx){super(ctx);shadowRadius=1.18f;}
 public Identifier getTexture(Actor a){return PAINT;}
 static int parkingSeed(double x,double z){
  int value=(int)Math.floor(x*34+z*82)*0x45d9f3b;
  return value^(value>>>16);
 }
 static void draw(MatrixStack m, VertexConsumer consumer,int light,int j,float yaw,float incline,float wheel,double dist,int seed,boolean runningLights){
  int paint=j==5?0:j==6?((seed&3)==0?5:0):seed&15;
  int plate=(seed>>>5)&31;
  m.push();m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(-yaw));m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(incline));
  Part[] parts=PARTS[j][dist<(CityView.ULTRA?2304:900)?0:dist<(CityView.ULTRA?10816:4096)?1:2];
  for(int n=0;n<3;n++){
   Part p=parts[n];float[] a=p.vertices;
   boolean turn=n!=0&&wheel!=0&&dist<(CityView.ULTRA?10816:4096);
   if(turn){m.push();m.translate(0,p.y,p.z);m.multiply(RotationAxis.POSITIVE_X.rotation(wheel/p.y));m.translate(0,-p.y,-p.z);}
   var entry=m.peek();
   for(int k=0;k<a.length;k+=24)for(int t=0;t<4;t++){
    int i=k+Math.min(t,2)*8;
    float u=a[i+3],v=a[i+4];
    // Map only painted panels. Preserve glazing, lamps, plates, taxi markings and tyres.
    int brightness=light;
    if(v<.125f)u+=paint/16f;
    else if(v>=272f/512){u+=(plate&3)*.25f;v+=(plate>>2)*30f/512;}
    else if(runningLights&&v<80f/512&&(u<32f/512||u==72f/512))brightness=LightmapTextureManager.MAX_LIGHT_COORDINATE;
    consumer.vertex(entry,a[i],a[i+1],a[i+2]).color(255,255,255,255).texture(u,v).overlay(OverlayTexture.DEFAULT_UV).light(brightness).normal(entry,a[i+5],a[i+6],a[i+7]);
   }
   if(turn)m.pop();
  }
  m.pop();
 }
 static void parked(WorldRenderContext ctx){
  var c=MinecraftClient.getInstance();var w=c.world;
  if(w==null||ctx.consumers()==null||ctx.matrixStack()==null||ctx.frustum()==null)return;
  Vec3d eye=ctx.camera().getPos();int x=MathHelper.floor(eye.x)>>5,z=MathHelper.floor(eye.z)>>5;
  MatrixStack m=ctx.matrixStack();VertexConsumer vc=null;
  int n=(CityView.PARK+31)/32;
  for(int a=x-n;a<=x+n;a++)for(int b=z-n;b<=z+n;b++){
   var group=PARKING.get(area(a,b));if(group==null)continue;
   for(var p:group){
    if(VehicleCollision.clientMissing.contains(p.slot))continue;
    double d=eye.squaredDistanceTo(p.x,p.y,p.z);
    if(d>Skyline.parkRadius2||!ctx.frustum().isVisible(p.box))continue;
    var where=BlockPos.ofFloored(p.x,p.y+.5,p.z);if(!w.isChunkLoaded(where))continue;
    if(vc==null)vc=ctx.consumers().getBuffer(LAYER);
    m.push();m.translate(p.x-eye.x,p.y-eye.y+.012,p.z-eye.z);
    draw(m,vc,WorldRenderer.getLightmapCoordinates(w,where),p.model,p.yaw,0,0,d,parkingSeed(p.x,p.z),false);m.pop();
   }
  }
 }
 @Override public void render(Actor a,float yaw,float tick,MatrixStack m,VertexConsumerProvider b,int light){
  if(CityView.ULTRA&&Skyline.drawn.contains(a.getId()))return;
  var mc=MinecraftClient.getInstance();
  if(mc.player!=null&&mc.player.getVehicle()==a&&mc.options.getPerspective().isFirstPerson())return;
  double dist=dispatcher.getSquaredDistanceToCamera(a);
  float wheel=a.wheelTravel+(float)Math.hypot(a.getX()-a.prevX,a.getZ()-a.prevZ)*tick;
  long time=a.getWorld().getTimeOfDay()%24000;
  draw(m,b.getBuffer(LAYER),light,MathHelper.clamp(a.style()-12,0,8),yaw,a.getPitch(tick),wheel,dist,a.paint(),time>=12500&&time<23500||a.getWorld().isRaining());
 }
}
