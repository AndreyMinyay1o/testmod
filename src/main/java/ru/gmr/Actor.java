package ru.gmr;
import net.minecraft.entity.*;
import net.minecraft.entity.mob.PathAwareEntity;
import net.minecraft.entity.data.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.util.*;
import net.minecraft.world.World;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
public class Actor extends PathAwareEntity {
 private static final TrackedData<Integer> STYLE=DataTracker.registerData(Actor.class,TrackedDataHandlerRegistry.INTEGER);
 private static final TrackedData<Integer> PAINT=DataTracker.registerData(Actor.class,TrackedDataHandlerRegistry.INTEGER);
 int paint(){return dataTracker.get(PAINT)==Integer.MIN_VALUE?getUuid().hashCode():dataTracker.get(PAINT);}
 void paint(int seed){dataTracker.set(PAINT,seed);}
 TramLine.Stop platform;
 int busStop=-1; boolean terminal;
 float wheelTravel;
 public float travelMeters(){return wheelTravel;}
 int waitTicks,stun;
 int poseCode,poseLeft,poseLength;
 static final byte IMPACT=102;
 @Override public void handleStatus(byte status){
  if(status>=103&&status<=109){
   poseCode=status;poseLeft=poseLength=status==109?58:status==108?10:21;return;
  }
  if(status==IMPACT){maxHurtTime=10;hurtTime=10;return;}
  super.handleStatus(status);
 }
 public boolean customer;
 public int vendor=-1,group=-1;
 static boolean local(int s){return (s>=6&&s<12)||(s>=40&&s<70);}
 static int texture(int s){return s>=100?65+s-100: s>=30&&s<38?s-18:s>=40&&s<70?s-20:s>=70?s-20:s;}
 @Override public void tick(){
  if(getWorld().isClient()&&getType()==Gmr.CYCLE)wheelTravel+=(float)Math.min(1,Math.hypot(getX()-prevX,getZ()-prevZ));
  if(getWorld().isClient() && (getType()==Gmr.CAR||getType()==Gmr.TRAM)) {
   noClip=true;
   wheelTravel+=(float)Math.min(1,Math.hypot(getX()-prevX,getZ()-prevZ));
  }
  if(poseLeft>0)poseLeft--;
  if(stun>0){stun--;getNavigation().stop();}
  super.tick();
 }
 @Override public boolean shouldRender(double d){return getType()==Gmr.CAR||getType()==Gmr.TRAM?d<CityView.VEHICLE*CityView.VEHICLE:d<CityView.NPC*CityView.NPC||super.shouldRender(d);}

 public Actor(EntityType<? extends Actor> type,World world){super(type,world);setPersistent();}
 protected void initDataTracker(DataTracker.Builder b){super.initDataTracker(b);b.add(STYLE,0);b.add(PAINT,Integer.MIN_VALUE);}
 public int style(){return dataTracker.get(STYLE);}
 public void skin(int s){
  dataTracker.set(STYLE,s);
  if(getType()==Gmr.RIDE){noClip=true;setNoGravity(true);return;}
  if(getType()==Gmr.TRAM){noClip=true;setNoGravity(true);return;}
  if(s>=100){setCustomNameVisible(true);return;}
  if(s>=70){setCustomName(Text.literal("Быдло ГМР"));setCustomNameVisible(true);}
  else if(s<12||local(s)){setCustomName(Text.literal(s==0?"Аким":s==1?"Продавщица":s<=5?"Школьник с 69-й":"Житель ГМР"));setCustomNameVisible(true);}
  else if(s<21){setNoGravity(true);noClip=true;}
 }
 public void face(double dx,double dz){
  float angle=(float)Math.toDegrees(Math.atan2(-dx,dz));
  setYaw(angle);setHeadYaw(angle);setBodyYaw(angle);
 }
 @Override public float getStepHeight(){return getType()==Gmr.CYCLE?1.05f:super.getStepHeight();}
 @Override protected boolean canAddPassenger(Entity p){return getType()==Gmr.CAR?getPassengerList().size()<2:getType()==Gmr.TRAM?style()!=98&&getPassengerList().size()<2:super.canAddPassenger(p);}
 @Override public Vec3d updatePassengerForDismount(LivingEntity p){
  if(getType()==Gmr.RIDE)return Park.sites.get(style()/32).exit();
  if(busStop>=0)return RoadLine.stops.get(busStop).point();
  if(platform!=null)return new Vec3d(platform.x()+.5,platform.y(),platform.z()+.5);
  if(getType()==Gmr.TRAM||getType()==Gmr.CAR){
   double yaw=Math.toRadians(getYaw());
   for(int side:new int[]{1,-1})for(double dist:new double[]{2.1,3.2,4.2})
    for(double dy:new double[]{0,.5,1,-.5,-1,1.5}){
     Vec3d pos=getPos().add(-Math.cos(yaw)*side*dist,dy,-Math.sin(yaw)*side*dist);
     Box space=p.getDimensions(EntityPose.STANDING).getBoxAt(pos);
     if(getWorld().isSpaceEmpty(p,space)&&!getWorld().isSpaceEmpty(p,space.offset(0,-.55,0)))return pos;
    }
  }
  return super.updatePassengerForDismount(p);
 }
 @Override public Vec3d getPassengerRidingPos(Entity passenger){
  if(getType()==Gmr.RIDE)return getPos().add(0,-.37,0).add(passenger.getVehicleAttachmentPos(this));
  if(getType()==Gmr.TRAM){
   // Use the same local transform as the body. Vanilla subtracts the rider's own attachment.
   boolean bus=style()>=200;double yaw=Math.toRadians(getYaw()),slope=Math.toRadians(getPitch());
   double z=getPassengerList().indexOf(passenger)>0?-1.12:1.12,y=bus?.55:.87;
   double forward=z*Math.cos(slope)+y*Math.sin(slope);
   return getPos().add(-Math.sin(yaw)*forward,y*Math.cos(slope)-z*Math.sin(slope),Math.cos(yaw)*forward)
     .add(passenger.getVehicleAttachmentPos(this));
  }
  if(getType()==Gmr.CAR){
   double u=getPassengerList().indexOf(passenger)==0?.36:-.36,rad=Math.toRadians(getYaw());
   return getPos().add(u*Math.cos(rad),.53,u*Math.sin(rad)).add(passenger.getVehicleAttachmentPos(this));
  }
  if(getType()!=Gmr.CYCLE)return super.getPassengerRidingPos(passenger);
  boolean scooter=style()>=26;
  double angle=Math.toRadians(getYaw());
  return getPos().add(Math.sin(angle)*(scooter?.06:.16),scooter?.78:.865,-Math.cos(angle)*(scooter?.06:.16));
 }
 @Override public boolean isPushable(){return false;}
 @Override public boolean canImmediatelyDespawn(double distance){return false;}
 @Override public boolean damage(DamageSource source,float amount){return false;}
 @Override protected ActionResult interactMob(PlayerEntity p, Hand hand){
  if(getType()==Gmr.RIDE)return ActionResult.PASS;
  if(hand==Hand.MAIN_HAND && p instanceof ServerPlayerEntity sp && Gmr.game!=null)Gmr.game.interact(sp,this);
  return ActionResult.SUCCESS;
 }
}
