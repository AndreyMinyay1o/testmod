package ru.gmr;

/** Price in roubles, speed in km/h, low-speed steering in degrees per tick. */
public final class Rides {
 public record Spec(String name,int price,int speed,double turn,double acceleration,double brake,int color){
  public double limit(){return speed/72.0;}
 }
 public static final Spec[] MODELS={
  new Spec("Сити",2000,38,5.6,0.0175,0.0703,0xff51bfb4),
  new Spec("BMX",3000,44,9.3,0.0245,0.0851,0xffff8530),
  new Spec("Трейл",4500,52,7.6,0.0280,0.0944,0xff9fcd42),
  new Spec("Шоссе",6000,63,4.7,0.0262,0.0888,0xfff2455d),
  new Spec("Электро",8500,72,6.1,0.0385,0.1091,0xff6ba5ff),
  new Spec("Стрит",290,33,10.2,0.0210,0.0777,0xffefcf41),
  new Spec("Импульс",1100,48,8.5,0.0315,0.0962,0xffca82f4),
  new Spec("Вольт",2500,61,7.1,0.0438,0.1110,0xff32d4fa)
 };
 public static final Spec RENTAL=new Spec("Яндекс · Прокат",45,54,8.7,.036,.10,0xffffd326);
 public static boolean valid(int i){return i>=0&&i<MODELS.length;}
 public static boolean owns(int mask,int i){return valid(i)&&(mask&(1<<i))!=0;}
 public static boolean buy(Story s,String owner,int index){
  if(!valid(index)||owns(s.sharedMask(),index)||!s.spend(owner,MODELS[index].price))return false;
  s.garage.merge(owner,1<<index,(a,b)->a|b);return true;
 }
 public static final class Motion {
  public double speed,steer;
  public float update(Spec s,int flags){
   boolean stop=(flags&16)!=0,forward=(flags&1)!=0,back=(flags&2)!=0;
   double goal=stop||forward==back?0:forward?s.limit():-.095;
   double rate=stop?s.brake:goal==0?.009:goal*speed<0?s.brake*.85:s.acceleration;
   speed+=Math.clamp(goal-speed,-rate,rate);
   double input=((flags&8)!=0?1:0)-((flags&4)!=0?1:0);
   steer+=(input-steer)*.39;
   return (float)(s.turn*steer*(1-.46*Math.abs(speed)/s.limit())*(speed<0?-1:1));
  }
 }
}
