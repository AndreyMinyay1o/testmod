package ru.gmr;
import java.util.*;
import net.minecraft.entity.boss.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.MovementType;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import static ru.gmr.Story.Stage.*;

/** Every strike has a fixed target, a wind-up, an active window and recovery. Server ticks only. */
final class Combat {
 final Game g;
 Combat(Game game){g=game;}
 static final String[] BASE={"Стеклянный дождь!","Плевок!","Подсечка!","Обманка!","Таран!","Разворот!","Отбой!","Заслон!","Наскок!","Двойка!","Встречный!"};
 static final String[] END={"В упор!","На сдачу!","По кругу!","Держи!","С рывка!","Из тени!","Вдогонку!","Навылет!","С разбега!","Без паузы!","На отходе!"};
 static final String[][] SUPER={
  {"Фальстарт!","Финишная прямая!","Догони!","Теперь быстрее!","Мимо!"},
  {"Рикошет!","Второй темп!","Размен!","Заберу ритм!","Ты сбился!"},
  {"Форсаж!","Вираж!","Отсечка!","Разгон!","Не тормози!"},
  {"Глухой блок!","Плечо!","Бетон!","Не пробьёшь!","Тяжёлый шаг!"},
  {"Чёрный лёд!","Пустой двор!","Последний звонок!","Здесь всё моё!","За конверт ответишь!"}
 };
 static final int[][] SHAPES={{3,4,8},{0,9,6},{4,5,8},{7,4,2},{1,0,5}};
 static final String[] CLUE={"уйди с линии","жди повтор","обойди сбоку","контратака после блока","следи за кольцом"};
 static final class Wind {
  int since,next,turn,move,mod,phase,wind,age,lock,bonus,echo,step,rest,boss=-1;
  double radius;
  Vec3d from,to,bullet;
  String title,tail;
  boolean running;
  final Set<UUID> grazed=new HashSet<>();
 }
 final Map<Actor,Wind> states=new HashMap<>();
 // Ticks of combat time. A group shares breathing room, even when it swaps targets.
 static final int GROUP_GAP=100, STATUS_GAP=260;
 record Telegraph(int start,UUID player,Vec3d origin,Vec3d target,int move){}
 final Deque<Telegraph> recent=new ArrayDeque<>();
 static int opening(int id,int boss){return boss>=0?60:80+10*Math.floorMod(id,5);}
 static int recovery(int id,int boss,int phase,int turn){
  if(boss>=0)return 180-20*phase;
  return 260+20*Math.floorMod(id*3+turn*2,5);
 }
 boolean crowded(Actor n,ServerPlayerEntity p,int move){
  for(var x:recent){
   int gap=move<=1 && x.move==move ? STATUS_GAP : GROUP_GAP;
   if(g.tick-x.start>=gap)continue;
   if(x.player.equals(p.getUuid())||p.squaredDistanceTo(x.target)<=20*20||n.squaredDistanceTo(x.origin)<=20*20)return true;
  }
  return false;
 }
 record Wound(Actor who,int time){}
 final Map<UUID,Wound> wounds=new HashMap<>();
 ServerBossBar bar;int shown=-1;
 void clear(){if(bar!=null)bar.clearPlayers();bar=null;shown=-1;states.clear();wounds.clear();recent.clear();}
 void tick(){
  while(!recent.isEmpty()&&g.tick-recent.peekFirst().start>=STATUS_GAP)recent.removeFirst();
  states.entrySet().removeIf(q->{
   Wind w=q.getValue();
   if(q.getKey().isRemoved())return true;
   // Do not resume a stale attack when sight or the target returns.
   if(w.running&&g.tick-w.since>20)w.running=false;
   return g.tick-w.since>50&&g.tick>=w.next;
  });
  if(g.s.stage!=BOUT&&bar!=null){bar.clearPlayers();bar=null;shown=-1;}
  for(var it=wounds.entrySet().iterator();it.hasNext();){
   var e=it.next();var p=g.server.getPlayerManager().getPlayer(e.getKey());var w=e.getValue();
   int t=g.tick-w.time;
   if(p==null||w.who.isRemoved()||t>65||g.s.line>=0||g.encounters.immune(p)||!g.here(p)||g.s.stage==NEXT||g.s.stage==EVAC){it.remove();continue;}
   if(t>0&&t%21==0){g.encounters.hit(p,w.who,.8f);p.sendMessage(Text.literal("§cКровотечение  ·  "+(3-t/21)+" с"),true);}
  }
 }
 void hud(Actor n,int k){
  int hp=g.s.arc.enemy,cap=Arc.HEALTH[k];int phase=hp*3<=cap?3:hp*3<=cap*2?2:1;
  if(bar==null||shown!=k){
   if(bar!=null)bar.clearPlayers();
   bar=new ServerBossBar(Text.literal(Arc.CAST[k+7]),BossBar.Color.RED,BossBar.Style.NOTCHED_10);shown=k;
  }
  for(var p:List.copyOf(bar.getPlayers()))if(!g.players().contains(p)||!g.close(p,Chapter.ARENA[k],24))bar.removePlayer(p);
  for(var p:g.players())if(g.close(p,Chapter.ARENA[k],24))bar.addPlayer(p);
  Wind w=states.get(n);
  String msg=w!=null&&w.running?w.title:w!=null&&w.bonus>g.tick?"§aОкно для удара":CLUE[k];
  bar.setName(Text.literal(Arc.CAST[7+k]+"   "+phase+"/3   "+hp+" / "+cap+"   §e"+msg));
  bar.setPercent(Math.clamp(hp/(float)cap,0f,1f));
  bar.setColor(phase==1?BossBar.Color.BLUE:phase==2?BossBar.Color.YELLOW:BossBar.Color.RED);
 }
 int damage(Actor a,int power,ServerPlayerEntity p){
  Wind w=states.get(a);if(w==null||w.boss<0)return power;
  int fighters=0;for(var q:g.players())if(g.close(q,Chapter.ARENA[w.boss],16)&&!g.encounters.down(q))fighters++;
  if(fighters>=2)power=Math.max(1,(power*2+1)/3);
  if(w.bonus>g.tick)return power+2;
  if(w.running&&w.move==7){
   if(w.age<w.wind-3){w.age=w.wind-3;w.to=p.getPos();}
   g.w.playSound(null,a.getBlockPos(),SoundEvents.ITEM_SHIELD_BLOCK,SoundCategory.PLAYERS,.8f,1.1f);
   return 0;
  }
  return w.running?Math.max(1,power-1):power;
 }
 void pulse(Vec3d v,double radius,int count,boolean warn){
  for(int j=0;j<count;j++){
   double a=6.2831853*j/count;
   g.w.spawnParticles(warn?ParticleTypes.FLAME:ParticleTypes.CRIT,v.x+Math.cos(a)*radius,v.y+.13,v.z+Math.sin(a)*radius,1,0,0,0,0);
  }
 }
 void line(Vec3d a,Vec3d b,boolean fire){
  int m=Math.min(34,Math.max(6,(int)(a.distanceTo(b)*3)));
  for(int i=0;i<=m;i++){
   var v=a.lerp(b,i/(double)m);g.w.spawnParticles(fire?ParticleTypes.FLAME:ParticleTypes.END_ROD,v.x,v.y+.16,v.z,1,0,0,0,.001);
  }
 }
 boolean cast(Actor n,ServerPlayerEntity p,int id,int boss){
  if(g.skills.sealed(n))return false;
  Wind w=states.computeIfAbsent(n,a->{var f=new Wind();f.next=g.tick+opening(id,boss);return f;});
  w.boss=boss;w.since=g.tick;
  if(w.lock>g.tick){n.getNavigation().stop();return true;}
  if(!w.running){
   if(g.tick<w.next||!n.canSee(p)||n.squaredDistanceTo(p)>144)return false;
   int phase=boss<0?1:g.s.arc.enemy*3<=Arc.HEALTH[boss]?3:g.s.arc.enemy*3<=Arc.HEALTH[boss]*2?2:1;
   int ix=w.turn%3;w.tail=null;w.mod=0;
   if(boss>=0){
    if(phase>w.phase&&w.phase>0){
     pulse(n.getPos(),2.3,36,true);Lines.say(g,n,n.getName().getString(),SUPER[boss][phase+1]);
     w.phase=phase;w.next=g.tick+21;return false;
    }
    w.move=SHAPES[boss][ix];w.title=SUPER[boss][ix];w.mod=boss+phase;
   }else if(w.turn%3==0){
    w.move=id%11;w.mod=(id/11)%11;w.title=BASE[w.move];w.tail=END[w.mod];
   }else{w.move=w.turn%3==1?1:4;w.title=BASE[w.move];}
   int m=w.move;
   if((m==2||m==5||m==7||m==9||m==10)&&n.squaredDistanceTo(p)>14)return false;
   if(crowded(n,p,m))return false;
   recent.addLast(new Telegraph(g.tick,p.getUuid(),n.getPos(),p.getPos(),m));
   w.rest=recovery(id,boss,phase,w.turn);
   // Reserve the cooldown even if a parry interrupts the wind-up.
   w.next=g.tick+w.rest;
   w.phase=phase;w.from=n.getPos();w.to=p.getPos();w.age=0;w.turn++;
   w.wind=boss>=0?24-3*phase+(m==4?3:0):w.tail==null?17:28+w.mod%4;
   w.radius=(m==2||m==5?3.15:m==0?1.98:m==1?1.24:m==7?2.54:1.75)+.065*w.mod;
   w.echo=(boss==1||boss==4&&phase==3||m==9||w.mod==6||w.mod==9)?(w.mod==9?10:15):0;
   w.running=true;w.grazed.clear();n.getNavigation().stop();n.face(w.to.x-n.getX(),w.to.z-n.getZ());
   Lines.say(g,n,n.getName().getString(),w.title);
   g.w.sendEntityStatus(n,(byte)(103+(m==0?0:m==1?1:m==7?2:m==2||m==5?3:4)));
   g.w.playSound(null,n.getBlockPos(),SoundEvents.BLOCK_NOTE_BLOCK_HAT.value(),SoundCategory.HOSTILE,1f,.72f);
  }
  n.getNavigation().stop();
  if(g.chapter.slow(p)&&!Arc.step(g.tick))return true;
  int t=++w.age,m=w.move;
  if(t==19&&w.tail!=null)Lines.say(g,n,n.getName().getString(),w.tail);
  boolean ranged=m<=1,run=m==3||m==4||m==8,spin=m==2||m==5||m==7;
  if(t<w.wind){
   if(m==3&&t==w.wind-9)w.to=p.getPos();
   if(w.mod==4&&t==w.wind-10&&m>1)n.move(MovementType.SELF,w.to.subtract(n.getPos()).multiply(1,0,1).normalize().multiply(.7));
   if(t%4==0){
    if(run)line(n.getPos(),w.to,true);
    else pulse(spin?n.getPos():w.to,w.radius,16,true);
   }
   if(t==w.wind-5)n.swingHand(Hand.MAIN_HAND,true);
   return true;
  }
  int active=t-w.wind;
  if(active==0){
   n.swingHand(Hand.MAIN_HAND,true);
   w.from=n.getPos();w.bullet=n.getEyePos();
   w.step=ranged?Math.clamp((int)(w.from.distanceTo(w.to)*1.45),6,16):run?7:1;
   if(m==5||m==2)g.w.sendEntityStatus(n,(byte)108);
   if(m==8)n.setVelocity(0,.29,0);
  }
  if(active<w.step){
   if(ranged){
    double f=(active+1.0)/w.step;Vec3d next=w.from.add(0,1.55,0).lerp(w.to.add(0,m==0?.23:1.3,0),f).add(0,m==0?5*f*(1-f):0,0);
    var ray=g.w.raycast(new RaycastContext(w.bullet,next,RaycastContext.ShapeType.COLLIDER,RaycastContext.FluidHandling.NONE,n));
    if(ray.getType()!=net.minecraft.util.hit.HitResult.Type.MISS){finish(w,n);return true;}
    w.bullet=next;
    if(m==0)g.w.spawnParticles(new net.minecraft.particle.ItemStackParticleEffect(ParticleTypes.ITEM,new net.minecraft.item.ItemStack(net.minecraft.item.Items.GLASS_BOTTLE)),next.x,next.y,next.z,7,.035,.035,.035,.005);
    else g.w.spawnParticles(ParticleTypes.SPIT,next.x,next.y,next.z,5,.05,.05,.05,.018);
   }else if(run){
    Vec3d delta=w.to.subtract(w.from).multiply(1,0,1);
    n.move(MovementType.SELF,delta.normalize().multiply(Math.min(1.16,(delta.length()+.46)/w.step)));
    g.w.spawnParticles(ParticleTypes.CLOUD,n.getX(),n.getY()+.18,n.getZ(),4,.18,.04,.18,.012);
    strike(w,n,n.getPos());
   }
   return true;
  }
  int dt=active-w.step;
  if(dt==0||dt==w.echo&&w.echo!=0){
   Vec3d center=spin||run||m==10||m==9?n.getPos():w.to;
   if(dt>0){w.grazed.clear();n.swingHand(Hand.MAIN_HAND,true);}
   if(m==0)g.w.playSound(null,BlockPos.ofFloored(center),SoundEvents.BLOCK_GLASS_BREAK,SoundCategory.HOSTILE,.91f,.79f);
   else g.w.playSound(null,n.getBlockPos(),SoundEvents.ENTITY_PLAYER_ATTACK_SWEEP,SoundCategory.HOSTILE,1f,.84f);
   pulse(center,w.radius,32,false);
   g.w.spawnParticles(ParticleTypes.SWEEP_ATTACK,center.x,center.y+.86,center.z,3,.6,.16,.6,.01);
   strike(w,n,center);
  }
  if(dt>=w.echo)finish(w,n);
  else if(dt%4==0)pulse(spin||run||m>=9?n.getPos():w.to,w.radius,16,true);
  return true;
 }
 void finish(Wind w,Actor n){
  if(w.mod==10)n.setVelocity(w.from.subtract(w.to).multiply(1,0,1).normalize().multiply(.34).add(0,.13,0));
  w.running=false;w.lock=g.tick+(w.boss<0?10:17-w.phase*2);
  w.bonus=w.grazed.isEmpty()?w.lock+7:w.lock;
  w.next=g.tick+w.rest;
  n.waitTicks=Math.max(n.waitTicks,14);
 }
 void strike(Wind w,Actor n,Vec3d center){
  for(var p:g.players()){
   if(!g.here(p)||g.encounters.immune(p)||p.isCreative()||!n.canSee(p)||Math.abs(p.getY()-center.y)>2.35||p.getPos().subtract(center).horizontalLengthSquared()>w.radius*w.radius||!w.grazed.add(p.getUuid()))continue;
   float hp=p.getHealth();int m=w.move;
   float points=w.boss>=0?2.4f+.32f*w.boss+.42f*w.phase:n.style()>=2&&n.style()<=5?1.6f:2.65f;
   if(g.encounters.hit(p,n,points)||p.getHealth()>=hp)continue;
   if(m==0){wounds.put(p.getUuid(),new Wound(n,g.tick));p.sendMessage(Text.literal("§cКровотечение · 3 с"),true);}
   if(m==1)p.addStatusEffect(new StatusEffectInstance(StatusEffects.BLINDNESS,36,0,false,false,true));
   if(m==2||m==8||w.mod==5)p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOWNESS,23,1,false,false,true));
   if(m==4||m==6||m==7||w.mod==7){p.addVelocity(p.getPos().subtract(n.getPos()).multiply(1,0,1).normalize().multiply(.54).add(0,.11,0));p.velocityModified=true;}
  }
 }
}
