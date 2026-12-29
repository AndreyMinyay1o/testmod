package ru.gmr;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.*;
import java.util.*;
import java.io.*;

final class Traffic {
 static final int CAR=0, FOOT=1;
 private static final int[] AVENUE={0,0,1,1,2,2,2,3,3,4,4,5,5,5,6,6,7,8};
 private static final int[] SIDE_STREET={0,1,1,1,2,2,3,3,4,5,7,8,8};
 private int pickCar(int width){
  int[] models=width>=8?AVENUE:SIDE_STREET;
  return 12+models[rng.nextInt(models.length)];
 }
 record Lane(Vec3d[] path,int kind,byte[] road) {
  int width(int t){return road==null?0:road[Math.min(road.length-1,Math.max(t,0))]&255;}
  Lane reverse(){
   Vec3d[] back=new Vec3d[path.length];byte[] category=road==null?null:new byte[path.length];
   for(int i=0;i<path.length;i++){
    back[i]=path[path.length-1-i];
    if(road!=null)category[i]=road[path.length-1-i];
   }
   return new Lane(back,kind,category);
  }
 }
 record Segment(Lane lane,int t){}
 static final class Run {
  Actor actor;Lane lane;double progress,speed;int idle,pause,nextBreak,waitForCar; int blocked;double step;
  Run(Actor a,Lane l,int start){actor=a;lane=l;progress=start;step=.025+.005*(a.style()%5);nextBreak=a.age+110+17*(a.style()%11);}
  Vec3d pos(){int k=(int)progress;return lane.path[k].lerp(lane.path[k+1],progress-k);}
 }
 final ServerWorld world;
 final Map<Long,List<Segment>> index=new HashMap<>();
 final List<Run> active=new ArrayList<>();
 final DistantTraffic far=new DistantTraffic();
 final Random rng=new Random(69);
 long key(double x,double z){return BlockPos.asLong(((int)Math.floor(x))>>5,0,((int)Math.floor(z))>>5);}
 Traffic(ServerWorld w)throws IOException{
  world=w;
  try(var types=new BufferedInputStream(Traffic.class.getResourceAsStream("/roadtypes.bin"))){
  for(int mode=0;mode<=1;mode++)try(var in=new BufferedReader(new InputStreamReader(Traffic.class.getResourceAsStream(mode==CAR?"/cars.csv":"/people.csv")))){
   String line;
   while((line=in.readLine())!=null){
    String[] points=line.split(";");Vec3d[] path=new Vec3d[points.length];Lane lane=new Lane(path,mode,mode==CAR?types.readNBytes(path.length):null);
    if(mode==CAR&&lane.road.length!=path.length)throw new IOException("Missing surface data");
    for(int i=0;i<points.length;i++){
     String[] v=points[i].split(",");Vec3d p=new Vec3d(Double.parseDouble(v[0]),Double.parseDouble(v[1]),Double.parseDouble(v[2]));
     path[i]=p;
     if(i%3==0&&i<points.length-3)index.computeIfAbsent(key(p.x,p.z),k->new ArrayList<>()).add(new Segment(lane,i));
    }
   }
  }
  if(types.read()!=-1)throw new IOException("Unexpected surface data");
  }
 }
 // Probe both wheel tracks. A one-block grade or curb is driveable, a wall is not.
 double floor(Vec3d p,Vec3d dir,boolean car){
  if(!world.isChunkLoaded(BlockPos.ofFloored(p)))return Double.NaN;
  double top=-Double.MAX_VALUE;
  for(int i=car?-1:0;i<=(car?1:0);i++){
   int x=MathHelper.floor(p.x-dir.z*i*.69),z=MathHelper.floor(p.z+dir.x*i*.69);
   if(!world.isChunkLoaded(x>>4,z>>4))return Double.NaN;
   int guess=(int)Math.round(p.y);
   double h=Double.NaN;
   for(int step=0;step<5;step++){
    int y=guess-1+(step==1?1:step==2?-1:step==3?2:step==4?-2:0);
    BlockPos a=new BlockPos(x,y,z);
    var shape=world.getBlockState(a).getCollisionShape(world,a);
    if(shape.isEmpty()||!world.getBlockState(a.up()).getCollisionShape(world,a.up()).isEmpty()||!world.getBlockState(a.up(2)).getCollisionShape(world,a.up(2)).isEmpty())continue;
    h=y+shape.getMax(Direction.Axis.Y);break;
   }
   if(Double.isNaN(h))return h;top=Math.max(h,top);
  }
  return top;
 }
 boolean nearby(Vec3d t,double r){return world.getPlayers().stream().anyMatch(a->a.squaredDistanceTo(t)<r*r);}
 void spawn(int mode,Vec3d center,boolean outer){
  boolean car=mode==CAR;int count=0,yard=0,local=0;
  for(Run r:active)if(r.lane.kind==mode&&(outer?r.actor.squaredDistanceTo(center)>=16000:r.actor.squaredDistanceTo(center)<16000)){
   count++;
   int w=r.lane.width((int)r.progress);
   if(w<=6)yard++;else if(w==7)local++;
  }
  if(count>=(outer?(car?(CityView.ULTRA?50:16):10):(car?25:15)))return;
  for(int j=0;j<(car?80:60);j++){
   int s=outer?(car?CityView.VEHICLE-52:CityView.NPC-4):(car?112:80);
   var set=index.get(key(center.x+rng.nextInt(s*2+1)-s,center.z+rng.nextInt(s*2+1)-s));if(set==null)continue;
   var seg=set.get(rng.nextInt(set.size()));var lane=seg.lane;int t=seg.t;
   if(lane.kind!=mode||t>=lane.path.length-(car?130:6))continue;
   Vec3d p=lane.path[t],dir=lane.path[t+1].subtract(p).normalize();
   if(outer){
    if(p.squaredDistanceTo(center)>s*s||nearby(p,car?158:103)||!world.isChunkLoaded(BlockPos.ofFloored(p)))continue;
   }else if(p.squaredDistanceTo(center)>(car?15500:7700)||nearby(p,car?66:20))continue;
   if(car){
    int width=lane.width(t);
    if(width<=6&&(yard>0||rng.nextInt(65)!=0))continue;
    if(width==7&&(local>=8||rng.nextInt(3)==0))continue;
    // Prefer cars that travel towards the district in view.
    if(dir.dotProduct(center.subtract(p))<0&&rng.nextInt(6)!=0)continue;
    if(!world.isChunkLoaded(BlockPos.ofFloored(lane.path[t+2])))continue;
   }
   if(active.stream().anyMatch(r->r.actor.squaredDistanceTo(p)<(car&&r.lane.kind==CAR?78:13)))continue;
   double y=floor(p,dir,car);if(Double.isNaN(y)||car&&Double.isNaN(floor(lane.path[t+2],dir,true)))continue;
   Actor a=Gmr.spawn(world,car?pickCar(lane.width(t)):(rng.nextInt(6)==0?6+rng.nextInt(6):40+rng.nextInt(30)),p.x,y,p.z);
   if(a==null)return;a.setAiDisabled(true);a.setNoGravity(true);a.noClip=true;
   a.face(dir.x,dir.z);active.add(new Run(a,lane,t));return;
  }
 }
 boolean ahead(Vec3d a,Vec3d dir,Vec3d target,double max){
  Vec3d r=target.subtract(a);double f=r.dotProduct(dir);
  return Math.abs(r.y)<2 && f>0&&f<max && Math.abs(r.x*dir.z-r.z*dir.x)<1.76;
 }
 void finish(Run r){
  Vec3d pos=r.actor.getPos(),forward=r.lane.path[r.lane.path.length-1].subtract(r.lane.path[r.lane.path.length-3]).normalize();
  double best=1.5;Segment pick=null;int at=0;
  for(double x=-3;x<=3;x+=6)for(double z=-3;z<=3;z+=6){
   var lanes=index.get(key(pos.x+x,pos.z+z));if(lanes==null)continue;
   for(Segment seg:lanes){
    if(seg.lane.kind!=CAR||seg.lane==r.lane||seg.t+90>=seg.lane.path.length)continue;
    for(int i=seg.t;i<seg.t+3;i++){
     Vec3d q=seg.lane.path[i];double dd=q.squaredDistanceTo(pos);
     if(dd>=best||seg.lane.path[i+1].subtract(q).normalize().dotProduct(forward)<.57)continue;
     pick=seg;at=i;best=dd;
    }
   }
  }
  if(pick!=null){r.lane=pick.lane;r.progress=at;r.blocked=r.idle=0;}else turn(r);
 }
 // Dead end or obstruction. Keep the actor and turn back along known passable points.
 void turn(Run r){
  r.progress=MathHelper.clamp(r.lane.path.length-1-r.progress,0,r.lane.path.length-1.01);
  r.lane=r.lane.reverse();r.speed=0;r.idle=r.blocked=0;
 }
 void stroll(Run r){turn(r);r.pause=28+rng.nextInt(46);}
 boolean waiting(Run r,Vec3d pos,Vec3d dir){
  Actor a=r.actor;
  if(a.waitTicks>0){a.waitTicks--;return true;}
  if(r.pause>0){r.pause--;return true;}
  if(a.age>=r.nextBreak){
   r.nextBreak=a.age+250+rng.nextInt(420);
   double best=12*12;BlockPos dest=null;
   for(var shop:District.SHOPS){
    double d=pos.squaredDistanceTo(Vec3d.ofCenter(shop.pos()));
    if(d<best){best=d;dest=shop.pos();}
   }
   if(dest!=null){
    a.face(dest.getX()+.5-pos.x,dest.getZ()+.5-pos.z);r.pause=46+rng.nextInt(65);return true;
   }
   if(rng.nextInt(3)==0){
    a.face(dir.z,-dir.x);r.pause=15+rng.nextInt(28);return true;
   }
  }
  for(var p:world.getPlayers())if(!p.isSpectator()&&ahead(pos,dir,p.getPos(),1.7)){
   a.face(p.getX()-pos.x,p.getZ()-pos.z);
   if(++r.waitForCar>60){stroll(r);r.waitForCar=0;}
   return true;
  }
  for(Run b:active){
   if(b==r||b.actor.isRemoved()||b.actor.squaredDistanceTo(a)>14*14)continue;
   if(b.lane.kind==CAR&&b.speed>.04){
    var carDir=b.lane.path[Math.min((int)b.progress+2,b.lane.path.length-1)].subtract(b.pos()).normalize();
    if(ahead(b.pos(),carDir,pos.add(dir.multiply(2.4)),13)&&b.actor.squaredDistanceTo(a)>9){
     a.face(b.pos().x-pos.x,b.pos().z-pos.z);r.pause=8;return true;
    }
   }else if(b.lane.kind==FOOT&&a.getId()>b.actor.getId()&&ahead(pos,dir,b.actor.getPos(),1.18)){
    if(++r.waitForCar>42){stroll(r);r.waitForCar=0;}
    return true;
   }
  }
  r.waitForCar=0;return false;
 }
 void tick(int tick){
  if(active.size()<(CityView.ULTRA?246:148))for(var player:world.getPlayers()){
   if(tick%4==1)spawn(CAR,player.getPos(),false);
   if(tick%5==2)spawn(CAR,player.getPos(),true);
   if(tick%9==1)spawn(FOOT,player.getPos(),false);
   if(CityView.ULTRA&&tick%13==3)spawn(FOOT,player.getPos(),true);
  }
  for(Iterator<Run> it=active.iterator();it.hasNext();){
   Run r=it.next();Actor a=r.actor;boolean car=r.lane.kind==CAR;
   if(a.isRemoved()||!nearby(a.getPos(),car?CityView.VEHICLE+8:Math.max(136,CityView.NPC))){
    far.leave(r);a.discard();it.remove();continue;
   }
   if(car&&CityView.ULTRA&&!nearby(a.getPos(),184)&&(!world.isChunkLoaded(a.getBlockPos())||r.blocked>=30)){far.leave(r);a.discard();it.remove();continue;}
   if(car&&r.blocked>=35){turn(r);continue;}
   if(!car&&(r.progress>=r.lane.path.length-1.3||r.idle>=10)){stroll(r);continue;}
   if(r.progress>=r.lane.path.length-1.3){finish(r);continue;}
   Vec3d pos=r.pos(),next=r.lane.path[Math.min((int)r.progress+2,r.lane.path.length-1)];
   Vec3d delta=next.subtract(pos);Vec3d dir=new Vec3d(delta.x,0,delta.z).normalize();
   if(!car&&waiting(r,pos,dir)){r.speed=0;continue;}
   boolean brake=false;
   if(car){
    for(var v:world.getEntitiesByClass(Actor.class,a.getBoundingBox().expand(14,3,14),q->q.getType()==Gmr.TRAM||q.getType()==Gmr.CAR&&!q.isRemoved()&&Gmr.game!=null&&Gmr.game.autos.byCar(q)!=null)){
     for(double f=3;f<6;f+=1.2){
      double rad=Math.toRadians(v.getYaw()),dx=pos.x+dir.x*f-v.getX(),dz=pos.z+dir.z*f-v.getZ();
      if(Math.abs(-dx*Math.sin(rad)+dz*Math.cos(rad))<VehicleCollision.len(v)+.78&&Math.abs(dx*Math.cos(rad)+dz*Math.sin(rad))<VehicleCollision.width(v)+.85){brake=true;break;}
     }
    }
    if(!brake&&VehicleCollision.parkedAt(Box.of(pos.add(dir.multiply(3.35)),1.54,1.64,1.54),null))brake=true;
    for(var player:world.getPlayers())if(!player.isSpectator()&&player.getVehicle()!=a&&ahead(pos,dir,player.getPos(),5.3)){brake=true;break;}
    if(!brake)for(Run b:active){
     if(b==r||b.actor.isRemoved()||b.actor.squaredDistanceTo(a)>54||!ahead(pos,dir,b.actor.getPos(),b.lane.kind==CAR?6.35:3.85))continue;
     if(b.lane.kind==CAR){
      var bd=b.lane.path[Math.min((int)b.progress+2,b.lane.path.length-1)].subtract(b.pos()).normalize();
      double dot=bd.dotProduct(dir);
      // A single yielding driver at intersections, a U-turn when two cars meet in a narrow lane.
      if(dot<-.67&&a.getId()>b.actor.getId()){r.blocked+=3;}
      if(dot>=-.67&&dot<.55&&a.getId()<b.actor.getId()&&a.squaredDistanceTo(b.actor)>17)continue;
     }
     brake=true;break;
    }
   }
   if(brake){
    r.idle++;r.speed=Math.max(0,r.speed-.055);
    if(r.idle>72+(a.getId()%23)){turn(r);continue;}
   }else{
    int width=r.lane.width((int)r.progress);
    double limit=width>=8?.235:width>=7?.183:.096;
    r.speed=Math.min(r.speed+.014,car?limit*(.92+.03*(a.style()%6)):r.step);
   }
   if(r.speed==0)continue;
   double prev=r.progress;r.progress=Math.min(r.progress+r.speed,r.lane.path.length-1.01);
   Vec3d dst=r.pos();double y=floor(dst,dir,car);
   if(Double.isNaN(y)||Math.abs(y-a.getY())>1.3){r.progress=prev;r.idle+=2;r.blocked++;r.speed=0;continue;}
   if(car){
    double front=floor(dst.add(dir.multiply(.98)),dir,true);
    if(Double.isNaN(front)||Math.abs(front-y)>1.05){r.progress=prev;r.blocked++;r.speed=0;continue;}
    double diff=front-a.getY();
    float tilt=(float)MathHelper.clamp(-14*diff,-15,15);a.setPitch(MathHelper.lerp(.25f,a.getPitch(),tilt));
    y=Math.max(y,front-.54);y=a.getY()+MathHelper.clamp(y-a.getY(),-.15,.16);
   }
   if(!brake)r.idle=r.blocked=0;a.setVelocity(Vec3d.ZERO);a.setPosition(dst.x,y+.006,dst.z);a.face(dir.x,dir.z);if(car)VehicleCollision.nudge(a);
  }
  far.tick(this,tick);
 }
}
