package ru.gmr;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.text.Text;
import net.minecraft.particle.ParticleTypes;
import static ru.gmr.Game.at;
import static ru.gmr.Story.Stage.*;

final class Favors {
 final Game g;Favors(Game game){g=game;}
 static final String[] TITLE={"После тренировки","Проводи до остановки","Круг на время","Бумажный пакет","Три скамейки"};
 static final String[] ASK={"Проверишь двор? У скамеек остались вещи после тренировки.","На углу нашего ждут. Проводишь его до остановки?","Сгоняй до площадки и обратно. Быстрее, чем я, сможешь?","Выручишь? Сходи за потерянным пакетом и принеси сюда.","Проверь, пожалуйста, три скамейки по дороге к парку."};
 static final String[] NAME={"Быдло ГМР","Быдло ГМР","Быдло ГМР","Лида","Нина"};
 static final BlockPos[] HOME={at(27,77,-15),at(-229,79,308),at(9,78,359),at(-251,77,555),at(-11,78,-9)};
 static final BlockPos[][] STEPS={
  {at(5,78,-2),at(-5,78,-2)},
  {at(-225,79,301),at(-245,78,239)},
  {at(30,78,397)},
  {at(-242,78,588)},
  {at(-18,78,-12),at(-5,78,-2),at(5,78,-2)}
 };
 static final int[] REP={5,9,7,5,6};
 Actor[] folk=new Actor[2];Actor friend;
 void clear(){for(var n:folk)if(n!=null)n.discard();if(friend!=null)friend.discard();friend=null;}
 int index(Actor a){
  if(a==folk[0])return 3;if(a==folk[1])return 4;
  if(a.group<0)return -1;
  int j=switch(a.group){case 0->0;case 7->1;case 5->2;default->-1;};
  if(j>=0)for(var seat:g.yard.spots)if(seat.person==a&&seat.pos.equals(HOME[j]))return j;
  return -1;
 }
 boolean possible(){
  return g.s.stage.ordinal()>=SCHOOL.ordinal()&&switch(g.s.stage){case FIGHT,FOUND,ESCAPE,DUEL,LESSON,TEAM,RUMBLE,EVAC,BOUT,TALE,SEARCH_WATER,ASSEMBLE->false;default->true;};
 }
 boolean active(){return g.s.favor>=0&&possible()&&g.s.line<0;}
 boolean done(){return g.s.leg>=STEPS[g.s.favor].length;}
 BlockPos target(){return done()?HOME[g.s.favor]:STEPS[g.s.favor][g.s.leg];}
 String goal(){
  int i=g.s.favor;
  return "✦ "+TITLE[i]+" · "+(done()?"вернись, ПКМ":i==1?g.s.leg==0?"найди парня":"иди вместе":(g.s.leg+1)+" / "+STEPS[i].length)+(i==2?" · "+(g.s.left+19)/20+" с":"");
 }
 void changed(){g.save();g.syncAll();}
 void cancel(){g.s.favor=-1;g.s.leg=g.s.left=0;if(friend!=null)friend.discard();friend=null;changed();}
 boolean interact(ServerPlayerEntity p,Actor a){
  int i=index(a);
  if(i<0||!possible()||!p.canSee(a)||g.encounters.active.containsKey(a.group))return false;
  if(g.s.favor==-1){
   long delay=g.s.favorAt.getOrDefault(i,0L)-g.w.getTime();
   if(delay>0){g.msg(p,"Вернись через "+((delay+19)/20)+" с.");return true;}
   g.s.favor=i;g.s.leg=0;g.s.left=720;
   Lines.say(g,a,NAME[i],ASK[i]);g.all("§6✦ "+TITLE[i]+" §f· +"+g.s.prestige(REP[i])+" респекта. Отказаться — /gmr cancel");
   for(var q:g.players())g.s.phone.get(g.id(q)).note(NAME[i],ASK[i]);
   changed();return true;
  }
  if(i!=g.s.favor||!done()){
   g.msg(p,"В работе · "+goal()+"  /gmr cancel");return true;
  }
  reward(p,a);return true;
 }
 void reward(ServerPlayerEntity p,Actor a){
  if(!active()||!done())return;
  int i=g.s.favor;
  int cash=145+REP[i]*20;
  cash=g.s.credit(g.id(p),cash);g.skills.team(70);int old=g.s.respect;g.s.grantRespect(REP[i]);
  g.s.favorAt.put(i,g.w.getTime()+6000);
  Lines.say(g,a,NAME[i],i<3?"Держи, заработал. И респект от наших.":"Спасибо, теперь я спокойна. Держи за помощь.");
  g.all("§a"+TITLE[i]+" · +"+(g.s.respect-old)+" респекта · +"+cash+" ₽ на команду");
  cancel();
 }
 void tick(){
  if(g.tick%10==0){
   for(int i=0;i<2;i++){
    var pos=HOME[i+3];var p=g.nearest(pos,80);var n=folk[i];
    if(p==null||!g.w.isChunkLoaded(pos)){if(n!=null)n.discard();folk[i]=null;continue;}
    if(n==null||n.isRemoved())n=folk[i]=Gmr.spawn(g.w,9+i,pos.getX()+.5,pos.getY(),pos.getZ()+.5);
    if(n!=null){n.setAiDisabled(true);n.setCustomName(Text.literal("§6✦ §f"+NAME[i+3]+" · Житель ГМР"));n.face(p.getX()-n.getX(),p.getZ()-n.getZ());}
   }
   for(var x:g.yard.spots)if(x.person!=null&&index(x.person)>=0&&!g.encounters.active.containsKey(x.group))x.person.setCustomName(Text.literal("§6✦ §fБыдло ГМР"));
  }
  if(!active())return;
  int i=g.s.favor;BlockPos b=target();
  if(i==2&&--g.s.left<=0){g.all("Время вышло. Можно попробовать ещё раз.");cancel();return;}
  if(i==1&&!done()){
   BlockPos start=STEPS[1][0];var p=g.nearest(start,110);
   if(p!=null&&(friend==null||friend.isRemoved())){
    Vec3d spot=g.s.leg==0?Vec3d.ofBottomCenter(start):p.getPos();
    if(g.w.isChunkLoaded(BlockPos.ofFloored(spot)))friend=Gmr.spawn(g.w,7,spot.x,spot.y,spot.z);
    if(friend!=null)friend.setCustomName(Text.literal("§6✦ §fСемён"));
   }
   if(g.s.leg==1&&friend!=null&&g.tick%8==0){
    var near=g.nearest(friend.getBlockPos(),20);
    if(near!=null&&near.squaredDistanceTo(friend)>4)friend.getNavigation().startMovingTo(near,1.22);
    if(near==null&&p.squaredDistanceTo(friend)>21*21&&!p.hasVehicle()&&p.isOnGround()){
     friend.requestTeleport(p.getX(),p.getY(),p.getZ());g.msg(p,"Семён догнал тебя. Дальше идите вместе.");
    }
   }
  }
  if(done()||g.tick%4!=0)return;
  var point=Vec3d.ofBottomCenter(b);
  g.w.spawnParticles(ParticleTypes.HAPPY_VILLAGER,point.x,point.y+.57,point.z,4,.37,.22,.37,0);
  for(var p:g.players())if(!p.hasVehicle()&&!g.encounters.down(p)&&g.close(p,b,3.8)){
   if(i==1&&(friend==null||friend.squaredDistanceTo(point)>64)){g.msg(p,"Подожди Семёна. Если отстал, вернись за ним.");return;}
   g.chapter.whistle(b);g.s.leg++;
   if(i==1&&done()){friend.discard();friend=null;}
   changed();return;
  }
 }
}
