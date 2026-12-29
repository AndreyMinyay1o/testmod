package ru.gmr;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.network.packet.s2c.play.PlaySoundS2CPacket;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.sound.*;
import net.minecraft.util.math.*;
import net.minecraft.text.Text;
final class Lines {
 static final Map<String,String> ids=new HashMap<>();
 static {
  try(var r=new BufferedReader(new InputStreamReader(Lines.class.getResourceAsStream("/talk.tsv"),StandardCharsets.UTF_8))){
   r.lines().forEach(l->{String[] q=l.split("\t",2);ids.put(q[1],"talk."+q[0]);});
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static void say(Game g,Actor a,String who,String what){
  if(a!=null)say(g,a.getEyePos(),who,what,true);
 }
 static void say(Game g,Vec3d at,String who,String what,boolean caption){
  String key=ids.get(what);if(key!=null)play(g,at,who,what,caption,key);
 }
 static void play(Game g,Vec3d at,String who,String what,boolean caption,String key){
  var snd=new PlaySoundS2CPacket(RegistryEntry.of(SoundEvent.of(Gmr.id(key))),SoundCategory.VOICE,at.x,at.y,at.z,1.45f,1f,g.w.random.nextLong());
  for(var p:g.players())if(g.here(p)&&p.squaredDistanceTo(at)<22*22){
   p.networkHandler.sendPacket(snd);
   if(caption)p.sendMessage(Text.literal("§6"+who+"  §f"+what),true);
  }
 }
}
