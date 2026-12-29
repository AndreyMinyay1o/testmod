package ru.gmr;
import java.util.*;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.sound.*;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.math.*;
import net.minecraft.util.math.random.Random;
import static ru.gmr.Story.Stage.*;

final class Radio {
 static final List<Vec3d> boxes=new ArrayList<>();
 static {
  try(var f=Yard.reader("yards")){
   int prev=-1;
   for(var ln:f.lines().toList()){
    var a=Arrays.stream(ln.split(",")).mapToInt(Integer::parseInt).toArray();
    if(prev!=a[0])boxes.add(new Vec3d(a[1]+.99,a[2],a[3]+.96));
    prev=a[0];
   }
  }catch(Exception e){throw new ExceptionInInitializerError(e);}
 }
 static int mode=-1,track=0,ticks,started,serial=-1;
 static boolean mute;
 static String name="";
 static PositionedSoundInstance music,dialog;
 static PositionedSoundInstance play(MinecraftClient c,String id,SoundCategory type,float volume,Vec3d anchor,boolean loop){
  boolean local=anchor==null;Vec3d at=local?Vec3d.ZERO:anchor;
  var snd=new PositionedSoundInstance(Gmr.id(id),type,volume,1f,Random.create(),loop,0,local?SoundInstance.AttenuationType.NONE:SoundInstance.AttenuationType.LINEAR,at.x,at.y,at.z,local);
  c.getSoundManager().play(snd);return snd;
 }
 static void skip(){track=1-track;mode=-2;}
 static void tick(MinecraftClient c,Gmr.Frame f){
  ticks++;var sm=c.getSoundManager();boolean menu=c.world==null&&c.currentScreen instanceof Arrival;
  boolean live=f!=null&&c.world!=null&&c.player!=null;
  if(!live||f.line()<0||serial!=f.serial()){
   if(dialog!=null)sm.stop(dialog);dialog=null;serial=-1;
   if(live&&f.line()>=0){
    serial=f.serial();String key=Lines.ids.get(f.words());
    if(key!=null)dialog=play(c,key,SoundCategory.VOICE,.94f,null,false);
   }
  }
  int want=-1;Vec3d pos=null;
  if(menu&&!mute)want=0;
  if(live&&f.line()<0){
   if(f.step()==BOUT.ordinal()){
    for(int i=0;i<5;i++)if(f.goal().startsWith(Arc.CAST[7+i]))want=1+i;
   }else if(f.step()==RUMBLE.ordinal())want=5;
   else if(!mute&&f.step()!=EVAC.ordinal()&&f.step()!=FIGHT.ordinal()&&f.step()!=TEAM.ordinal()&&f.step()!=LESSON.ordinal()&&f.step()!=ESCAPE.ordinal()&&quiet<=ticks){
    double best=16*16;
    for(int i=0;i<boxes.size();i++){
     Vec3d v=boxes.get(i);double d=c.player.squaredDistanceTo(v);
     if(d<best&&c.world.isChunkLoaded(BlockPos.ofFloored(v))){best=d;want=10+i;pos=v;}
    }
   }
  }
  if(want>=0)c.getMusicTracker().stop();
  if(want!=mode){
   if(music!=null)sm.stop(music);music=null;mode=want;
   if(mode>=10)track=(mode+(int)(c.world.getTime()/2400L))%2;
  }
  if(want<0)return;
  if(music!=null){
   if(ticks-started<45||sm.isPlaying(music))return;
   if(want==0||want>=10)track=1-track;
  }
  boolean score=want>0&&want<10;
  name=score?"boss"+(want-1):(track==0?"eto":"lyubit")+(want==0?"2":"1");
  music=play(c,"radio."+name,want>=10?SoundCategory.RECORDS:SoundCategory.MUSIC,score?.37f:want==0?.42f:.72f,pos,score);
  started=ticks;
 }
 static int quiet;
}
