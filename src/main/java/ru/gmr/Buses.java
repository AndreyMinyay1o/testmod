package ru.gmr;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.text.Text;
final class Buses {
 final Game g;final List<Run> runs=new ArrayList<>();
 static final class Run {
  int dir,clock,blocked;Actor actor;
  Run(int i,int t){dir=i;clock=t;}
  RoadLine line(){return RoadLine.lines.get(dir);}
  void clear(){if(actor!=null)actor.discard();actor=null;}
  void advance(){
   if(++clock>=line().duration){clock=0;dir^=1;}
  }
 }
 Buses(Game game){
  g=game;
  try(var plan=new java.io.BufferedReader(new java.io.InputStreamReader(Buses.class.getResourceAsStream("/dispatch.csv"),java.nio.charset.StandardCharsets.UTF_8))){
  for(int i=0;i<RoadLine.lines.size();i+=2){
   RoadLine outbound=RoadLine.lines.get(i),back=RoadLine.lines.get(i+1);
   int length=outbound.duration+back.duration;
   String[] row=plan.readLine().split(",");
   if(!row[0].equals(outbound.number))throw new IllegalStateException("Dispatch "+i);
   int n=Integer.parseInt(row[1]),phase=Integer.parseInt(row[2]);
   for(int j=0;j<n;j++){
    int t=Math.floorMod(g.w.getTime()+phase+j*(long)length/n,length);
    runs.add(new Run(i+(t>=outbound.duration?1:0),t<outbound.duration?t:t-outbound.duration));
   }
  }
  }catch(java.io.IOException e){throw new IllegalStateException(e);}
 }
 void clear(){for(var r:runs)r.clear();}
 boolean board(ServerPlayerEntity p,Actor a){
  if(a.style()<200)return false;
  if(a.busStop<0||a.terminal){g.msg(p,a.terminal?"Конечная. Дождись обратного рейса.":"Дождись остановки.");return true;}
  if(p.hasVehicle()||g.s.line>=0||!g.here(p)||g.encounters.down(p)||g.chapter.loaded(p)||g.chapter.busy()||g.island.training(p))return true;
  if(a.getPassengerList().size()>=2){g.msg(p,"Оба места заняты.");return true;}
  var line=RoadLine.of(a.style());var id=g.id(p);
  if(g.s.balance(id)<RoadLine.FARE){g.msg(p,"Билет стоит 50 ₽. Не хватает "+(50-g.s.balance(id))+" ₽.");return true;}
  if(p.startRiding(a,true)){
   if(!g.s.spend(id,RoadLine.FARE)){p.stopRiding();return true;}
   g.save();g.sync(p);g.phone.show(p,false,-1,"");
   g.msg(p,line.title()+" до «"+line.end()+"»  §6−50 ₽ §f· Shift для выхода");
  }
  return true;
 }
 Actor nearby(ServerPlayerEntity p){
  Actor best=null;double score=1e9;
  for(Run r:runs){
   var a=r.actor;
   if(a==null||a.isRemoved()||a.busStop<0||a.terminal||p.squaredDistanceTo(a)>21*21)continue;
   double d=p.squaredDistanceTo(a);
   if(d>7.5*7.5&&p.squaredDistanceTo(RoadLine.stops.get(a.busStop).point())>25)continue;
   if(!p.canSee(a)&&p.squaredDistanceTo(RoadLine.stops.get(a.busStop).point())>9)continue;
   double s=d*(1.25-p.getRotationVec(1).dotProduct(a.getPos().subtract(p.getPos()).normalize()));
   if(s<score){score=s;best=a;}
  }
  return best;
 }
 boolean platform(ServerPlayerEntity p){
  Actor a=nearby(p);
  if(a==null)return false;
  double look=p.getRotationVec(1).dotProduct(a.getPos().subtract(p.getPos()).normalize());
  if(look<.24&&p.squaredDistanceTo(RoadLine.stops.get(a.busStop).point())>4)return false;
  return board(p,a);
 }
 void tick(){
  for(var r:runs){
   var line=r.line();var t=line.pose(r.clock);
   var pos=BlockPos.ofFloored(t.x(),t.y(),t.z());
   if(r.actor!=null&&r.actor.isRemoved())r.actor=null;
   if((r.actor==null||!r.actor.hasPassengers())&&(g.nearest(pos,CityView.VEHICLE)==null||!g.w.isChunkLoaded(pos))){
    r.clear();r.advance();continue;
   }
   int style=200+r.dir*2+(t.at()>=0?1:0);
   if(r.actor==null){
    r.actor=Gmr.spawn(g.w,style,t.x(),t.y(),t.z());
    if(r.actor==null){r.advance();continue;}
    r.actor.setAiDisabled(true);
   }
   Actor a=r.actor;
   if(t.at()<0&&a.busStop<0&&a.style()==style&&r.clock>1&&r.blocked<280&&queue(a,t)){r.blocked++;continue;}
   r.blocked=0;
   if(a.style()!=style)a.skin(style);
   a.busStop=t.at();a.terminal=t.terminal();
   a.setVelocity(Vec3d.ZERO);a.setPosition(t.x(),t.y(),t.z());a.setYaw(t.yaw());a.setBodyYaw(t.yaw());a.setHeadYaw(t.yaw());a.setPitch(t.pitch());
   VehicleCollision.nudge(a);
   for(var rider:List.copyOf(a.getPassengerList()))if(rider instanceof ServerPlayerEntity p){
    a.updatePassengerPosition(p);p.fallDistance=0;
    if(t.terminal()){
     p.stopRiding();var d=RoadLine.stops.get(t.at()).point();p.requestTeleport(d.x,d.y,d.z);
     g.msg(p,line.title()+" · "+line.end()+" · конечная на карте");continue;
    }
    String stop=t.at()>=0?"Остановка · "+RoadLine.stops.get(t.at()).name()+"  "+((t.remaining()+19)/20)+" с":t.next()<0?"В парк":"Далее · "+RoadLine.stops.get(t.next()).name();
    if(g.tick%10==0)p.sendMessage(Text.literal("§6"+line.title()+"  §f"+stop+"  §bShift · выход"),true);
   }
   r.advance();
  }
  if(g.tick%10==0)for(var p:g.players())if(!p.hasVehicle()&&g.here(p)&&g.s.line<0){
   var a=nearby(p);
   if(a!=null){var line=RoadLine.of(a.style());p.sendMessage(Text.literal("§e"+line.title()+" → "+line.end()+"  §fПКМ · 50 ₽"),true);}
  }
 }
 boolean queue(Actor a,RoadLine.Pose p){
  double ang=Math.toRadians(p.yaw()),dx=-Math.sin(ang),dz=Math.cos(ang);
  for(var person:g.w.getPlayers()){
   if(person.hasVehicle()||person.isSpectator()||Math.abs(person.getY()-p.y())>2.65)continue;
   double x=person.getX()-p.x(),z=person.getZ()-p.z(),f=x*dx+z*dz;
   if(f>0&&f<VehicleCollision.len(a)+1.4&&Math.abs(z*dx-x*dz)<VehicleCollision.width(a)+.21)return true;
  }
  for(var car:g.w.getEntitiesByClass(Actor.class,a.getBoundingBox().expand(11,2,11),q->q.getType()==Gmr.CAR)){
   double x=car.getX()-p.x(),z=car.getZ()-p.z(),f=x*dx+z*dz;
   if(f>0&&f<VehicleCollision.len(a)+VehicleCollision.len(car)+.9&&Math.abs(z*dx-x*dz)<VehicleCollision.width(a)+.61)return true;
  }
  for(var b:g.w.getEntitiesByClass(Actor.class,a.getBoundingBox().expand(30,2,30),q->q!=a&&q.getType()==Gmr.TRAM)){
   double x=b.getX()-p.x(),z=b.getZ()-p.z(),f=x*dx+z*dz;
   if(f>.1&&f<(b.style()>=200&&Math.cos(ang-Math.toRadians(b.getYaw()))>.95?28:VehicleCollision.len(a)+VehicleCollision.len(b)+.84)&&Math.abs(z*dx-x*dz)<2.13&&Math.cos(ang-Math.toRadians(b.getYaw()))>.5)return true;
  }
  return false;
 }
}
