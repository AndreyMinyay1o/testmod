package ru.gmr;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.util.Formatting;
import net.minecraft.text.Text;
import net.minecraft.item.*;
import net.minecraft.component.*;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.*;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.HitResult;

/** Server-owned garage, road physics, NPC fares and the arcade memory challenge. */
final class Autos {
 final Game g;
 Autos(Game g){this.g=g;}
 static final int PICK=69079,COST=150;
 record Model(String name,int price,int speed,double accel,double turn,int color){}
 static final Model[] CATALOG={
  new Model("Классик 124",19500,122,.033,3.8,0xff85c4ef),
  new Model("Хэтч 97",9500,98,.029,5.25,0xffe99461),
  new Model("Спринт 92",25600,140,.041,4.4,0xffe96560),
  new Model("Квадро",11900,103,.030,4.95,0xff65d5bb),
  new Model("Универсал",14800,115,.031,3.95,0xffa4afbf),
  new Model("Такси 23",16500,110,.032,4.25,0xffffca42),
  new Model("Микроавтобус",24000,95,.022,3.35,0xffeee8dc),
  new Model("Тайга 4×4",22800,108,.030,4.1,0xff94ba72),
  new Model("Семёрка",6500,86,.024,4.65,0xff86acef)
 };
 static final class Ride {
  Actor car,customer;UUID owner;int model,slot=-1,input=16,last,unused,stand;
  boolean fleet;double speed,steer,meters;
  Fare fare;
  Ride(Actor a,UUID id,int m){car=a;model=m;owner=id;}
  void move(int buttons){
   var info=CATALOG[model];double max=info.speed/72d;
   boolean gas=(buttons&1)!=0,back=(buttons&2)!=0,brake=(buttons&16)!=0;
   double target=brake||gas==back?0:gas?max:-.28;
   double rate=brake?.128:speed*target<0?.095:target==0?.019:info.accel;
   speed+=Math.clamp(target-speed,-rate,rate);
   double input=((buttons&8)!=0?1:0)-((buttons&4)!=0?1:0);
   steer+=(input-steer)*.26;
  }
  float rotation(){return (float)(steer*CATALOG[model].turn*Math.clamp(speed/.24,-1,1)*(1-.60*Math.abs(speed)*72/CATALOG[model].speed));}
 }
 record Puzzle(int id,int slot,int start,String pattern){}
 record Fare(int line,int from,int to,int distance,int price,String rider,boolean aboard){
  RoadLine route(){return RoadLine.lines.get(line);}
  RoadLine.Stop point(int index){return RoadLine.stops.get(route().calls[index].stop());}
  RoadLine.Stop stop(){return point(aboard?to:from);}
  Vec3d kerb(){var r=route();int m=r.calls[aboard?to:from].metre();return new Vec3d(r.at(m,0),r.at(m,1),r.at(m,2));}
  Fare board(){return new Fare(line,from,to,distance,price,rider,true);}
 }
 record Info(int mask,int picks,int active,boolean fleet,boolean borrowed,int done,int paid,Fare fare,Puzzle puzzle){}
 record Dash(int speed,boolean driver,int dwell,Fare fare,List<Integer> hidden){}
 final Map<UUID,Ride> rides=new LinkedHashMap<>();
 final Map<UUID,Puzzle> puzzles=new HashMap<>();
 final Set<Integer> missing=new TreeSet<>();
 final Random rng=new Random();
 static final String[] PEOPLE={"Саша","Илья","Аня","Лена","Кирилл","Дима","Маша","Рома"};
 boolean free(ServerPlayerEntity p){return g.phone.available(p)&&!g.island.busy(p)&&!g.chapter.busy()&&!g.chapter.loaded(p)&&g.s.stage!=Story.Stage.FIGHT;}
 Ride byCar(Actor actor){for(var r:rides.values())if(r.car==actor)return r;return null;}
 ItemStack pick(ServerPlayerEntity p){
  for(int j=0;j<p.getInventory().size();j++){
   var i=p.getInventory().getStack(j);
   if(i.isOf(Items.TRIPWIRE_HOOK)&&new CustomModelDataComponent(PICK).equals(i.get(DataComponentTypes.CUSTOM_MODEL_DATA)))return i;
  }
  return ItemStack.EMPTY;
 }
 int count(ServerPlayerEntity p){int total=0;for(int j=0;j<p.getInventory().size();j++){
  var i=p.getInventory().getStack(j);if(i.isOf(Items.TRIPWIRE_HOOK)&&new CustomModelDataComponent(PICK).equals(i.get(DataComponentTypes.CUSTOM_MODEL_DATA)))total+=i.getCount();
 }return total;}
 Info info(ServerPlayerEntity p){
  var r=rides.get(p.getUuid());
  return new Info(g.s.autoMask,count(p),r==null?-1:r.model,r!=null&&r.fleet,r!=null&&r.slot>=0,g.s.taxiTrips,g.s.taxiRevenue,r==null?null:r.fare,puzzles.get(p.getUuid()));
 }
 Dash dash(ServerPlayerEntity p){
  var own=rides.get(p.getUuid());var r=p.getVehicle() instanceof Actor a?byCar(a):null;
  return new Dash(r==null?0:(int)Math.round(r.speed*72),r!=null&&own==r,r==null?0:r.stand,own==null?null:own.fare,List.copyOf(missing));
 }
 void reply(ServerPlayerEntity p,int tab,String msg){g.phone.show(p,true,tab,msg);}
 void publish(){g.save();g.syncAll();}
 void action(ServerPlayerEntity p,String cmd){
  if(!free(p)){g.msg(p,"Закончи текущее действие перед поездкой.");return;}
  UUID id=p.getUuid();var r=rides.get(id);
  String[] words=cmd.split(" ",3);int k=-1;
  if(words.length>1)try{k=Integer.parseInt(words[1]);}catch(NumberFormatException e){return;}
  switch(words[0]){
   case "pick"->{
    if(g.s.balance(g.id(p))<COST){reply(p,13,"Не хватает денег");return;}
    ItemStack item=new ItemStack(Items.TRIPWIRE_HOOK);
    item.set(DataComponentTypes.CUSTOM_MODEL_DATA,new CustomModelDataComponent(PICK));
    item.set(DataComponentTypes.CUSTOM_NAME,Text.literal("Отмычка · игра на память").formatted(Formatting.GOLD));
    if(!p.getInventory().insertStack(item)){reply(p,13,"Освободи слот");return;}
    g.s.spend(g.id(p),COST);publish();reply(p,13,"Отмычка в инвентаре");
   }
   case "buy"->{
    if(k<0||k>=CATALOG.length)return;
    if((g.s.autoMask&(1<<k))!=0){reply(p,13,"Уже в гараже");return;}
    if(!g.s.spend(g.id(p),CATALOG[k].price)){reply(p,13,"Не хватает денег");return;}
    g.s.autoMask|=1<<k;g.all("§bАвтосалон §f· "+CATALOG[k].name+" теперь в общем гараже.");publish();reply(p,13,"Куплено · вызови авто");
   }
   case "call"->{
    if(k<0||k>=CATALOG.length||(g.s.autoMask&(1<<k))==0)return;
    if(!ready(p,r))return;
    if(create(p,k,null,false)==null)g.msg(p,"Найди свободную ровную площадку на улице.");
   }
   case "park"->{
    if(r==null)return;
    if(r.fare!=null||busy(r)||Math.abs(r.speed)>.05){g.msg(p,"Закончи заказ, остановись и высади пассажиров.");return;}
    remove(id);g.syncAll();reply(p,13,"Машина убрана");
   }
   case "near"->near(p);
   case "parked"->{
    if(k<0||k>=VehicleCollision.spaces.size()||missing.contains(k))return;
    var spot=VehicleCollision.spaces.get(k);if(!visible(p,spot.pos()))return;
    attempt(p,spot);
   }
   case "memory"->{if(words.length==3)solve(p,k,words[2]);}
   case "taxi"->start(p);
   case "cancel"->{if(r==null||r.fare==null)return;clearJob(r);g.syncAll();reply(p,14,"Заказ отменён");}
  }
 }
 boolean busy(Ride r){for(var a:r.car.getPassengerList())if(a!=r.customer&&!a.getUuid().equals(r.owner))return true;return false;}
 boolean ready(ServerPlayerEntity p,Ride old){
  if(p.hasVehicle()||!p.isOnGround()||p.isTouchingWater()){g.msg(p,"Выйди из транспорта и встань на землю.");return false;}
  if(old!=null&&(old.fare!=null||busy(old))){g.msg(p,"Закончи заказ и высади пассажиров.");return false;}
  return true;
 }
 boolean visible(ServerPlayerEntity p,Vec3d pos){
  return p.squaredDistanceTo(pos)<20&&g.w.raycast(new RaycastContext(p.getEyePos(),pos.add(0,.94,0),RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()==HitResult.Type.MISS;
 }
 void near(ServerPlayerEntity p){
  if(!free(p)||p.hasVehicle())return;
  Actor candidate=null;VehicleCollision.Space spot=null;double best=20;
  for(var v:g.w.getEntitiesByClass(Actor.class,p.getBoundingBox().expand(5),v->v.getType()==Gmr.CAR)){
   double d=p.squaredDistanceTo(v);if(d<best&&p.canSee(v)){best=d;candidate=v;}
  }
  for(var s:VehicleCollision.spaces){
   double d=p.squaredDistanceTo(s.pos());if(d<best&&!missing.contains(s.id())&&visible(p,s.pos())){spot=s;best=d;}
  }
  if(spot==null){if(candidate!=null)enter(p,candidate);else g.msg(p,"Подойди к двери машины ближе.");return;}
  attempt(p,spot);
 }
 void attempt(ServerPlayerEntity p,VehicleCollision.Space spot){
  if(!ready(p,rides.get(p.getUuid())))return;
  if(pick(p).isEmpty()){reply(p,13,"Нужна отмычка · 150 ₽");return;}
  String pattern="";for(int i=0;i<4;i++)pattern+=rng.nextInt(4);
  puzzles.put(p.getUuid(),new Puzzle(rng.nextInt(Integer.MAX_VALUE),spot.id(),g.tick,pattern));
  reply(p,15,CATALOG[spot.model()].name);
 }
 void solve(ServerPlayerEntity p,int token,String code){
  var id=p.getUuid();var ticket=puzzles.get(id);
  if(ticket==null||token!=ticket.id||g.tick-ticket.start<45)return;
  puzzles.remove(id);var s=VehicleCollision.spaces.get(ticket.slot);
  var key=pick(p);
  if(key.isEmpty()||!free(p)||!ready(p,rides.get(id))||missing.contains(ticket.slot)||!visible(p,s.pos())||g.tick-ticket.start>380){g.msg(p,"Попытка истекла или машина уже занята.");return;}
  if(!code.equals(ticket.pattern)){key.decrement(1);g.msg(p,"§cКомбинация неверна. Отмычка сломалась.");return;}
  if(create(p,s.model(),s,false)!=null){key.decrement(1);g.msg(p,"§eМашина открыта. Она доступна до конца поездки и не попадёт в гараж.");g.syncAll();}
  else g.msg(p,"Место занято. Отмычка осталась у тебя.");
 }
 void enter(ServerPlayerEntity p,Actor a){
  if(a.getType()!=Gmr.CAR||p.hasVehicle()||!free(p)||!visible(p,a.getPos()))return;
  var r=byCar(a);boolean driving=r!=null&&r.owner.equals(p.getUuid());
  if(r!=null&&!driving&&(r.fare!=null||a.getPassengerList().size()>1||a.getPassengerList().stream().noneMatch(e->e.getUuid().equals(r.owner)))){g.msg(p,"Место занято.");return;}
  if(r==null){
   var route=g.traffic.active.stream().filter(t->t.actor==a).findFirst().orElse(null);
   if(route==null||Math.abs(route.speed)>.26){g.msg(p,"Дождись остановки машины.");return;}
   route.pause=0;
  }else if(Math.abs(r.speed)>.1){g.msg(p,"Дождись остановки.");return;}
  if(a.getPassengerList().size()>=2||!p.startRiding(a,true))return;
  p.setYaw(a.getYaw());p.setPitch(14);p.fallDistance=0;
  g.msg(p,driving?"§b"+CATALOG[r.model].name+" §f· W/S ход · A/D руль · пробел тормоз · Shift выход":"Пассажир · Shift для выхода");
  g.sync(p);
 }
 // Test oriented hull slices before spawning and at every substep. Keep both wheel tracks supported.
 Vec3d surface(Vec3d v,float yaw,int k,Actor self,ServerPlayerEntity driver,int except){
  var dir=Vec3d.fromPolar(0,yaw);double reach=VehicleCollision.L[k]*.29,high=-1e9,low=1e9;
  for(int q=-1;q<=1;q++){
   var sample=v.add(dir.multiply(q*reach));
   if(!g.w.getWorldBorder().contains(BlockPos.ofFloored(sample)))return null;
   double h=g.traffic.floor(sample,dir,true);
   if(!Double.isFinite(h)||Math.abs(h-v.y)>1.055)return null;
   high=Math.max(h,high);low=Math.min(h,low);
  }
  if(high-low>1.05)return null;
  var pos=new Vec3d(v.x,high+.006,v.z);
  var parts=new ArrayList<Box>();
  VehicleCollision.hull(parts,null,pos.x,pos.y,pos.z,yaw,0,VehicleCollision.L[k]/2-.09,VehicleCollision.W[k]/2-.045,VehicleCollision.H[k]);
  // Wheel tracks do not include the overhang. Pick up a curb under either bumper
  // before testing headroom. Multiple layers of a wall must never count as a step.
  double top=high;
  for(var shape:parts)for(var obstacle:g.w.getBlockCollisions(null,shape)){
   top=Math.max(top,obstacle.getMax(Direction.Axis.Y));
   if(top-v.y>1.055||top-low>1.055)return null;
  }
  if(top>high){
   double dy=top-high;pos=pos.add(0,dy,0);
   parts.replaceAll(box->box.offset(0,dy,0));
   for(var shape:parts)if(g.w.getBlockCollisions(null,shape).iterator().hasNext())return null;
  }
  var area=Box.of(pos,18,6,18);
  var colliders=g.w.getEntitiesByClass(Actor.class,area,e->e!=self&&!e.isRemoved()&&(self==null||e.getVehicle()!=self)&&
     (e.getType()==Gmr.CAR||e.getType()==Gmr.TRAM||e.getType()==Gmr.CYCLE||e.getType()==Gmr.PERSON));
  for(var shape:parts){
   if(!VehicleCollision.blocked(shape,missing,except)){
    for(var car:colliders){
     if(car.getType()==Gmr.CAR||car.getType()==Gmr.TRAM){
      var list=new ArrayList<Box>();
      VehicleCollision.hull(list,shape,car.getX(),car.getY(),car.getZ(),car.getYaw(),car.getPitch(),VehicleCollision.len(car),VehicleCollision.width(car),VehicleCollision.height(car));
      if(!list.isEmpty())return null;
     }else if(car.getBoundingBox().intersects(shape))return null;
    }
    for(var q:g.players())if(q!=driver&&!q.isSpectator()&&(self==null||q.getVehicle()!=self)&&q.getBoundingBox().intersects(shape))return null;
   }else return null;
  }
  return pos;
 }
 Ride create(ServerPlayerEntity p,int model,VehicleCollision.Space parked,boolean fleet){
  Vec3d pos=null;float yaw=p.getYaw();int slot=-1;
  if(parked!=null){
   slot=parked.id();yaw=parked.yaw();pos=surface(parked.pos(),yaw,model,null,p,slot);
  }else{
   outer:for(double offset:new double[]{0,90,-90,180,45,-45,135,-135})for(double radius:new double[]{0,3.55,4.25}){
    if(radius==0&&offset!=0)continue;
    float angle=(float)(p.getYaw()+offset);Vec3d center=p.getPos().add(Vec3d.fromPolar(0,angle).multiply(radius));
    pos=surface(center,p.getYaw(),model,null,p,-1);
    if(pos!=null){if(radius==0||visible(p,pos))break outer;pos=null;}
   }
  }
  if(pos==null)return null;
  var a=Gmr.spawn(g.w,12+model,pos.x,pos.y,pos.z);if(a==null)return null;
  a.setAiDisabled(true);a.setNoGravity(true);a.noClip=true;
  a.setYaw(yaw);a.setBodyYaw(yaw);a.setHeadYaw(yaw);
  int seed=slot<0?p.getUuid().hashCode()+model*97:VehicleCollision.paint(pos.x,pos.z);
  a.paint(seed);
  if(!p.startRiding(a,true)){a.discard();return null;}
  remove(p.getUuid());var r=new Ride(a,p.getUuid(),model);r.slot=slot;r.fleet=fleet;
  if(slot>=0)missing.add(slot);rides.put(r.owner,r);
  p.setYaw(yaw);p.setPitch(14);p.fallDistance=0;
  g.msg(p,"§b"+CATALOG[model].name+" §f· W/S ход · A/D руль · пробел тормоз · Shift выход");
  g.syncAll();return r;
 }
 void input(ServerPlayerEntity p,int buttons){
  var r=rides.get(p.getUuid());
  if(r!=null&&p.getVehicle()==r.car&&buttons>=0&&buttons<=31){r.input=buttons;r.last=g.tick;}
 }
 void drive(Ride r,ServerPlayerEntity p){
  var a=r.car;int flags=g.tick-r.last>6||!free(p)?16:r.input;
  r.move(flags);
  if(Math.abs(r.speed)<.00001){r.speed=0;return;}
  float yaw=a.getYaw()+r.rotation();int steps=(int)Math.ceil(Math.abs(r.speed)/.32);
  var movement=Vec3d.fromPolar(0,yaw).multiply(r.speed/steps);var start=a.getPos();
  for(int i=0;i<steps;i++){
   var next=surface(a.getPos().add(movement),yaw,r.model,a,p,r.slot);
   if(next==null){
    if(i==0&&yaw!=a.getYaw()){
     yaw=a.getYaw();movement=Vec3d.fromPolar(0,yaw).multiply(r.speed/steps);
     next=surface(a.getPos().add(movement),yaw,r.model,a,p,r.slot);
    }
    if(next==null){r.speed=0;break;}
   }
   a.setPosition(next);a.setYaw(yaw);a.setHeadYaw(yaw);a.setBodyYaw(yaw);
  }
  double moved=a.getPos().subtract(start).horizontalLength();
  r.meters+=moved;a.setVelocity(Vec3d.ZERO);
  a.setPitch((float)Math.clamp(a.getPitch()*.7-5*(a.getY()-start.y),-8,8));
  for(var passenger:a.getPassengerList()){passenger.fallDistance=0;a.updatePassengerPosition(passenger);}
 }
 void clearJob(Ride r){
  if(r.customer!=null){r.customer.stopRiding();r.customer.discard();r.customer=null;}
  r.fare=null;r.stand=0;r.meters=0;
 }
 void remove(UUID id){
  var r=rides.remove(id);if(r==null)return;clearJob(r);
  r.car.removeAllPassengers();r.car.discard();missing.remove(r.slot);
 }
 void reset(){for(var id:List.copyOf(rides.keySet()))remove(id);puzzles.clear();missing.clear();}
 void tick(){
  puzzles.entrySet().removeIf(t->g.tick-t.getValue().start>380);
  for(var id:List.copyOf(rides.keySet())){
   var r=rides.get(id);var a=r.car;var p=g.server.getPlayerManager().getPlayer(id);
   if(p==null||!g.here(p)||a.isRemoved()){remove(id);continue;}
   if(p.getVehicle()!=a){
    r.speed=r.steer=0;r.input=16;
    if(!busy(r)&&(p.squaredDistanceTo(a)>160*160||++r.unused>2400)){remove(id);g.msg(p,"Машина возвращена.");}
    continue;
   }
   r.unused=0;drive(r,p);
   if(r.fare!=null&&g.s.line<0)service(r,p);
  }
 }
 Fare choose(Vec3d origin){
  Fare best=null;double score=Double.MAX_VALUE;
  for(var line:RoadLine.lines)for(int i=0;i<line.calls.length-1;i++){
   var start=RoadLine.stops.get(line.calls[i].stop());
   double distance=start.point().distanceTo(origin);
   if(distance>score+1)continue;
   for(int j=i+1;j<line.calls.length;j++){
    int meters=line.calls[j].metre()-line.calls[i].metre();
    if(meters>1300)break;
    var end=RoadLine.stops.get(line.calls[j].stop());
    if(meters<225||end.name().equals(start.name())||start.point().distanceTo(end.point())<165)continue;
    double v=distance+rng.nextDouble()*135;
    if(v<score){score=v;best=new Fare(line.id,i,j,meters,245+(int)Math.round(.68*meters),PEOPLE[rng.nextInt(PEOPLE.length)],false);}
   }
  }
  return best;
 }
 void start(ServerPlayerEntity p){
  if(g.phone.account(p).job()!=null||g.chapter.shift(p).working){reply(p,14,"Сначала заверши работу");return;}
  var r=rides.get(p.getUuid());
  if(r!=null&&r.fare!=null){reply(p,14,"Уже есть заказ");return;}
  if(r!=null&&r.slot>=0){reply(p,14,"Убери угнанную машину");return;}
  Fare next=choose(p.getPos());if(next==null){reply(p,14,"Нет заказов");return;}
  if(!p.hasVehicle()&&ready(p,r))r=create(p,5,null,true);
  if(r==null||p.getVehicle()!=r.car||busy(r)){reply(p,14,"Нужно свободное авто");return;}
  r.fare=next;r.meters=0;r.stand=0;g.sync(p);
  g.msg(p,"§eТакси · "+next.rider+" ждёт у «"+next.stop().name()+"». Остановись у метки на секунду.");
  g.phone.show(p,false,-1,"");
 }
 void service(Ride r,ServerPlayerEntity p){
  var f=r.fare;var target=f.kerb();double distance=r.car.getPos().distanceTo(target);
  if(!f.aboard&&distance<50&&(r.customer==null||r.customer.isRemoved())){
   var at=f.stop().point();
   if(g.w.isChunkLoaded(BlockPos.ofFloored(at))){
    r.customer=Gmr.spawn(g.w,6+rng.nextInt(6),at.x,at.y,at.z);
    if(r.customer!=null){r.customer.setAiDisabled(true);r.customer.setCustomName(Text.literal("§eТакси · "+f.rider));r.customer.setCustomNameVisible(true);}
   }
  }
  if(distance<35&&g.tick%5==0)g.w.spawnParticles(ParticleTypes.END_ROD,target.x,target.y+1.25,target.z,6,.24,.64,.24,.009);
  if(distance>9||Math.abs(r.speed)>.055){r.stand=0;return;}
  if(++r.stand<20){if(r.stand%4==0&&g.tick%8!=0)g.sync(p);return;}
  r.stand=0;
  if(!f.aboard){
   if(r.customer==null||r.customer.isRemoved()||!r.customer.startRiding(r.car,true))return;
   r.customer.setCustomNameVisible(false);
   r.fare=f.board();r.meters=0;g.sync(p);
   g.msg(p,"§e"+f.rider+" §f· Спасибо! До «"+r.fare.stop().name()+"», пожалуйста.");
  }else{
   if(r.meters<.62*f.point(f.from).point().distanceTo(f.point(f.to).point())){g.msg(p,"Сначала довези пассажира по дороге.");return;}
   if(r.customer==null||r.customer.getVehicle()!=r.car){clearJob(r);g.sync(p);return;}
   int base=r.fleet?f.price*85/100:f.price;
   clearJob(r);
   int amount=g.s.credit(g.id(p),base);
   g.s.taxiTrips++;g.s.taxiRevenue+=amount;
   g.skills.award(p,55);g.phone.account(p).note("Такси ГМР",f.rider+" · "+f.distance+" м. На общий счёт поступило "+amount+" ₽.");
   publish();g.all("§eТакси §f· "+f.rider+" на месте. §a+"+amount+" ₽ §f· водителю 55 XP");
  }
  g.w.playSound(null,r.car.getBlockPos(),SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,SoundCategory.PLAYERS,.85f,1.18f);
 }
}
