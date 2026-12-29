package ru.gmr;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.*;
import net.fabricmc.fabric.api.event.player.*;
import net.fabricmc.fabric.api.networking.v1.*;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.*;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.registry.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import java.util.*;
import static net.minecraft.server.command.CommandManager.*;

public final class Gmr implements ModInitializer {
 public static Identifier id(String path){return Identifier.of("gmr",path);}
 public static final EntityType<Actor> PERSON=type("person",0.6f,1.85f),CAR=type("car",1.65f,1.48f),TRAM=type("tram",2.4f,3.05f),CYCLE=type("cycle",.73f,1.01f),RIDE=type("park_seat",.64f,.38f);
 static Game game;
 static EntityType<Actor> type(String name,float w,float h){
  return Registry.register(Registries.ENTITY_TYPE,id(name),EntityType.Builder.<Actor>create(Actor::new,SpawnGroup.MISC)
    .dimensions(w,h).maxTrackingRange((name.equals("car")||name.equals("tram"))?(CityView.VEHICLE/16+1):(CityView.NPC/16+1)).trackingTickInterval(name.equals("park_seat")?1:2).disableSaving().build("gmr:"+name));
 }
 public record RoadFrame(byte[] data) implements CustomPayload {
  public static final Id<RoadFrame> ID=new Id<>(id("distant_cars"));
  public static final PacketCodec<RegistryByteBuf,RoadFrame> CODEC=PacketCodec.tuple(PacketCodecs.BYTE_ARRAY,RoadFrame::data,RoadFrame::new);
  public Id<RoadFrame> getId(){return ID;}
 }
 public record Splash(int actor,int seed) implements CustomPayload {
  public static final Id<Splash> ID=new Id<>(id("impact"));
  public static final PacketCodec<RegistryByteBuf,Splash> CODEC=PacketCodec.tuple(PacketCodecs.VAR_INT,Splash::actor,PacketCodecs.VAR_INT,Splash::seed,Splash::new);
  public Id<Splash> getId(){return ID;}
 }
 public record Lab(String json) implements CustomPayload {
  public static final Id<Lab> ID=new Id<>(id("tester"));
  public static final PacketCodec<RegistryByteBuf,Lab> CODEC=PacketCodec.tuple(PacketCodecs.STRING,Lab::json,Lab::new);
  public Id<Lab> getId(){return ID;}
 }
 public record Mobile(String json) implements CustomPayload {
  public static final Id<Mobile> ID=new Id<>(id("mobile"));
  public static final PacketCodec<RegistryByteBuf,Mobile> CODEC=PacketCodec.tuple(PacketCodecs.STRING,Mobile::json,Mobile::new);
  public Id<Mobile> getId(){return ID;}
 }
 public record Sync(String json) implements CustomPayload {
  public static final Id<Sync> ID=new Id<>(id("state"));
  public static final PacketCodec<RegistryByteBuf,Sync> CODEC=PacketCodec.tuple(PacketCodecs.STRING,Sync::json,Sync::new);
  public Id<Sync> getId(){return ID;}
 }
 public record Window(String json) implements CustomPayload {
  public static final Id<Window> ID=new Id<>(id("window"));
  public static final PacketCodec<RegistryByteBuf,Window> CODEC=PacketCodec.tuple(PacketCodecs.STRING,Window::json,Window::new);
  public Id<Window> getId(){return ID;}
 }
 public record Press(int token,int key) implements CustomPayload {
  public static final Id<Press> ID=new Id<>(id("press"));
  public static final PacketCodec<RegistryByteBuf,Press> CODEC=PacketCodec.tuple(PacketCodecs.VAR_INT,Press::token,PacketCodecs.VAR_INT,Press::key,Press::new);
  public Id<Press> getId(){return ID;}
 }
 public record Frame(String goal,int respect,int power,int money,int step,int line,int count,int serial,
   String speaker,String words,String leader,boolean control,int x,int y,int z,int bins,int remaining,String training,int trainTime,String tip,java.util.Map<String,Integer> down,Phone.Goal delivery,java.util.List<String> couriers,java.util.List<String> carriers,SkillBook.View skills,Autos.Dash dash){}
 public static Actor spawn(net.minecraft.server.world.ServerWorld w,int kind,double x,double y,double z){
  Actor a=new Actor((kind>=90&&kind<=98||kind>=200)?TRAM:kind>=12&&kind<21?CAR:kind==99||kind>=21&&kind<=29?CYCLE:PERSON,w);a.skin(kind);a.refreshPositionAndAngles(x,y,z,0,0);
  if(!w.spawnEntity(a))return null;
  return a;
 }
 public void onInitialize(){
  System.out.println("[GMR] Initializing story, actors and group networking");
  for(var t:List.of(PERSON,CAR,CYCLE,TRAM,RIDE))FabricDefaultAttributeRegistry.register(t,MobEntity.createMobAttributes().add(EntityAttributes.GENERIC_MOVEMENT_SPEED,.285).add(EntityAttributes.GENERIC_FOLLOW_RANGE,38));
  PayloadTypeRegistry.playS2C().register(Lab.ID,Lab.CODEC);
  PayloadTypeRegistry.playC2S().register(Lab.ID,Lab.CODEC);
  ServerPlayNetworking.registerGlobalReceiver(Lab.ID,(msg,ctx)->{
   if(game!=null)game.tester.request(ctx.player(),msg.json());
  });
  PayloadTypeRegistry.playS2C().register(Mobile.ID,Mobile.CODEC);
  PayloadTypeRegistry.playC2S().register(Mobile.ID,Mobile.CODEC);
  ServerPlayNetworking.registerGlobalReceiver(Mobile.ID,(msg,ctx)->{
   if(game!=null){
    String data=msg.json();
    if(data.startsWith("pedal ")&&data.length()<=8){
     try{int buttons=Integer.parseInt(data.substring(6));game.cycles.input(ctx.player(),buttons);game.autos.input(ctx.player(),buttons);}catch(NumberFormatException ignored){}
    }else game.phone.action(ctx.player(),data);
   }
  });
  PayloadTypeRegistry.playS2C().register(RoadFrame.ID,RoadFrame.CODEC);
  PayloadTypeRegistry.playS2C().register(Splash.ID,Splash.CODEC);
  PayloadTypeRegistry.playS2C().register(Sync.ID,Sync.CODEC);
  PayloadTypeRegistry.playS2C().register(Window.ID,Window.CODEC);
  PayloadTypeRegistry.playC2S().register(Press.ID,Press.CODEC);
  ServerPlayNetworking.registerGlobalReceiver(Press.ID,(msg,ctx)->{
   if(game!=null)game.district.input(ctx.player(),msg.token(),msg.key());
  });
  ServerLifecycleEvents.SERVER_STARTED.register(s->{game=Game.load(s);});
  ServerLifecycleEvents.SERVER_STOPPING.register(s->{if(game!=null)game.save();game=null;});
  ServerTickEvents.END_SERVER_TICK.register(s->{if(game!=null)game.tick();});
  ServerPlayConnectionEvents.JOIN.register((handler,sender,server)->{if(game!=null)game.join(handler.player);});
  ServerLivingEntityEvents.AFTER_DEATH.register((who,why)->{if(game!=null&&who instanceof ServerPlayerEntity p)game.cancel(p);});
  ServerLivingEntityEvents.ALLOW_DAMAGE.register((who,src,amount)->!(who instanceof ServerPlayerEntity p&&game!=null&&game.encounters.down(p)));
  UseItemCallback.EVENT.register((p,w,hand)->{
   if(hand==Hand.MAIN_HAND&&game!=null&&p instanceof ServerPlayerEntity sp&&p.getMainHandStack().isEmpty()&&game.park.board(sp,p.getPos()))return TypedActionResult.success(p.getStackInHand(hand));
   if(game!=null&&p instanceof ServerPlayerEntity sp&&game.encounters.down(sp))return TypedActionResult.fail(p.getStackInHand(hand));
   if(game!=null&&p instanceof ServerPlayerEntity sp&&Phone.tagged(p.getStackInHand(hand),Phone.SMART)){
    game.phone.action(sp,"open");return TypedActionResult.success(p.getStackInHand(hand));
   }
   return TypedActionResult.pass(p.getStackInHand(hand));
  });
  UseBlockCallback.EVENT.register((p,w,hand,hit)->{
   if(hand==Hand.MAIN_HAND && game!=null && p instanceof ServerPlayerEntity sp && game.use(sp,hit.getBlockPos()))return game.machines.containsKey(hit.getBlockPos())?ActionResult.CONSUME:ActionResult.SUCCESS;
   if(game!=null&&p instanceof ServerPlayerEntity sp&&Phone.tagged(p.getStackInHand(hand),Phone.SMART)&&!sp.isSneaking()){
    game.phone.action(sp,"open");return ActionResult.SUCCESS;
   }
   return ActionResult.PASS;
  });
  AttackEntityCallback.EVENT.register((p,w,hand,e,hit)->{
   if(e instanceof Actor a && p instanceof ServerPlayerEntity sp && game!=null){
    if(hand==Hand.MAIN_HAND)game.punch(sp,a);
    return ActionResult.SUCCESS;
   }
   return ActionResult.PASS;
  });
  CommandRegistrationCallback.EVENT.register((d,r,e)->d.register(literal("gmr")
   .executes(c->{if(game!=null)game.status(c.getSource().getPlayerOrThrow());else c.getSource().sendFeedback(()->Text.literal("Нужен мир из комплекта «Выжить на Гидрострое»."),false);return 1;})
   .then(QuestLab.commands())
   .then(literal("tester").requires(src->src.getPlayer()!=null&&Tester.allowed(src.getPlayer()))
    .executes(c->{if(game==null)return 0;game.tester.request(c.getSource().getPlayerOrThrow(),"open");return 1;}))
   .then(literal("cancel").executes(c->{if(game==null||game.s.favor<0||!game.here(c.getSource().getPlayerOrThrow()))return 0;
    game.favors.cancel();game.all("Поручение отменено. Вернулись к сюжету.");return 1;}))
   .then(literal("next").then(argument("id",IntegerArgumentType.integer(0)).executes(c->{if(game!=null)game.advance(c.getSource().getPlayerOrThrow(),IntegerArgumentType.getInteger(c,"id"));return 1;})))
   .then(literal("reset").requires(s->s.hasPermissionLevel(2)).then(literal("confirm").executes(c->{if(game!=null)game.reset();return 1;})))
   .then(literal("money").requires(s->s.hasPermissionLevel(2)).then(argument("amount",IntegerArgumentType.integer(1,1000000)).executes(c->{
    if(game==null)return 0;
    game.grant(c.getSource().getPlayerOrThrow(),IntegerArgumentType.getInteger(c,"amount"));return 1;
   })))
   .then(literal("home").executes(c->{if(game!=null)game.home(c.getSource().getPlayerOrThrow());return 1;}))
   .then(literal("stick").executes(c->{if(game!=null)game.stick(c.getSource().getPlayerOrThrow(),true);return 1;}))
  ));
 }
}
