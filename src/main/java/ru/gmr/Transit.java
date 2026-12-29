package ru.gmr;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.text.Text;
final class Transit {
 final Game g; final Actor[] fleet=new Actor[TramLine.CARS];
 final Map<UUID,Integer> entered=new HashMap<>();
 Buses buses;
 Transit(Game g){this.g=g;}
 void clear(){if(buses!=null)buses.clear();for(int j=0;j<fleet.length;j++)remove(j);entered.clear();}
 void remove(int i){if(fleet[i]!=null){fleet[i].discard();fleet[i]=null;}}
 boolean board(ServerPlayerEntity p,Actor a){
  if(a.getType()!=Gmr.TRAM)return false;
  if(a.style()>=200)return buses!=null&&buses.board(p,a);
  if(a.style()==98)return true;
  if(a.platform==null){g.msg(p,"Посадка только на остановке.");return true;}
  if(g.chapter.loaded(p)||g.chapter.busy()||p.hasVehicle()||g.encounters.down(p)||g.s.line>=0||g.island.training(p)||!g.here(p))return true;
  if(a.getPassengerList().size()>=2){g.msg(p,"Вагон занят, подожди следующий.");return true;}
  if(p.startRiding(a,true)){
   entered.put(p.getUuid(),a.platform.id());g.msg(p,"Трамвай №"+(a.style()<92?9:10)+" · Shift для выхода");
  }
  return true;
 }
 boolean platform(ServerPlayerEntity p){
  if(p.hasVehicle())return false;
  if(buses!=null&&buses.platform(p))return true;
  for(var a:fleet)if(a!=null&&a.platform!=null&&p.squaredDistanceTo(a)<56&&p.canSee(a))return board(p,a);
  return false;
 }
 void tick(){
  if(buses==null)buses=new Buses(g);buses.tick();
  long clock=g.w.getTime();
  for(int i=0;i<fleet.length;i++){
   var t=TramLine.pose(i,clock);var pos=BlockPos.ofFloored(t.x(),t.y(),t.z());
   Actor a=fleet[i];if(a!=null&&a.isRemoved())a=fleet[i]=null;
   if((a==null||!a.hasPassengers())&&(g.nearest(pos,CityView.VEHICLE)==null||!g.w.isChunkLoaded(pos))){remove(i);continue;}
   int style=90+t.route()*2+(t.at()!=null?1:0);
   if(a==null){
    a=fleet[i]=Gmr.spawn(g.w,style,t.x(),t.y(),t.z());if(a==null)continue;
    a.setAiDisabled(true);a.setNoGravity(true);a.noClip=true;
   }
   if(a.style()!=style)a.skin(style);
   a.platform=t.at();a.setPosition(t.x(),t.y(),t.z());a.setYaw(t.yaw());a.setBodyYaw(t.yaw());a.setHeadYaw(t.yaw());a.setPitch(t.pitch());VehicleCollision.nudge(a);
   for(var rider:a.getPassengerList())if(rider instanceof ServerPlayerEntity p){
    a.updatePassengerPosition(p);p.fallDistance=0;
    var at=t.at();String name=at!=null?TramLine.NAMES[at.id()]+"  ·  "+((t.waitTicks()+19)/20)+" с":t.next()!=null?"Далее · "+TramLine.NAMES[t.next().id()]:"Оборот на границе карты";
    if(g.tick%12==0)p.sendMessage(Text.literal("§6№ "+(9+t.route())+"  §f"+name+"   §bShift · выход"),true);
    if(at!=null&&entered.containsKey(p.getUuid())&&entered.get(p.getUuid())!=at.id()){
     entered.put(p.getUuid(),at.id());
    }
   }
  }
  if(g.tick%10==0)for(var p:g.players()){
   if(p.hasVehicle()||g.s.line>=0||!g.here(p)||g.encounters.down(p))continue;
   entered.remove(p.getUuid());
   for(var a:fleet)if(a!=null&&a.platform!=null&&a.squaredDistanceTo(p)<56){
    p.sendMessage(Text.literal("§6№ "+(a.style()<92?9:10)+" §f"+TramLine.NAMES[a.platform.id()]+" §b· ПКМ рядом с дверью"),true);break;
   }
  }
 }
}
