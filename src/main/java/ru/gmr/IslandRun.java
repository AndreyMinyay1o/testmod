package ru.gmr;
import java.util.*;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.CustomModelDataComponent;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import static ru.gmr.Story.Stage.*;
import static ru.gmr.Game.at;

/** All progress lives in Story. These actors can be recreated after a chunk unload or a reconnect. */
final class IslandRun {
 static final int BAG=69071, PROP=29;
 static final BlockPos SHOP_DOOR=at(-233,75,-163),ISLE=at(-1509,67,237),PARK=at(-67,77,-85);
 static final BlockPos[] CHASERS={at(-1514,67,232),at(-1515,67,240),at(-1517,67,235)};
 static final BlockPos[] RING={at(-73,77,-86),at(-73,77,-83),at(-71,77,-81)};
 final Game g;
 Actor bag;
 final Actor[] foes=new Actor[3];
 int nextHit,missing,safeStart;
 IslandRun(Game g){this.g=g;}
 static ItemStack bagStack(){
  ItemStack st=new ItemStack(Items.PAPER);
  st.set(DataComponentTypes.CUSTOM_MODEL_DATA,new CustomModelDataComponent(BAG));
  st.set(DataComponentTypes.CUSTOM_NAME,Text.literal("Сумка Акима").formatted(Formatting.GOLD));
  return st;
 }
 boolean holding(ServerPlayerEntity p){
  var s=g.s;return (s.stage==FOUND||s.stage==ESCAPE||s.stage==BRING)&&s.bearer.equals(g.id(p));
 }
 void inventory(ServerPlayerEntity p){
  var inv=p.getInventory();boolean need=holding(p);
  var screen=p.currentScreenHandler;
  if(Phone.tagged(screen.getCursorStack(),BAG)){if(need)need=false;else screen.setCursorStack(ItemStack.EMPTY);}
  for(int j=0;j<inv.size();j++)if(Phone.tagged(inv.getStack(j),BAG)){
   if(need)need=false;else inv.setStack(j,ItemStack.EMPTY);
  }
  // The token is cosmetic. Full inventory, death or dropping it cannot erase or duplicate quest progress.
  if(need&&!g.s.bagIssued&&inv.getEmptySlot()>=0&&inv.insertStack(bagStack()))g.s.bagIssued=true;
 }
 void notifyTeam(String note){
  for(var p:g.players())g.s.phone.get(g.id(p)).note("Аким",note);
  g.all(note);
 }
 void change(){
  g.save();g.syncAll();
 }
 void remove(int i){if(foes[i]!=null){foes[i].discard();foes[i]=null;}}
 void clear(){
  if(bag!=null){bag.discard();bag=null;}
  for(int i=0;i<3;i++)remove(i);
  missing=safeStart=nextHit=0;
 }
 ServerPlayerEntity player(String key){
  for(var p:g.players())if(g.id(p).equals(key)&&g.here(p))return p;
  return null;
 }
 boolean training(ServerPlayerEntity p){return g.s.stage==DUEL&&g.id(p).equals(g.s.trainee);}
 boolean protectedScene(ServerPlayerEntity p){
  return training(p)||g.s.stage==TEAM&&g.close(p,PARK,24)||g.s.stage==ESCAPE&&holding(p);
 }
 boolean inAction(){var st=g.s.stage;return st==DUEL||st==TEAM;}
 boolean busy(ServerPlayerEntity p){return holding(p)||training(p)||g.s.stage==TEAM&&g.close(p,PARK,24);}
 String tip(ServerPlayerEntity p){
  return switch(g.s.stage){
   case BIKE -> "Мачуги · ПКМ по продавцу → Сити";
   case ISLAND -> g.s.arrivedByBike?"Чёрная сумка с рыжей молнией":"V → Гараж → Сити. Подъедь к метке";
   case ESCAPE -> holding(p)?"Отъедь на 52 м и оторвись на 16 м":"Прикрой напарника с сумкой";
   case BRING -> holding(p)?"У крыльца слезь с велосипеда · ПКМ":"Аким ждёт того, кто везёт сумку";
   case DUEL -> training(p)?"ЛКМ · держись рядом с Акимом":"Смотри спарринг. Подменить ушедшего · ПКМ";
   case TEAM -> "ЛКМ · атакуй вместе с Акимом";
   case SQUARE -> "У памятника · ПКМ по Акиму";
   default -> "";
  };
 }
 void ready(){
  if(!g.s.readyBike())return;
  startRide();change();
 }
 void startRide(){
  notifyTeam("Садись на велосипед через V → Гараж. Едем за сумкой на Солнечный остров. На время задания «Сити» доступен обоим.");
 }
 void afterTalk(){
  switch(g.s.stage){
   case BIKE -> notifyTeam("Загляни в «Велодвор» на Мачуги. «Сити» стоит 2 000 ₽. Общий гараж доступен с телефона.");
   case ISLAND -> startRide();
   case ESCAPE -> {
    safeStart=g.tick+36;
    g.all("§cПогоня! §fУезжайте с сумкой. Если её отберут, ищите на том же месте.");
   }
   case DUEL -> {
    for(var q:g.players())inventory(q);
    nextHit=g.tick+54;
    g.all("Тренировка · три раунда. Встань рядом с Акимом. За тренировочный нокдаун респект сохраняется.");
   }
   case SQUARE -> {
    g.remove(0);notifyTeam("Жду в сквере Пограничников, у памятника. В GPS выбери «Сюжет».");
   }
   case TEAM -> {nextHit=g.tick+17;Lines.say(g,g.npc[0],"Аким","Прикрой меня! Я помогу пробить защиту.");}
   case PUMP,GATE -> {clear();g.remove(0);g.all("§a+"+g.s.awarded+" респекта §f· "+g.s.respect+"/100. Вторая глава пройдена!");}
   default -> {}
  }
 }
 boolean interact(ServerPlayerEntity p,Actor a){
  Story s=g.s;
  if(a==bag){
   if(!p.canSee(a)||s.stage!=ISLAND)return true;
   if(!s.arrivedByBike){g.msg(p,"Подъедь к сумке на велосипеде. Он в телефоне, в «Гараже».");return true;}
   if(s.takeBag(g.id(p))){
    bag.discard();bag=null;inventory(p);
    g.lastPage=g.tick;change();
   }
   return true;
  }
  for(Actor enemy:foes)if(a==enemy){g.msg(p,s.stage==TEAM?"ЛКМ · помоги Акиму":"Пора уезжать!");return true;}
  if(a!=g.npc[0])return false;
  switch(s.stage){
   case BRING -> {
    if(!holding(p))g.msg(p,"Сумка у напарника. Пусть он подойдёт к Акиму.");
    else if(p.hasVehicle())g.msg(p,"Нажми Shift, слезь с велосипеда и передай сумку.");
    else if(g.close(p,Game.MEET,7)&&p.canSee(a))g.talk(p);
   }
   case DUEL -> {
    var old=player(s.trainee);
    if(!s.resting&&!p.hasVehicle()&&(old==null||!g.close(old,Game.MEET,18))){
     s.trainee=g.id(p);nextHit=g.tick+42;change();g.all("На спарринг выходит "+p.getName().getString());
    }else g.msg(p,"Держись у крыльца. Спарринг идёт один на один.");
   }
   case SQUARE,LESSON,PRAISE -> {
    if(p.hasVehicle())g.msg(p,"Сначала слезь с транспорта · Shift");
    else if(p.canSee(a))g.talk(p);
   }
   default -> {return false;}
  }
  return true;
 }
 boolean hit(ServerPlayerEntity p,Actor a){
  Story s=g.s;int slot=-1;
  for(int i=0;i<3;i++)if(a==foes[i])slot=i;
  if(slot<0&&a!=g.npc[0]&&a!=bag)return false;
  if(!g.here(p)||s.line>=0||p.hasVehicle()||a==bag||p.squaredDistanceTo(a)>14||!p.canSee(a)||g.tick<g.attackAt.getOrDefault(p.getUuid(),0))return true;
  g.attackAt.put(p.getUuid(),g.tick+g.skills.delay(p));
  if(a==g.npc[0]){
   if(training(p)&&!s.resting&&g.close(p,Game.MEET,10)){
    g.w.sendEntityStatus(a,Actor.IMPACT);
    a.face(p.getX()-a.getX(),p.getZ()-a.getZ());
    p.sendMessage(Text.literal("§6Аким  §fЕсть контакт!"),true);
    if(nextHit>g.tick+12)nextHit=g.tick+12;
   }
   return true;
  }
  if(s.stage==TEAM&&g.close(p,PARK,23)){
   int loss=s.jointHit(slot,4*(s.punch(g.id(p))-1),false);
   if(loss>0){
    g.encounters.impact(p,a,loss,s.rivals[slot]==0);
    p.sendMessage(Text.literal("§6Вместе с Акимом §f· "+s.rivals[slot]+" / 60"),true);
    result(slot);
   }
  }else if(s.stage==ESCAPE)g.msg(p,"Не задерживайся. Увози сумку!");
  return true;
 }
 void result(int i){
  if(g.s.rivals[i]==0){
   g.skills.team(40);
   if(foes[i]!=null){foes[i].getNavigation().stop();foes[i].setSneaking(true);}
   g.all("Соперник отступил · "+g.s.beaten()+"/3");
  }
  if(g.s.stage==PRAISE)g.all("§6Аким  §fЧисто. Подойди ко мне!");
  change();
 }
 void stay(Actor a,BlockPos pos){
  if(a==null||a.stun>0)return;
  if(a.squaredDistanceTo(Vec3d.ofBottomCenter(pos))<1.6)a.getNavigation().stop();
  else if(g.tick%12==0)a.getNavigation().startMovingTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,1.08);
 }
 void spawnRivals(boolean park){
  BlockPos center=park?PARK:ISLE;
  var near=g.nearest(center,CityView.NPC);
  for(int i=0;i<3;i++){
   var pos=(park?RING:CHASERS)[i];
   if(near==null||park&&g.s.rivals[i]==0){
    if(foes[i]==null||foes[i].stun<=0)remove(i);continue;
   }
   if((foes[i]==null||foes[i].isRemoved())&&g.w.isChunkLoaded(pos)){
    var a=foes[i]=Gmr.spawn(g.w,(park?72:70)+i*5,pos.getX()+.5,pos.getY(),pos.getZ()+.5);
    if(a!=null){a.waitTicks=16+i*7;a.face(near.getX()-a.getX(),near.getZ()-a.getZ());}
   }
   if(park&&g.s.stage==SQUARE||!park&&g.s.stage!=ESCAPE)stay(foes[i],pos);
  }
 }
 void island(){
  if(g.nearest(ISLE,82)==null){clear();return;}
  if((bag==null||bag.isRemoved())&&g.w.isChunkLoaded(ISLE)){
   bag=Gmr.spawn(g.w,PROP,ISLE.getX()+.5,ISLE.getY()+.01,ISLE.getZ()+.5);
   if(bag!=null){bag.setAiDisabled(true);bag.setCustomName(Text.literal("Сумка Акима"));bag.setCustomNameVisible(true);}
  }
  if(!g.s.arrivedByBike)for(var q:g.players()){
   var t=g.cycles.trips.get(q.getUuid());
   if(t!=null&&t.index<5&&q.getVehicle()==t.actor&&g.close(q,ISLE,32)&&t.traveled>=5){
    g.s.arrivedByBike=true;g.all("§6Сумка Акима §f· забери её правой кнопкой мыши.");change();break;
   }
  }
  if(g.nearest(ISLE,28)!=null)spawnRivals(false);
 }
 void chase(){
  Story s=g.s;var p=player(s.bearer);
  if(p==null){
   if(++missing<300)return;
  }else missing=0;
  if(p==null||g.encounters.down(p)){
   if(s.loseBag()){
    clear();for(var v:g.players())inventory(v);
    g.all("Сумка осталась на острове. Забери её снова. Велосипед остался в гараже.");change();
   }
   return;
  }
  if(g.tick%40==0&&!s.bagIssued)inventory(p);
  if(s.stage==BRING)return;
  spawnRivals(false);
  double gap=999;
  for(var a:foes)if(a!=null&&!a.isRemoved()){
   double d=p.distanceTo(a);gap=Math.min(gap,d);
   a.getLookControl().lookAt(p,40,40);
   if(g.tick<safeStart||g.combat.cast(a,p,93+java.util.Arrays.asList(foes).indexOf(a),-1))continue;
   if(a.waitTicks>0)a.waitTicks--;
   if(g.tick%5==0)a.getNavigation().startMovingTo(p,1.11);
   if(a.waitTicks==0&&d<2.08&&a.canSee(p)){
    a.waitTicks=33;a.swingHand(Hand.MAIN_HAND,true);
    if(g.encounters.hit(p,a,3f))return;
   }
  }
  double dist=Math.hypot(p.getX()-ISLE.getX()-.5,p.getZ()-ISLE.getZ()-.5);
  if(g.tick%12==0)p.sendMessage(Text.literal("§6От острова §f"+(int)dist+"/52 м   §6Отрыв §f"+(int)Math.min(16,gap)+"/16 м"),true);
  if(s.getAway(g.id(p),dist,gap)){
   clear();notifyTeam("Оторвался? Вези сумку к крыльцу 69-й, я всё ещё здесь.");change();
  }
 }
 void train(){
  var s=g.s;var a=g.npc[0];var p=player(s.trainee);
  if(s.resting){
   stay(a,Game.MEET);
   if(s.resumeRound(g.encounters.now())){
    nextHit=g.tick+50;change();
    if(s.stage==LESSON)g.all("§6Аким §fПоднимайся. Поговорим.");
    else g.all(s.round==2?"§6Аким  §fПоднимайся. Давай ещё раз!":"§6Аким  §fПоследний раунд. Посмотрим, сколько продержишься.");
   }
   return;
  }
  if(a==null)return;
  if(p==null||!g.close(p,Game.MEET,10)||p.hasVehicle()||g.encounters.down(p)){
   if(g.tick%80==0)g.all("Аким ждёт у крыльца 69-й. Подойди пешком, чтобы продолжить спарринг.");
   stay(a,Game.MEET);nextHit=g.tick+32;return;
  }
  a.getLookControl().lookAt(p,40,40);
  if(a.squaredDistanceTo(p)>4||!a.canSee(p)){
   if(g.tick%6==0)a.getNavigation().startMovingTo(p,1.055);
   return;
  }
  a.getNavigation().stop();
  if(g.tick<nextHit||p.hurtTime>0)return;
  if(!s.coachHit(g.id(p),g.encounters.now()))return;
  a.swingHand(Hand.MAIN_HAND,true);
  Lines.say(g,a,"Аким",s.resting?"Хорош!":s.blows==1?"Руки выше!":"Смотри на плечи!");
  nextHit=g.tick+28;
  // A controlled knockdown uses the shared lying pose and never spends reputation.
  
  g.w.playSound(null,p.getBlockPos(),net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_STRONG,net.minecraft.sound.SoundCategory.PLAYERS,.8f,.96f);
  g.w.sendEntityStatus(p,(byte)2);
  if(s.resting){
   p.setHealth(Math.max(1f,Math.min(p.getHealth(),3f)));g.cancel(p);p.stopRiding();p.stopUsingItem();
   p.setVelocity(Vec3d.ZERO);p.velocityModified=true;g.encounters.anchors.put(g.id(p),p.getPos());
   g.all("Раунд "+s.round+"/3 за Акимом. Попаданий · "+s.blows+". Отдых 10 секунд.");
  }else{
   p.setHealth(Math.max(1f,p.getHealth()-1f));
   var d=p.getPos().subtract(a.getPos()).multiply(1,0,1).normalize();
   p.setVelocity(d.x*.28,.14,d.z*.28);p.velocityModified=true;
   p.sendMessage(Text.literal("§6Раунд 3 · §f"+s.blows+"/3"),true);
  }
  change();
 }
 void joint(){
  var s=g.s;var a=g.npc[0];
  if(a==null)return;
  ServerPlayerEntity partner=null;double near=24*24;
  for(var q:g.players())if(g.here(q)&&!g.encounters.down(q)&&!q.hasVehicle()){
   double d=q.squaredDistanceTo(Vec3d.ofCenter(PARK));
   if(d<near){partner=q;near=d;}
  }
  if(partner==null){
   stay(a,PARK);for(int i=0;i<3;i++)stay(foes[i],RING[i]);return;
  }
  int focus=-1;double best=Double.MAX_VALUE;
  for(int i=0;i<3;i++){
   var n=foes[i];if(n==null||n.isRemoved()||s.rivals[i]==0)continue;
   if((s.helped||s.rivals[i]>30)&&n.squaredDistanceTo(a)<best){best=n.squaredDistanceTo(a);focus=i;}
  }
  if(focus<0){
   if(!s.helped&&g.tick%80==0)g.all("§6Аким  §fПомоги мне, бей ЛКМ!");
   stay(a,PARK);
  }else{
   var n=foes[focus];a.getLookControl().lookAt(n,42,40);
   if(best>4.65||!a.canSee(n)){
    if(g.tick%5==0)a.getNavigation().startMovingTo(n,1.13);
   }else{
    a.getNavigation().stop();
    if(g.tick>=nextHit&&a.stun==0){
     nextHit=g.tick+22;a.swingHand(Hand.MAIN_HAND,true);
     int loss=s.jointHit(focus,0,true);
     if(loss>0){
      n.getNavigation().stop();n.stun=8;g.w.sendEntityStatus(n,Actor.IMPACT);
      var d=n.getPos().subtract(a.getPos()).multiply(1,0,1).normalize();
      n.setVelocity(d.x*.30,.22,d.z*.30);n.velocityModified=true;g.encounters.splash(n);result(focus);
     }
    }
   }
  }
  for(int i=0;i<3;i++){
   Actor n=foes[i];if(n==null||n.isRemoved()||s.rivals[i]==0||n.stun>0)continue;
   if(n.waitTicks>0)n.waitTicks--;
   boolean atCoach=i==focus||i==2;
   if(g.combat.cast(n,partner,96+i,-1))continue;
   net.minecraft.entity.LivingEntity target=atCoach?a:partner;
   n.getLookControl().lookAt(target,40,40);
   if(n.squaredDistanceTo(target)>4.4||!n.canSee(target)){
    if(g.tick%7==0)n.getNavigation().startMovingTo(target,1);
   }else{
    n.getNavigation().stop();
    if(n.waitTicks==0){
     n.waitTicks=38+i*3;n.swingHand(Hand.MAIN_HAND,true);
     if(atCoach){g.w.sendEntityStatus(a,Actor.IMPACT);a.stun=4;}
     else g.encounters.hit(partner,n,2.25f);
    }
   }
  }
 }
 void tick(){
  var s=g.s;
  if(g.tick%80==0&&s.stage.ordinal()>=ISLAND.ordinal())for(var player:g.players())inventory(player);
  if(s.line>=0)return;
  switch(s.stage){
   case BIKE -> ready();
   case ISLAND -> island();
   case ESCAPE,BRING -> chase();
   case DUEL -> train();
   case LESSON -> {
    var p=player(s.trainee);
    if(p!=null&&g.npc[0]!=null&&g.close(p,Game.MEET,6)&&p.canSee(g.npc[0]))g.talk(p);
   }
   case SQUARE,TEAM -> {
    spawnRivals(true);
    if(s.stage==TEAM)joint();
    else{
     var p=g.nearest(PARK,4);
     if(p!=null&&g.npc[0]!=null&&!p.hasVehicle()&&p.canSee(g.npc[0]))g.talk(p);
    }
   }
   case PRAISE -> {for(int i=0;i<3;i++)if(foes[i]==null||foes[i].stun<=0)remove(i);}
   default -> {}
  }
 }
}
