package ru.gmr;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.*;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.particle.ParticleTypes;

/** Small groups near the paths. Automatic reactions fire once per visit. */
final class Yard {
 static final class Place {
  int group,skin;BlockPos pos;Actor person;
  Place(int[] a){group=a[0];pos=new BlockPos(a[1],a[2],a[3]);skin=a[4];}
 }
 final List<Place> spots=new ArrayList<>();
 final List<String[]> lines=new ArrayList<>();
 final Map<UUID,Integer> heard=new HashMap<>();
 final Map<Integer,Integer> last=new HashMap<>(),delay=new HashMap<>();
 final Random random=new Random();
 final Game g;
 Yard(Game game)throws IOException{
  g=game;
  try(var r=reader("yards")){for(String s:r.lines().toList())spots.add(new Place(Arrays.stream(s.split(",")).mapToInt(Integer::parseInt).toArray()));}
  try(var r=reader("voices")){for(String s:r.lines().toList())lines.add(s.split(";",2));}
  if(lines.size()!=36)throw new IOException("Неполный набор реплик ГМР");
 }
 static BufferedReader reader(String path){return new BufferedReader(new InputStreamReader(Yard.class.getResourceAsStream("/"+path+".csv"),StandardCharsets.UTF_8));}
 void respond(ServerPlayerEntity p,Actor a,boolean direct){
  if(!direct&&g.favors.active()&&indexMatch(a))return;
  if(g.encounters.down(p)||g.encounters.active.containsKey(a.group)||g.s.line>=0||!g.here(p)||!a.canSee(p)||g.tick<delay.getOrDefault(a.group,0)||g.district.open.containsKey(p.getUuid()))return;
  if(!direct&&g.tick<heard.getOrDefault(p.getUuid(),0))return;
  int mood=g.s.mood(),part=(a.style()-70)/5,base=12*part+mood*3,n=base+random.nextInt(3);
  if(last.getOrDefault(base,-1)==n)n=base+(n-base+1+random.nextInt(2))%3;
  last.put(base,n);delay.put(a.group,g.tick+80);
  var v=lines.get(n);a.face(p.getX()-a.getX(),p.getZ()-a.getZ());a.swingHand(Hand.MAIN_HAND,true);
  int color=mood==0?0xff9273:mood==1?0xefca82:0x84e7bf;
  var line=Text.literal("Быдло ГМР  ").withColor(color).append(Text.literal(v[1]).formatted(Formatting.WHITE));
  var snd=new PlaySoundS2CPacket(RegistryEntry.of(SoundEvent.of(Gmr.id(v[0]))),SoundCategory.NEUTRAL,
    a.getX(),a.getEyeY(),a.getZ(),.95f,.97f+(a.style()%5)*.015f,random.nextLong());
  for(var who:g.players())if(g.here(who)&&who.squaredDistanceTo(a)<100&&who.canSee(a)){
   who.networkHandler.sendPacket(snd);who.sendMessage(line,true);heard.put(who.getUuid(),g.tick+480);
  }
  if(mood==0&&n%3==2){
   Vec3d dir=p.getPos().subtract(a.getPos()).normalize();
   // Short cosmetic splash aimed at the pavement. No projectiles or damage.
   for(int k=0;k<8;k++){
    double t=k*.125;
    g.w.spawnParticles(ParticleTypes.SPIT,a.getX()+dir.x*(.36+t),a.getEyeY()-.19-t*t*1.35,a.getZ()+dir.z*(.36+t),1,.018,.02,.018,.009);
   }
  }else if(mood==3)g.w.spawnParticles(ParticleTypes.HAPPY_VILLAGER,a.getX(),a.getEyeY()+.55,a.getZ(),5,.24,.1,.24,0);
 }
 boolean indexMatch(Actor a){return g.s.favor<3&&a.group==new int[]{0,7,5}[g.s.favor];}
 final Set<Integer> busy=new HashSet<>();
 void tick(){
  if(g.tick%8!=0)return;
  if(g.tick%400==0)heard.keySet().removeIf(id->g.server.getPlayerManager().getPlayer(id)==null);
  var close=new HashMap<Integer,List<Place>>();
  for(var seat:spots){
   Actor a=seat.person;
   if(a!=null&&a.isRemoved())seat.person=a=null;
   var p=g.nearest(seat.pos,CityView.NPC);
   if(p==null){if(a!=null)a.discard();seat.person=null;continue;}
   if(a==null&&g.w.isChunkLoaded(seat.pos)){
    seat.person=a=Gmr.spawn(g.w,seat.skin,seat.pos.getX()+.5,seat.pos.getY(),seat.pos.getZ()+.5);
    if(a!=null){a.group=seat.group;a.setAiDisabled(true);}
   }
   if(a==null||g.encounters.active.containsKey(seat.group))continue;
   if(p.squaredDistanceTo(a)<64&&p.canSee(a)){
    a.face(p.getX()-a.getX(),p.getZ()-a.getZ());
    if(p.squaredDistanceTo(a)<34)close.computeIfAbsent(seat.group,k->new ArrayList<>()).add(seat);
   }else if(g.tick%80==0||a.age<10){
    for(Place other:spots)if(other!=seat&&other.group==seat.group){
     a.face(other.pos.getX()-seat.pos.getX(),other.pos.getZ()-seat.pos.getZ());break;
    }
   }
  }
  busy.removeIf(k->!close.containsKey(k));
  if(g.s.line>=0)return;
  for(var entry:close.entrySet())if(!busy.contains(entry.getKey())){
   var lst=entry.getValue();var seat=lst.get(random.nextInt(lst.size()));
   var p=g.nearest(seat.pos,6.6);
   if(p!=null&&p.canSee(seat.person)){respond(p,seat.person,false);busy.add(entry.getKey());}
  }
 }
}
