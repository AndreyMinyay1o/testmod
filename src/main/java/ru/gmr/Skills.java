package ru.gmr;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.entity.effect.*;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.*;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import net.minecraft.text.Text;
import static ru.gmr.Story.Stage.*;
import static ru.gmr.SkillBook.*;

final class Skills {
 final Game g;
 Skills(Game game){g=game;}
 static class Boost {int parry,dodge,guard,reflect,rush,cover;}
 final Map<UUID,Boost> buffs=new HashMap<>();
 final Map<Actor,Integer> silence=new HashMap<>(),blind=new HashMap<>();
 record Action(ServerPlayerEntity user,int due,Runnable effect){}
 final List<Action> actions=new ArrayList<>();
 Boost buff(ServerPlayerEntity p){return buffs.computeIfAbsent(p.getUuid(),k->new Boost());}
 void clear(){buffs.clear();silence.clear();blind.clear();actions.clear();}
 void after(ServerPlayerEntity p,int t,Runnable job){actions.add(new Action(p,g.tick+t,job));}
 void tick(){
  silence.entrySet().removeIf(e->e.getKey().isRemoved()||e.getValue()<=g.tick);
  blind.entrySet().removeIf(e->e.getKey().isRemoved()||e.getValue()<=g.tick);
  if(g.tick%200==0)buffs.keySet().removeIf(k->g.server.getPlayerManager().getPlayer(k)==null);
  for(var a:List.copyOf(actions)){
   var p=a.user;
   if(!g.here(p)||p.isRemoved()||p.hasVehicle()||g.encounters.down(p)||g.s.line>=0){actions.remove(a);continue;}
   if(a.due<=g.tick&&actions.remove(a))a.effect.run();
  }
 }
 void team(int xp){for(var p:g.players())if(g.here(p))award(p,xp);}
 void award(ServerPlayerEntity p,int xp){
  String key=g.id(p);int before=g.s.strength(key),prior=g.s.book(key).xp;
  if(g.s.earnXP(key,xp)>0)level(p,before,prior);
 }
 void level(ServerPlayerEntity p,int before,int prior){
  String u=g.id(p);int lv=g.s.strength(u),n=lv-before,xp=g.s.book(u).xp;
  String info="§b+"+(n*100+xp-prior)+" опыта";
  if(n>0){
   g.bonus(p);g.msg(p,info+"   §6Уровень "+lv+"   §e+"+n+" очк. навыков  §f[K]");
   g.w.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_PLAYER_LEVELUP,SoundCategory.PLAYERS,.55f,1.22f);
   g.w.spawnParticles(ParticleTypes.HAPPY_VILLAGER,p.getX(),p.getY()+1,p.getZ(),16,.4,.6,.4,.01);
  }else p.sendMessage(Text.literal(info+" §7· "+xp+" / 100"),true);
 }
 View view(ServerPlayerEntity p){
  String u=g.id(p);var b=g.s.book(u);
  boolean fight=g.here(p)&&g.s.line<0&&(g.s.stage==BOUT||g.s.stage==FIGHT||g.s.stage==RUMBLE||g.s.stage==TEAM||!g.encounters.active.isEmpty())&&!near(p,p.getPos(),16).isEmpty();
  return b.view(g.s.strength(u),g.w.getTime(),fight);
 }
 int delay(ServerPlayerEntity p){return buff(p).rush>g.tick?6:10;}
 boolean sealed(Actor n){return silence.containsKey(n)||blind.containsKey(n);}
 float defense(ServerPlayerEntity p,Actor a,float damage){
  var b=buff(p);
  if(b.dodge>g.tick||blind.containsKey(a))return 0;
  if(b.parry>g.tick&&foe(p,a)&&p.squaredDistanceTo(a)<=25){
   b.parry=0;stop(a,13);attack(p,a,1.65);g.combat.pulse(p.getPos(),1.1,18,false);return 0;
  }
  if(b.reflect>g.tick&&foe(p,a)){
   b.reflect=0;attack(p,a,.75);damage*=.55f;
  }
  if(b.guard>g.tick)damage*=.25f;
  if(b.cover>g.tick)damage*=.55f;
  return damage*(1-.02f*g.s.book(g.id(p)).ranks[4]);
 }
 int streetHp(ServerPlayerEntity p,int hp,int points){
  int min=g.s.strength(g.id(p))<StreetRules.MIN_POWER?Math.min(hp,StreetRules.RIVAL_HP/2):0;
  return Math.max(min,hp-points);
 }
 int index(Actor n,Actor[] seats){for(int i=0;i<seats.length;i++)if(n==seats[i])return i;return -1;}
 boolean foe(ServerPlayerEntity p,Actor n){
  if(n==null||n.isRemoved()||!n.isAlive()||n.getWorld()!=g.w||g.s.line>=0)return false;
  var s=g.s;var a=s.arc;int i=n.style();
  if(n.group>=0)return g.encounters.active.containsKey(n.group)&&g.encounters.stamina.getOrDefault(n.getId(),0)>0;
  if(s.stage==FIGHT)return i>=2&&i<=5&&g.npc[i]==n&&s.hp[i-2]>0;
  if(s.stage==TEAM){int j=index(n,g.island.foes);return j>=0&&s.rivals[j]>0&&g.close(p,IslandRun.PARK,23);}
  if(s.stage==BOUT)return i==107+a.ladder&&n==g.chapter.actors[i-100]&&a.enemy>0&&g.close(p,Chapter.ARENA[a.ladder],16);
  return s.stage==RUMBLE&&a.elapsed<580&&i>=113&&i<=120&&n==g.chapter.actors[i-100]&&a.away[i-113]>0&&g.close(p,Chapter.PITCH,20);
 }
 List<Actor> near(ServerPlayerEntity p,Vec3d at,double r){
  return g.w.getEntitiesByClass(Actor.class,new Box(at,at).expand(r),n->foe(p,n)&&n.squaredDistanceTo(at)<=r*r&&p.canSee(n));
 }
 Actor aim(ServerPlayerEntity p,double range){
  var look=p.getRotationVec(1f);double score=.46;Actor best=null;
  for(Actor n:near(p,p.getPos(),range)){
   var to=n.getEyePos().subtract(p.getEyePos());double k=to.normalize().dotProduct(look)-.018*to.length();
   if(k>score){score=k;best=n;}
  }
  return best;
 }
 void stop(Actor n,int ticks){
  var w=g.combat.states.get(n);
  if(w!=null){w.running=false;w.lock=g.tick+ticks;w.bonus=w.lock+6;w.next=Math.max(w.next,w.lock+17);}
  n.getNavigation().stop();n.stun=Math.max(ticks,n.stun);
 }
 boolean hurt(Actor n){
  if(n.group>=0)return g.encounters.stamina.getOrDefault(n.getId(),0)<=30;
  int i=n.style();if(i>=113)return g.s.arc.away[i-113]<=10;
  if(i>=107)return g.s.arc.enemy*2<=Arc.HEALTH[i-107];
  if(i>=2&&i<=5)return g.s.hp[i-2]<=7;
  int j=index(n,g.island.foes);return j>=0&&g.s.rivals[j]<=30;
 }
 void attack(ServerPlayerEntity p,Actor n,double scale){
  if(!foe(p,n)||!p.canSee(n)||p.squaredDistanceTo(n)>256)return;
  var s=g.s;var a=s.arc;
  int power=n.group<0&&s.stage==FIGHT?0:Math.max(1,(int)Math.round(scale*s.punch(g.id(p)))),i=n.style(),loss=0,xp=0;
  boolean out=false,boss=false;
  if(n.group>=0){
   int old=g.encounters.stamina.get(n.getId()),hp=streetHp(p,old,power);
   loss=old-hp;g.encounters.stamina.put(n.getId(),hp);out=hp==0;xp=50;
   if(loss==0)g.msg(p,"Защита соперника · нужен уровень 24.");
  }else if(s.stage==FIGHT){
   if(!g.club(p.getMainHandStack()))return;
   int j=i-2,old=s.hp[j];if(!s.hit(j,Math.min(5,Math.max(1,(int)Math.round(scale*3)))))return;
   loss=old-s.hp[j];out=s.hp[j]==0;xp=35;
   if(s.stage==RETURN)g.all("§a+"+s.lastSchool+" респекта §f· возвращайся к Акиму.");
  }else if(s.stage==BOUT){
   int dmg=g.combat.damage(n,power,p);if(dmg<=0)return;
   boss=true;loss=a.strike(s,dmg);out=a.enemy==0;xp=125;
   if(out)g.all("§aРаунд за вами. §fПКМ · выслушай соперника.");
  }else if(s.stage==RUMBLE){
   int j=i-113;loss=Math.min(a.away[j],power);a.away[j]-=loss;out=a.away[j]==0;xp=15;
  }else if(s.stage==TEAM){
   int j=index(n,g.island.foes);loss=s.jointHit(j,4*(power-1),false);out=s.rivals[j]==0;
   if(loss>0)g.island.result(j);
  }
  if(loss<=0)return;
  g.encounters.impact(p,n,loss,out);
  if(out){n.setSneaking(true);g.combat.states.remove(n);if(xp>0)team(xp);}
  else if(boss){n.stun=2;n.waitTicks=Math.min(9,n.waitTicks);}
  g.save();if(out)g.syncAll();
 }
 void propel(net.minecraft.entity.Entity e,Vec3d d,double x,double y){
  e.setVelocity(d.multiply(1,0,1).normalize().multiply(x).add(0,y,0));e.velocityModified=true;
 }
 void wave(ServerPlayerEntity p,double range,double scale,int stun,double push){
  g.combat.pulse(p.getPos(),range,42,false);
  for(Actor n:near(p,p.getPos(),range)){
   attack(p,n,scale);
   if(stun>0)stop(n,stun);
   if(push>0)propel(n,n.getPos().subtract(p.getPos()),push,.29);
  }
 }
 void action(ServerPlayerEntity p,String cmd){
  String[] q=cmd.split(" ");if(q.length<3||q.length>4)return;
  var b=g.s.book(g.id(p));int level=g.s.strength(g.id(p));long now=g.w.getTime();
  try{
   int k=Integer.parseInt(q[2]);
   switch(q[1]){
    case "learn" -> {
     if(!b.learn(k,level))return;g.bonus(p);
     g.w.playSound(null,p.getBlockPos(),SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP,SoundCategory.PLAYERS,.65f,1.45f);
    }
    case "bind" -> {if(q.length!=4||!b.bind(k,Integer.parseInt(q[3])))return;}
    case "use" -> {
     if(k<0||k>=3||p.hasVehicle()||b.gate>now||p.isCreative())return;
     int i=b.bars[k];if(!has(b.mask,i))return;
     if(b.ends[i]>now){p.sendMessage(Text.literal("§7"+NAMES[i]+" · "+((b.ends[i]-now+19)/20)+" с"),true);return;}
     if(!cast(p,i))return;
     b.used(i,now);
     Lines.play(g,p.getEyePos(),p.getName().getString(),NAMES[i]+"!",true,"talk.g"+(300+i));
     p.swingHand(Hand.MAIN_HAND,true);g.combat.pulse(p.getPos(),.66,12,false);
    }
    default -> {return;}
   }
  }catch(NumberFormatException e){return;}
  g.save();g.sync(p);
 }
 boolean cast(ServerPlayerEntity p,int i){
  var b=buff(p);var at=p.getPos();var dir=Vec3d.fromPolar(0,p.getYaw());var left=new Vec3d(dir.z,0,-dir.x);
  boolean target=switch(i){case 0,1,2,5,7,13,17,20,21,23,25,27,28->true;default->false;};
  double range=switch(i){case 20,21,27,28->11;case 17,25,13->7;default->4;};
  var n=target?aim(p,range):null;
  if(target&&n==null){p.sendMessage(Text.literal("§7Наведи прицел на противника · до "+(int)range+" м"),true);return false;}
  if(g.s.stage==FIGHT&&!g.club(p.getMainHandStack())&&i!=10&&i!=11&&i!=15){
   p.sendMessage(Text.literal("§eСначала возьми палку Акима"),true);return false;
  }
  switch(i){
   case 0 -> {attack(p,n,.85);after(p,5,()->{if(p.squaredDistanceTo(n)<25){p.swingHand(Hand.MAIN_HAND,true);attack(p,n,1.05);}});}
   case 1 -> {attack(p,n,.77);stop(n,22);n.setVelocity(Vec3d.ZERO);}
   case 2 -> {attack(p,n,1.15);propel(n,n.getPos().subtract(at),1.27,.28);}
   case 3 -> b.parry=g.tick+20;
   case 4 -> wave(p,4,1,0,0);
   case 5 -> {g.combat.line(p.getEyePos(),n.getPos(),false);after(p,11,()->{if(p.squaredDistanceTo(n)<=20){p.swingHand(Hand.MAIN_HAND,true);attack(p,n,2.4);}});}
   case 6 -> {
    propel(p,dir,1.33,.16);Set<Actor> hit=new HashSet<>();
    for(int t=1;t<=9;t+=2)after(p,t,()->{
     g.combat.pulse(p.getPos(),1.1,10,false);
     for(var a:near(p,p.getPos(),2.1))if(hit.add(a)){attack(p,a,1.12);stop(a,14);propel(a,dir,.64,.32);}
    });
   }
   case 7 -> {stop(n,12);attack(p,n,1.52);stop(n,13);}
   case 8 -> b.rush=g.tick+100;
   case 9 -> {g.combat.pulse(at,4.6,58,false);for(var a:near(p,at,4.6))attack(p,a,hurt(a)?2.4:1.2);}
   case 10 -> propel(p,dir,-.9,.25);
   case 11 -> {propel(p,dir,.97,.12);b.dodge=g.tick+9;}
   case 12 -> {
    if(!p.isOnGround()){p.sendMessage(Text.literal("§7Встань на землю"),true);return false;}
    propel(p,dir,.48,.58);after(p,6,()->land(p,29));
   }
   case 13 -> {propel(p,left,.74,.15);stop(n,16);}
   case 14 -> {propel(p,left,-.78,.13);after(p,6,()->wave(p,2.9,1.08,0,0));}
   case 15 -> p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED,80,1,false,true));
   case 16 -> {wave(p,3.8,.65,0,1.01);propel(p,dir,-.77,.21);}
   case 17 -> {propel(p,n.getPos().subtract(at),Math.min(1.3,p.distanceTo(n)*.21),.13);b.dodge=g.tick+13;}
   case 18 -> wave(p,3.3,.8,28,0);
   case 19 -> {
    for(int t=0;t<80;t+=5)after(p,t,()->{
     g.combat.pulse(at,4.5,35,false);g.w.spawnParticles(ParticleTypes.SNOWFLAKE,at.x,at.y+.18,at.z,22,1.95,.09,1.95,.03);
     for(var a:near(p,at,4.5))a.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,10,3,false,false));
    });
   }
   case 20 -> {
    g.combat.line(p.getEyePos(),n.getEyePos(),false);stop(n,7);blind.put(n,g.tick+31);
    g.w.spawnParticles(ParticleTypes.SPIT,n.getX(),n.getEyeY(),n.getZ(),16,.13,.14,.12,.02);
   }
   case 21 -> {
    var mark=n.getPos();g.combat.line(p.getEyePos(),mark,false);
    g.combat.pulse(mark,1.96,24,false);after(p,7,()->{
     g.w.playSound(null,BlockPos.ofFloored(mark),SoundEvents.BLOCK_GLASS_BREAK,SoundCategory.PLAYERS,.8f,1.1f);
     g.combat.pulse(mark,1.96,32,false);
     for(var a:near(p,mark,1.96)){
      attack(p,a,.74);
      for(int t=18;t<=54;t+=18)after(p,t,()->attack(p,a,.25));
     }
    });
   }
   case 22 -> {
    g.combat.pulse(at,6,52,false);
    for(var q:g.players())if(g.here(q)&&q.squaredDistanceTo(p)<=36)buff(q).cover=g.tick+80;
   }
   case 23 -> {
    Set<Actor> chain=new HashSet<>();Actor a=n;
    for(int j=0;j<3&&a!=null;j++){
     chain.add(a);attack(p,a,1.22-.21*j);Actor prev=a;
     a=near(p,prev.getPos(),4.3).stream().filter(e->!chain.contains(e)&&prev.canSee(e)).min(Comparator.comparingDouble(e->e.squaredDistanceTo(prev))).orElse(null);
     if(a!=null)g.combat.line(prev.getEyePos(),a.getEyePos(),false);
    }
   }
   case 24 -> b.guard=g.tick+40;
   case 25 -> {stop(n,22);propel(n,at.subtract(n.getPos()),Math.min(1.16,p.distanceTo(n)*.17),.12);}
   case 26 -> b.reflect=g.tick+45;
   case 27 -> {
    var w=g.combat.states.get(n);
    if(w==null||!w.running){p.sendMessage(Text.literal("§7Дождись замаха противника"),true);return false;}
    int m=w.move;stop(n,10);g.combat.line(p.getEyePos(),n.getEyePos(),false);
    switch(m){
     case 0 -> {attack(p,n,.9);for(int t=15;t<=45;t+=15)after(p,t,()->attack(p,n,.33));}
     case 1 -> {blind.put(n,g.tick+36);attack(p,n,.85);}
     case 2 -> {attack(p,n,1.25);stop(n,28);}
     case 3,4,8 -> {attack(p,n,1.35);propel(n,n.getPos().subtract(at),1.03,.22);b.dodge=g.tick+9;}
     case 5 -> {g.combat.pulse(n.getPos(),3.4,32,false);for(var a:near(p,n.getPos(),3.4))attack(p,a,1.25);}
     case 7 -> {b.guard=g.tick+38;attack(p,n,1.1);}
     case 9 -> {attack(p,n,.9);after(p,6,()->attack(p,n,.95));}
     default -> {b.parry=g.tick+20;attack(p,n,1.4);}
    }
   }
   case 28 -> {stop(n,6);silence.put(n,g.tick+100);g.combat.line(p.getEyePos(),n.getEyePos(),false);}
   case 29 -> {for(int j=1;j<=5;j++){int r=j;after(p,j,()->g.combat.pulse(at,r,36,false));}wave(p,5.3,1.45,17,1.27);}
   default -> {return false;}
  }
  return true;
 }
 void land(ServerPlayerEntity p,int left){
  if(p.isOnGround())wave(p,3.7,1.32,11,.54);
  else if(left>0)after(p,1,()->land(p,left-1));
 }
}
