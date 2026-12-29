package ru.gmr;
import com.google.gson.Gson;
import static ru.gmr.Story.Stage.*;
public class TestStory {
 static Story team=new Story();
 static final String a="player-a",b="player-b";
 static Gson gson=new Gson();
 static void reload(){team=gson.fromJson(gson.toJson(team),Story.class);}
 static void dialogue(String owner,Story.Stage result){
  assert team.talk(owner);assert !team.talk(owner.equals(a)?b:a);
  while(team.line>=0){
   int token=team.serial;
   assert !team.next(owner.equals(a)?b:a,token);
   assert team.next(owner,token);
   assert !team.next(owner,token);
   reload();
  }
  assert team.stage==result;
 }
 public static void main(String[] args){
  Story repTest=new Story();
  repTest.earnXP(a,200);assert repTest.book(a).learn(30,2)&&repTest.book(a).learn(32,2);
  int repTotal=0,dmgTotal=0;
  for(int j=0;j<20;j++){
   int preview=repTest.prestige(3);int actual=repTest.grantRespect(3);assert preview==actual;repTotal+=actual;dmgTotal+=repTest.punch(a);
   assert repTest.respect==repTotal-50;
   repTest=gson.fromJson(gson.toJson(repTest),Story.class);
  }
  assert repTotal==63&&dmgTotal==22;
  Story fresh=new Story();SkillBook sb=fresh.book(a);
  assert sb.free(0)==0&&!sb.learn(0,0)&&!sb.learn(5,2)&&!sb.learn(37,99)&&!sb.learn(-1,9)&&!sb.learn(29,60);
  assert fresh.earnXP(a,99)==99&&fresh.strength(a)==0;
  fresh.earnXP(a,1);assert sb.learn(0,fresh.strength(a))&&!sb.learn(10,1)&&sb.free(1)==0;
  fresh.earnXP(a,9899);assert fresh.strength(a)==99;assert fresh.earnXP(a,500)==1&&fresh.strength(a)==100;
  for(int j=1;j<30;j++){
   if(j%10==8)assert !sb.learn(j+1,100);
   assert sb.learn(j,100)&&!sb.learn(j,100)&&sb.bind(j,j%3);
  }
  assert !sb.bind(30,0)&&!sb.bind(4,3);
  for(int j=30;j<37;j++){for(int k=0;k<10;k++)assert sb.learn(j,100);assert !sb.learn(j,100);}
  assert sb.free(100)==0&&fresh.credit(a,100)==150&&fresh.prestige(10)==15;
  assert fresh.strength(b)==0&&fresh.book(b).mask==0&&fresh.balance(b)==fresh.balance(a);
  sb.used(29,1000);assert sb.bind(29,0);
  fresh=gson.fromJson(gson.toJson(fresh),Story.class);sb=fresh.book(a);
  assert sb.mask==1073741823&&sb.bars[0]==29&&sb.free(100)==0&&sb.view(100,1000,true).rest()[0]==17;
  assert sb.view(100,1322,true).rest()[0]==0&&sb.ranks[6]==10;
  System.out.println("100 levels, 30 moves, 70 ranks, cooldowns and progression save PASS");
  assert StreetRules.canBorrow(SCHOOL)&&StreetRules.canBorrow(FIGHT);
  assert !StreetRules.canBorrow(RETURN)&&!StreetRules.canBorrow(PARKING)&&!StreetRules.canBorrow(DONE);
  assert StreetRules.sparringDamage(false)==0&&StreetRules.sparringDamage(true)==5;
  for(int power=0;power<=100;power++){
   int hp=StreetRules.RIVAL_HP;
   for(int strike=0;strike<100;strike++)hp=StreetRules.remainingHp(hp,power);
   assert (hp<=0)==(power>=StreetRules.MIN_POWER);
   assert StreetRules.remainingHp(3,power)<=3;
  }
  assert StreetRules.meal(14)==4&&StreetRules.meal(54)==4&&StreetRules.meal(55)==8&&StreetRules.meal(129)==8;
  Story upgrade=new Story();upgrade.stage=SCHOOL;upgrade.wallets.put(a,-144);upgrade.wallets.put(b,74);
  assert upgrade.balance(a)==290&&upgrade.balance(b)==290;
  assert upgrade.spend(b,280)&&upgrade.balance(a)==10&&!upgrade.spend(a,11);
  Story rides=new Story();
  assert !Rides.buy(rides,a,4)&&!Rides.buy(rides,a,-1)&&!Rides.buy(rides,a,8);
  int[] prices={2000,3000,4500,6000,8500,290,1100,2500};
  for(int i=0;i<prices.length;i++){
   assert Rides.MODELS[i].price()==prices[i];
   Story checkout=new Story();
   checkout.grant(a,prices[i]-1);
   assert !Rides.buy(checkout,a,i)&&checkout.balance(a)==prices[i]-1&&!checkout.garage.containsKey(a);
   checkout.grant(a,1);
   assert Rides.buy(checkout,a,i)&&checkout.balance(a)==0;
  }
  rides.grant(a,40000);
  var uniqueSpeed=new java.util.HashSet<Integer>();var uniqueTurn=new java.util.HashSet<Double>();
  for(int k=0;k<8;k++){
   int cash=rides.balance(a);var spec=Rides.MODELS[k];
   assert Rides.buy(rides,a,k)&&!Rides.buy(rides,a,k);
   rides=gson.fromJson(gson.toJson(rides),Story.class);
   assert Rides.owns(rides.garage.get(a),k)&&Rides.owns(rides.sharedMask(),k)&&!Rides.buy(rides,b,k);
   assert rides.balance(a)==cash-spec.price();
   assert uniqueSpeed.add(spec.speed())&&uniqueTurn.add(spec.turn());
   var move=new Rides.Motion();
   for(int j=0;j<110;j++)move.update(spec,1);
   assert Math.abs(move.speed-spec.limit())<1e-6&&move.update(spec,9)>0;
   for(int j=0;j<20;j++)move.update(spec,16);
   assert Math.abs(move.speed)<.00001;
   for(int j=0;j<28;j++)move.update(spec,2);
   assert move.speed<0&&move.speed>-.1;
  }
  System.out.println("Balances, 8 vehicles, purchases, saved ownership, steering, speed and brakes OK");
  assert team.stage==INTRO&&team.respect==-50;
  assert !team.train(a,2,100)&&!team.search(3)&&!team.hit(0,100);
  for(int kind=0;kind<5;kind++) for(int seed=1;seed<=60;seed++){
   Drill d=new Drill(kind,100,seed);
   int now=100;
   for(int j=0;j<Drill.SIZE[kind];j++){
    now+=kind==2?(j==0?10:20):6;
    int key=d.sequence.charAt(j)-48;
    assert d.press(key,now);
    assert d.reps==j+1 && d.misses==0;
    assert !d.press(key,now);
    if(kind==2)assert !d.press(key,now+4);
   }
   assert d.complete()&&!d.press(0,now+20);
   d=new Drill(kind,0,seed);
   for(int j=1;j<=4;j++)assert d.press((d.sequence.charAt(0)-47)%5,j*15);
   assert d.failed(61)&&!d.complete();
   d=new Drill(kind,0,seed);assert !d.press(-1,15)&&!d.press(5,15)&&!d.press(2,500);
  }
  assert team.balance(a)==0&&!team.spend(a,1)&&team.recycle(a,0,0)<0;
  StreetRules.Gaze gaze=new StreetRules.Gaze();
  for(int j=0;j<90;j++)assert gaze.advance(2)==j+1;
  for(int j=0;j<6;j++)gaze.advance(-1);
  assert gaze.advance(2)==1&&gaze.advance(3)==1;
  for(int i=2;i<=StreetRules.START;i++)assert gaze.advance(3)==i;
  assert team.street.knockout(a,1700);assert !team.street.knockout(a,1701);
  assert !team.street.down(b,1702);reload();
  assert team.street.remaining(a,11699)==1&&!team.street.down(a,11700)&&team.street.safe(a,11700)&&!team.street.safe(a,23700);
  assert team.mood()==0;
  var parallel=new Story();
  var courier=parallel.phone.get(a);var other=parallel.phone.get(b);
  assert !courier.accept(0);courier.member=true;other.member=true;
  assert courier.accept(0)&&other.accept(1);
  int store=courier.job().store();assert courier.finish(0)==0&&!courier.pickup(store+1);
  assert courier.pickup(store)&&!courier.pickup(store)&&!other.picked;
  assert courier.finish(1)==0;int reward=courier.finish(0);
  assert reward==Delivery.ORDERS.getFirst().fee()&&courier.finish(0)==0;
  parallel.credit(a,reward);assert parallel.spend(a,12)&&parallel.balance(a)==reward-12;
  assert parallel.balance(b)==reward-12&&parallel.money()==0;
  parallel.stage=SCHOOL;assert parallel.balance(a)==reward-12+180;
  other.cancel();assert other.job()==null;
  for(var order:Delivery.ORDERS)assert order.fee()>=35&&order.meters()>=65;
  for(int i=0;i<60;i++)courier.note("Тест","Сообщение "+i);
  assert courier.messages.size()==24&&courier.messages.getFirst().endsWith("59");
  dialogue(a,SHOP);dialogue(b,SEARCH);
  for(int n:new int[]{2,0,3,4,1}){
   assert team.search(n);reload();assert !team.search(n);
  }
  assert team.money()==100;
  dialogue(a,DELIVER);assert team.money()==0;
  dialogue(b,SCHOOL);
  assert team.balance(a)==180&&team.balance(b)==180;
  assert !team.spend(a,-10)&&!team.spend(a,181)&&team.spend(a,89);
  reload();assert team.balance(a)==91&&team.balance(b)==91;
  assert team.recycle(a,0,10)==0&&team.recycle(b,0,10)==0;
  reload();assert team.recycle(a,0,100)==119910&&team.recycle(a,0,120010)==0;
  assert team.balance(a)==361&&team.balance(b)==361;
  dialogue(a,FIGHT);
  for(int i=0;i<4;i++){assert team.hit(i,5);reload();assert team.hit(i,5);assert team.hit(i,5);assert !team.hit(i,5);}
  assert team.respect==-40&&team.defeated==15&&team.stage==RETURN;
  dialogue(b,PARKING);dialogue(a,WALK);team.walk=244;team.stage=TRAIN;reload();
  assert team.train(a,12,10000)&&team.stage==AFTER;reload();
  assert !team.train(a,12,1209999)&&team.train(b,12,1209999);
  assert team.train(a,12,1210000)&&team.train(a,13,1210000)&&team.strength(a)==1&&team.book(a).xp==95&&team.strength(b)==0&&team.book(b).xp==65;
  dialogue(b,EARN);assert team.respect==-40;
  team.grant(a,2500);assert team.stage==EARN&&team.teamEarned==0;
  team.credit(a,1200);assert team.spend(a,720)&&team.teamEarned==1200;
  reload();team.credit(b,799);assert team.teamEarned==1999&&team.stage==EARN;
  team.credit(a,36);assert team.stage==REUNION&&team.teamEarned==2000;reload();
  dialogue(a,BIKE);assert team.respect==-40;
  assert !team.readyBike()&&!team.takeBag(a)&&!team.loseBag();
  int total=team.balance(a);assert team.balance(b)==total;
  assert Rides.buy(team,b,0)&&!Rides.buy(team,a,0);
  assert team.balance(a)==total-2000&&team.balance(b)==total-2000;

  assert team.readyBike()&&team.stage==ISLAND;reload();
  assert !team.takeBag(b);team.arrivedByBike=true;
  assert team.takeBag(b)&&!team.takeBag(a);
  while(team.line>=0){assert team.next(b,team.serial);reload();}
  assert team.stage==ESCAPE&&team.loseBag()&&team.stage==ISLAND;
  assert team.takeBag(a);
  while(team.line>=0){assert team.next(a,team.serial);reload();}
  assert !team.getAway(b,100,100)&&!team.getAway(a,52,15)&&!team.getAway(a,51,40);
  assert team.getAway(a,52,16)&&team.stage==BRING;
  dialogue(a,DUEL);
  assert team.trainee.equals(a)&&team.bearer.isEmpty();
  long now=500000;
  for(int i=1;i<=3;i++){
   assert team.round==i&&!team.resting&&!team.coachHit(b,now);
   for(int n=1;n<=(i<3?1:3);n++){
    assert team.coachHit(a,now);
    reload();assert team.blows==n&&team.resting==(i<3||n==3);now+=1700;
   }
   now-=1700;
   assert team.street.down(a,now)&&!team.coachHit(a,now);
   assert !team.resumeRound(now+9999)&&team.resumeRound(now+10000);
   assert !team.resumeRound(now+10001)&&team.respect==-40;
   reload();now+=15000;
  }
  assert team.stage==LESSON;
  dialogue(a,SQUARE);dialogue(b,TEAM);
  for(int i=0;i<3;i++)for(int j=0;j<20;j++)team.jointHit(i,100,true);
  assert team.stage==TEAM&&team.beaten()==0&&!team.helped;
  assert team.jointHit(0,1,false)>0;reload();
  for(int i=0;i<3;i++)for(int j=0;j<20;j++)team.jointHit(i,0,true);
  assert team.stage==PRAISE&&team.beaten()==3&&team.respect==-40;
  dialogue(b,PUMP);assert team.respect==-25&&!team.talk(a);reload();team.resume();
  assert team.completed&&team.stage==PUMP&&team.respect==-25;
  Story legacy=gson.fromJson("{\"stage\":\"DONE\",\"teamEarned\":2000,\"respect\":7,\"garage\":{\"player-a\":1}}",Story.class);
  legacy.resume();assert legacy.stage==REUNION&&legacy.respect==7&&legacy.talk(b);
  while(legacy.line>=0)assert legacy.next(b,legacy.serial);
  assert legacy.stage==ISLAND;
  System.out.println("OK — old ending, preowned bike, shared checkout, lost bag, pursuit, saved 1/1/3 rounds, joint fight, +15 once");

  for(int i=0;i<165;i++)team.train(b,200+i,5000000);
  assert team.strength(b)==100&&team.respect==-25&&team.mood()==1;
  var shift=new Delivery.Account();assert shift.join()&&!shift.join();
  assert shift.accept(0)&&!shift.leave()&&shift.member;
  shift.cancel();assert shift.leave()&&!shift.member&&!shift.accept(1);
  assert shift.join()&&shift.accept(0)&&shift.pickup(shift.job().store())&&shift.finish(0)>0;
  assert shift.member&&shift.leave()&&shift.completed==1&&shift.revenue>0;
  System.out.println("OK — shift entry, duplicate rejection, order protection, uniform removal and rejoin");
  System.out.println("OK — two players / chapter / replay rejection / persistence / cooldown / stats / wallets / 300 drill runs + timeouts + mistakes / 2 couriers / gaze / unconscious state / SMS");
 }
}
