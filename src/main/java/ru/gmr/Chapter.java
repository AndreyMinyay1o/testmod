package ru.gmr;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Hand;
import net.minecraft.text.Text;
import static ru.gmr.Game.at;
import static ru.gmr.Story.Stage.*;

final class Chapter {
 static final BlockPos GATE70=at(-63,78,346),PITCH=at(29,78,423),TRAINER=at(-499,75,87),
   STACK=at(-305,76,627),DROP=at(-336,76,613),BEACHPOINT=at(-1057,65,458),
   OLD=at(-1053,65,461),END=at(-57,77,-80),PLATFORM=at(-418,74,-462);
 static final BlockPos[] FRIEND={at(-54,78,350),at(-31,78,358),at(-10,78,367),at(8,78,383),at(30,78,397)};
 static final BlockPos[] CHECK={at(-60,78,359),at(-52,78,363),at(-48,78,354)};
 static final BlockPos MED=at(-1,78,391),CELL=at(22,78,410);
 static final BlockPos[] ARENA={at(-528,74,71),at(367,78,902),at(-227,78,570),at(-248,75,-148),at(-59,77,-84)};
 static final BlockPos[] TRAIL={at(-1082,63,458),at(-1109,63,455),at(-1133,63,461),at(-1164,62,458)};
 static final int[] SPEED={35,32,28,30,26};
 static final String[] BUBBLES={"Отпечаток хвоста. Странно ровные края.","Зацепилась зелёная чешуйка. Похожа на пластмассу.","Пузырьки кончаются у белого пятна. Нырни!","Шесть деталей на дне. Выходи из воды к Акиму."};
 final Game g;final Actor[] actors=new Actor[24];
 final boolean[] keep=new boolean[actors.length];
 Actor ambulance,bones;
 int lastChime,waiting;
 Chapter(Game game){g=game;}
 Arc a(){return g.s.arc;}
 void clear(){
  for(int j=0;j<actors.length;j++)remove(j);
  if(ambulance!=null)ambulance.discard();ambulance=null;
  if(bones!=null)bones.discard();bones=null;
  waiting=0;
 }
 void remove(int i){if(actors[i]!=null)actors[i].discard();actors[i]=null;}
 boolean busy(){return switch(g.s.stage){case RUMBLE,EVAC,BOUT->true;default->false;};}
 boolean hideAkim(){return switch(g.s.stage){
  case EVAC->a().elapsed>=116;
  case LOSS,WORK,COACH,BOX,LEADS,RIVAL,BOUT,NEXT->true;default->false;};}
 BlockPos akim(){return switch(g.s.stage){
  case PUMP,GATE,FRIENDS->GATE70;
  case RALLY,RUMBLE,EVAC,LOSS->PITCH;
  case FINALE->END;
  case BEACH,TALE,SEARCH_WATER,ASSEMBLE,REVEAL,GASSIA->BEACHPOINT;
  default->GATE70;
 };}
 boolean jobOpen(){return g.s.stage.ordinal()>=WORK.ordinal();}
 Arc.Worker shift(ServerPlayerEntity p){return a().shift(g.id(p));}
 boolean loaded(ServerPlayerEntity p){return jobOpen()&&shift(p).carrying;}
 BlockPos work(ServerPlayerEntity p){return loaded(p)?DROP:STACK;}
 BlockPos target(ServerPlayerEntity p){
  Arc r=a();
  if(jobOpen()&&shift(p).working&&(loaded(p)||g.s.stage==WORK))return work(p);
  return switch(g.s.stage){
   case PUMP->g.machines.keySet().stream().min(Comparator.comparingDouble(t->p.squaredDistanceTo(Vec3d.ofCenter(t))+(g.s.remaining(g.id(p),t.asLong(),System.currentTimeMillis())>0?1e9:0))).orElse(Game.GYM);
   case FRIENDS->{
    if(!r.asked||r.done)yield FRIEND[r.friend];
    yield switch(r.friend){
     case 0->CHECK[Math.min(2,r.checks)];
     case 3->MED;
     case 4->CELL;
     default->FRIEND[r.friend];};
   }
   case WORK->work(p);
   case COACH,BOX->g.close(p,TRAINER,18)?TRAINER:Game.DOOR;
   case LEADS->FRIEND[r.lead==0?0:4];
   case RIVAL,BOUT,NEXT->ARENA[r.ladder];
   case TALE,REVEAL->OLD;
   case SEARCH_WATER->TRAIL[r.trace];
   default->akim();
  };
 }
 String objective(ServerPlayerEntity p){
  Arc.Worker j=shift(p);
  if(jobOpen()&&j.working&&(j.carrying||g.s.stage==WORK))
   return (j.carrying?"Отнеси мешок · 02":"Возьми мешок · 01")+"  "+j.loads+"/10"+(g.s.stage==WORK?"  ·  "+a().earned+"/5000 ₽":"");
  return g.s.objective();
 }
 String tip(ServerPlayerEntity p){
  if(loaded(p))return "На разгрузке нажми ПКМ по рабочему или поддону";
  return switch(g.s.stage){
   case PUMP->"65 XP за тренировку. Достаточно одного игрока уровня 15";
   case FRIENDS->!a().asked||a().done?"ПКМ · поговорить":new String[]{"Пройди три метки по порядку пешком","ПКМ · Даня покажет лапы","ПКМ · повтори связку Макса","Подойди к красному футляру","Телефон у сетки · слушай вибрацию"}[a().friend];
   case WORK->"V → Стройка · 10 мешков = 1000 ₽. Курьерские тоже в счёт";
   case COACH->"Общий урок для команды · 5 000 ₽";
   case BOX->"ПКМ по Виктору · три раунда без перезарядки";
   case RUMBLE->"Помоги команде. Не покидай поле";
   case BOUT->"Чутьё · замедление на 30% на 5 с, перезарядка 15 с";
   case SEARCH_WATER->"Плыви к пузырькам. На последней точке нырни";
   case ASSEMBLE->"На суше нажми ПКМ по Акиму";
   case GASSIA->"Свободная игра · стройка и доставки доступны";
   default->"Подойди и нажми ПКМ";
  };
 }
 void update(){g.save();g.syncAll();}
 void note(String who,String message){
  for(var p:g.players())g.s.phone.get(g.id(p)).note(who,message);
  if(Lines.ids.containsKey(message)){
   var actor=who.equals("Аким")?g.npc[0]:who.equals("Виктор")?actors[6]:who.equals("Руслан")?actors[3]:null;
   if(actor!=null)Lines.say(g,actor.getEyePos(),who,message,false);
  }
  g.all("§6"+who+"  §f"+message);
 }
 void afterTalk(ServerPlayerEntity p){
  var s=g.s;var r=a();
  switch(s.stage){
   case PUMP,GATE->note("Аким","Глава 3 · Белая линия. Жду у 70-й. Нужен уровень 15.");
   case FRIENDS->{if(!r.asked)note("Аким","Следующий контакт — "+Arc.CAST[r.friend]+". Точка в GPS.");}
   case RALLY->{g.remove(0);note("Руслан","Пятеро в сборе. Увидимся на поле.");}
   case RUMBLE->{for(var q:g.players())if(g.close(q,PITCH,20))q.stopRiding();g.all("§6Град  §fВремя пошло!");}
   case WORK->note("Руслан","Глава 4 · Голос на записи. Аким в больнице, пришёл в себя. Виктор ждёт оплату.");
   case BOX->note("Виктор","Оплачено 5 000 ₽ за команду. Подойди ко мне для первого раунда.");
   case BOUT->{p.stopRiding();waiting=0;}
   case FINALE->{g.remove(0);note("Неизвестный номер","Обернись. Я у ограды.");}
   case BEACH->{g.remove(0);note("Аким","Старая Кубань. Встретимся у воды, вещи можешь оставить у меня.");}
   case TALE->{r.elapsed=0;g.all("К вам идёт незнакомец с берега…");}
   case SEARCH_WATER->note("Аким","Я караулю вещи. Смотри за пузырьками, а на последней точке нырни.");
   case GASSIA->{note("Аким","Фото на память · крокодил КБ-69. В следующий раз — Гассия!");for(var q:g.players())souvenir(q);}
   default->{}
  }
 }
 void souvenir(ServerPlayerEntity q){
  if(g.s.received.add("toy/"+g.id(q))){
   var toy=toy(69073,"Крокодил КБ-69 · копия");
   if(!q.giveItemStack(toy))q.dropItem(toy,false);
  }
 }
 static net.minecraft.item.ItemStack toy(int n,String label){
  var s=new net.minecraft.item.ItemStack(net.minecraft.item.Items.PAPER);
  s.set(net.minecraft.component.DataComponentTypes.CUSTOM_MODEL_DATA,new net.minecraft.component.type.CustomModelDataComponent(n));
  s.set(net.minecraft.component.DataComponentTypes.CUSTOM_NAME,Text.literal(label));return s;
 }
 boolean slow(ServerPlayerEntity p){return a().slow(g.id(p),g.w.getTime());}
 void sense(ServerPlayerEntity p){
  if(!a().learned)return;
  if(!a().sense(g.id(p),g.w.getTime()))return;
  g.w.spawnParticles(ParticleTypes.END_ROD,p.getX(),p.getY()+1.18,p.getZ(),16,.46,.3,.46,.015);
  p.playSoundToPlayer(net.minecraft.sound.SoundEvents.BLOCK_AMETHYST_BLOCK_CHIME,net.minecraft.sound.SoundCategory.PLAYERS,.9f,.68f);
  update();
 }
 String job(ServerPlayerEntity p){
  if(!jobOpen())return "Доступно с четвёртой главы";
  var j=shift(p);if(j.carrying)return "Сначала сдай мешок на точке 02";
  j.working=!j.working;
  g.s.phone.get(g.id(p)).note("Борис Ильич",j.working?"Проходи на склад 01 у рынка. Каждые десять мешков оплачиваю сразу.":"Смена закрыта. Уже перенесённые мешки учтены.");
  return j.working?"Смена открыта · склад 01":"Смена закрыта";
 }
 boolean sack(ServerPlayerEntity p,boolean unloading){
  if(!jobOpen()||!g.close(p,unloading?DROP:STACK,5.9))return false;
  Arc.Worker j=shift(p);
  if(!j.working){g.msg(p,"V → Стройка → Выйти на смену");return true;}
  if(p.hasVehicle()){g.msg(p,"Слезь с транспорта.");return true;}
  if(unloading){
   int paid=j.drop();if(paid<0){g.msg(p,"Сначала возьми мешок на точке 01.");return true;}
   if(paid>0){
    int base=paid;paid=g.s.credit(g.id(p),paid);j.paid+=paid-base;g.skills.award(p,45);Lines.say(g,actors[21],"Борис Ильич","Принял! Тысяча на общий счёт!");g.msg(p,"§a+"+paid+" ₽ · бригада приняла 10 мешков.");
    if(g.s.stage==COACH)j.working=false;
   }else g.msg(p,"Принято "+j.loads+"/10. Следующий мешок на складе.");
  }else if(j.take()){if(j.loads==0)Lines.say(g,actors[5],"Борис Ильич","Как зазвенит, сбрасывай мешок. Тут каждый десятый оплачивается.");g.msg(p,"Мешок на плече. Отнеси его к табличке 02.");}
  else g.msg(p,"Сначала сдай мешок.");
  update();return true;
 }
 boolean use(ServerPlayerEntity p,BlockPos b){
  if(!jobOpen())return false;
  if(b.isWithinDistance(STACK,2.6))return sack(p,false);
  if(b.isWithinDistance(DROP,2.6))return sack(p,true);
  return false;
 }
 void finish(int i){
  if(a().finish(g.s,i)){g.all("§aГотово! §fВернись к другу · "+Arc.CAST[i]);update();}
 }
 void crew(){
  var r=a();actor(r.friend,FRIEND[r.friend],false);
  if(!r.asked||r.done||r.friend==1||r.friend==2)return;
  BlockPos marker=r.friend==0?CHECK[Math.min(2,r.checks)]:r.friend==3?MED:CELL;
  if(g.tick%7==0){
   var pt=Vec3d.ofBottomCenter(marker);
   g.w.spawnParticles(r.friend==0?ParticleTypes.END_ROD:r.friend==3?ParticleTypes.HEART:ParticleTypes.PORTAL,pt.x,pt.y+.39,pt.z,4,.26,.1,.26,.008);
   if(r.friend==4&&g.tick%42==0)g.w.playSound(null,marker,net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_DIDGERIDOO.value(),net.minecraft.sound.SoundCategory.PLAYERS,1.3f,.73f);
  }
  for(var p:g.players())if(!p.hasVehicle()&&!g.encounters.down(p)&&g.close(p,marker,2.4)){
   whistle(marker);if(r.friend==0&&++r.checks<3){update();return;}
   finish(r.friend);return;
  }
 }
 void completeDrill(ServerPlayerEntity p,int store,int kind){
  if(store==-4&&kind==4)finish(1);
  if(store==-4&&kind==1)finish(2);
  if(store==-3&&a().lesson(g.s,kind)){
   g.skills.team(30);
   if(a().learned){note("Виктор","Теперь у тебя есть чутьё. Пять секунд замедления. Восстановление — пятнадцать секунд.");g.all("§eЧутьё · H    Перекат · R");}
   else note("Виктор",a().drills==1?"Связку запомнил. Теперь лови момент, когда бегунок в зелёной зоне.":"С ритмом порядок. Теперь смотри, какая лапа поднимется первой.");
   update();
  }
  if(store==-5&&g.s.stage==ASSEMBLE&&kind==1){
   g.s.stage=REVEAL;note("Аким","Шесть из шести. Пузо у него какое-то плоское… Неси деду!");update();
  }
 }
 Actor actor(int id,BlockPos pos,boolean move){
  keep[id]=true;
  var q=g.nearest(pos,CityView.NPC);if(q==null||!g.w.isChunkLoaded(pos)){remove(id);return null;}
  Actor a=actors[id];
  if(a==null||a.isRemoved()){
   a=actors[id]=Gmr.spawn(g.w,100+id,pos.getX()+.5,pos.getY(),pos.getZ()+.5);
   if(a==null)return null;
   a.setCustomName(Text.literal(Arc.CAST[id]));a.waitTicks=20;
  }
  if(a.stun>0)return a;
  if(!move){
   a.getNavigation().stop();
   if(a.squaredDistanceTo(Vec3d.ofBottomCenter(pos))>2.7)a.refreshPositionAndAngles(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
   a.face(q.getX()-a.getX(),q.getZ()-a.getZ());
  }
  return a;
 }
 boolean interact(ServerPlayerEntity p,Actor a){
  var s=g.s;var r=a();
  if(!s.late())return false;
  boolean ak=a==g.npc[0];
  if(!ak&&a!=bones&&a!=ambulance&&a.style()<100)return false;
  if(!p.canSee(a))return true;
  int i=a.style()-100;
  if(i==5||i==21){sack(p,i==21);return true;}
  if(a==bones){water();return true;}
  if(p.hasVehicle()){g.msg(p,"Нажми Shift, чтобы слезть с транспорта.");return true;}
  switch(s.stage){
   case PUMP->g.msg(p,"Аким ждёт, пока у кого-нибудь в команде будет 15-й уровень.");
   case GATE,RALLY,FINALE,BEACH->{if(ak)g.talk(p);}
   case FRIENDS->{
    if(i!=r.friend){g.msg(p,g.s.objective());break;}
    if(!r.asked||r.done)g.talk(p);
    else if(i==1||i==2)g.district.special(p,a.getBlockPos(),-4,i==1?4:1);
    else g.msg(p,tip(p));
   }
   case LOSS->{if(i==0)g.talk(p);}
   case COACH->{
    if(i!=6)break;
    if(s.balance(g.id(p))<5000)g.msg(p,"Виктор · Нужно 5 000 ₽ в общем кошельке.");
    else g.talk(p);
   }
   case BOX->{if(i==6)g.district.special(p,TRAINER,-3,Arc.DRILLS[r.drills]);}
   case LEADS->{if(i==(r.lead==0?0:4))g.talk(p);}
   case RIVAL,NEXT->{if(i==7+r.ladder)g.talk(p);}
   case TALE->{if(i==12&&r.elapsed>=32)g.talk(p);}
   case ASSEMBLE->{
    if(ak&&p.isOnGround()&&!p.isTouchingWater())g.district.special(p,BEACHPOINT,-5,1);
    else g.msg(p,"Выйди на сушу и подойди к Акиму.");
   }
   case REVEAL->{if(i==12)g.talk(p);}
   case GASSIA->{if(ak)Lines.say(g,a,"Аким","Если ещё один дед предложит спор, я занят.");}
   default->g.msg(p,tip(p));
  }
  return true;
 }
 boolean hit(ServerPlayerEntity p,Actor n){
  int i=n.style()-100;var s=g.s;var r=a();
  if(i<0||i>=actors.length||n!=actors[i])return false;
  if(!g.here(p)||s.line>=0||p.hasVehicle()||!p.canSee(n)||p.squaredDistanceTo(n)>14||g.tick<g.attackAt.getOrDefault(p.getUuid(),0))return true;
  int hit=0;boolean out=false;
  if(s.stage==RUMBLE&&r.elapsed<580&&i>=13&&i<=20&&g.close(p,PITCH,20)){
   int j=i-13;hit=Math.min(r.away[j],g.s.punch(g.id(p)));r.away[j]-=hit;out=r.away[j]==0;
  }else if(s.stage==BOUT&&i==7+r.ladder&&g.close(p,ARENA[r.ladder],16)){
   int damage=g.combat.damage(n,g.s.punch(g.id(p)),p);
   if(damage==0){g.attackAt.put(p.getUuid(),g.tick+10);return true;}
   hit=r.strike(s,damage);out=r.enemy==0;
   if(out){n.setSneaking(true);g.all("§aРаунд за вами. §fПКМ · выслушай соперника.");}
  }
  if(hit>0){g.attackAt.put(p.getUuid(),g.tick+g.skills.delay(p));if(out)g.skills.team(i>=13?15:125);g.encounters.impact(p,n,hit,out);if(i>=7&&i<=11&&!out){n.stun=2;n.waitTicks=Math.min(9,n.waitTicks);}update();}
  return true;
 }
 void duel(Actor n,ServerPlayerEntity p,int k){
  if(n==null||p==null||n.stun>0||g.encounters.immune(p))return;
  if(g.combat.cast(n,p,99+n.style()-113,g.s.stage==BOUT?k:-1))return;
  boolean slow=slow(p);
  if(n.waitTicks>0&&(!slow||Arc.step(g.tick)))n.waitTicks--;
  n.getLookControl().lookAt(p,40,40);
  double speed=new double[]{.88,.97,1.08,.88,1.09}[k];
  var dist=n.squaredDistanceTo(p);
  if(g.tick%5==0){
   if((k==1||k==4)&&dist<8&&n.waitTicks>14){
    double t=g.tick*.12;
    n.getNavigation().startMovingTo(p.getX()+2.1*Math.cos(t),p.getY(),p.getZ()+2.1*Math.sin(t),speed*(slow?.7:1));
   }else n.getNavigation().startMovingTo(p,speed*(slow?.7:1));
  }
  if(n.waitTicks==7&&dist<10)g.w.spawnParticles(ParticleTypes.CRIT,n.getX(),n.getY()+2.05,n.getZ(),4,.14,.08,.14,.01);
  if(n.waitTicks<=0&&dist<4.4&&n.canSee(p)){
   n.swingHand(Hand.MAIN_HAND,true);
   n.waitTicks=SPEED[k]+(k==4&&a().enemy<25?-4:0);
   g.encounters.hit(p,n,1.55f+.22f*k);
  }
 }
 ServerPlayerEntity ready(BlockPos where,int radius,Actor n){
  ServerPlayerEntity best=null;double range=Double.MAX_VALUE;
  for(var p:g.players())if(g.close(p,where,radius)&&!p.hasVehicle()&&!g.encounters.down(p)&&p.squaredDistanceTo(n)<range){best=p;range=p.squaredDistanceTo(n);}
  return best;
 }
 void ladder(){
  var r=a();int k=r.ladder;var pos=ARENA[k];Actor n=actor(7+k,pos,g.s.stage==BOUT);
  if(n!=null)n.setSneaking(g.s.stage==NEXT);
  if(g.s.stage!=BOUT)return;
  if(n!=null)g.combat.hud(n,k);
  var p=n==null?null:ready(pos,16,n);
  if(p==null){
   if(++waiting>60){
    g.s.stage=RIVAL;waiting=0;g.all("Раунд прерван. Поешь и вернись к сопернику. Пройденные бои сохранены.");update();
   }
   return;
  }
  waiting=0;
  if(g.tick%20==0&&n.squaredDistanceTo(Vec3d.ofCenter(pos))>18*18){n.requestTeleport(pos.getX()+.5,pos.getY(),pos.getZ()+.5);}
  duel(n,p,k);
 }
 void npcDuel(Actor from,Actor to,int[] hp,int index){
  if(from==null||to==null||from.stun>0||to.stun>0||hp[index]<=0)return;
  if(from.waitTicks>0)from.waitTicks--;
  if(g.tick%9==0)from.getNavigation().startMovingTo(to,.86);
  from.getLookControl().lookAt(to,35,35);
  if(from.waitTicks>0||from.squaredDistanceTo(to)>4.4)return;
  from.swingHand(Hand.MAIN_HAND,true);from.waitTicks=28+index;
  g.w.sendEntityStatus(to,Actor.IMPACT);to.stun=5;hp[index]=Math.max(0,hp[index]-2);
  Vec3d d=to.getPos().subtract(from.getPos()).multiply(1,0,1).normalize();
  to.setVelocity(d.x*.24,.15,d.z*.24);to.velocityModified=true;
 }
 void field(){
  var r=a();boolean live=g.s.stage==RUMBLE;var s=g.s;
  Actor[] team=new Actor[6];team[5]=g.npc[0];
  for(int j=0;j<5;j++)team[j]=actor(j,PITCH.add((j-2)*2,0,3),live);
  Actor[] visitors=new Actor[8];
  for(int j=0;j<8;j++){
   var n=visitors[j]=actor(13+j,PITCH.add((j%4)*3-4,0,-3-2*(j/4)),live);
   if(n!=null&&r.away[j]<=0){n.setSneaking(true);n.getNavigation().stop();}
  }
  if(!live||g.nearest(PITCH,25)==null)return;
  boolean turning=Arrays.stream(r.away).filter(h->h<=0).count()>=5;
  if(!turning)r.elapsed=Math.min(578,r.elapsed+1);else r.elapsed=Math.max(580,r.elapsed+1);
  if(r.elapsed>=580){
   var shooter=actor(11,PITCH.add(1,0,-8),false);var ak=team[5];int t=r.elapsed;
   for(var v:visitors)if(v!=null)v.getNavigation().stop();
   for(var ally:team)if(ally!=null)ally.getNavigation().stop();
   if(shooter!=null&&ak!=null){
    shooter.face(ak.getX()-shooter.getX(),ak.getZ()-shooter.getZ());
    if(t==580)Lines.say(g,shooter,"Град","Они сдают назад? Стоять!");
    if(t>605&&t<646&&shooter.age==1)g.w.sendEntityStatus(shooter,(byte)109);
    if(t==605){g.w.sendEntityStatus(shooter,(byte)109);Lines.say(g,team[3],"Руслан","Он вытащил пистолет!");}
    if(t==629)Lines.say(g,ak,"Аким","Все за сетку, быстро!");
    if(t==648){
     Vec3d start=shooter.getEyePos().add(0,-.18,0);g.combat.line(start,ak.getPos().add(0,1.06,0),false);
     g.w.spawnParticles(ParticleTypes.FLASH,start.x,start.y,start.z,1,0,0,0,0);
     g.w.spawnParticles(ParticleTypes.SMOKE,start.x,start.y,start.z,23,.23,.15,.23,.049);
     g.w.playSound(null,shooter.getBlockPos(),net.minecraft.sound.SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST,net.minecraft.sound.SoundCategory.HOSTILE,2.5f,.64f);
     g.w.sendEntityStatus(ak,Actor.IMPACT);ak.setSneaking(true);
    }
    if(t>=648)ak.setSneaking(true);
    if(t==665)Lines.say(g,team[4],"Пашка","Аким! Руслан, скорую!");
   }
   if(t>=700){
    g.skills.team(90);
    if(ak!=null){r.evacX=ak.getX();r.evacZ=ak.getZ();}
    clear();s.stage=EVAC;r.elapsed=0;update();
   }
   return;
  }
  if(r.elapsed%43==31&&r.elapsed<344){
   int j=r.elapsed/43;Lines.say(g,visitors[j],Arc.CAST[j+13],new String[]{"Стоять!","Без рывков!","Давай ещё!","Вижу тебя!","Не стой на месте!","Слева!","Справа!","Финальный круг!"}[j]);
  }
  if(r.elapsed%43==10&&r.elapsed<258){
   int j=r.elapsed/43;Lines.say(g,team[j],j==5?"Аким":Arc.CAST[j],new String[]{"Берегись!","Я держу!","Я справа!","Держите проход!","За угол!","Подстрахую!"}[j]);
  }
  for(int j=0;j<6;j++){
   var ally=team[j];if(ally==null)continue;
   if(r.home[j]<=0||r.elapsed>580){ally.setSneaking(r.home[j]<=0||j==5&&r.elapsed>=625);ally.getNavigation().stop();continue;}
   for(int k=0;k<8;k++){
    int i=(j+k)%8;if(r.away[i]<=0||visitors[i]==null)continue;
    npcDuel(ally,visitors[i],r.away,i);break;
   }
  }
  for(int j=0;j<8;j++){
   Actor n=visitors[j];if(r.away[j]<=0||n==null)continue;
   if(j<6&&r.home[j]>0&&team[j]!=null){
    var q=ready(PITCH,18,n);
    if(q==null||!n.canSee(q)||q.squaredDistanceTo(n)>52||!g.combat.cast(n,q,99+j,-1))npcDuel(n,team[j],r.home,j);
   }
   else{var p=ready(PITCH,18,n);if(p!=null)duel(n,p,0);}
  }
  if(r.elapsed%40==0)g.save();
 }
 void whistle(BlockPos where){
  g.w.playSound(null,where,net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(),net.minecraft.sound.SoundCategory.PLAYERS,1.5f,1.86f);
 }
 void rescue(){
  var r=a();
  if(g.nearest(PITCH,50)==null)return;
  if(ambulance==null||ambulance.isRemoved()){
   ambulance=Gmr.spawn(g.w,98,29.5,78,413.5);
   if(ambulance!=null)ambulance.setAiDisabled(true);
  }
  int t=++r.elapsed;
  if(ambulance!=null){
   // Reverse towards the team, then accelerate away facing the gate.
   double z=t<65?420.0-6.5*Math.pow((65-t)/65.0,2):t<132?420.0:420.0-Math.pow((t-132)/81.0,1.52)*10;
   ambulance.face(0,-1);
   ambulance.setPosition(29.5,78.03,z);
   if(t%12==0)g.w.spawnParticles(ParticleTypes.END_ROD,29.5,80.58,z,5,.25,.02,.1,.015);
   if(t%32==0)g.w.playSound(null,PITCH,net.minecraft.sound.SoundEvents.BLOCK_NOTE_BLOCK_FLUTE.value(),net.minecraft.sound.SoundCategory.PLAYERS,1.2f,t%64==0?.93f:1.32f);
  }
  double u=Math.clamp((t-10)/75.0,0,1);
  u=u*u*(3-2*u);
  double x=MathHelper.lerp(u,r.evacX,29.5),z=MathHelper.lerp(u,r.evacZ,424.0);
  // Keep the whole party visible until Akim reaches the rear doors.
  if(t<116&&g.npc[0]!=null){
   var ak=g.npc[0];ak.setSneaking(true);ak.getNavigation().stop();ak.setVelocity(Vec3d.ZERO);
   double lift=Math.clamp((t-77)/14.0,0,1),inside=Math.clamp((t-91)/25.0,0,1);
   ak.setNoGravity(true);ak.setPosition(x,78.03+.86*lift,z-2.85*inside);ak.face(0,1);
  }
  for(int j:new int[]{0,3}){
   var helper=actor(j,PITCH.add(j==0?-2:2,0,0),true);if(helper==null)continue;
   helper.getNavigation().stop();helper.setVelocity(Vec3d.ZERO);
   helper.setPosition(x+(j==0?-1.35:1.35),78.03,z-.5*Math.clamp((t-90)/25.0,0,1));
   helper.face(j==0?1:-1,t>90?-2:0);
  }
  if(t==12)Lines.say(g,actors[0],"Тимур","Аким, слышишь меня? Машина уже здесь.");
  if(t==65)Lines.say(g,actors[3],"Руслан","Разойдитесь! Дайте машине выехать.");
  if(t==116){g.remove(0);g.save();}
  if(t==146)Lines.say(g,actors[3],"Руслан","Я поеду следом. Тимур, держи телефон рядом.");
  if(t>=213){clear();g.s.stage=LOSS;r.elapsed=0;update();}
 }
 void water(){
  var r=a();if(g.s.stage!=SEARCH_WATER||r.trace>=4)return;
  int j=r.trace;BlockPos b=TRAIL[j];
  if(j==3&&g.nearest(b,55)!=null&&g.w.isChunkLoaded(b)&&(bones==null||bones.isRemoved())){
   bones=Gmr.spawn(g.w,99,b.getX()+.5,61.1,b.getZ()+.5);
   if(bones!=null){bones.setAiDisabled(true);bones.setNoGravity(true);bones.noClip=true;}
  }
  if(g.tick%6==0){
   g.w.spawnParticles(ParticleTypes.BUBBLE,b.getX()+.5,62,b.getZ()+.5,22,.55,.42,.55,.045);
   g.w.spawnParticles(ParticleTypes.SPLASH,b.getX()+.5,64,b.getZ()+.5,10,.4,.06,.4,.025);
  }
  for(var p:g.players())if(g.close(p,b,j==3?3.4:4.7)&&!g.encounters.down(p)&&p.isTouchingWater()&&(j!=3||p.isSubmergedInWater())){
   if(!r.find(g.s,j))break;
   if(j==3&&bones!=null){bones.discard();bones=null;}
   g.all("§b"+BUBBLES[j]);update();break;
  }
 }
 void grandpa(){
  var r=a();var s=g.s;
  if(s.stage==TALE){
   Actor man=actor(12,at(-1044,66,458),true);
   if(man==null)return;
   if(g.tick%7==0)man.getNavigation().startMovingTo(OLD.getX()+.5,OLD.getY(),OLD.getZ()+.5,.87);
   var p=g.nearest(BEACHPOINT,10);if(p==null)return;
   if(++r.elapsed>130||man.squaredDistanceTo(Vec3d.ofCenter(OLD))<3){
    if(r.elapsed>130)man.refreshPositionAndAngles(-1052.5,65,461.5,0,0);
    man.face(p.getX()-man.getX(),p.getZ()-man.getZ());g.talk(p);
   }
  }else actor(12,OLD,false);
 }
 void tick(){
  if(!g.s.late()||g.s.line>=0)return;
  Arrays.fill(keep,false);var s=g.s;var r=a();
  if(jobOpen()){
   actor(5,STACK.add(2,0,2),false);actor(21,DROP.add(2,0,2),false);
   for(var q:g.players())if(g.here(q)&&loaded(q)){
    q.setSprinting(false);if(q.hasVehicle())q.stopRiding();
    if(g.tick%12==0)q.sendMessage(Text.literal("§6Мешок · разгрузка 02  §f"+(int)Math.sqrt(q.squaredDistanceTo(Vec3d.ofCenter(DROP)))+" м"),true);
   }
  }
  switch(s.stage){
   case PUMP->{if(r.best(s)>=15){s.stage=GATE;note("Аким","Пятнадцать есть. Я жду тебя у 70-й!");update();}}
   case FRIENDS->crew();
   case RALLY,RUMBLE->field();
   case EVAC->rescue();
   case LOSS->actor(0,PITCH,false);
   case COACH,BOX->actor(6,TRAINER,false);
   case LEADS->{int i=r.lead==0?0:4;actor(i,FRIEND[i],false);}
   case RIVAL,BOUT,NEXT->ladder();
   case BEACH,FINALE->{var p=g.nearest(akim(),4);if(p!=null&&g.npc[0]!=null&&p.canSee(g.npc[0])&&!p.hasVehicle())g.talk(p);}
   case TALE,ASSEMBLE,REVEAL,GASSIA->grandpa();
   case SEARCH_WATER->{grandpa();water();}
   default->{}
  }
  for(int i=0;i<actors.length;i++)if(!keep[i])remove(i);
 }
}
