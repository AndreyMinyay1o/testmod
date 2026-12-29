package ru.gmr;
import java.util.Random;

/** One instance per player. Server ticks arbitrate reps, cooldowns and timing. */
public final class Drill {
 public static final int[] SIZE={8,6,3,8,6};
 public static final String[] TITLE={"Беговая дорожка","Гантели","Жим лёжа","Велотренажёр","Боксёрская груша"};
 public static final String[] HELP={"Чередуй A и D в ритме бега","Повтори связку рук слева направо","Нажми пробел, когда бегунок в зелёной зоне","Крути педали по кругу W → D → S → A","Бей по подсвеченной цели клавишей со стрелкой"};
 public final int kind,start;
 public int reps,misses,last,changed;
 public final String sequence;
 public Drill(int type,int tick,long seed){
  kind=type;start=tick;last=tick-10;changed=tick;Random r=new Random(seed);
  StringBuilder seq=new StringBuilder();int prev=-1;
  for(int j=0;j<SIZE[type];j++){
   int key=switch(type){
    case 0->j%2==0?1:3;
    case 1->r.nextBoolean()?1:3;
    case 2->4;
    case 3->new int[]{0,3,2,1}[j%4];
    default->{int n=r.nextInt(4);if(n==prev)n=(n+1)%4;yield n;}
   };
   prev=key;seq.append(key);
  }
  sequence=seq.toString();
 }
 public static float pointer(float ticks){return 1f-Math.abs(1f-(ticks%40)/20f);}
 public boolean complete(){return reps==SIZE[kind];}
 public boolean failed(int now){return now-start>=500||misses>=4;}
 public boolean press(int key,int now){
  if(key<0||key>4||complete()||failed(now)||now-last<(kind==2?10:3))return false;
  boolean hit=sequence.charAt(reps)-48==key;
  if(kind==0&&reps>0&&now-changed>27){reps=0;hit=key==1;}
  if(kind==2)hit&=Math.abs(pointer(now-start)-.5f)<=.245;
  if(kind==4&&now-changed>47)hit=false;
  last=now;changed=now;
  if(hit)reps++;else misses++;
  return true;
 }
}
