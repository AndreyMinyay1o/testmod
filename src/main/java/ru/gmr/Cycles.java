package ru.gmr;
import net.minecraft.entity.MovementType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import java.util.*;

final class Cycles {
 final Game g;
 static final class Trip {
  final Actor actor;
  final int index;
  final Rides.Motion motion=new Rides.Motion();
  int flags,received;double traveled,fall;boolean rental;
  Trip(Actor actor,int index){this.actor=actor;this.index=index;}
 }
 final Map<UUID,Trip> trips=new HashMap<>();
 Cycles(Game g){this.g=g;}
 int mask(ServerPlayerEntity p){
  int owned=g.s.sharedMask();
  return switch(g.s.stage){case ISLAND,FOUND,ESCAPE,BRING->owned|1;default->owned;};
 }
 void buy(ServerPlayerEntity p,int k){
  if(!Rides.valid(k)||!g.here(p)||g.encounters.down(p))return;
  if(Rides.owns(mask(p),k)){g.msg(p,"Уже в гараже. Открой телефон и выбери модель.");return;}
  if(!Rides.buy(g.s,g.id(p),k)){g.msg(p,"Не хватает денег.");return;}
  g.island.ready();g.save();g.syncAll();
  g.msg(p,"§aКуплено · "+Rides.MODELS[k].name()+" §f— выйди на улицу и открой «Гараж» в телефоне.");
 }
 void rent(ServerPlayerEntity p,Delivery.Account job){
  mount(p,5,true);
  Trip t=trips.get(p.getUuid());
  if(t!=null&&t.rental){job.rented=true;g.save();g.msg(p,"§eЯндекс · 54 км/ч. 45 ₽ из оплаты заказа, повторная посадка бесплатно.");}
 }
 void mount(ServerPlayerEntity p,int k){mount(p,k,false);}
 void mount(ServerPlayerEntity p,int k,boolean rental){
  if(!rental&&!Rides.owns(mask(p),k)||!g.here(p)||g.s.line>=0||g.encounters.down(p))return;
  if(g.chapter.loaded(p)||g.chapter.busy()||g.island.training(p)||g.s.stage==Story.Stage.TEAM&&g.close(p,IslandRun.PARK,24)){g.msg(p,"Закончи бой перед поездкой.");return;}
  if(p.hasVehicle()){g.msg(p,"Сначала слезь с транспорта с помощью Shift.");return;}
  if(!p.isOnGround()||p.isTouchingWater()||!g.w.isSpaceEmpty(p,new Box(p.getX()-.46,p.getY()+.05,p.getZ()-.46,p.getX()+.46,p.getY()+2.45,p.getZ()+.46))){
   g.msg(p,"Найди ровное место со свободным пространством над головой.");return;
  }
  remove(p.getUuid());
  Actor a=Gmr.spawn(g.w,21+k,p.getX(),p.getY()+.01,p.getZ());
  if(a==null)return;
  a.setAiDisabled(true);a.setYaw(p.getYaw());a.setHeadYaw(p.getYaw());a.setBodyYaw(p.getYaw());
  if(!p.startRiding(a,true)){a.discard();return;}
  var trip=new Trip(a,k);trip.rental=rental;trips.put(p.getUuid(),trip);
  if(rental){a.setCustomName(net.minecraft.text.Text.literal("§eЯндекс §f· Прокат"));a.setCustomNameVisible(true);}
  g.msg(p,"§b"+(rental?Rides.RENTAL:Rides.MODELS[k]).name()+" §f· W/S ход · A/D поворот · Пробел тормоз · Shift слезть");
 }
 void input(ServerPlayerEntity p,int flags){
  Trip t=trips.get(p.getUuid());
  if(t==null||p.getVehicle()!=t.actor||flags<0||flags>31)return;
  t.flags=flags;t.received=g.tick;
 }
 void remove(UUID id){Trip t=trips.remove(id);if(t!=null){t.actor.removeAllPassengers();t.actor.discard();}}
 void reset(){for(var key:List.copyOf(trips.keySet()))remove(key);}
 void tick(){
  for(var key:List.copyOf(trips.keySet())){
   var t=trips.get(key);var p=g.server.getPlayerManager().getPlayer(key);var a=t.actor;
   if(p==null||a.isRemoved()||p.getVehicle()!=a||!g.here(p)||g.encounters.down(p)||(t.rental?!g.s.phone.get(g.id(p)).rented:!Rides.owns(mask(p),t.index))||a.isTouchingWater()){
    remove(key);continue;
   }
   int flags=g.tick-t.received>6||g.s.line>=0||g.district.open.containsKey(key)?16:t.flags;
   var spec=t.rental?Rides.RENTAL:Rides.MODELS[t.index];var m=t.motion;
   float yaw=a.getYaw()+m.update(spec,flags);
   a.setYaw(yaw);a.setBodyYaw(yaw);a.setHeadYaw(yaw);
   double r=Math.toRadians(yaw),dx=-Math.sin(r)*m.speed,dz=Math.cos(r)*m.speed;
   BlockPos dst=BlockPos.ofFloored(a.getX()+dx,a.getY(),a.getZ()+dz);
   if(!g.w.isChunkLoaded(dst)||!g.w.getWorldBorder().contains(dst)){m.speed=dx=dz=0;}
   double x=a.getX(),y=a.getY(),z=a.getZ();
   int steps=Math.max(1,(int)Math.ceil(Math.hypot(dx,dz)/.26));
   boolean grounded=a.isOnGround()||!g.w.isSpaceEmpty(a,a.getBoundingBox().offset(0,-.045,0));
   for(int step=0;step<steps;step++){
    double ox=a.getX(),oy=a.getY(),oz=a.getZ();
    a.move(MovementType.SELF,new Vec3d(dx/steps,-.002,dz/steps));
    Box body=p.getBoundingBox().offset(a.getX()-x,a.getY()-y,a.getZ()-z).contract(.04);
    if(!g.w.isSpaceEmpty(p,body)){a.setPosition(ox,oy,oz);m.speed=0;break;}
    if(a.horizontalCollision){m.speed*=.46;break;}
   }
   // Settle directly onto a lower slab or step. Fall under gravity at larger drops.
   t.fall=Math.min(2.8,t.fall+.085);
   double settle=grounded&&!g.w.isSpaceEmpty(a,a.getBoundingBox().offset(0,-1.02,0))?1.02:t.fall;
   a.move(MovementType.SELF,new Vec3d(0,-settle,0));
   if(a.isOnGround())t.fall=0;
   double moved=Math.hypot(a.getX()-x,a.getZ()-z);t.traveled+=moved;
   a.updatePassengerPosition(p);
  }
 }
}
