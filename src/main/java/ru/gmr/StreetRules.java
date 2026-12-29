package ru.gmr;
import java.util.*;
public final class StreetRules {
 public static final int NOTICE=60, START=120;
 public static final int RIVAL_HP=60, MIN_POWER=24;
 public static boolean canBorrow(Story.Stage stage){
  return stage==Story.Stage.SCHOOL||stage==Story.Stage.FIGHT;
 }
 public static int sparringDamage(boolean hasStick){return hasStick?5:0;}
 public static int strike(int strength){return 1+Math.min(100,Math.max(0,strength))/4;}
 // An untrained fighter cannot break the group's guard. Never increase a wounded rival's health.
 public static int remainingHp(int hp,int strength){
  int guard=strength<MIN_POWER?Math.min(hp,RIVAL_HP/2):0;
  return Math.max(guard,hp-strike(strength));
 }
 public static float incoming(int strength){return Math.max(1.5f,3.5f-Math.max(0,strength)*.035f);}
 public static int meal(int price){return price>=55?8:4;}
 public static final long REST=10000;
 public static final class Gaze {
  int group=-1,ticks,missed;
  public int advance(int next){
   if(next<0){if(++missed>3){ticks=0;group=-1;}return 0;}
   if(group!=next){group=next;ticks=0;}
   missed=0;return ++ticks;
  }
 }
 public final Map<String,Long> downUntil=new HashMap<>();
 public final Map<String,Long> safeUntil=new HashMap<>();
 public boolean down(String id,long now){return downUntil.getOrDefault(id,0L)>now;}
 public boolean safe(String id,long now){return safeUntil.getOrDefault(id,0L)>now;}
 public boolean knockout(String id,long now){
  if(safe(id,now))return false;
  downUntil.put(id,now+REST);safeUntil.put(id,now+REST+12000);return true;
 }
 public int remaining(String id,long now){return (int)Math.max(0,Math.min(REST,downUntil.getOrDefault(id,0L)-now));}
}
