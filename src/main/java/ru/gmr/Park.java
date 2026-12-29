package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import static java.lang.Math.*;

/** All positions, including passenger paths, use metres and the same world clock as the client models. */
final class Park {
 static final double TAU=2*PI;
 record Pose(double x,double y,double z,float yaw){}
 record Ride(int id,String name,String kind,int x,int y,int z,double radius,int seats,int period,int gx,int gz){
  Vec3d exit(){return new Vec3d(gx+.5,y+.04,gz+.5);}
  double angle(double time){return (time%period)*TAU/period;}
  double phase(int j){return switch(kind){case "train","coaster"->j*2.35/(radius*.8);case "sky","loop"->PI*j;default->TAU*j/seats;};}
  int duration(){return period*(kind.equals("wheel")?1:kind.equals("bounce")?5:2);}
  Pose at(double time,int j){
   double t=angle(time),a=t+phase(j),r=radius*.76,u=cos(a)*r,v=sin(a)*r,h=.75,dir=a;
   switch(kind){
    case "wheel"->{u=16.5*sin(a);v=0;h=17.7-16.5*cos(a);dir=0;}
    case "sky","loop"->{u=(radius-.8)*sin(a);v=0;h=radius+.4-(radius-.8)*cos(a);dir=0;}
    case "coaster","train","matter","river"->{
     h=switch(kind){case "coaster"->3.35+2.25*sin(3*a);case "matter"->1.48+.65*sin(4*a);case "river"->.55;default->.87;};
    }
    case "chain"->{h=1.36;dir+=.11;}
    case "jet","orbit","air","elephant","fish","sun","space","bell"->{h=2.15+1.23*sin(2*a+t);}
    case "horse","mushroom"->{h=1.02+.22*sin(4*a);}
    case "waltz","dance","whirl"->{dir+=t*3;h=1.05;}
    case "auto","boat"->{double k=1-.32*pow(sin(2*a),2);u*=k;v*=k;h=.55;}
    case "globe"->{h=.87;dir+=t;}
    case "jump","bounce"->{u=v=0;h=.53+(kind.equals("jump")?4.7:2.55)*(.5-.5*cos(a));dir=0;}
    case "swing"->{double s=1.11*sin(t);u=0;v=r*sin(s);h=.72+r*(1-cos(s));dir=0;}
    case "tunnel","mirror","water"->{u=sin(t)*r*.58;v=0;h=.58;dir=PI;}
    case "playground"->{v=sin(a)*r*.58;h=1.15+.42*sin(4*a);}
   }
   return new Pose(x+.5+u,y+h,z+.5+v,(float)toDegrees(dir));
  }
 }
 static final List<Ride> sites=new ArrayList<>();
 static {
  try(var f=new BufferedReader(new InputStreamReader(Park.class.getResourceAsStream("/park.csv"),java.nio.charset.StandardCharsets.UTF_8))){
   for(String line:f.lines().toList()){
    var a=line.split(";");
    sites.add(new Ride(sites.size(),a[0],a[1],Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]),Double.parseDouble(a[5]),Integer.parseInt(a[6]),Integer.parseInt(a[7]),Integer.parseInt(a[8]),Integer.parseInt(a[9])));
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 record Trip(ServerPlayerEntity player,Actor seat,Ride ride,int slot,long end){}
 final List<Trip> trips=new ArrayList<>();
 final Game g;
 Park(Game g){this.g=g;}
 static Ride closest(Vec3d at,double reach){
  if(at.x> -1470||at.x< -1870||at.z>266||at.z<0)return null;
  Ride chosen=null;double dd=reach*reach;
  for(var s:sites){double d=s.exit().squaredDistanceTo(at);if(d<dd){chosen=s;dd=d;}}
  return chosen;
 }
 boolean board(ServerPlayerEntity p,Vec3d point){
  if(p.hasVehicle()||!g.here(p)||g.s.line>=0||g.encounters.down(p)||g.chapter.loaded(p)||g.chapter.busy()||g.island.training(p))return false;
  Ride s=closest(point,4.4);if(s==null||p.squaredDistanceTo(s.exit())>30)return false;
  int i=-1;double best=Double.MAX_VALUE;long now=g.w.getTime();
  outer:for(int j=0;j<s.seats;j++){
   for(var trip:trips)if(trip.ride==s&&trip.slot==j)continue outer;
   var pos=s.at(now,j);double dist=p.squaredDistanceTo(pos.x,pos.y,pos.z);
   if(dist<best){best=dist;i=j;}
  }
  if(i<0){g.msg(p,"Все места заняты. Подожди следующего круга.");return true;}
  var pos=s.at(now,i);var a=new Actor(Gmr.RIDE,g.w);
  a.skin(s.id*32+i);a.setAiDisabled(true);a.setNoGravity(true);a.noClip=true;
  a.refreshPositionAndAngles(pos.x,pos.y,pos.z,pos.yaw,0);
  if(!g.w.spawnEntity(a)||!p.startRiding(a,true)){a.discard();return true;}
  trips.add(new Trip(p,a,s,i,now+s.duration()));a.updatePassengerPosition(p);p.fallDistance=0;
  g.msg(p,"§e"+s.name+" §f· Shift — вернуться к входу");return true;
 }
 void tick(){
  long now=g.w.getTime();
  for(Iterator<Trip> it=trips.iterator();it.hasNext();){
   var t=it.next();var a=t.seat;var p=t.player;
   if(p.getVehicle()!=a||!p.isAlive()||p.isRemoved()||a.isRemoved()||now>=t.end||!g.here(p)||g.encounters.down(p)||g.s.line>=0){
    if(p.getVehicle()==a)p.stopRiding();
    if(g.here(p)&&p.isAlive()&&!p.isRemoved()&&!p.hasVehicle()&&p.squaredDistanceTo(t.ride.exit())<55*55){
     Vec3d q=t.ride.exit();p.requestTeleport(q.x,q.y,q.z);p.fallDistance=0;p.setVelocity(Vec3d.ZERO);
    }
    it.remove();a.discard();continue;
   }
   var m=t.ride.at(now,t.slot);a.setPosition(m.x,m.y,m.z);a.setVelocity(Vec3d.ZERO);a.setYaw(m.yaw);a.setBodyYaw(m.yaw);
   a.updatePassengerPosition(p);p.fallDistance=0;
   if(now%10==0)p.sendMessage(Text.literal("§6"+t.ride.name+"  §f"+((t.end-now+19)/20)+" с   §bShift · выход"),true);
  }
  if(g.tick%10==0)for(var p:g.players())if(!p.hasVehicle()&&g.here(p)&&g.s.line<0){
   Ride s=closest(p.getPos(),4.4);if(s!=null)p.sendMessage(Text.literal("§e"+s.name+" §f· ПКМ у входа — прокатиться"),true);
  }
 }
}
