package ru.gmr;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.test.*;
import net.minecraft.world.level.storage.LevelStorage;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.resource.VanillaDataPackProvider;
import net.minecraft.util.math.*;
import java.util.*;
import java.nio.file.Files;
import java.nio.file.*;
import com.mojang.authlib.GameProfile;
import static ru.gmr.Story.Stage.*;
public class Life implements DedicatedServerModInitializer {
 static Game game; static TestServer server; static ServerWorld w; static ServerPlayerEntity a,b;
 static void cadence(Actor npc){
  var c=game.combat;go(a,new BlockPos(0,151,1));var crowd=new ArrayList<Actor>();
  for(int j=0;j<4;j++)crowd.add(Gmr.spawn(w,72,.5+j*.35,151,3.5));
  int first=game.tick,last=-9999,bleed=-9999,blind=-9999,starts=0;
  int[] prev={-9999,-9999,-9999,-9999};
  for(int t=0;t<1200;t++){
   game.tick++;a.setHealth(20);c.tick();
   for(int j=0;j<4;j++){
    var enemy=crowd.get(j);var state=c.states.get(enemy);int before=state==null?0:state.turn;
    c.cast(enemy,a,j==3?11:j,-1);state=c.states.get(enemy);
    if(state.turn>before){
     check(game.tick-last>=100&&game.tick-prev[j]>=260,"crowded casts "+t);
     if(state.move==0){check(game.tick-bleed>=260,"bottle chain");bleed=game.tick;}
     if(state.move==1){check(game.tick-blind>=260,"blind chain");blind=game.tick;}
     prev[j]=last=game.tick;starts++;
    }
   }
  }
  check(starts>=5&&starts<=12,"one minute group starts "+starts);
  for(var e:crowd)e.discard();
  log("4 enemies in 60s: "+starts+" specials, group gap and repeat control PASS");
  c.clear();a.setHealth(20);a.clearStatusEffects();
  for(int i=0;i<81;i++){game.tick++;c.tick();c.cast(npc,a,0,-1);}
  var s=c.states.get(npc);check(s.running,"parry test");game.skills.stop(npc,10);
  int due=s.next;check(due-game.tick>=260,"interrupted cooldown");
  npc.stun=0;
  for(int i=0;i<70;i++){game.tick++;c.tick();}
  check(c.states.get(npc)==s,"cooldown reset out of combat");
  while(game.tick<due-1){game.tick++;c.tick();c.cast(npc,a,0,-1);check(!s.running,"interrupted cast restarted");}
  game.tick++;c.tick();c.cast(npc,a,0,-1);check(s.running,"stalled after cooldown");
  int old=game.s.arc.enemy;
  for(int phase=1;phase<=3;phase++){
   c.clear();game.s.arc.enemy=phase==1?Arc.HEALTH[1]:phase==2?Arc.HEALTH[1]/2:1;
   int count=0;last=-9999;
   for(int t=0;t<1200;t++){
    a.setHealth(20);game.tick++;c.tick();c.cast(npc,a,99,1);
    var wind=c.states.get(npc);
    if(wind.turn>count){
     check(t>=60&&game.tick-last>=180-20*phase,"boss cadence");
     check(wind.rest==180-20*phase&&wind.phase==phase,"boss delay");
     last=game.tick;count++;
    }
   }
   check(count>=4&&count<=9,"boss casts "+count);
   log("Boss phase "+phase+" in 60s: "+count+" specials PASS");
  }
  game.s.arc.enemy=old;a.setHealth(20);a.clearStatusEffects();a.setVelocity(Vec3d.ZERO);npc.waitTicks=0;
 }
 static void log(String s){System.out.println("[LIFE] "+s);}
 public void onInitializeServer(){
  try{
   log("start");
   var thread=Thread.currentThread(); new Thread(()->{try{for(int j=0;j<12;j++){Thread.sleep(15000);log("trace");for(var e:thread.getStackTrace())log(e.toString());}System.exit(7);}catch(Exception e){}}).start();
   net.minecraft.Bootstrap.initialize();
   var root=Path.of("testmaps");
   Slots.install(root,Slots.TEMPLATE);
   var session=LevelStorage.create(root).createSession(Slots.TEMPLATE);
   var packs=VanillaDataPackProvider.createManager(session);
   var test=new TestFunction("gmr","gmrprobe","empty",80,0L,true,c->c.complete());
   server=TestServer.create(Thread.currentThread(),session,packs,List.of(test),new BlockPos(0,64,0));
   log("bootstrap");
   if(!server.setupServer())throw new AssertionError("setup failed");
   w=server.getOverworld();game=Gmr.game=Game.load(server);
   if(game==null)throw new AssertionError("game");
   log("world "+w.getBlockState(new BlockPos(0,77,0)));
   a=make("April");b=make("River");log("players="+game.players().size());
   testLab();additions();funfair();changes();scenario();log("TEST PASS");System.exit(0);
  }catch(Throwable fail){fail.printStackTrace();System.exit(2);}
 }
 static ServerPlayerEntity make(String name){
  var p=new ServerPlayerEntity(server,w,new GameProfile(UUID.nameUUIDFromBytes(name.getBytes()),name),net.minecraft.network.packet.c2s.common.SyncedClientOptions.createDefault());p.networkHandler=new net.fabricmc.fabric.impl.event.interaction.FakePlayerNetworkHandler(p);server.getPlayerManager().getPlayerList().add(p);
  try{
   var pm=server.getPlayerManager();
   for(var f:net.minecraft.server.PlayerManager.class.getDeclaredFields())if(f.getType()==Map.class&&f.getGenericType().getTypeName().contains(ServerPlayerEntity.class.getName())){
    f.setAccessible(true);((Map)f.get(pm)).put(p.getUuid(),p);
   }
   if(pm.getPlayer(p.getUuid())!=p)throw new AssertionError("player registry");
  }catch(Exception e){throw new RuntimeException(e);}
  game.join(p);return p;
 }
 static void load(BlockPos t){
  for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)w.getChunk((t.getX()>>4)+x,(t.getZ()>>4)+z);
 }
 static void go(ServerPlayerEntity p,BlockPos t){
  load(t);p.stopRiding();p.refreshPositionAndAngles(t.getX()+.5,t.getY(),t.getZ()+.5,0,0);p.setOnGround(true);
 }
 static void check(boolean value,String what){
  if(!value)throw new AssertionError(what+" at "+game.s.stage+" "+game.s.objective()+" line "+game.s.line);
 }
 static void talk(Story.Stage end){
  check(game.s.line>=0,"dialogue");
  int count=0;
  while(game.s.line>=0){
   check(++count<60,"loop");check(Lines.ids.containsKey(game.s.script()[game.s.line].split("[|]",2)[1]),"missing voice");
   var lead=game.s.leader.equals(game.id(a))?a:b;
   int t=game.s.serial;game.advance(lead==a?b:a,t);check(game.s.serial==t,"spectator");game.advance(lead,t);
  }
  check(game.s.stage==end,"expected "+end);log("→ "+end+" ["+count+"]");
 }
 static void time(long t){((net.minecraft.world.level.ServerWorldProperties)w.getLevelProperties()).setTime(t);}
 static void next(int n){
  while(n-->0){time(w.getTime()+1);game.tick();}
 }
 static void click(Actor n){
  check(n!=null,"missing actor");
  check(a.canSee(n),"hidden actor "+n.getName().getString()+" "+n.getPos()+" from "+a.getPos());
  game.interact(a,n);
 }
 static void at(BlockPos t){
  go(a,t.add(0,0,1));next(2);
 }
 static void drill(){
  var ui=game.district.open.get(a.getUuid());check(ui!=null,"missing exercise");
  var d=ui.drill();check(d!=null,"wrong session");
  while(d.reps<d.sequence.length()&&game.tick<d.start+500){
   int k=d.sequence.charAt(d.reps)-48;int n=d.reps;
   if(d.kind==2)while(Math.abs(Drill.pointer(game.tick-d.start)-.5)>.21)next(1);
   game.district.input(a,ui.token(),k);
   check(d.reps>n,"press "+k+" n="+n+" misses="+d.misses+" p="+a.getPos()+" at="+ui.pos()+" valid="+game.district.valid(a,ui)+" active="+game.district.open.containsKey(a.getUuid())+" tick="+game.tick+" last="+d.last);next(d.kind==2?10:4);
  }
  check(d.complete(),"drill failed");
 }
 static void lab(String action){
  var lab=game.tester;var t=lab.snapshot(a,false,"",false);
  lab.request(a,t.token()+" "+action);
 }
 static void testLab()throws Exception{
  var lab=game.tester;String id=game.id(a);go(a,Game.START);go(b,Game.START);
  game.s=new Story();game.s.stage=EARN;game.s.grant(id,100);game.save();
  var original=a.getPos();var partner=b.getPos();
  log("default perms "+a.getCommandSource().hasPermissionLevel(2)+" "+b.getCommandSource().hasPermissionLevel(2));
  server.getPlayerManager().getOpList().add(new net.minecraft.server.OperatorEntry(a.getGameProfile(),2,false));
  check(Tester.allowed(a),"host role");check(!Tester.allowed(b),"guest role");
  lab.request(b,"open");check(!lab.tickets.containsKey(b.getUuid()),"guest denied");
  check(server.getCommandManager().getDispatcher().execute("gmr tester",a.getCommandSource())==1,"tester command");
  check(lab.tickets.containsKey(a.getUuid()),"missing ticket");
  lab("copy -");check(game.testing,"copy");String file=Files.readString(game.path);
  int balance=game.s.balance(id);
  var v=lab.snapshot(a,true,"",false);
  lab.request(a,v.token()+" cash 876");lab.request(a,v.token()+" cash 876");
  check(game.s.balance(game.id(b))==balance+876&&game.s.teamEarned==0,"money and reuse gate");
  lab("cash 1000001");lab("cash -4");lab("cash 0");check(game.s.balance(id)==balance+876,"bad money accepted");
  lab("xp 10001");check(game.s.strength(id)==0,"xp limit");
  lab("xp 357");check(game.s.strength(id)==3&&game.s.book(id).xp==57&&game.s.strength(game.id(b))==0,"custom xp");
  game.s.book(id).learn(36,3);lab("xp 43");check(game.s.strength(id)==4&&game.s.book(id).xp==0,"exact with passive");
  lab("step -");check(game.s.stage==REUNION&&game.s.teamEarned==2000,"goal");
  lab("tp -");check(game.close(a,Game.MEET,5)&&b.squaredDistanceTo(partner)<.05,"teleported partner");
  check(Files.readString(game.path).equals(file),"campaign modified");
  lab("restore -");check(!game.testing&&game.s.stage==EARN&&game.s.balance(id)==balance&&game.s.strength(id)==0&&a.squaredDistanceTo(original)<.01,"restore copy");
  lab("jump intro");check(game.testing&&game.s.stage==INTRO,"jump intro");
  int i=0;
  while(game.s.stage!=GASSIA&&i++<120){
   var before=lab.marker(a);var x=lab.snapshot(a,true,"",false);
   log("Step "+i+" "+game.s.stage+" "+x.step());
   lab.request(a,x.token()+" step -");check(!lab.marker(a).equals(before),"stalled");
  }
  check(game.s.stage==GASSIA&&game.s.arc.learned&&game.s.hasCity()&&game.s.received.contains("toy/"+id),"story end");
  lab("restore -");check(!game.testing&&game.s.stage==EARN,"second restore");
  game.s.stage=GASSIA;game.s.favor=4;
  for(int q=0;q<4;q++)lab("step -");
  check(game.s.favor==-1&&game.s.respect==-44,"favor");
  var account=game.phone.account(a);check(account.join()&&account.accept(0),"order setup");
  var store=District.SHOPS.get(account.job().store()).pos();lab("order -");check(game.close(a,store,5.3),"seller");
  check(account.pickup(account.job().store()),"pickup");
  var job=account.job();lab("order -");check(game.close(a,new BlockPos(job.x(),job.y(),job.z()),4.7),"customer");
  account.cancel();log("Tester courier destinations PASS");
  int n=0;
  for(var entry:QuestLab.ALL.entrySet()){
   game.s=QuestLab.prepare(entry.getValue(),id);QuestLab.fund(game.s,id);
   var pos=lab.target(a);if(pos==null)continue;
   var dest=lab.landing(a,pos,game.s.stage==SEARCH_WATER);
   check(dest!=null,"landing "+entry.getKey()+" at "+pos);
   n++;
  }
  game.s=new Story();game.s.stage=SHOP;lab("tp -");check(game.close(a,Game.MARKET,5)&&a.getZ()>=548,"inside shop");
  var ticket=lab.snapshot(a,false,"",false);game.s.stage=SEARCH;
  lab.request(a,ticket.token()+" step -");check(game.s.stage==SEARCH&&game.s.bins==0,"stale button");
  game.s.stage=TRAIN;lab("xp 10000");check(game.s.train(id,77231L,1000)&&game.s.stage==AFTER,"cap training");
  log("TESTER PASS "+n+" destinations. Grants, access, copy, steps, handoff and restore verified.");
  game.s=new Story();game.tester.tickets.clear();game.s.stage=EARN;game.save();
 }
 static void additions()throws Exception{
  go(a,Game.START);go(b,Game.START);
  game.s=new Story();game.s.stage=EARN;game.s.respect=17;game.s.grant(game.id(b),543);game.save();
  var before=Files.readString(game.path);
  a.getInventory().setStack(3,new net.minecraft.item.ItemStack(net.minecraft.item.Items.BRICK,23));
  var dm=server.getCommandManager().getDispatcher();
  var source=a.getCommandSource().withLevel(4);
  check(dm.execute("gmr quest list",source)>0,"command list");
  for(var entry:QuestLab.ALL.entrySet()){
   String name=entry.getKey();
   check(dm.execute("gmr quest start "+name,source)==1,"start "+name);
   check(game.s.stage==entry.getValue().stage(),"test stage");
   check(game.testing&&Files.readString(game.path).equals(before),"test isolation");
   load(a.getBlockPos());next(2);
   if(name.equals("fight"))check(game.club(a.getInventory().getStack(0))&&game.club(b.getInventory().getStack(0))&&game.npc[2]!=null,"stick");
   if(name.equals("buy"))check(game.s.money()==100,"market cash");
   if(name.equals("escape"))check(game.island.holding(a)&&game.s.hasCity(),"escape");
   if(name.equals("coach"))check(game.s.balance(game.id(a))==5000,"coach cash");
   if(name.equals("bout5"))check(game.s.arc.enemy==Arc.HEALTH[4]&&game.s.arc.learned,"boss");
   if(name.equals("duel3"))check(game.s.round==3&&game.s.required()==3,"duel3");
  }
  check(dm.execute("gmr quest restore",source)==1&&!game.testing,"restore");
  check(game.s.stage==EARN&&game.s.respect==17&&game.s.balance(game.id(b))==723,"restore cash");
  check(a.getInventory().getStack(3).getCount()==23,"inventory backup");
  log("Jumps + restore OK "+QuestLab.ALL.size());
  for(RoadLine line:RoadLine.lines){
   for(var c:line.calls){
    var t=line.pose(c.arrive());
    check(t.at()==c.stop()&&line.pose(c.arrive()+RoadLine.DWELL-1).at()==c.stop(),"bad call");
   }
  }
  var buses=game.transit.buses;buses.clear();var run=buses.runs.get(0);
  for(int dir:new int[]{0,6,10}){
   var line=RoadLine.lines.get(dir);
   var c=line.calls[1];var d=RoadLine.stops.get(c.stop());
   go(a,new BlockPos(d.x(),d.y(),d.z()));go(b,a.getBlockPos());
   run.dir=dir;run.clock=c.arrive();buses.tick();
   var v=run.actor;check(v!=null&&v.busStop==c.stop(),"bus at stop");
   game.s.wallets.put("@team",-131);buses.board(a,v);check(!a.hasVehicle()&&game.s.balance(game.id(a))==49,"insufficient funds");
   game.s.grant(game.id(a),1);buses.board(a,v);buses.board(a,v);
   game.s.grant(game.id(b),50);int wallet=game.s.balance(game.id(b));buses.board(b,v);
   check(v.getPassengerList().size()==2&&game.s.balance(game.id(a))==0&&game.s.balance(game.id(b))==wallet-50,"ticket");
   buses.tick();check(a.getY()>v.getY()+.46&&a.getY()<v.getY()+.66,"bus floor");
   if(dir==6){
    int elapsed=0;
    for(int it=0;it<2400;it++){
     if(it%65==0)load(BlockPos.ofFloored(v.getPos()));
     buses.tick();elapsed++;
     if(v.busStop>=0&&v.busStop!=c.stop())break;
     check(a.getVehicle()==v&&b.getVehicle()==v,"ride broke");
     check(Math.abs(a.getY()-v.getY()-.55)<.28,"seating on ramp");
    }
    check(v.busStop==line.calls[2].stop(),"next station reached "+v.busStop);
    check(game.s.balance(game.id(a))==0&&game.s.balance(game.id(b))==wallet-50,"unchanged ticket");
    log("bus ride PASS, ticks "+elapsed);
   }
   a.stopRiding();b.stopRiding();buses.clear();
  }
  log("Trolley, bus and minibus boarding/payment PASS");
  for(int kind:new int[]{12,18,90,93,200,212,220}){
   go(a,Game.START);
   var v=Gmr.spawn(w,kind,3.5,78,-.5);v.setYaw(0);
   var box=Box.of(new Vec3d(3.5,78.91,VehicleCollision.len(v)-.95),.54,1.76,.54);
   check(!w.getEntityCollisions(a,box).isEmpty(),"body collision "+kind);
   check(w.getEntityCollisions(a,box.offset(3.5,0,0)).isEmpty(),"false positive "+kind);
   v.discard();
  }
  go(a,new BlockPos(33,77,-835));check(!w.getEntityCollisions(a,Box.of(new Vec3d(33,77.9,-834.5),.55,1.77,.55)).isEmpty(),"parked collision");
  log("Body collisions PASS");
 }
 static void funfair(){
  check(game.transit.buses.runs.size()==42,"dispatch size");
  check(Park.sites.size()==47,"park size");
  game.s=new Story();game.s.stage=EARN;game.s.line=-1;
  int poses=0,rides=0,blocked=0;
  for(var r:Park.sites){
   BlockPos pad=BlockPos.ofFloored(r.exit());
   go(a,pad);go(b,pad);
   check(!w.getBlockState(pad.down()).isAir()&&w.getBlockState(pad).isAir()&&w.getBlockState(pad.up()).isAir(),"pad "+r);
   check(Park.closest(a.getPos(),4.4)==r,"gate "+r);
   check(game.use(a,pad.down())&&a.hasVehicle(),"board "+r);
   var actor=(Actor)a.getVehicle();check(actor.getType()==Gmr.RIDE&&actor.style()/32==r.id(),"seat assignment");
   check(game.park.board(b,r.exit())&&(b.hasVehicle()==(r.seats()>1)),"occupancy "+r.name());
   if(b.hasVehicle()){
    check(b.getVehicle()!=actor&&((Actor)b.getVehicle()).style()!=actor.style(),"double booking");
    b.stopRiding();
   }
   game.park.tick();
   for(int seat=0;seat<r.seats();seat++)for(int i=0;i<r.period();i++){
    var pos=r.at(i,seat);var q=r.at(i+1,seat);poses++;
    check(Double.isFinite(pos.y())&&pos.y()>=r.y()&&pos.y()<=r.y()+36,"trajectory");
    check(Vec3d.ofCenter(BlockPos.ofFloored(q.x(),q.y(),q.z())).squaredDistanceTo(pos.x(),pos.y(),pos.z())<5,"teleport");
    var block=BlockPos.ofFloored(pos.x(),pos.y()+1.25,pos.z());
    if(w.getBlockState(block).isSolidBlock(w,block)){if(blocked<8)log("occupied "+r.name()+" "+block);blocked++;}
   }
   time(w.getTime()+13);game.park.tick();check(a.getVehicle()==actor,"midway");
   if(r.id()%2==0)a.stopRiding();else time(w.getTime()+r.duration());
   game.park.tick();check(!a.hasVehicle()&&game.park.trips.isEmpty()&&a.squaredDistanceTo(r.exit())<.4&&a.fallDistance==0,"exit "+r);
   rides++;
  }
  log("Park "+CityView.LABEL+" "+rides+" rides / "+poses+" sample positions / "+blocked+" obstructed");
  check(blocked==0,"park clearance");
 }
 static void fleetTest(){
  Story old=game.s;game.s=new Story();game.s.stage=GASSIA;
  var autos=game.autos;var id=a.getUuid();var uid=game.id(a);go(b,Game.START);
  for(int x=-5;x<=5;x++)for(int z=-5;z<=42;z++){
   int y=z<8?150:z<14?150:z<24?149:148;
   for(int dy=145;dy<=154;dy++)w.setBlockState(new BlockPos(x,dy,z),(dy==y?(z>=8&&z<14?net.minecraft.block.Blocks.STONE_SLAB:net.minecraft.block.Blocks.STONE):net.minecraft.block.Blocks.AIR).getDefaultState());
  }
  go(a,new BlockPos(0,151,1));autos.action(a,"buy 0");check(game.s.autoMask==0,"free car");
  game.s.grant(uid,450000);int money=game.s.balance(uid);
  for(int i=0;i<9;i++){
   autos.action(a,"buy "+i);autos.action(b,"buy "+i);
   money-=Autos.CATALOG[i].price();check(game.s.balance(uid)==money,"double debit "+i);
   check((autos.info(b).mask()&1<<i)!=0,"co-op garage");
   go(a,new BlockPos(0,151,1));autos.action(a,"call "+i);
   var ride=autos.rides.get(id);
   check(ride!=null&&a.getVehicle()==ride.car&&ride.model==i,"call "+i);
   if(i==0){
    go(b,new BlockPos(2,151,1));game.interact(b,ride.car);
    check(b.getVehicle()==ride.car,"passenger");
    autos.input(b,1);check(ride.input==16,"passenger controls");
   }
   int time=0;
   while(ride.car.getZ()<30&&++time<110){game.tick++;autos.input(a,1);autos.tick();}
   check(time<110&&Math.abs(ride.car.getY()-149)<.1,"road steps "+i+" "+ride.car.getPos());
   for(int k=0;k<15;k++){game.tick++;autos.input(a,16);autos.tick();}
   check(ride.speed==0,"braking "+i);
   for(int k=0;k<155&&ride.car.getZ()>4.5;k++){game.tick++;autos.input(a,2);autos.tick();}
   check(ride.car.getZ()<=4.5&&Math.abs(ride.car.getY()-151)<.1,"uphill "+i+" "+ride.car.getPos());
   if(i==0){
    b.stopRiding();go(b,Game.START);
    for(int k=0;k<10;k++){game.tick++;autos.input(a,2|8);autos.tick();}
    check(ride.speed<0&&ride.car.getYaw()<0,"reverse steer");
   }
   a.stopRiding();autos.remove(id);
  }
  check(Game.JSON.fromJson(Game.JSON.toJson(game.s),Story.class).autoMask==511,"garage save");
  log("9 car models, two players, debit, steering, braking, reverse, slab descent/ascent and ownership PASS");
  for(int y=149;y<153;y++)for(int x=-4;x<5;x++)w.setBlockState(new BlockPos(x,y,34),net.minecraft.block.Blocks.STONE.getDefaultState());
  go(a,new BlockPos(0,151,1));autos.action(a,"call 2");var r=autos.rides.get(id);
  for(int t=0;t<74;t++){game.tick++;autos.input(a,1);autos.tick();}
  check(r.car.getZ()>28&&r.car.getZ()<32.5,"tunnel through wall "+r.car.getZ());
  a.stopRiding();autos.remove(id);log("Car wall collision PASS");
  go(a,new BlockPos(2,151,1));
  var ai=Gmr.spawn(w,16,.5,151,1.5);
  var lane=new Traffic.Lane(new Vec3d[]{ai.getPos(),ai.getPos().add(0,0,1)},0,new byte[]{7,7});
  var run=new Traffic.Run(ai,lane,0);game.traffic.active.add(run);
  autos.enter(a,ai);check(a.getVehicle()==ai&&!autos.dash(a).driver(),"ride as passenger in traffic");
  a.stopRiding();game.traffic.active.remove(run);ai.discard();log("AI taxi passenger PASS");
  var space=VehicleCollision.spaces.stream().filter(s->Math.abs(s.pos().x)<800&&Math.abs(s.pos().z)<800&&s.yaw()%90==0).sorted(Comparator.comparingDouble(s->s.pos().squaredDistanceTo(Vec3d.ZERO))).toList();
  VehicleCollision.Space picked=null;
  for(var s:space.subList(0,Math.min(30,space.size()))){
   var pos=s.pos();go(a,BlockPos.ofFloored(pos));
   if(autos.surface(pos,s.yaw(),s.model(),null,a,s.id())==null)continue;
   var side=Vec3d.fromPolar(0,s.yaw()+90).multiply(1.38);a.setPosition(pos.add(side));a.setOnGround(true);
   if(!autos.visible(a,pos))continue;
   picked=s;break;
  }
  check(picked!=null,"missing accessible parked car");
  autos.action(a,"near");check(!autos.puzzles.containsKey(id),"no pick bypass");
  autos.action(a,"pick");autos.action(a,"pick");check(autos.count(a)==2,"pick purchase");
  var sight=VehicleCollision.aimed(a.getEyePos(),picked.pos().add(0,.84,0),Set.of());
  check(sight!=null&&sight.id()==picked.id(),"door raycast");
  check(VehicleCollision.aimed(a.getEyePos(),picked.pos().add(0,.84,0),Set.of(picked.id()))==null,"hidden door");
  autos.action(a,"parked "+sight.id());var q=autos.puzzles.get(id);check(q!=null,"open puzzle");autos.solve(a,q.id(),q.pattern());check(!a.hasVehicle(),"puzzle too early");
  game.tick+=55;autos.solve(a,q.id(),"xxxx");check(!a.hasVehicle()&&autos.count(a)==1,"wrong answer");
  autos.action(a,"near");q=autos.puzzles.get(id);game.tick+=55;autos.solve(a,q.id(),q.pattern());
  r=autos.rides.get(id);check(r!=null&&r.slot==q.slot()&&autos.missing.contains(q.slot()),"theft");
  var stolen=VehicleCollision.spaces.get(q.slot());
  var probe=Box.of(stolen.pos().add(0,.55,0),.15,.15,.15);
  check(!VehicleCollision.parkedAt(probe,null),"parked ghost after theft");
  autos.solve(a,q.id(),q.pattern());check(autos.rides.get(id)==r&&autos.count(a)==0,"replay");
  a.stopRiding();autos.remove(id);check(VehicleCollision.parkedAt(probe,null),"parked restoration");
  log("Street parking, item, wrong and correct puzzle, replay, parked collision restore PASS");
  go(a,new BlockPos(0,151,1));autos.start(a);r=autos.rides.get(id);
  check(r!=null&&r.fleet&&r.fare!=null,"taxi start");var f=r.fare;
  int bal=game.s.balance(uid);
  for(int i=0;i<2;i++){
   var loc=r.fare.kerb();load(BlockPos.ofFloored(loc));r.car.setPosition(loc);r.car.updatePassengerPosition(a);
   for(int t=0;t<21;t++){game.tick++;autos.tick();}
   if(i==0)check(r.fare.aboard()&&r.customer.getVehicle()==r.car,"pickup");
  }
  check(game.s.balance(uid)==bal&&r.fare!=null,"no payment via teleport");
  r.meters=f.distance();
  for(int t=0;t<25;t++){game.tick++;autos.tick();}
  check(r.fare==null&&r.customer==null&&game.s.balance(uid)==bal+f.price()*85/100&&game.s.taxiTrips==1,"drop off");
  autos.start(a);check(r.fare!=null,"repeat");autos.action(a,"cancel");check(r.fare==null,"cancel");
  log("Taxi passenger, location checks, meter, hire fee and single payout PASS");
  a.stopRiding();autos.remove(id);
  var order=new Autos.Fare(7,4,5,245,412,"Илья",false);
  var entry=order.kerb();var exit=order.board().kerb();
  for(int m=0;m<245;m+=14)load(BlockPos.ofFloored(entry.lerp(exit,m/245d)));
  load(BlockPos.ofFloored(exit));go(a,BlockPos.ofFloored(entry));
  a.setPosition(entry);a.setYaw((float)Math.toDegrees(Math.atan2(entry.x-exit.x,exit.z-entry.z)));
  autos.action(a,"call 8");r=autos.rides.get(id);
  check(r!=null&&!r.fleet,"taxi street spawn at "+entry);r.fare=order;
  bal=game.s.balance(uid);
  for(int t=0;t<21;t++){game.tick++;autos.tick();}
  check(r.fare.aboard(),"city pickup");
  for(int t=0;t<310&&r.car.getPos().distanceTo(exit)>6;t++){
   game.tick++;autos.input(a,1);autos.tick();
  }
  for(int t=0;t<38;t++){game.tick++;autos.input(a,16);autos.tick();}
  log("street drive actual "+r.car.getPos()+" target "+exit+" paid "+(game.s.balance(uid)-bal));
  check(r.fare==null&&game.s.balance(uid)==bal+412&&game.s.taxiTrips==2,"city drop-off at "+r.car.getPos());
  log("Taxi 245 m from School 46 to Detskiy Sad using W/brake only, own vehicle full fare PASS");
  a.stopRiding();autos.reset();game.s=old;go(a,new BlockPos(0,151,1));go(b,Game.START);
 }
 static void changes(){
  game.s=new Story();game.s.stage=EARN;game.s.garage.put(game.id(b),255);
  go(b,Game.START);go(a,new BlockPos(0,151,1));
  for(int x=-1;x<=1;x++)for(int z=-1;z<=38;z++){
   int y=z<5?150:z<9?150:z<12?149:z<19?148:145;
   w.setBlockState(new BlockPos(x,y,z),(z>=5&&z<9?net.minecraft.block.Blocks.STONE_SLAB:net.minecraft.block.Blocks.STONE).getDefaultState());
  }
  for(int j=0;j<8;j++){
   go(a,new BlockPos(0,151,1));game.cycles.mount(a,j);
   check(a.hasVehicle(),"mount "+j);var bike=(Actor)a.getVehicle();int count=0;boolean half=false,step=false;
   while(bike.getZ()<30&&++count<120){
    game.cycles.input(a,1);game.tick++;game.cycles.tick();check(a.hasVehicle(),"unexpected dismount");
    if(bike.getZ()>6&&bike.getZ()<8&&Math.abs(bike.getY()-150.5)<.004)half=true;
    if(bike.getZ()>14&&bike.getZ()<17&&Math.abs(bike.getY()-149)<.004)step=true;
   }
   check(half&&step&&Math.abs(bike.getY()-146)<.004&&count<120,"descent "+j+" pos="+bike.getPos()+" half="+half+" step="+step);
   game.cycles.remove(a.getUuid());
  }
  log("8 cycles: full block, slab, fall, passenger and shared ownership PASS");
  fleetTest();
  game.s.garage.clear();go(a,new BlockPos(0,151,1));var user=game.phone.account(a);
  check(user.join()&&user.accept(0),"courier setup");game.phone.action(a,"rent");check(a.hasVehicle()&&user.rented,"rental spawn");
  user.cancel();game.cycles.tick();check(!a.hasVehicle()&&!user.rented&&game.cycles.mask(a)==0,"cancel rental");
  go(a,new BlockPos(0,151,1));game.tick+=4;check(user.accept(1),"new job");game.phone.action(a,"rent");
  int netFee=user.job().fee()-45;check(user.rented&&user.pickup(user.job().store())&&user.finish(1)==netFee&&!user.rented,"rental net");
  game.cycles.tick();check(!a.hasVehicle(),"return");
  log("Rental cancellation and fee PASS");
  for(int i=0;i<5;i++){
   game.s.stage=GASSIA;var home=Favors.HOME[i];at(home);next(12);
   Actor npc=i>=3?game.favors.folk[i-3]:game.yard.spots.stream().filter(x->x.pos.equals(home)).findFirst().get().person;
   int rep=game.s.respect;click(npc);check(game.s.favor==i,"accept "+i);
   for(var dest:Favors.STEPS[i]){
    at(dest);
    if(i==1&&game.s.leg>0&&game.favors.friend!=null)game.favors.friend.setPosition(Vec3d.ofBottomCenter(dest));
    next(6);
   }
   check(game.favors.done(),"waypoints "+i);at(home);next(12);click(npc);
   check(game.s.favor==-1&&game.s.respect==rep+Favors.REP[i],"claim "+i);click(npc);check(game.s.favor==-1,"duplicate favor");
  }
  log("Five side jobs, rewards and replay gates PASS");
  game.favors.clear();game.s=new Story();game.s.stage=GASSIA;
  go(a,new BlockPos(0,151,1));a.setHealth(20);
  for(int t=0;t<70;t++)a.tick();var npc=Gmr.spawn(w,72,.5,151,3.5);
  for(int id=0;id<2;id++){
   a.hurtTime=0;a.timeUntilRegen=0;float hp=a.getHealth();game.combat.clear();
   int delay=Combat.opening(id,-1);check(delay>=80&&delay<=120,"street delay");
   for(int t=0;t<delay+50;t++){
    game.tick++;game.combat.tick();game.combat.cast(npc,a,id,-1);
    var state=game.combat.states.get(npc);
    if(t<delay)check(!state.running&&state.turn==0,"premature cast");
    if(t==delay)check(state.running&&state.turn==1,"missing opener");
   }
   var state=game.combat.states.get(npc);
   check(state.turn==1&&!state.running&&state.rest>=260&&state.rest<=340,"street recovery");
   check(hp>a.getHealth(),"no special damage "+id+" hp "+hp+" cansee "+npc.canSee(a)+" grazes "+game.combat.states.get(npc).grazed+" immunity "+a.getAbilities().invulnerable);
   if(id==0)check(game.combat.wounds.containsKey(a.getUuid()),"no bleed");
   else check(a.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.BLINDNESS),"no blind");
  }
  game.combat.clear();a.clearStatusEffects();a.setHealth(20);a.hurtTime=0;a.timeUntilRegen=0;
  go(a,new BlockPos(0,151,1));
  int opening=Combat.opening(0,-1);
  for(int t=0;t<opening+50;t++){game.tick++;game.combat.tick();if(t==opening+20)a.setPosition(5.5,151,1.5);game.combat.cast(npc,a,0,-1);}
  check(a.getHealth()==20&&game.combat.wounds.isEmpty(),"bottle dodge");
  game.combat.clear();cadence(npc);game.combat.clear();skills(npc);npc.discard();a.clearStatusEffects();a.setHealth(20);
  int distinct=0;var unique=new HashSet<String>();
  for(int j=0;j<107;j++){
    String base=Combat.BASE[j%11],tail=Combat.END[j/11];
    check(Lines.ids.containsKey(base)&&Lines.ids.containsKey(tail)&&unique.add(base+tail),"signature "+j);distinct++;
  }
  for(var group:Combat.SUPER)for(var shout:group)check(Lines.ids.containsKey(shout),"voice "+shout);
  for(var start:Chapter.FRIEND)check(start.getSquaredDistance(Chapter.PITCH)<120*120,"distant errand");
  log("Dodge and "+distinct+" signature calls PASS");
  log("Bottle and spit status effects PASS");
 }
 static void skills(Actor npc){
  String key=game.id(a);go(a,new BlockPos(0,151,1));var sk=game.skills;
  game.s=new Story();game.s.stage=GASSIA;game.skills.team(35);
  check(game.s.book(key).xp==35&&game.s.book(game.id(b)).xp==35,"both XP");int rep=game.s.respect;
  check(game.s.train(key,6394211L,1000)&&game.s.strength(key)==1&&game.s.respect==rep,"training progress");
  game.phone.action(a,"skill learn 2");check(game.s.book(key).mask==0,"locked node");
  game.phone.action(a,"skill learn 0");game.phone.action(a,"skill learn 1");check(game.s.book(key).mask==1,"skill budget");
  check(!sk.foe(a,npc),"no civilian");game.s.power.put(key,100);
  npc.group=900;game.encounters.active.put(npc.group,new Encounter.Chase(a.getUuid(),game.tick+10000));
  var book=game.s.book(key);game.s.power.put(key,100);
  for(int i=1;i<30;i++)game.phone.action(a,"skill learn "+i);
  check(book.free(100)==70,"skill unlock");
  for(int i=0;i<30;i++){
   sk.clear();game.combat.clear();go(a,new BlockPos(0,151,1));a.setVelocity(Vec3d.ZERO);
   npc.stun=0;npc.setPosition(.5,151,3.5);npc.setVelocity(Vec3d.ZERO);game.encounters.stamina.put(npc.getId(),60);
   if(i==27){var wind=new Combat.Wind();wind.move=9;wind.running=true;game.combat.states.put(npc,wind);}
   game.phone.action(a,"skill bind "+i+" 0");check(book.bars[0]==i,"bind "+i);
   long now=w.getTime();game.phone.action(a,"skill use 0");long end=book.ends[i];
   check(end==now+SkillBook.SECS[i]*20,"use "+i+" at "+now+" ends "+end+" pos "+a.getPos()+" actor "+npc.getPos()+" sees "+a.canSee(npc)+" foe "+sk.foe(a,npc));
   if(i==3||i==11)check(sk.defense(a,npc,5)==0,"parry");
   if(i==8)check(sk.delay(a)==6,"faster");
   if(i==22||i==24||i==26)check(sk.defense(a,npc,5)<4,"block");
   if(i==28)check(sk.sealed(npc),"silence");
   for(int t=0;t<81;t++){
    time(w.getTime()+1);game.tick++;sk.tick();
    if(t==14){game.phone.action(a,"skill use 0");check(book.ends[i]==end,"cooldown "+i);}
   }
   if(switch(i){case 0,1,2,3,4,5,6,7,9,12,14,16,18,21,23,26,27,29->true;default->false;})
    check(game.encounters.stamina.get(npc.getId())<60,"dealt damage "+i);
   check(sk.actions.isEmpty(),"pending actions "+i);
  }
  for(int i=30;i<37;i++)for(int k=0;k<10;k++)game.phone.action(a,"skill learn "+i);
  check(sk.view(a).points()==0&&sk.view(b).mask()==0,"personal builds");
  game.encounters.active.remove(npc.group);game.encounters.stamina.remove(npc.getId());
  sk.clear();game.combat.clear();a.setVelocity(Vec3d.ZERO);a.clearStatusEffects();
  log("30 active skills, target filtering, reuse gates, XP and all passive ranks PASS");
 }
 static void scenario(){
  game.s=new Story();
  go(a,Game.START);go(b,Game.START);next(60);talk(SHOP);
  game.s.stage=PRAISE;at(IslandRun.PARK);click(game.npc[0]);talk(PUMP);
  game.s.power.put(game.id(a),14);next(1);check(game.s.stage==PUMP,"14 strength gate");game.s.power.put(game.id(b),15);
  at(Chapter.GATE70);click(game.npc[0]);talk(FRIENDS);
  var c=game.chapter;
  var prev=Chapter.GATE70;
  for(var pos:Chapter.FRIEND){
   var route=RouteFinder.find(prev.getX(),prev.getZ(),pos.getX(),pos.getZ());check(route!=null,"missing navigation");
   log("neighbourhood leg "+route.meters()+" m");prev=pos;
  }
  for(int j=0;j<5;j++){
   at(Chapter.FRIEND[j]);click(c.actors[j]);talk(FRIENDS);next(1);
   switch(j){
    case 0->{
     var shop=District.SHOPS.get(51);at(shop.pos());next(12);
     a.setHealth(6);game.s.grant(game.id(a),300);
     var n=game.district.staff[51];click(n);
     var session=game.district.open.get(a.getUuid());
     check(session!=null,"no food menu");
     int before=game.s.balance(game.id(a));int received=b.getInventory().count(District.menu(shop)[0].stack().getItem());game.district.input(a,session.token(),0);
     check(b.getInventory().count(District.menu(shop)[0].stack().getItem())==received+1,"partner item");
     check(a.getHealth()==10,"food heal "+a.getHealth());
     game.district.input(a,session.token(),0);check(a.getHealth()==10,"reused packet");
     game.district.input(a,game.district.open.get(a.getUuid()).token(),10);
     check(a.getHealth()==10,"packed food instant");
     var meal=District.menu(shop)[0].stack();meal.finishUsing(w,a);log("after eating effects "+a.getStatusEffects());a.baseTick();
     check(a.getHealth()>=14,"packed food heal "+a.getHealth());
     game.district.close(a);check(!c.a().done,"legacy bakery hook");
     check(game.s.balance(game.id(b))==game.s.balance(game.id(a)),"shared debit");
     for(var point:Chapter.CHECK)at(point);
    }
    case 1->{click(c.actors[1]);drill();}
    case 2->{click(c.actors[2]);drill();}
    case 3->{
     var user=game.phone.account(a);check(user.join()&&user.accept(0),"order");var slot=user.job();
     at(District.SHOPS.get(slot.store()).pos());check(game.phone.pickup(a,slot.store()),"pickup");
     go(a,new BlockPos(slot.x(),slot.y(),slot.z()));next(12);click(game.phone.customers.get(game.id(a)));check(user.completed==1&&!c.a().done,"drop");at(Chapter.MED);
    }
    case 4->{
     int car=0,t=0;
     while(++t<20000){var pose=TramLine.pose(car,t);if(pose.at()!=null&&pose.at().id()==3&&pose.at().track()==3)break;}
     check(t<20000,"no tram");var pos=TramLine.pose(car,t);
     go(a,Chapter.PLATFORM);go(b,Chapter.PLATFORM);time(t);game.transit.tick();
     Actor tram=game.transit.fleet[car];check(tram!=null,"tram spawn");
     click(tram);game.interact(b,tram);check(a.getVehicle()==tram&&b.getVehicle()==tram,"boarding A="+a.hasVehicle()+" B="+b.hasVehicle()+" dist="+a.squaredDistanceTo(tram)+" seats="+tram.getPassengerList().size());
     for(int i=1;i<5000;i++){
      var q=TramLine.pose(car,t+i);
      if(i%34==0)load(BlockPos.ofFloored(q.x(),q.y(),q.z()));
      time(t+i);game.transit.tick();
      for(var member:List.of(a,b)){
       var riding=member.getPos().subtract(tram.getPos()).rotateY((float)Math.toRadians(tram.getYaw())).rotateX((float)Math.toRadians(tram.getPitch()));
       check(Math.abs(riding.y-.87)<.045,"carriage floor "+riding);
      }
      if(q.at()!=null&&q.at().id()!=3)break;
     }
     check(!c.a().done,"no outdated tram hook");a.stopRiding();b.stopRiding();at(Chapter.CELL);
    }
   }
   check(c.a().done,"errand "+j);at(Chapter.FRIEND[j]);click(c.actors[j]);talk(j==4?RALLY:FRIENDS);
  }
  at(Chapter.PITCH);click(game.npc[0]);talk(RUMBLE);go(b,Chapter.PITCH);next(1);
  check(c.actors[20]!=null,"team");next(600);check(game.s.stage==RUMBLE,"cannot lose on a timer");
  for(int j=0;j<5;j++)c.a().away[j]=0;next(122);check(game.s.stage==EVAC&&c.ambulance!=null,"ambulance");next(75);
  check(game.npc[0]!=null&&game.npc[0].isSneaking()&&c.actors[3]!=null&&c.actors[0]!=null,"team holds the rear doors");
  next(45);check(game.npc[0]==null&&c.ambulance!=null,"depart with Akim");
  next(95);click(c.actors[0]);talk(WORK);
  next(4);game.phone.action(a,"site");check(c.shift(a).working,"start shift");int before=game.s.balance(game.id(a));
  for(int j=0;j<50;j++){
   go(a,Chapter.STACK.add(0,0,2));next(1);check(game.use(a,Chapter.STACK.down())&&c.loaded(a),"pickup bag");
   go(a,Chapter.DROP.add(0,0,2));next(1);check(game.use(a,Chapter.DROP.down())&&!c.loaded(a),"drop bag");
  }
  check(game.s.stage==COACH&&game.s.balance(game.id(a))==before+5000,"salary");
  at(Chapter.TRAINER);click(c.actors[6]);check(game.s.line==0,"coach intro");
  int own=game.s.balance(game.id(a)),other=game.s.balance(game.id(b));
  game.s.leader="disconnected";next(1);
  check(game.s.stage==COACH&&game.s.line<0&&game.s.balance(game.id(a))==own&&game.s.balance(game.id(b))==other,"payer offline");
  click(c.actors[6]);talk(BOX);check(game.s.balance(game.id(a))==before,"debit");
  for(int j=0;j<3;j++){next(1);click(c.actors[6]);drill();}
  check(c.a().learned,"sense");game.phone.action(a,"sense");check(c.slow(a)&&!c.slow(b),"personal cooldown");
  var saved=game.s;game.save();game.s=Game.JSON.fromJson(Game.JSON.toJson(saved),Story.class);game.s.resume();
  at(Chapter.FRIEND[0]);click(c.actors[0]);talk(LEADS);
  at(Chapter.FRIEND[4]);click(c.actors[4]);talk(RIVAL);
  for(int j=0;j<5;j++){
   at(Chapter.ARENA[j]);a.setHealth(20);click(c.actors[j+7]);talk(BOUT);
   int ticks=0;
   while(game.s.stage==BOUT&&ticks++<1100){
    Actor n=c.actors[j+7];n.stun=0;game.punch(a,n);next(1);
    if(game.s.stage==BOUT){check(game.combat.bar!=null,"missing boss bar");a.setPosition(n.getX()+.9,n.getY(),n.getZ());}
   }
   check(game.s.stage==NEXT,"rival "+j);click(c.actors[j+7]);talk(j==4?FINALE:RIVAL);
  }
  at(Chapter.END);if(game.s.line<0)click(game.npc[0]);talk(BEACH);
  at(Chapter.BEACHPOINT);if(game.s.line<0)click(game.npc[0]);talk(TALE);next(134);talk(SEARCH_WATER);
  for(int i=0;i<4;i++){
   var pos=Chapter.TRAIL[i];go(a,pos);a.setPosition(pos.getX()+.5,61.25,pos.getZ()+.5);
   for(int t=0;t<3;t++)a.baseTick();
   log("trace "+i+" water "+a.isTouchingWater()+" submerged "+a.isSubmergedInWater());
   next(1);check(c.a().trace==i+1,"trace");
  }
  at(Chapter.BEACHPOINT);a.baseTick();a.setOnGround(true);click(game.npc[0]);drill();check(game.s.stage==REVEAL,"puzzle");
  at(Chapter.OLD);click(c.actors[12]);talk(GASSIA);
  check(game.s.received.contains("toy/"+game.id(b)),"souvenir");
 }
}
