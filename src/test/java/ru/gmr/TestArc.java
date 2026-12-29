package ru.gmr;
import com.google.gson.Gson;
import static ru.gmr.Story.Stage.*;
import java.util.*;
public class TestArc {
 static Gson json=new Gson();
 static Story team;
 static final String a="left",b="right";
 static void persist(){team=json.fromJson(json.toJson(team),Story.class);team.resume();assert !team.objective().isEmpty();}
 static int lines;
 static void talk(String leader,Story.Stage end){
  assert team.talk(leader):team.stage;
  var guest=leader.equals(a)?b:a;
  while(team.line>=0){
   var s=team.script()[team.line].split("\\|"); assert s.length==2&&s[1].length()>1:s[0];
   assert s[0].equals("Вы")||s[0].equals("Аким")||Arc.portrait(s[0])>=65:s[0];
   int token=team.serial;
   assert !team.next(guest,token);
   assert team.next(leader,token);
   assert !team.next(leader,token);
   persist();lines++;
  }
  assert team.stage==end:team.stage+" expected "+end;
 }
 static void campaign(){
  team=json.fromJson("{\"stage\":\"DONE\",\"completed\":true,\"respect\":-25}",Story.class);
  team.resume();assert team.stage==PUMP;assert !team.arc.sense(a,0);
  team.power.put(a,14);assert team.arc.ready(team)==PUMP;
  team.power.put(b,15);team.stage=team.arc.ready(team);assert team.stage==GATE;
  talk(a,FRIENDS);
  for(int j=0;j<5;j++){
   assert !team.arc.finish(team,j);talk(a,FRIENDS);
   assert !team.talk(a)&&!team.arc.finish(team,j+1);
   assert team.arc.finish(team,j)&&!team.arc.finish(team,j);persist();
   talk(b,j==4?RALLY:FRIENDS);
  }
  talk(b,RUMBLE);team.arc.away[2]=0;team.arc.elapsed=360;persist();assert team.arc.away[2]==0&&team.arc.elapsed==360;
  team.stage=EVAC;persist();team.stage=LOSS;
  talk(a,WORK);team.grant(a,1000);assert team.arc.earned==0;
  assert team.balance(a)==team.balance(b)&&team.arc.earned==0;
  assert !team.arc.shift(a).take();
  for(int j=0;j<50;j++){
   var w=team.arc.shift(a);w.working=true;
   assert w.take()&&!w.take();persist();
   assert !team.arc.shift(b).carrying;
   w=team.arc.shift(a);int cash=w.drop();assert w.drop()==-1;
   assert cash==((j+1)%10==0?1000:0);
   if(j==49)assert team.stage==WORK;
   team.credit(a,cash);persist();
  }
  assert team.arc.earned==5000&&team.arc.shift(a).paid==5000&&team.stage==COACH;
  int cash=team.balance(a);assert team.balance(b)==cash;
  talk(a,BOX);assert team.balance(a)==cash-5000;
  assert !team.arc.lesson(team,2);
  for(int k:Arc.DRILLS){assert team.arc.lesson(team,k);persist();assert !team.arc.lesson(team,k);}
  assert team.stage==LEADS&&team.arc.learned;
  assert team.arc.sense(a,1)&&team.arc.sense(b,2);persist();
  int slow=0,moves=0;
  for(int i=1;i<=300;i++){
   if(team.arc.slow(a,i)){slow++;if(Arc.step(i))moves++;}
   assert !team.arc.sense(a,i);
  }
  assert slow==100&&moves==70&&team.arc.sense(a,301);
  talk(b,LEADS);talk(a,RIVAL);
  for(int j=0;j<5;j++){
   assert team.arc.ladder==j;talk(a,BOUT);assert team.arc.enemy==Arc.HEALTH[j];
   assert team.arc.strike(team,3)==3;persist();
   while(team.stage==BOUT)assert team.arc.strike(team,4)>0;
   assert team.stage==NEXT&&team.arc.strike(team,6)==0;persist();
   talk(b,j<4?RIVAL:FINALE);
  }
  talk(b,BEACH);talk(a,TALE);talk(b,SEARCH_WATER);
  for(int j=0;j<4;j++){assert !team.arc.find(team,j+1);assert team.arc.find(team,j)&&!team.arc.find(team,j);persist();}
  assert team.stage==ASSEMBLE;Drill d=new Drill(1,0,254);
  for(int j=0;j<6;j++)assert d.press(d.sequence.charAt(j)-'0',j*5);
  assert d.complete();team.stage=REVEAL;talk(a,GASSIA);assert !team.talk(a);
  System.out.println("OK — two players, "+lines+" shared lines with reconnect after each, 5 errands, 50 bags, charge once, sense 70/100, 4+1 fights, 4 traces and toy.");
 }
 static void trams(){
  int count=0;double worst=0,grade=0;
  for(int j=0;j<TramLine.CARS;j++){
   int cycle=j<10?20000:12000;int[] dwell=new int[7];int last=-1;
   for(int t=0;t<cycle;t++){
    var car=TramLine.pose(j,t);var next=TramLine.pose(j,t+1);
    double d=Math.hypot(car.x()-next.x(),car.z()-next.z());
    worst=Math.max(worst,d);grade=Math.max(grade,Math.abs(car.y()-next.y()));
    assert Double.isFinite(d)&&d<1.0:j+" "+t+" "+car+" → "+next;
    if(car.at()!=null){dwell[car.at().id()]++;assert d<.01;last=car.at().id();}
    count++;
   }
   for(int i=0;i<7;i++)assert dwell[i]==(i<3||j<10?360:0):Arrays.toString(dwell);
  }
  for(int j=0;j<14;j++)for(int route=0;route<2;route++){
   var stop=TramLine.stops[j];
   for(int t=0;t<2000;t++){
    int eta=TramLine.waitFor(route,j,t);assert (eta<0)==(route==1&&stop.id()>=3);
    if(eta<0)continue;
    int hits=0;
    for(int car=route==0?0:10;car<(route==0?10:16);car++){
     var v=TramLine.pose(car,t+eta);
     if(v.at()==stop){assert eta==0||v.waitTicks()==180;hits++;}
    }
    assert hits==1;
   }
  }
  System.out.println("OK — 56,000 live departures checked against vehicle schedules");
  System.out.println("OK — "+count+" tram poses, all stops twice per vehicle, max Δ="+worst+" Δy="+grade);
 }
 public static void main(String[] args){campaign();trams();}
}
