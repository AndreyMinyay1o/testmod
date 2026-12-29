package ru.gmr;
import java.util.*;
import java.nio.ByteBuffer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.util.math.*;
import net.minecraft.server.world.ServerWorld;

/** Visual continuation for cars leaving the entity simulation. No collision or chunk tickets outside it. */
final class DistantTraffic {
 static final int SIZE=28;
 static final class Tail {
  final Traffic.Lane lane;
  final int id,model,seed;
  double distance;
  Tail(Traffic.Run r){
   lane=r.lane;id=r.actor.getId();seed=r.actor.getUuid().hashCode();model=r.actor.style()-12;
   distance=r.progress;
  }
  Vec3d pos(){int k=(int)distance;return lane.path()[k].lerp(lane.path()[k+1],distance-k);}
  float yaw(){var d=lane.path()[(int)distance+1].subtract(lane.path()[(int)distance]);return (float)Math.toDegrees(Math.atan2(-d.x,d.z));}
 }
 final List<Tail> tails=new ArrayList<>();
 void leave(Traffic.Run r){
  if(CityView.ULTRA&&r.lane.kind()==Traffic.CAR&&r.progress<r.lane.path().length-2&&tails.size()<128)tails.add(new Tail(r));
 }
 static void entry(ByteBuffer data,int id,int model,int seed,Vec3d pos,float yaw){
  data.putInt(id).putInt(model).putInt(seed).putFloat((float)pos.x).putFloat((float)pos.y).putFloat((float)pos.z).putFloat(yaw);
 }
 void tick(Traffic t,int tick){
  if(!CityView.ULTRA)return;
  for(Iterator<Tail> it=tails.iterator();it.hasNext();){
   Tail r=it.next();r.distance+=r.lane.width((int)r.distance)>=8?.235:.158;
   if(r.distance>=r.lane.path().length-1||t.nearby(r.pos(),192)||!t.nearby(r.pos(),3000))it.remove();
  }
  if(tick%4!=0)return;
  ByteBuffer data=ByteBuffer.allocate(SIZE*(t.active.size()+tails.size()));
  for(var r:t.active){
   var a=r.actor;if(a.isRemoved()||r.lane.kind()!=Traffic.CAR)continue;
   entry(data,a.getId(),a.style()-12,a.getUuid().hashCode(),a.getPos(),a.getYaw());
  }
  for(var r:tails)entry(data,r.id,r.model,r.seed,r.pos(),r.yaw());
  var packet=new Gmr.RoadFrame(Arrays.copyOf(data.array(),data.position()));
  for(var player:t.world.getPlayers())if(ServerPlayNetworking.canSend(player,Gmr.RoadFrame.ID))ServerPlayNetworking.send(player,packet);
 }
}
