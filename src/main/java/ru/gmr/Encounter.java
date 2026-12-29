package ru.gmr;
import java.util.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import static ru.gmr.StreetRules.*;

final class Encounter {
 final Game g;
 final Map<String,Gaze> watching=new HashMap<>();
 final Map<String,Vec3d> anchors=new HashMap<>();
 final Map<Integer,Chase> active=new HashMap<>();
 final Map<Integer,Integer> recover=new HashMap<>();
 final Map<Integer,Integer> stamina=new HashMap<>();
 record Chase(UUID target,int expires){}
 Encounter(Game world){g=world;}
 long now(){return System.currentTimeMillis();}
 boolean down(ServerPlayerEntity p){return g.s.street.down(g.id(p),now());}
 boolean immune(ServerPlayerEntity p){return g.s.street.safe(g.id(p),now());}
 Map<String,Integer> visible(){
  var map=new HashMap<String,Integer>();long t=now();
  for(ServerPlayerEntity p:g.players()){
   int left=g.s.street.remaining(g.id(p),t);
   if(left>0)map.put(g.id(p),left);
  }
  return map;
 }
 void splash(net.minecraft.entity.Entity entity){
  var packet=new Gmr.Splash(entity.getId(),g.w.random.nextInt());
  for(var q:g.players())if(g.here(q)&&q.squaredDistanceTo(entity)<48*48&&net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.canSend(q,Gmr.Splash.ID))
   net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(q,packet);
 }
 void impact(ServerPlayerEntity p,Actor a,int points,boolean finalHit){
  var away=new Vec3d(a.getX()-p.getX(),0,a.getZ()-p.getZ());
  if(away.horizontalLengthSquared()<1e-4)away=Vec3d.fromPolar(0,p.getYaw());
  double amount=finalHit?.64:p.isSprinting()?.57:g.club(p.getMainHandStack())?.47:.36;
  var direction=away.normalize().multiply(amount);
  a.getNavigation().stop();a.stun=8;a.waitTicks=Math.max(12,a.waitTicks);
  a.setVelocity(direction.x,a.isOnGround()?.31:Math.min(.2,Math.max(0,a.getVelocity().y)),direction.z);
  a.velocityModified=true;
  g.w.sendEntityStatus(a,Actor.IMPACT);splash(a);
  g.w.spawnParticles(net.minecraft.particle.ParticleTypes.DAMAGE_INDICATOR,a.getX(),a.getY()+1.44,a.getZ(),Math.min(5,Math.max(1,points)),.19,.14,.19,.04);
  g.w.playSound(null,a.getX(),a.getY(),a.getZ(),points>3?net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_STRONG:net.minecraft.sound.SoundEvents.ENTITY_PLAYER_ATTACK_WEAK,net.minecraft.sound.SoundCategory.PLAYERS,.84f,.92f+g.w.random.nextFloat()*.16f);
 }
 boolean hit(ServerPlayerEntity p,Actor a,float points){
  if(immune(p)||!g.here(p)||g.s.line>=0||p.isCreative())return false;
  if(p.hurtTime>0)return false;
  points=g.skills.defense(p,a,points);if(points<=0)return false;
  boolean low=p.getHealth()<=points+1;
  var cause=g.w.getDifficulty()==net.minecraft.world.Difficulty.PEACEFUL?g.w.getDamageSources().generic():g.w.getDamageSources().mobAttack(a);
  float old=p.getHealth();
  if(old>1){
   float dmg=Math.min(points,old-1);
   if(!p.damage(cause,dmg))return false;
   splash(p);
   var d=p.getPos().subtract(a.getPos()).multiply(1,0,1).normalize();
   p.setVelocity(d.x*.39,p.isOnGround()?.26:.15,d.z*.39);p.velocityModified=true;
   if(p.getHealth()>1.01f||!low)return false;
  }
  if(!g.s.street.knockout(g.id(p),now()))return false;
  g.s.respect=Math.max(-100,g.s.respect-5);g.cancel(p);p.stopRiding();p.stopUsingItem();
  p.setHealth(1);p.setVelocity(Vec3d.ZERO);p.velocityModified=true;
  watching.remove(g.id(p));anchors.put(g.id(p),p.getPos());
  g.all("§c"+p.getName().getString()+" без сознания на 10 секунд. §fРеспект команды "+g.s.respect+"/100.");
  g.save();g.syncAll();return true;
 }
 void protect(ServerPlayerEntity p){
  String key=g.id(p);
  if(down(p)){
   Vec3d spot=anchors.computeIfAbsent(key,k->p.getPos());
   if(p.squaredDistanceTo(spot)>.016)p.requestTeleport(spot.x,spot.y,spot.z);
   p.setVelocity(Vec3d.ZERO);p.velocityModified=true;p.fallDistance=0;p.setAir(p.getMaxAir());
   p.setSprinting(false);p.stopUsingItem();
  }else if(anchors.remove(key)!=null||g.s.street.downUntil.containsKey(key)){
   g.s.street.downUntil.remove(key);p.setHealth(Math.max(p.getHealth(),3f));g.save();
   if(!g.island.training(p))g.msg(p,"Ты пришёл в себя. Есть 12 секунд, чтобы уйти.");g.syncAll();
  }
 }
 void provoke(ServerPlayerEntity p,int group){
  if(g.island.protectedScene(p)||g.chapter.busy()||active.containsKey(group)||immune(p)||g.s.line>=0||p.isCreative())return;
  active.put(group,new Chase(p.getUuid(),g.tick+640));watching.remove(g.id(p));
  g.msg(p,g.s.strength(g.id(p))<MIN_POWER?"§cУходи! §fДля победы над компанией нужен уровень "+MIN_POWER+". Тренируйся в зале.":"§cКомпания разозлилась. §fМожешь отбиться или уйти от погони.");
  for(var seat:g.yard.spots)if(seat.person!=null&&seat.group==group){
   var a=seat.person;a.setAiDisabled(false);a.waitTicks=9+g.w.random.nextInt(9);stamina.put(a.getId(),RIVAL_HP);
  }
 }
 void look(ServerPlayerEntity p){
  String id=g.id(p);
  if(!g.here(p)||g.island.protectedScene(p)||immune(p)||g.s.line>=0||p.isCreative()||g.district.open.containsKey(p.getUuid())||active.values().stream().anyMatch(v->v.target.equals(p.getUuid()))){
   watching.remove(id);return;
  }
  var ray=p.getRotationVec(1f);var eye=p.getEyePos();double nearest=10;int group=-1;
  for(var s:g.yard.spots){
   var a=s.person;if(a==null||a.isRemoved()||active.containsKey(s.group)||g.tick<recover.getOrDefault(s.group,0))continue;
   if(g.favors.index(a)==g.s.favor&&g.s.favor>=0)continue;
   Vec3d d=a.getPos().add(0,1.04,0).subtract(eye);
   double len=d.length();if(len>nearest||len<.5)continue;
   double proj=d.dotProduct(ray);if(proj<=0)continue;
   Vec3d off=d.subtract(ray.multiply(proj));
   if(Math.hypot(off.x,off.z)>.41||Math.abs(off.y)>.94||!p.canSee(a))continue;
   nearest=len;group=s.group;
  }
  int n=watching.computeIfAbsent(id,k->new Gaze()).advance(group);
  if(n>=START)provoke(p,group);
  else if(n>=NOTICE&&n%10==0)p.sendMessage(Text.literal("§6Чего уставился? §fОтведи взгляд!"),true);
 }
 void defend(ServerPlayerEntity p,Actor a){
  if(!g.here(p)||immune(p)||p.isCreative()||p.isSpectator()||g.s.line>=0||p.squaredDistanceTo(a)>14||!p.canSee(a)||g.tick<g.attackAt.getOrDefault(p.getUuid(),0)||g.tick<recover.getOrDefault(a.group,0))return;
  provoke(p,a.group);if(!active.containsKey(a.group)||stamina.getOrDefault(a.getId(),0)<=0)return;
  g.attackAt.put(p.getUuid(),g.tick+g.skills.delay(p));
  int power=g.s.strength(g.id(p));
  int hp=g.skills.streetHp(p,stamina.get(a.getId()),g.s.punch(g.id(p)));
  int loss=stamina.get(a.getId())-hp;
  if(loss==0){
   p.sendMessage(Text.literal("§eСоперник блокирует удары · Уровень "+power+" / "+MIN_POWER),true);
   return;
  }
  stamina.put(a.getId(),hp);impact(p,a,loss,hp==0);
  p.sendMessage(Text.literal("§c−"+loss+" §f· Соперник  "+hp+" / "+RIVAL_HP),true);
  if(hp==0){g.skills.team(50);g.save();a.getNavigation().stop();a.setSneaking(true);g.msg(p,"Один отступил.");}
 }
 void tick(){
  for(var p:g.players()){protect(p);look(p);}
  for(var it=active.entrySet().iterator();it.hasNext();){
   var e=it.next();int group=e.getKey();Chase c=e.getValue();var p=g.server.getPlayerManager().getPlayer(c.target);
   boolean chasing=p!=null&&g.here(p)&&!g.island.protectedScene(p)&&!immune(p)&&g.tick<c.expires&&g.s.line<0;int left=0;
   for(var seat:g.yard.spots)if(seat.group==group&&seat.person!=null){
    Actor a=seat.person;if(a.isRemoved()||stamina.getOrDefault(a.getId(),0)<=0||!chasing)continue;
    if(!g.close(p,seat.pos,27)||p.squaredDistanceTo(a)>26*26)continue;
    boolean slow=g.chapter.slow(p);left++;a.getLookControl().lookAt(p,40,45);if(a.waitTicks>0&&(!slow||Arc.step(g.tick)))a.waitTicks--;
    if(a.stun>0||g.combat.cast(a,p,g.yard.spots.indexOf(seat),-1))continue;
    if(g.tick%7==0)a.getNavigation().startMovingTo(p,slow?.721:1.03);
    if(a.waitTicks==0&&p.squaredDistanceTo(a)<4.4&&a.canSee(p)&&!immune(p)){
     a.waitTicks=30+g.w.random.nextInt(8);a.swingHand(Hand.MAIN_HAND,true);
     hit(p,a,incoming(g.s.strength(g.id(p))));
    }
   }
   if(left==0){
    it.remove();recover.put(group,g.tick+450);
    for(var seat:g.yard.spots)if(seat.group==group&&seat.person!=null){
     var a=seat.person;a.setSneaking(false);a.getNavigation().stop();stamina.remove(a.getId());
    }
   }
  }
  if(g.tick%20==0)for(var seat:g.yard.spots){
   var a=seat.person;
   if(a==null||active.containsKey(seat.group)||a.isAiDisabled())continue;
   Vec3d pos=Vec3d.ofBottomCenter(seat.pos);
   if(a.squaredDistanceTo(pos)<.64){a.getNavigation().stop();a.setAiDisabled(true);}
   else a.getNavigation().startMovingTo(pos.x,pos.y,pos.z,1);
  }
 }
 void reset(){watching.clear();active.clear();stamina.clear();anchors.clear();recover.clear();
  for(var seat:g.yard.spots)if(seat.person!=null){seat.person.discard();seat.person=null;}
 }
}
