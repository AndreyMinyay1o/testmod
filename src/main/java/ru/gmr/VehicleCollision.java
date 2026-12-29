package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.util.shape.*;
import net.minecraft.world.World;

/** Same road hulls on both logical sides. Long bodies are sliced along the local forward axis. */
public final class VehicleCollision {
 static boolean client;
 static final double[] L={4.62,4.087,4.273,3.964,4.442,4.462,4.79,4.398,4.095};
 static final double[] W={1.752,1.723,1.672,1.786,1.764,1.75,1.823,1.846,1.632};
 static final double[] H={1.44,1.456,1.349,1.602,1.557,1.466,2.038,1.821,1.435};
 static int index(Actor a){return MathHelper.clamp(a.style()-12,0,8);}
 static double len(Actor a){
  if(a.getType()==Gmr.CAR)return L[index(a)]/2;
  if(a.style()==98)return 2.64;
  if(a.style()>=200)return RoadLine.of(a.style()).kind==2?3.47:5.82;
  return 6.78;
 }
 static double width(Actor a){return a.getType()==Gmr.CAR?W[index(a)]/2:a.style()==98?.96:a.style()>=200&&RoadLine.of(a.style()).kind==2?1.03:1.19;}
 static double height(Actor a){return a.getType()==Gmr.CAR?H[index(a)]:a.style()==98?2.36:a.style()>=200?(RoadLine.of(a.style()).kind==2?2.67:3.1):3.22;}
 static long key(int x,int z){return ((long)x<<32)^(z&0xffffffffL);}
 static int cell(double x){return MathHelper.floor(x)>>4;}
 static final Map<Long,List<Box>> parked=new HashMap<>();
 static {
  try(var f=new BufferedReader(new InputStreamReader(VehicleCollision.class.getResourceAsStream("/parked.csv")))){
   for(String line:f.lines().toList()){
    var p=line.split(",");double x=Double.parseDouble(p[0]),y=Double.parseDouble(p[1]),z=Double.parseDouble(p[2]),yaw=Double.parseDouble(p[3]);
    int k=Integer.parseInt(p[4]);
    hull(parked.computeIfAbsent(key(cell(x),cell(z)),i->new ArrayList<>()),null,x,y,z,yaw,0,L[k]*.5,W[k]*.5,H[k]);
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static void hull(List<Box> out,Box test,double x,double y,double z,double yaw,double pitch,double l,double w,double h){
  double rad=Math.toRadians(yaw),dx=-Math.sin(rad),dz=Math.cos(rad);
  int n=Math.min(Math.abs(dx),Math.abs(dz))<.015?1:(int)Math.ceil(l/.29);
  double step=l/n,rx=Math.abs(dx)*step+Math.abs(dz)*w,rz=Math.abs(dz)*step+Math.abs(dx)*w;
  for(int j=0;j<n;j++){
   double t=(2*j+1)*step-l,u=x+t*dx,v=z+t*dz,b=y-t*Math.sin(Math.toRadians(pitch));
   var box=new Box(u-rx,b+.025,v-rz,u+rx,b+h,v+rz);
   if(test==null||test.intersects(box))out.add(box);
  }
 }
 static boolean parkedAt(Box box,List<Box> result){
  for(int i=cell(box.minX-3);i<=cell(box.maxX+3);i++)for(int j=cell(box.minZ-3);j<=cell(box.maxZ+3);j++){
   var group=parked.get(key(i,j));if(group==null)continue;
   for(var b:group)if(b.intersects(box)){if(result==null)return true;result.add(b);}
  }
  return false;
 }
 public static List<VoxelShape> include(Entity e,Box query,List<VoxelShape> original){
  if(!(e instanceof PlayerEntity||e instanceof Actor)||e.isSpectator()||e.noClip||query.getLengthX()>64||query.getLengthZ()>64)return original;
  if(e instanceof Actor a&&(a.getType()==Gmr.TRAM||a.getType()==Gmr.CAR))return original;
  World w=e.getWorld();
  if(w.getRegistryKey()!=World.OVERWORLD||!(w.isClient()?client:Gmr.game!=null&&w==Gmr.game.w))return original;
  List<Box> add=new ArrayList<>();parkedAt(query,add);
  for(var v:w.getEntitiesByClass(Actor.class,query.expand(7.5,3.5,7.5),a->(a.getType()==Gmr.TRAM||a.getType()==Gmr.CAR)&&!a.isRemoved()&&e.getVehicle()!=a)){
   hull(add,query,v.getX(),v.getY(),v.getZ(),v.getYaw(),v.getPitch(),len(v),width(v),height(v));
  }
  if(add.isEmpty())return original;
  List<VoxelShape> result=new ArrayList<>(original);
  for(var b:add)result.add(VoxelShapes.cuboid(b));return result;
 }
 // Kinematic traffic follows a polyline. Avoid walking through a stopped vehicle and
 // prevent a moving vehicle swallowing a pedestrian between successive ticks.
 static void nudge(Actor a){
  double rad=Math.toRadians(a.getYaw()),dx=-Math.sin(rad),dz=Math.cos(rad);
  for(var p:a.getWorld().getPlayers()){
   if(p.hasVehicle()||p.isSpectator()||p.noClip||p.squaredDistanceTo(a)>100||p.getY()>=a.getY()+height(a)-.06||p.getY()+p.getHeight()<a.getY())continue;
   double x=p.getX()-a.getX(),z=p.getZ()-a.getZ(),f=dx*x+dz*z,side=dz*x-dx*z,reach=width(a)+p.getWidth()*.5;
   if(Math.abs(f)>len(a)+.21||Math.abs(side)>reach)continue;
   for(double sign:new double[]{side<0?-1:1,side<0?1:-1}){
    double shift=sign*(reach+.16)-side,u=dz*shift,v=-dx*shift;
    var box=p.getBoundingBox().offset(u,.025,v);
    if(!a.getWorld().isSpaceEmpty(p,box))continue;
    p.requestTeleport(p.getX()+u,p.getY()+.025,p.getZ()+v);break;
   }
  }
 }
}
