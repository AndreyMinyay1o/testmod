package ru.gmr;
import com.google.gson.Gson;
import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.*;
import net.minecraft.entity.attribute.*;
import net.minecraft.item.*;
import net.minecraft.server.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.world.GameMode;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import java.nio.file.*;
import java.util.*;
import java.io.*;
import static ru.gmr.Story.Stage.*;

public final class Game {
 static final Gson JSON=new Gson();
 static final BlockPos MEET=at(198,78,312),START=at(3,78,-1),MARKET=at(-287,77,546),FIELD=at(63,78,299),LOT=at(-522,74,64),DOOR=at(-506,74,91),GYM=at(-500,75,84);
 static final BlockPos[] BINS={at(-287,76,573),at(-322,76,566),at(-298,77,530),at(-254,77,575),at(-255,77,522)};
 static final BlockPos[] KIDS={at(60,78,296),at(63,78,297),at(65,78,300),at(63,78,302)};
 static final String[] MACHINES={"Беговая дорожка","Гантели","Жим лёжа","Велотренажёр","Боксёрская груша"};
 static final Identifier BONUS=Gmr.id("strength");
 static BlockPos at(int x,int y,int z){return new BlockPos(x,y,z);}
 final ServerWorld w; final MinecraftServer server; final Path path; Story s;
 boolean testing;
 final Tester tester=new Tester(this);
 final Skills skills=new Skills(this);
 final Favors favors=new Favors(this);
 final Combat combat=new Combat(this);
 final Actor[] npc=new Actor[6]; final int[] hitDelay=new int[4];
 final Map<BlockPos,Integer> machines=new HashMap<>();
 final District district=new District(this);
 final Map<UUID,Integer> attackAt=new HashMap<>();
 final Map<UUID,String> lastFrame=new HashMap<>();
 final Transit transit=new Transit(this); final Chapter chapter=new Chapter(this);
 final IslandRun island=new IslandRun(this);
 final Autos autos=new Autos(this);
 final Cycles cycles=new Cycles(this);
 final MapFix repairs;
 final Park park=new Park(this); final Encounter encounters=new Encounter(this); final Phone phone=new Phone(this); final Traffic traffic; final Yard yard;
 int tick,lastPage,quiet,retreat; boolean greeted;

 static Game load(MinecraftServer server){
  Path root=server.getSavePath(WorldSavePath.ROOT);
  if(!Files.isRegularFile(root.resolve("gmr-world.txt")))return null;
  try{return new Game(server,root.resolve("gmr-story.json"));}catch(Exception e){throw new IllegalStateException("Не удалось открыть историю ГМР. Проверь gmr-story.json",e);}
 }
 Game(MinecraftServer server,Path path)throws Exception{
  this.server=server;this.path=path;this.w=server.getOverworld();
  testing=Files.isRegularFile(QuestLab.branch(this));Path current=testing?QuestLab.branch(this):path;
  s=Files.exists(current)?JSON.fromJson(Files.readString(current),Story.class):new Story();
  if(s==null||s.stage==null)throw new IOException("Пустое сохранение");
  s.resume();
  try(var f=new BufferedReader(new InputStreamReader(Game.class.getResourceAsStream("/machines.csv")))){
   for(String line:f.lines().toList()){String[] a=line.split(",");machines.put(at(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2])),Integer.parseInt(a[3]));}
  }
  repairs=new MapFix();traffic=new Traffic(w);yard=new Yard(this);
  w.getGameRules().get(net.minecraft.world.GameRules.NATURAL_REGENERATION).set(false,server);
 }
 void save(){
  Path path=testing?QuestLab.branch(this):this.path;
  try{Path temp=path.resolveSibling("gmr-story.tmp");Files.writeString(temp,JSON.toJson(s));
   try{Files.move(temp,path,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
   catch(AtomicMoveNotSupportedException e){Files.move(temp,path,StandardCopyOption.REPLACE_EXISTING);}
  }catch(IOException e){throw new UncheckedIOException(e);}
 }
 List<ServerPlayerEntity> players(){return server.getPlayerManager().getPlayerList();}
 boolean here(ServerPlayerEntity p){return p.getWorld()==w && p.isAlive() && !p.isSpectator();}
 String id(ServerPlayerEntity p){return p.getUuidAsString();}
 boolean close(ServerPlayerEntity p,BlockPos a,double radius){return here(p)&&p.squaredDistanceTo(a.getX()+.5,a.getY(),a.getZ()+.5)<radius*radius;}
 ServerPlayerEntity nearest(BlockPos pos,double dist){
  ServerPlayerEntity best=null;double rr=dist*dist;
  for(ServerPlayerEntity p:players())if(here(p)){double d=p.squaredDistanceTo(Vec3d.ofCenter(pos));if(d<rr){rr=d;best=p;}}
  return best;
 }
 void msg(ServerPlayerEntity p,String text){p.sendMessage(Text.literal("§6ГМР §8› §f"+text),false);}
 void all(String text){for(var p:players())msg(p,text);}
 void status(ServerPlayerEntity p){msg(p,s.objective()+" §7· §fРеспект "+s.respect+"/100 · Уровень "+s.strength(id(p))+" · "+(s.stage.ordinal()>=SCHOOL.ordinal()?s.balance(id(p)):s.money())+" ₽");}
 void home(ServerPlayerEntity p){
  if(s.stage==FIGHT||chapter.busy()||island.busy(p)||s.line>=0||!here(p)||encounters.down(p))return;
  p.teleport(w,.5,78,-.5,-90,0);
 }
 void join(ServerPlayerEntity p){
  lastFrame.remove(p.getUuid());tester.tickets.remove(p.getUuid());
  QuestLab.resume(this,p);phone.welcome(p);island.inventory(p);if(s.stage==GASSIA)chapter.souvenir(p);
  if(!p.isSpectator())p.changeGameMode(GameMode.ADVENTURE);
  p.setSpawnPoint(w.getRegistryKey(),at(0,78,-1),-90f,true,false);
  if(s.stage.ordinal()>=PARKING.ordinal())takeStick(p);
  stick(p,false);bonus(p);if(s.stage!=DELIVER)clearFood(p);msg(p,"Выжить на Гидрострое   §e[G] §f— задания, §e[E] §f— опыт и респект   §e[K] §f— навыки");
  sync(p);
 }
 boolean club(ItemStack stack){return stack.isOf(Items.STICK)&&stack.getName().getString().equals("Палка Акима");}
 void takeStick(ServerPlayerEntity p){
  var inv=p.getInventory();
  for(int n=0;n<inv.size();n++)if(club(inv.getStack(n)))inv.setStack(n,ItemStack.EMPTY);
  var screen=p.currentScreenHandler;
  if(club(screen.getCursorStack()))screen.setCursorStack(ItemStack.EMPTY);
 }
 void stick(ServerPlayerEntity p,boolean request){
  if(!StreetRules.canBorrow(s.stage)){
   if(request)msg(p,"Аким даёт палку только на время задания у 69-й.");
   return;
  }
  if((!request&&s.received.contains(id(p)))||club(p.currentScreenHandler.getCursorStack()))return;
  for(int n=0;n<p.getInventory().size();n++)if(club(p.getInventory().getStack(n)))return;
  ItemStack a=new ItemStack(Items.STICK);a.set(DataComponentTypes.CUSTOM_NAME,Text.literal("Палка Акима").formatted(Formatting.GOLD));
  a.set(DataComponentTypes.ENCHANTMENT_GLINT_OVERRIDE,true);
  a.set(DataComponentTypes.ATTRIBUTE_MODIFIERS,AttributeModifiersComponent.builder().add(EntityAttributes.GENERIC_ATTACK_DAMAGE,new EntityAttributeModifier(Gmr.id("stick"),4,EntityAttributeModifier.Operation.ADD_VALUE),AttributeModifierSlot.MAINHAND).build());
  if(p.giveItemStack(a)){s.received.add(id(p));msg(p,"Получена палка Акима §a+4 к урону");save();}
  else msg(p,"Освободи слот и введи /gmr stick");
 }
 void bonus(ServerPlayerEntity p){
  var pace=p.getAttributeInstance(EntityAttributes.GENERIC_MOVEMENT_SPEED);
  var key=Gmr.id("walk");double speed=s.book(id(p)).ranks[1]*.02;
  if(pace!=null&&(!pace.hasModifier(key)||pace.getModifier(key).value()!=speed)){
   pace.removeModifier(key);if(speed>0)pace.addTemporaryModifier(new EntityAttributeModifier(key,speed,EntityAttributeModifier.Operation.ADD_MULTIPLIED_BASE));
  }
  var at=p.getAttributeInstance(EntityAttributes.GENERIC_ATTACK_DAMAGE);
  if(at==null)return;double amt=s.book(id(p)).ranks[2]*.1;
  if(at.hasModifier(BONUS)&&at.getModifier(BONUS).value()==amt)return;
  at.removeModifier(BONUS);if(amt>0)at.addTemporaryModifier(new EntityAttributeModifier(BONUS,amt,EntityAttributeModifier.Operation.ADD_VALUE));
 }
 void clearFood(ServerPlayerEntity p){
  for(int j=0;j<p.getInventory().size();j++){
   var item=p.getInventory().getStack(j);
   if(item.isOf(Items.PAPER)&&new CustomModelDataComponent(69033).equals(item.get(DataComponentTypes.CUSTOM_MODEL_DATA)))p.getInventory().setStack(j,ItemStack.EMPTY);
  }
 }
 void reset(){
  skills.clear();favors.clear();combat.clear();chapter.clear();transit.clear();island.clear();cycles.reset();autos.reset();phone.clear();for(var p:players())phone.removeParcel(p);
  for(int i=0;i<6;i++)remove(i);encounters.reset();s=new Story();quiet=tick+60;greeted=false;retreat=0;for(var p:players())district.close(p);
  for(var p:players()){island.inventory(p);clearFood(p);for(int i=0;i<p.getInventory().size();i++)if(club(p.getInventory().getStack(i)))p.getInventory().setStack(i,ItemStack.EMPTY);bonus(p);home(p);}
  save();all("Глава начата заново.");syncAll();
 }
 BlockPos walk(int t){
  int[][] steps={{-522,64,0},{-517,64,35},{-514,79,140},{-506,90,235},{-506,91,244}};
  for(int i=1;i<steps.length;i++){int[] u=steps[i-1],v=steps[i];if(t<=v[2]){double f=(double)(t-u[2])/(v[2]-u[2]);return at((int)Math.round(u[0]+(v[0]-u[0])*f),74,(int)Math.round(u[1]+(v[1]-u[1])*f));}}
  return DOOR;
 }
 BlockPos akim(){if(s.late())return chapter.akim();return switch(s.stage){case PARKING->LOT;case WALK->walk(s.walk);case TRAIN,AFTER->DOOR;case EARN,REUNION,BIKE,ISLAND,FOUND,ESCAPE,BRING,DUEL,LESSON->MEET;case SQUARE,TEAM,PRAISE,DONE->IslandRun.PARK;default ->START;};}
 BlockPos target(ServerPlayerEntity p){
  if(favors.active())return favors.target();
  if(s.late())return chapter.target(p);
  return switch(s.stage){
   case SHOP,BUY->MARKET;
   case SEARCH->{BlockPos best=null;double d=1e20;for(int i=0;i<5;i++)if((s.bins&(1<<i))==0){double t=p.squaredDistanceTo(Vec3d.ofCenter(BINS[i]));if(t<d){best=BINS[i];d=t;}}yield best==null?MARKET:best;}
   case SCHOOL,FIGHT->FIELD;
   case BIKE->IslandRun.SHOP_DOOR;
   case ISLAND,FOUND->IslandRun.ISLE;
   case TRAIN->close(p,DOOR,6)||p.getX()>-503&&p.getX()<-482&&p.getZ()>55&&p.getZ()<120?GYM:DOOR;
   default->akim();
  };
 }
 void syncAll(){for(var p:players())sync(p);}
 void sync(ServerPlayerEntity p){
  String leader="",who="",words="";int total=0;
  if(s.line>=0){
   var lines=s.script();total=lines.length;String[] q=lines[s.line].split("\\|",2);
   for(var other:players())if(id(other).equals(s.leader))leader=other.getName().getString();
   who=q[0].equals("Вы")&&!s.leader.equals(id(p))?leader:q[0];words=q[1];
  }
  var a=target(p);
  String tip="";
  if(s.stage==Story.Stage.SEARCH)tip="ПКМ по зелёному контейнеру с белым знаком";
  else if(s.stage==FIGHT)tip="ЛКМ · выбери палку Акима";
  else if(s.stage==TRAIN)tip="ПКМ по тренажёру · пройди мини-игру";
  else if(s.stage==WALK)tip="Если отстанешь, Аким подождёт";
  else if(s.stage==EARN)tip="V · Курьер или сдача вторсырья";
  else if(s.late())tip=chapter.tip(p);
  else if(!island.tip(p).isEmpty())tip=island.tip(p);
  else if(s.stage==DONE)tip="Ищи задания у местных с меткой ✦";
  else tip="ПКМ по персонажу";
  if(favors.active())tip="Поручение района · /gmr cancel для отмены";
  var fr=new Gmr.Frame(favors.active()?favors.goal():s.late()?chapter.objective(p):s.objective(),s.respect,s.strength(id(p)),(s.stage.ordinal()>=SCHOOL.ordinal()?s.balance(id(p)):s.money()),s.stage.ordinal(),s.line,total,s.serial,who,words,leader,id(p).equals(s.leader),a.getX(),a.getY(),a.getZ(),s.bins,4-Integer.bitCount(s.defeated),s.arc.learned?"Чутьё":"",s.arc.cool(id(p),w.getTime()),tip,encounters.visible(),phone.goal(p),players().stream().filter(this::here).map(this::id).filter(u->s.phone.get(u).member).sorted().toList(),players().stream().filter(this::here).filter(chapter::loaded).map(this::id).sorted().toList(),skills.view(p),autos.dash(p));
  String data=JSON.toJson(fr);
  if(!data.equals(lastFrame.get(p.getUuid()))&&ServerPlayNetworking.canSend(p,Gmr.Sync.ID)){
   ServerPlayNetworking.send(p,new Gmr.Sync(data));lastFrame.put(p.getUuid(),data);
  }
 }
 void talk(ServerPlayerEntity p){
  if(!encounters.down(p)&&s.talk(id(p))){lastPage=tick;save();syncAll();}
 }
 void advance(ServerPlayerEntity p,int serial){
  var earlier=s.stage;boolean didFriend=earlier==FRIENDS&&s.arc.done;
  if(!s.next(id(p),serial))return;
  lastPage=tick;
  if(s.line<0){
   int xp=didFriend?55:switch(earlier){
    case INTRO,SHOP->50;
    case BUY,DELIVER,AFTER,RETURN,REUNION,BRING,LESSON,PRAISE,GATE,LOSS,COACH,FINALE,REVEAL->75;
    case LEADS,NEXT,TALE->40;
    default->0;
   };
   if(xp>0)skills.team(xp);
   switch(s.stage){
    case SEARCH->all("Найди пять разных мусорок. Деньги общие.");
    case DELIVER->{
     var lunch=new ItemStack(Items.PAPER);
     lunch.set(DataComponentTypes.CUSTOM_NAME,Text.literal("Обед для Акима").formatted(Formatting.GOLD));
     lunch.set(DataComponentTypes.CUSTOM_MODEL_DATA,new CustomModelDataComponent(69033));
     for(var member:players())if(!member.giveItemStack(lunch.copy()))member.dropItem(lunch.copy(),false);
     all("§aОбед получен. §fПакет у группы, его может отдать любой игрок.");
    }
    case SCHOOL->{all("Аким добавил в общий кошелёк 180 ₽ за доставку. У контейнеров можно сдавать вторсырьё.");for(var a:players()){clearFood(a);stick(a,false);}}
    case FIGHT->{for(int i=2;i<6;i++)if(npc[i]!=null)npc[i].waitTicks=20;all("Спарринг начался! Выиграйте четыре поединка.");}
    case PARKING->{
     retreat=55;
     for(var member:players())takeStick(member);
     all("Палку вернули Акиму. Прокачивай приёмы в дереве навыков [K].");
    }
    case WALK->s.walk=0;
    case EARN->{
     remove(0);
     for(var person:players())s.phone.get(id(person)).note("Аким","Заработайте вместе 2 000 ₽. Доставки и вторсырьё идут в зачёт. Потом к крыльцу 69-й.");
     all("Глава 1 · Финальная встреча. Доступны заказы на телефоне [V].");
    }
    case DONE->{}
    default->{}
   }
   island.afterTalk();chapter.afterTalk(p);all(s.objective());
  }
  save();syncAll();
 }
 void interact(ServerPlayerEntity p,Actor a){
  if(!here(p)||encounters.down(p)||s.line>=0||p.squaredDistanceTo(a)>26)return;
  if(a.getType()==Gmr.CAR){autos.enter(p,a);return;}
  if(favors.interact(p,a))return;
  if(transit.board(p,a)||chapter.interact(p,a)||island.interact(p,a))return;
  int i=a.style();
  if(a.customer){phone.hand(p,a);return;}
  if(a.group>=0){yard.respond(p,a,true);return;}
  if(a.vendor>=0){district.store(p,a.vendor);return;}
  if(i==1&&s.stage!=SHOP&&s.stage!=BUY){
   for(int j=0;j<District.SHOPS.size();j++)if(District.SHOPS.get(j).pos().equals(MARKET)){district.store(p,j);return;}
  }
  if(i==0 && (s.stage==INTRO||s.stage==DELIVER||s.stage==RETURN||s.stage==AFTER||s.stage==REUNION||s.stage==PARKING&&retreat==0))talk(p);
  else if(i==1&&(s.stage==SHOP||s.stage==BUY)&&p.getZ()<552&&p.getZ()>544&&p.getX()>-291&&p.getX()<-282)talk(p);
  else if(i>=2&&i<=5&&s.stage==SCHOOL)talk(p);
  else if(Actor.local(i)){
   if(a.waitTicks>0)return;
   a.waitTicks=72;a.face(p.getX()-a.getX(),p.getZ()-a.getZ());
   boolean woman=i==9||i==10||i>=40&&(i-20)%3==0;
   String words=(woman?new String[]{"У 69-й поле за синим забором.","В GPS есть поиск ближайшего зала.","Чай с пирожком? На рынке есть."}:new String[]{"На рынок? Держись Игнатова.","На острове к вечеру хорошо.","У нас тут все друг друга знают."})[Math.floorMod(a.getId()+tick/120,3)];
   Lines.say(this,a,"Житель ГМР",words);
  }
  else status(p);
 }
 void punch(ServerPlayerEntity p,Actor n){
  if(encounters.down(p))return;
  if(chapter.hit(p,n)||island.hit(p,n))return;
  if(n.group>=0){encounters.defend(p,n);return;}
  int j=n.style()-2;
  if(j<0||j>=4||s.stage!=FIGHT||s.line>=0||!here(p)||p.squaredDistanceTo(n)>16||!p.canSee(n)||tick<attackAt.getOrDefault(p.getUuid(),0))return;
  attackAt.put(p.getUuid(),tick+9);
  int power=StreetRules.sparringDamage(club(p.getMainHandStack()));
  if(power==0){p.sendMessage(Text.literal("§eВозьми палку Акима в основную руку. §fПотерял? /gmr stick"),true);return;}
  int old=s.hp[j];
  if(!s.hit(j,power))return;
  encounters.impact(p,n,old-s.hp[j],s.hp[j]==0);
  if(s.hp[j]==0){skills.team(35);n.setSneaking(true);all("Соперник сдался · "+Integer.bitCount(s.defeated)+"/4");}
  else p.sendMessage(Text.literal("Спарринг · "+s.hp[j]+" / 14"),true);
  if(s.stage==RETURN)all("§a+"+s.lastSchool+" респекта §f· теперь "+s.respect+"/100. Возвращайся к Акиму.");
  save();syncAll();
 }
 void cancel(ServerPlayerEntity p){district.close(p);lastFrame.remove(p.getUuid());}
 boolean use(ServerPlayerEntity p,BlockPos b){
  if(encounters.down(p))return true;
  if(!here(p)||s.line>=0||p.squaredDistanceTo(Vec3d.ofCenter(b))>32)return false;
  if(park.board(p,Vec3d.ofCenter(b))||transit.platform(p)||chapter.use(p,b))return true;
  // The desk can intercept a click aimed at the shopkeeper's face.
  if((s.stage==SHOP||s.stage==BUY) && b.getZ()==547 && b.getX()>=-290 && b.getX()<=-285
       && b.getY()>=77 && b.getY()<=78 && p.getZ()>=548 && p.getZ()<552 && p.getX()>-290 && p.getX()<-284){
   talk(p);return true;
  }
  for(int i=0;i<5;i++)if(BINS[i].equals(b)){
   if(s.stage.ordinal()>=SCHOOL.ordinal()){
    long delay=s.recycle(id(p),i,System.currentTimeMillis());
    if(delay==0){msg(p,"Сдано вторсырьё · +"+Math.round(90*(1+.05*s.book(id(p)).ranks[3]))+" ₽");save();syncAll();}
    else msg(p,"Следующая сдача через "+((delay+999)/1000)+" с.");
    return true;
   }
   if(s.search(i)){all(p.getName().getString()+" нашёл 20 ₽. В кошельке группы "+(s.stage.ordinal()>=SCHOOL.ordinal()?s.balance(id(p)):s.money())+" ₽.");save();syncAll();}
   else msg(p,(s.bins&(1<<i))!=0?"Эту мусорку уже проверили.":"Сначала загляни в магазин на рынке.");
   return true;
  }
  if(!machines.containsKey(b))return district.counter(p,b);
  if(s.stage.ordinal()<TRAIN.ordinal()){msg(p,"Сначала встреться с Акимом на парковке «Ленты» по сюжету.");return true;}
  if(district.open.containsKey(p.getUuid()))return true;
  long wait=s.remaining(id(p),b.asLong(),System.currentTimeMillis());
  if(wait>0){long seconds=(wait+999)/1000;msg(p,"Этот тренажёр занят ещё "+seconds/60+" мин "+seconds%60+" сек. Попробуй соседний.");return true;}
  if(s.strength(id(p))>=100&&s.stage!=TRAIN){msg(p,"Уровень уже на максимуме.");return true;}
  district.train(p,b,machines.get(b));return true;
 }
 void remove(int i){if(npc[i]!=null){npc[i].discard();npc[i]=null;}}
 void keep(int i,BlockPos at){
  Actor a=npc[i];
  if(a!=null&&a.isRemoved())npc[i]=a=null;
  var p=nearest(at,CityView.NPC);
  if(p==null){remove(i);return;}
  if(a==null && w.isChunkLoaded(at)){
   a=npc[i]=Gmr.spawn(w,i,at.getX()+.5,at.getY(),at.getZ()+.5);
   if(a!=null)a.face(p.getX()-a.getX(),p.getZ()-a.getZ());
  }
  if(a==null)return;
  if(a.waitTicks>0)a.waitTicks--;
  if(a.stun>0)return;
  if(a.isGlowing())a.setGlowing(false);
  if(i>=2&&s.stage==FIGHT&&s.line<0){
   p=null;double near=29*29;
   for(var q:players())if(here(q)&&!encounters.immune(q)&&q.squaredDistanceTo(a)<near){p=q;near=q.squaredDistanceTo(a);}
   if(p!=null&&close(p,FIELD,22)&&a.squaredDistanceTo(Vec3d.ofCenter(FIELD))<420){
    if(combat.cast(a,p,89+i-2,-1))return;
    double d=a.squaredDistanceTo(p);
    if(tick%6==0)a.getNavigation().startMovingTo(p,1.04);
    a.getLookControl().lookAt(p,40,40);
    if(d<5&&a.waitTicks==0&&a.canSee(p)){
     a.waitTicks=30+i*2;a.swingHand(Hand.MAIN_HAND,true);
     if(encounters.hit(p,a,2f))for(int j=2;j<=5;j++)if(npc[j]!=null)npc[j].waitTicks=60;
    }
    return;
   }
  }
  if(i==0&&(island.inAction()||s.stage==RUMBLE||s.stage==EVAC))return;
  if(i==0&&s.stage==WALK){
   double d=a.squaredDistanceTo(Vec3d.ofBottomCenter(at));
   if(d>.15&&tick%4==0)a.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,1.05);
   if(d>20)a.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,a.getYaw(),0);
  }else if(a.squaredDistanceTo(Vec3d.ofBottomCenter(at))>2.5){
   if(tick%15==0)a.getNavigation().startMovingTo(at.getX()+.5,at.getY(),at.getZ()+.5,1);
   if(a.squaredDistanceTo(Vec3d.ofBottomCenter(at))>160)a.refreshPositionAndAngles(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
  }else{
   a.getNavigation().stop();if(a.squaredDistanceTo(p)<90)a.getLookControl().lookAt(p,40,35);
  }
 }
 boolean reunionAlert;
 void grant(ServerPlayerEntity p,int amount){
  s.grant(id(p),amount);save();syncAll();phone.show(p,false,-1,"");
  msg(p,"Начислено "+amount+" ₽. Баланс "+s.balance(id(p))+" ₽. Команда не меняет заработок для Акима.");
 }
 void tick(){
  tick++;skills.tick();combat.tick();park.tick();cycles.tick();autos.tick();if(players().isEmpty())return;
  if((tick&3)==1)repairs.tick(w);
  if(tick%10==0 && s.stage.ordinal()>=PARKING.ordinal())for(var q:players())takeStick(q);
  if(s.stage==REUNION&&!reunionAlert){
   reunionAlert=true;all("§aЗаработано 2 000 ₽! §fАким ждёт у крыльца 69-й.");
   for(var q:players())s.phone.get(id(q)).note("Аким","Красавцы! Я у крыльца 69-й. Выбери в GPS «Сюжет».");
   save();syncAll();
  }else if(s.stage!=REUNION)reunionAlert=false;
  if(retreat>0){
   if(npc[0]!=null&&retreat==55)npc[0].getNavigation().startMovingTo(-9,78,2,1.2);
   if(--retreat==0)remove(0);
  }else if(chapter.hideAkim())remove(0);else keep(0,akim());
  keep(1,MARKET);
  for(int i=0;i<4;i++)if((s.stage==SCHOOL||s.stage==FIGHT)&&s.hp[i]>0)keep(i+2,KIDS[i]);else if(npc[i+2]==null||npc[i+2].stun<=0)remove(i+2);
  if(s.line>=0){
   var active=players().stream().filter(p->id(p).equals(s.leader)).findFirst().orElse(null);
   // Do not debit a purchase if the player who confirmed it left.
   if(s.stage==COACH&&(active==null||!here(active)||encounters.down(active))){
    s.line=-1;s.serial++;s.leader="";save();syncAll();
    all("Виктор · Оплату отменил. Кто оплачивает курс, подойдите ко мне ещё раз.");
   }else if(active==null||encounters.down(active)){var next=players().stream().filter(q->!encounters.down(q)).findFirst();if(next.isEmpty()){encounters.tick();return;}s.leader=id(next.get());s.serial++;lastPage=tick;save();syncAll();}
   else if(tick-lastPage>=280)advance(active,s.serial);
  }else if(s.stage==INTRO){
   var p=nearest(START,9);
   if(p!=null){
    if(!greeted){all("§eАким§f  Эй, подходи сюда!");Lines.say(this,npc[0],"Аким","Эй, подходи сюда!");greeted=true;quiet=tick+55;}
    if(tick>=quiet&&close(p,START,5))talk(p);
   }
  }else if(s.stage==PARKING&&retreat==0){
   var p=nearest(LOT,5);if(p!=null)talk(p);
  }else if(s.stage==REUNION){
   var p=nearest(MEET,4);if(p!=null&&!encounters.down(p)&&npc[0]!=null&&p.canSee(npc[0]))talk(p);
  }else if(s.stage==WALK){
   if(nearest(akim(),10)!=null){s.walk++;if(s.walk%40==0)save();}
   if(s.walk>=244){s.stage=TRAIN;save();syncAll();all("Вход под жёлтой вывеской. Тренажёры наверху и внизу.");}
  }
  for(var p:players()){

   if(tick%40==0)bonus(p);
   if(tick%8==0)sync(p);
  }
  if(tick%100==0){tester.expire();lastFrame.keySet().removeIf(u->server.getPlayerManager().getPlayer(u)==null);attackAt.keySet().removeIf(u->server.getPlayerManager().getPlayer(u)==null);}
  district.tick();traffic.tick(tick);yard.tick();favors.tick();encounters.tick();island.tick();chapter.tick();transit.tick();phone.tick();
 }
}
