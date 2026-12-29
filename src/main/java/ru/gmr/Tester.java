package ru.gmr;
import java.util.*;
import java.nio.file.Files;
import java.io.IOException;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Blocks;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import static ru.gmr.Story.Stage.*;

final class Tester {
 final Game g;
 Tester(Game game){g=game;}
 record Panel(boolean open,int token,boolean testing,String objective,String step,int x,int y,int z,
              int cash,int level,int xp,int points,boolean courier,String reply,boolean exit){}
 record Ticket(Story state,String marker,int token,int until){}
 final Map<UUID,Ticket> tickets=new HashMap<>();
 int nonce;
 static boolean allowed(ServerPlayerEntity p){return p.getCommandSource().hasPermissionLevel(2)||p.getServer().isHost(p.getGameProfile());}
 void expire(){tickets.entrySet().removeIf(t->t.getValue().until<g.tick||g.server.getPlayerManager().getPlayer(t.getKey())==null);}
 String marker(ServerPlayerEntity p){
  var s=g.s;var a=s.arc;var job=g.phone.account(p);
  return Arrays.asList(g.testing,s.stage,s.serial,s.favor,s.leg,s.bins,s.round,s.resting,s.arrivedByBike,a.friend,a.checks,a.asked,a.done,a.drills,a.trace,a.lead,a.ladder,a.elapsed>=579,job.order,job.picked,g.chapter.loaded(p)).toString();
 }
 String condition(){
  var s=g.s;var r=s.arc;
  if(g.favors.active())return g.favors.done()?"Сдать поручение":"Пройти точку поручения";
  if(s.line>=0)return "Закончить разговор";
  return switch(s.stage){
   case SEARCH->"Обыскать все мусорки";
   case FIGHT->"Закончить спарринг";
   case WALK->"Дойти до зала";
   case TRAIN->"Пройти тренировку";
   case EARN->"Закрыть цель 2 000 ₽";
   case BIKE->"Получить «Сити»";
   case ISLAND->s.arrivedByBike?"Забрать сумку":"Засчитать приезд";
   case ESCAPE->"Оторваться от погони";
   case DUEL->"Завершить раунд "+s.round;
   case TEAM->"Победить в сквере";
   case PUMP->"Добрать 15-й уровень";
   case FRIENDS->r.asked&&!r.done?"Выполнить поручение":"Завершить разговор";
   case RUMBLE->r.elapsed<579?"Выиграть схватку":"Завершить сцену";
   case EVAC->"Завершить эвакуацию";
   case WORK->"Закрыть цель 5 000 ₽";
   case COACH->"Оплатить курс";
   case BOX->"Пройти урок "+(r.drills+1);
   case BOUT->"Выиграть бой";
   case SEARCH_WATER->r.trace==3?"Поднять находку":"Найти след "+(r.trace+1);
   case ASSEMBLE->"Собрать крокодила";
   case GASSIA,DONE->"";
   default->"Завершить разговор";
  };
 }
 BlockPos target(ServerPlayerEntity p){
  if(g.favors.active())return g.favors.target();
  var s=g.s;
  return switch(s.stage){
   case SHOP,BUY->Game.MARKET;
   case WALK->Game.DOOR;
   case TRAIN->g.machines.keySet().stream().min(Comparator.comparingDouble(t->t.getSquaredDistance(Game.GYM))).orElse(Game.GYM);
   case EARN->Game.BINS[0];
   case COACH,BOX->Chapter.TRAINER;
   case ESCAPE->Game.MEET;
   case GASSIA,DONE->null;
   case WORK->g.chapter.work(p);
   case RIVAL,BOUT,NEXT->Chapter.ARENA[s.arc.ladder];
   case LEADS->Chapter.FRIEND[s.arc.lead==0?0:4];
   case FINALE->Chapter.END;
   case REVEAL,TALE->Chapter.OLD;
   case ASSEMBLE,BEACH->Chapter.BEACHPOINT;
   case SEARCH_WATER->Chapter.TRAIL[s.arc.trace];
   default->g.target(p);
  };
 }
 Panel snapshot(ServerPlayerEntity p,boolean open,String reply,boolean exit){
  var s=g.s;String id=g.id(p);var b=s.book(id);var pos=target(p);int level=s.strength(id);
  var ticket=new Ticket(s,marker(p),++nonce,g.tick+2400);
  if(!exit)tickets.put(p.getUuid(),ticket);
  String goal=g.favors.active()?g.favors.goal():s.stage==WORK?g.chapter.objective(p):s.objective();
  return new Panel(open,ticket.token,g.testing,goal,condition(),pos==null?0:pos.getX(),pos==null?-999:pos.getY(),
   pos==null?0:pos.getZ(),s.balance(id),level,b.xp,b.free(level),g.phone.account(p).job()!=null,reply,exit);
 }
 void send(ServerPlayerEntity p,boolean open,String reply,boolean exit){
  var info=snapshot(p,open,reply,exit);
  if(ServerPlayNetworking.canSend(p,Gmr.Lab.ID))ServerPlayNetworking.send(p,new Gmr.Lab(Game.JSON.toJson(info)));
 }
 void request(ServerPlayerEntity p,String cmd){
  if(cmd==null||cmd.length()>90||!g.here(p)||g.encounters.down(p))return;
  UUID id=p.getUuid();
  if(!allowed(p)){tickets.remove(id);g.msg(p,"Меню тестера доступно владельцу мира и операторам.");return;}
  if(cmd.equals("open")){
   if(!g.district.open.containsKey(id))send(p,true,"",false);
   return;
  }
  String[] q=cmd.split(" ",-1);if(q.length!=3)return;
  var ticket=tickets.get(id);
  if(ticket==null||!Integer.toString(ticket.token).equals(q[0]))return;
  tickets.remove(id);
  if(q[1].equals("close"))return;
  if(g.district.open.containsKey(id))return;
  if(ticket.until<g.tick||ticket.state!=g.s||!ticket.marker.equals(marker(p))){
   send(p,false,"Цель изменилась. Проверь новый шаг.",false);return;
  }
  var s=g.s;String user=g.id(p);String reply="";boolean exit=false;
  switch(q[1]){
   case "tp","order"->{
    BlockPos pos=target(p);boolean order=q[1].equals("order");
    if(order){var dest=g.phone.goal(p);pos=dest==null?null:new BlockPos(dest.x(),dest.y(),dest.z());}
    if(pos==null)reply="Сейчас нет цели.";
    else if(!teleport(p,pos,!order&&!g.favors.active()&&s.stage==SEARCH_WATER))reply="Свободное место рядом не найдено.";
    else{g.msg(p,"§bТелепорт §f· "+pos.toShortString());exit=true;}
   }
   case "xp","cash"->{
    boolean xp=q[1].equals("xp");
    if(!q[2].matches("[0-9]{1,7}"))break;
    int amount=Integer.parseInt(q[2]);
    if(amount<1||amount>(xp?10000:1000000)){reply="Сумма вне диапазона.";break;}
    if(xp){
     int gain=exact(p,amount);reply=gain>0?"Начислено лично   +"+gain+" XP":"Уровень уже на максимуме.";
    }else{
     int old=s.balance(user);s.grant(user,amount);
     int inc=s.balance(user)-old;
     reply=inc>0?"Общий кошелёк   +"+inc+" ₽":"Кошелёк заполнен.";
     if(inc>0)g.all("Тестер · "+p.getName().getString()+" добавил "+inc+" ₽ в общий кошелёк.");
    }
    g.save();g.syncAll();
   }
   case "step"->{
    String action=condition();
    if(action.isBlank()||!complete(p))reply="Сейчас это условие недоступно.";
    else{
     for(var member:g.players())g.district.close(member);
     g.save();g.syncAll();
     g.all("§bТестер · "+p.getName().getString()+" §f· "+action);
     reply="Выполнено   ·   "+action;
    }
   }
   case "copy"->{reply=fork()?"Тест начат с текущей точки.":"Не удалось начать тест.";}
   case "restore"->{if(g.testing)exit=QuestLab.start(p,null)==1;if(!exit)reply="Прохождение не восстановлено.";}
   case "jump"->{
    var j=QuestLab.ALL.get(q[2]);
    if(j==null)break;
    exit=QuestLab.start(p,j)==1;
    if(!exit)reply="Переход не удался. Проверь сообщения.";
   }
   case "refresh"->{}
   default->{return;}
  }
  send(p,false,reply,exit);
 }
 int exact(ServerPlayerEntity p,int amount){
  String key=g.id(p);int old=g.s.strength(key),prior=g.s.book(key).xp;
  int gain=g.s.exactXP(key,amount);if(gain>0)g.skills.level(p,old,prior);
  return gain;
 }
 boolean fork(){
  if(g.testing||g.players().stream().anyMatch(p->!g.here(p)||g.encounters.down(p)))return false;
  List<java.nio.file.Path> created=new ArrayList<>();
  try{
   g.save();
   for(var p:g.players()){
    if(Files.exists(QuestLab.player(g,p)))throw new IOException("Сначала восстанови инвентарь");
    QuestLab.remember(g,p);created.add(QuestLab.player(g,p));
   }
   g.testing=true;g.save();
   g.all("§bТест с текущей точки. §fВернуться можно через меню тестера.");
   return true;
  }catch(IOException|java.io.UncheckedIOException e){
   g.testing=false;
   for(var file:created)try{Files.deleteIfExists(file);}catch(IOException failed){e.addSuppressed(failed);}
   e.printStackTrace();return false;
  }
 }
 boolean dialogue(ServerPlayerEntity p){
  var s=g.s;
  var lead=s.line<0?p:g.island.player(s.leader);
  if(lead==null||g.encounters.down(lead))return false;
  if(s.line<0&&!s.talk(g.id(lead)))return false;
  s.line=s.script().length-1;
  g.advance(lead,s.serial);
  return true;
 }
 boolean complete(ServerPlayerEntity p){
  Story s=g.s;var a=s.arc;String k=g.id(p);
  if(g.favors.active()){
   if(g.favors.done())g.favors.reward(p,null);
   else{
    s.leg++;
    if(g.favors.done())g.favors.clear();
   }
   return true;
  }
  if(s.stage==COACH){
   int need=5000-s.balance(k);if(need>0)s.grant(k,need);
  }
  if(s.line>=0)return dialogue(p);
  switch(s.stage){
   case SEARCH->{for(int i=0;i<5;i++)s.search(i);}
   case FIGHT->{
    for(int i=0;i<4;i++)if(s.hp[i]>0&&s.hit(i,14)){
     g.skills.team(35);g.remove(i+2);
    }
    g.combat.clear();
   }
   case WALK->{s.walk=244;s.stage=TRAIN;g.retreat=0;g.remove(0);}
   case TRAIN->{g.skills.award(p,65);s.stage=AFTER;}
   case EARN->{
    int left=Story.GOAL-s.teamEarned;s.grant(k,left);s.teamEarned=Story.GOAL;s.stage=REUNION;
   }
   case BIKE->{s.garage.merge(k,1,(m,n)->m|n);g.island.ready();}
   case ISLAND->{
    if(!s.arrivedByBike)s.arrivedByBike=true;
    else{
     if(!s.takeBag(k))return false;
     if(g.island.bag!=null){g.island.bag.discard();g.island.bag=null;}
     g.island.inventory(p);g.lastPage=g.tick;
    }
   }
   case ESCAPE->{
    if(!s.getAway(s.bearer,52,16))return false;
    g.island.clear();g.combat.clear();
   }
   case DUEL->{
    if(s.resting){s.street.downUntil.remove(s.trainee);s.street.safeUntil.remove(s.trainee);}
    s.resting=true;s.resumeRound(System.currentTimeMillis());g.island.nextHit=g.tick+50;
   }
   case TEAM->{
    int left=3-s.beaten();
    Arrays.fill(s.rivals,0);s.helped=s.backedUp=true;s.stage=PRAISE;
    g.skills.team(40*left);g.island.clear();g.combat.clear();
   }
   case PUMP->{
    if(a.best(s)<15)exact(p,(15-s.strength(k))*100-s.book(k).xp);
    s.stage=GATE;g.chapter.note("Аким","Пятнадцать есть. Я жду тебя у 70-й!");
   }
   case FRIENDS->{
    if(!a.asked||a.done)return dialogue(p);
    if(a.friend==0)a.checks=3;
    g.chapter.finish(a.friend);
   }
   case RUMBLE->{
    if(a.elapsed<579){
     int need=5-(int)Arrays.stream(a.away).filter(h->h==0).count();
     for(int j=0;j<a.away.length&&need>0;j++)if(a.away[j]>0){
      a.away[j]=0;g.skills.team(15);need--;
     }
     a.elapsed=579;g.combat.clear();
    }else{
     if(g.npc[0]!=null){a.evacX=g.npc[0].getX();a.evacZ=g.npc[0].getZ();}
     g.chapter.clear();g.skills.team(90);a.elapsed=0;s.stage=EVAC;
    }
   }
   case EVAC->{g.remove(0);g.chapter.clear();s.stage=LOSS;a.elapsed=0;}
   case WORK->{
    s.grant(k,5000-a.earned);a.earned=5000;s.stage=COACH;
    for(var job:a.jobs.values()){job.working=false;job.carrying=false;}
   }
   case BOX->g.chapter.completeDrill(p,-3,Arc.DRILLS[a.drills]);
   case BOUT->{
    if(a.strike(s,a.enemy)<=0)return false;g.skills.team(125);
    g.combat.clear();g.chapter.waiting=0;
    var n=g.chapter.actors[7+a.ladder];if(n!=null){n.setSneaking(true);n.getNavigation().stop();}
   }
   case SEARCH_WATER->{
    if(!a.find(s,a.trace))return false;
    if(g.chapter.bones!=null){g.chapter.bones.discard();g.chapter.bones=null;}
   }
   case ASSEMBLE->g.chapter.completeDrill(p,-5,1);
   case GASSIA,DONE->{return false;}
   default->{
    if(s.stage==PARKING){g.retreat=0;g.remove(0);}
    return dialogue(p);
   }
  }
  return true;
 }
 // Only server-selected waypoints. Search walkable surfaces around the marker, including slabs.
 Vec3d landing(ServerPlayerEntity p,BlockPos marker,boolean swim){
  double best=1e9;Vec3d dest=null;
  var w=g.w;boolean shop=marker.equals(Game.MARKET);
  var aim=Vec3d.ofBottomCenter(marker).add(0,1.3,0);
  for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++){
   double radius=Math.hypot(dx,dz);if(radius>5.1||radius<(swim?0:1.55))continue;
   if(shop&&(marker.getZ()+dz<548||marker.getZ()+dz>551||Math.abs(dx)>2))continue;
   for(int dy=-3;dy<=3;dy++){
    var at=marker.add(dx,dy,dz);var floor=at.down();var base=w.getBlockState(floor);
    double y;
    if(swim){
     if(!w.getFluidState(at).isIn(net.minecraft.registry.tag.FluidTags.WATER)||!w.getFluidState(at.up()).isEmpty())continue;
     y=at.getY()+.25;
    }else{
     if(!w.getFluidState(at).isEmpty()||!w.getFluidState(at.up()).isEmpty()||!base.getFluidState().isEmpty())continue;
     if(base.isOf(Blocks.CACTUS)||base.isOf(Blocks.MAGMA_BLOCK)||base.isOf(Blocks.CAMPFIRE)||base.isOf(Blocks.SWEET_BERRY_BUSH)
       ||w.getBlockState(at).isOf(Blocks.FIRE)||w.getBlockState(at).isOf(Blocks.POWDER_SNOW))continue;
     var shape=base.getCollisionShape(w,floor);
     if(shape.isEmpty())continue;
     double top=shape.getMax(Direction.Axis.Y);if(top>1.001||top<.125)continue;
     var bounds=shape.getBoundingBox();
     if(bounds.minX>.2||bounds.minZ>.2||bounds.maxX<.8||bounds.maxZ<.8)continue;
     y=floor.getY()+top;
    }
    var site=new Vec3d(at.getX()+.5,y,at.getZ()+.5);
    double fit=Math.abs(radius-(swim?0:2.45))+1.2*Math.abs(y-marker.getY())+(shop?Math.abs(dx)*.8:0);
    if(fit>=best)continue;
    var box=new Box(site.x-.31,y+.001,site.z-.31,site.x+.31,y+1.9,site.z+.31);
    if(!w.getWorldBorder().contains(at)||!w.isSpaceEmpty(p,box)||!w.getOtherEntities(p,box,e->e.isAlive()&&e!=p.getVehicle()).isEmpty())continue;
    if(!swim&&w.raycast(new RaycastContext(site.add(0,1.58,0),aim,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,p)).getType()!=net.minecraft.util.hit.HitResult.Type.MISS)fit+=7;
    if(fit<best){best=fit;dest=site;}
   }
  }
  return dest;
 }
 boolean teleport(ServerPlayerEntity p,BlockPos marker,boolean water){
  Vec3d point=landing(p,marker,water);if(point==null)return false;
  var d=Vec3d.ofBottomCenter(marker).subtract(point);
  float yaw=(float)Math.toDegrees(Math.atan2(-d.x,d.z));
  p.stopRiding();g.cycles.remove(p.getUuid());g.transit.entered.remove(p.getUuid());
  g.park.trips.removeIf(t->{if(t.player()!=p)return false;t.seat().discard();return true;});
  p.teleport(g.w,point.x,point.y,point.z,yaw,water?50:9);
  p.setVelocity(Vec3d.ZERO);p.velocityModified=true;p.fallDistance=0;p.setOnGround(!water);
  if(water)p.setAir(p.getMaxAir());
  return true;
 }
}
