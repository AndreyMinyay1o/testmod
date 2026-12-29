package ru.gmr;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.*;
import net.minecraft.nbt.*;
import net.minecraft.text.Text;
import static net.minecraft.server.command.CommandManager.*;
import static ru.gmr.Story.Stage.*;
import ru.gmr.Story.Stage;

/** Shared test branch. The campaign file and pre-test inventories survive stage changes and restarts. */
final class QuestLab {
 record Jump(Stage stage,int variant){}
 static final Map<String,Jump> ALL=new LinkedHashMap<>();
 static {
  for(Stage s:Stage.values())if(s!=DONE){
   int count=switch(s){case DUEL,BOX->3;case FRIENDS,BOUT,RIVAL,NEXT->5;case LEADS->2;case SEARCH_WATER->4;default->1;};
   for(int i=1;i<=count;i++)ALL.put(s.name().toLowerCase(Locale.ROOT)+(count>1?i:""),new Jump(s,i-1));
  }
 }
 static LiteralArgumentBuilder<ServerCommandSource> commands(){
  var root=literal("quest").requires(src->src.hasPermissionLevel(2)||src.getPlayer()!=null&&src.getServer().isHost(src.getPlayer().getGameProfile()))
    .executes(c->list(c.getSource(),1))
    .then(literal("list").executes(c->list(c.getSource(),1)).then(argument("page",IntegerArgumentType.integer(1,(ALL.size()+6)/7)).executes(c->list(c.getSource(),IntegerArgumentType.getInteger(c,"page")))))
    .then(literal("restore").executes(c->start(c.getSource().getPlayerOrThrow(),null)));
  var run=literal("start");
  ALL.forEach((name,j)->run.then(literal(name).executes(c->start(c.getSource().getPlayerOrThrow(),j))));
  return root.then(run);
 }
 static int list(ServerCommandSource src,int page){
  src.sendFeedback(()->Text.literal("§6Тест · "+page+"/"+((ALL.size()+6)/7)+"  §f/gmr quest start <имя>"),false);
  ALL.entrySet().stream().skip((page-1)*7L).limit(7).forEach(e->{
   var t=prepare(e.getValue(),"test");
   String cmd="/gmr quest start "+e.getKey();
   src.sendFeedback(()->Text.literal("§b"+e.getKey()+" §7· §f"+t.objective()).styled(s->s.withClickEvent(new net.minecraft.text.ClickEvent(net.minecraft.text.ClickEvent.Action.SUGGEST_COMMAND,cmd))),false);
  });
  src.sendFeedback(()->Text.literal("§e/gmr quest restore §7· вернуть прохождение"),false);return 1;
 }
 static Story prepare(Jump j,String lead){
  var s=new Story();s.stage=j.stage;var a=s.arc;int t=j.stage.ordinal(),v=j.variant;
  if(t>=BUY.ordinal())s.bins=31;
  if(t>=RETURN.ordinal()){Arrays.fill(s.hp,0);s.defeated=15;s.respect=-40;}
  if(t>=REUNION.ordinal())s.teamEarned=2000;
  if(t>=FOUND.ordinal())s.arrivedByBike=true;
  if(j.stage==FOUND||j.stage==ESCAPE||j.stage==BRING)s.bearer=lead;
  if(j.stage==DUEL){s.trainee=lead;s.round=v+1;}
  if(t>=PRAISE.ordinal()){s.helped=s.backedUp=true;Arrays.fill(s.rivals,0);}
  if(s.late()){s.completed=true;s.awarded=15;s.respect=-25;}
  if(j.stage==FRIENDS)a.friend=v;
  if(t>=RALLY.ordinal())a.friend=5;
  if(t>=COACH.ordinal())a.earned=5000;
  if(j.stage==BOX)a.drills=v;
  if(t>=LEADS.ordinal()){a.learned=true;a.drills=3;a.lead=j.stage==LEADS?v:2;}
  if(j.stage==RIVAL||j.stage==BOUT||j.stage==NEXT){a.ladder=v;s.respect+=v*3;if(j.stage==BOUT)a.enemy=Arc.HEALTH[v];}
  if(t>=FINALE.ordinal()){a.ladder=5;s.respect+=15;}
  if(t>=BEACH.ordinal())s.respect+=10;
  if(j.stage==SEARCH_WATER)a.trace=v;else if(t>=ASSEMBLE.ordinal())a.trace=4;
  return s;
 }
 static void fund(Story s,String id){
  int t=s.stage.ordinal();
  if(t>=SCHOOL.ordinal()){
   int cash=t>=REUNION.ordinal()&&t<=BIKE.ordinal()?2000:s.stage==COACH?5000:t>=ISLAND.ordinal()?600:180;
   s.wallets.putIfAbsent("@team",cash-180);
   s.power.putIfAbsent(id,s.stage==GASSIA?100:t>=GATE.ordinal()?15:s.stage==PUMP?14:t>=AFTER.ordinal()?1:0);
   if(t>=ISLAND.ordinal())s.garage.putIfAbsent(id,1);
  }
 }
 record Original(double x,double y,double z,float yaw,float pitch,float hp,int slot,String inventory){}
 static Path branch(Game g){return g.path.resolveSibling("gmr-quest-test.json");}
 static Path player(Game g,ServerPlayerEntity p){return g.path.resolveSibling("gmr-return-"+p.getUuid()+".json");}
 static void remember(Game g,ServerPlayerEntity p)throws IOException{
  Path file=player(g,p);if(Files.exists(file))return;
  var inv=p.getInventory();var bag=new NbtCompound();bag.put("bag",inv.writeNbt(new NbtList()));
  var info=new Original(p.getX(),p.getY(),p.getZ(),p.getYaw(),p.getPitch(),p.getHealth(),inv.selectedSlot,bag.toString());
  var tmp=Files.createTempFile(g.path.getParent(),".quest-",".tmp");
  try{Files.writeString(tmp,Game.JSON.toJson(info));Files.move(tmp,file);}finally{Files.deleteIfExists(tmp);}
 }
 static void resume(Game g,ServerPlayerEntity p){
  try{
   Path f=player(g,p);
   if(g.testing){
    if(!Files.exists(f)){remember(g,p);fund(g.s,g.id(p));p.getInventory().clear();move(g,p,1);}
    g.msg(p,"§eТест квеста · /gmr quest restore");
   }else if(Files.isRegularFile(f)){
    var orig=Game.JSON.fromJson(Files.readString(f),Original.class);
    var bag=StringNbtReader.parse(orig.inventory).getList("bag",NbtElement.COMPOUND_TYPE);
    p.getInventory().readNbt(bag);p.getInventory().selectedSlot=orig.slot;
    p.teleport(g.w,orig.x,orig.y,orig.z,orig.yaw,orig.pitch);p.setHealth(orig.hp);
    p.currentScreenHandler.syncState();Files.delete(f);
   }
  }catch(Exception e){throw new IllegalStateException("Не удалось восстановить инвентарь игрока",e);}
 }
 static void move(Game g,ServerPlayerEntity p,int index){
  BlockPos target=switch(g.s.stage){
   case INTRO,DELIVER,RETURN->Game.START;
   case SHOP,BUY->Game.at(-287,77,549);
   case SEARCH->Game.BINS[0];case SCHOOL,FIGHT->Game.FIELD;
   case TRAIN,PUMP->Game.GYM;case EARN,REUNION,BRING,DUEL,LESSON->Game.MEET;
   case ISLAND,FOUND,ESCAPE->IslandRun.ISLE;
   case ASSEMBLE,SEARCH_WATER,REVEAL,TALE->Chapter.BEACHPOINT;
   case COACH,BOX->Chapter.TRAINER;
   default->g.target(p);
  };
  BlockPos dest=target;double best=1e8;
  for(int dx=-5;dx<=5;dx++)for(int dz=-5;dz<=5;dz++)for(int dy=-1;dy<=1;dy++){
   var at=target.add(dx,dy,dz);double d=Math.hypot(dx,dz);
   if(d<1.6||d>5.4)continue;
   if(!g.w.getBlockState(at.down()).isSolidBlock(g.w,at.down())||!g.w.getBlockState(at).isAir()||!g.w.getBlockState(at.up()).isAir())continue;
   double fit=Math.abs(d-2.85)+Math.abs(dy)*1.3+Math.abs(dx-(index%2==0?1:-1))*.18+(dz<0?.85:0);
   if(fit<best){best=fit;dest=at;}
  }
  float yaw=(float)Math.toDegrees(Math.atan2(dest.getX()-target.getX(),target.getZ()-dest.getZ()));
  p.teleport(g.w,dest.getX()+.5,dest.getY(),dest.getZ()+.5,yaw,0);
  p.setHealth(p.getMaxHealth());p.fallDistance=0;p.setVelocity(Vec3d.ZERO);p.setOnGround(true);
 }
 static int start(ServerPlayerEntity owner,Jump jump){
  Game g=Gmr.game;if(g==null||!g.here(owner))return 0;
  boolean restore=jump==null;
  if(restore&&!g.testing){g.msg(owner,"Тест не запущен.");return 0;}
  if(g.players().stream().anyMatch(p->!g.here(p))){g.msg(owner,"Для смены квеста все игроки должны быть в городе и в игре.");return 0;}
  try{
   if(!g.testing)g.save();
   Story next=restore?Game.JSON.fromJson(Files.readString(g.path),Story.class):prepare(jump,g.id(owner));
   if(next==null||next.stage==null)throw new IOException("Повреждено сохранение");
   for(var p:g.players()){
    p.closeHandledScreen();
    if(restore){
     var check=Game.JSON.fromJson(Files.readString(player(g,p)),Original.class);
     if(check==null||check.inventory==null)throw new IOException("Нет сохранения игрока");
     try{StringNbtReader.parse(check.inventory);}catch(Exception bad){throw new IOException("Повреждено сохранение игрока",bad);}
    }else remember(g,p);
   }
   for(var p:g.players()){g.district.close(p);p.stopRiding();}
   g.skills.clear();g.favors.clear();g.combat.clear();g.chapter.clear();g.transit.clear();g.island.clear();g.cycles.reset();g.autos.reset();g.phone.clear();g.encounters.reset();
   for(int i=0;i<6;i++)g.remove(i);
   Arrays.fill(g.hitDelay,0);g.attackAt.clear();g.lastFrame.clear();g.greeted=g.reunionAlert=false;
   g.quiet=g.tick+50;g.lastPage=g.tick;g.retreat=0;
   next.serial=Math.max(next.serial,g.s.serial)+1;
   g.testing=!restore;g.s=next;int index=0;
   if(restore){Files.deleteIfExists(branch(g));next.resume();}
   else for(var p:g.players())fund(next,g.id(p));
   for(var p:g.players()){
    if(restore)resume(g,p);
    else{
     p.getInventory().clear();move(g,p,index++);
     g.stick(p,false);g.island.inventory(p);
     if(next.stage==DELIVER&&p==owner)p.giveItemStack(Chapter.toy(69033,"Обед для Акима"));
     if(next.stage==GASSIA)g.chapter.souvenir(p);
    }
    g.phone.welcome(p);g.bonus(p);p.currentScreenHandler.syncState();
   }
   if(!restore){
    if(next.stage==FOUND)next.talk(g.id(owner));
    if(next.stage==DUEL||next.stage==TEAM||next.stage==ESCAPE)g.island.afterTalk();
    if(next.stage==ESCAPE)g.island.safeStart=g.tick+120;
   }
   g.save();g.syncAll();g.all((restore?"§aПрохождение восстановлено. ":"§eТест · /gmr quest restore §f")+next.objective());return 1;
  }catch(IOException|RuntimeException e){g.msg(owner,"Ошибка теста. Проверь файлы слота. "+e.getMessage());e.printStackTrace();return 0;}
 }
}
