package ru.gmr;
import java.io.*;
import java.util.*;

/** One metre samples, one common trunk, bidirectional cabs and four minute-scale loops. */
final class TramLine {
 static final int CARS=16,DWELL=180;
 static final String[] NAMES={"Супермаркет","Парк «Солнечный остров»","ТЭЦ","Улица Энергетиков","Краевая улица","Школа № 57","Октябрьская улица"};
 record Stop(int track,int id,int metre,int x,int y,int z){}
 record Pose(double x,double y,double z,float yaw,float pitch,int route,int direction,Stop at,Stop next,int waitTicks){}
 static final float[][] data=new float[6][];
 static final Stop[] stops=new Stop[14];
 static final Pose[][] timetable={new Pose[20000],new Pose[12000]};
 static double xyz(int track,double s,int k){
  float[] a=data[track];s=Math.clamp(s,0,a.length/3-1);
  int n=Math.min((int)s,a.length/3-2),i=3*n+k;
  return a[i]+(a[i+3]-a[i])*(s-n);
 }
 static final int[][] departures=new int[2][14];
 /** Time until the next arrival, in game ticks. Every car is shifted by one headway. */
 static int waitFor(int route,int index,long clock){
  int phase=departures[route][index];if(phase<0)return -1;
  int diff=Math.floorMod(phase-clock,2000);
  return diff>2000-DWELL?0:diff;
 }
 static Pose pose(int car,long tick){
  int line=car<10?0:1;var motion=timetable[line];
  return motion[Math.floorMod(tick+(car-(line==1?10:0))*2000L+line*1000L,motion.length)];
 }
 static Pose frame(int track,double m,int route,Stop at,Stop next,int remain){
  double dx=xyz(track,m+3,0)-xyz(track,m-3,0),dz=xyz(track,m+3,2)-xyz(track,m-3,2);
  double dy=xyz(track,m+3,1)-xyz(track,m-3,1);
  if(track%2!=0){dx=-dx;dy=-dy;dz=-dz;}
  return new Pose(xyz(track,m,0),xyz(track,m,1)+.02,xyz(track,m,2),(float)Math.toDegrees(Math.atan2(-dx,dz)),(float)-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))),route,track%2==0?1:-1,at,next,remain);
 }
 static int segment(Pose[] table,int start,int length,int track,int line,Stop following){
  int last=data[track].length/3-1;
  boolean out=track%2==0;
  Stop[] pts=Arrays.stream(stops).filter(a->a.track==track).sorted(Comparator.comparingInt(a->out?a.metre:-a.metre)).toArray(Stop[]::new);
  int duration=length-pts.length*DWELL,now=start,prev=0;
  for(int j=0;j<=pts.length;j++){
   Stop at=j==pts.length?null:pts[j];
   int end=at==null?last:out?at.metre:last-at.metre;
   int until=start+Math.round(end*duration/(float)last)+j*DWELL;
   int ticks=until-now;
   double acc=Math.min(48,ticks*.29);
   for(int t=0;t<ticks;t++){
    double f=(t<acc?t*t/(2*acc):t>ticks-acc?ticks-acc-(ticks-t)*(ticks-t)/(2*acc):t-acc/2)/(ticks-acc);
    double q=prev+(end-prev)*f;
    table[now++]=frame(track,out?q:last-q,line,null,at==null?following:at,until-now+1);
   }
   if(at!=null)for(int t=0;t<DWELL;t++)table[now++]=frame(track,at.metre,line,at,j+1<pts.length?pts[j+1]:following,DWELL-t);
   prev=end;
  }
  return now;
 }
 static Stop stop(int track,int id){for(var s:stops)if(s.track==track&&s.id==id)return s;return null;}
 static int hold(Pose[] a,int now){for(int k=0;k<200;k++){a[now]=a[now-1];now++;}return now;}
 static {
  try(var f=new DataInputStream(new BufferedInputStream(TramLine.class.getResourceAsStream("/tram.bin")))){
   for(int j=0;j<6;j++){float[] p=data[j]=new float[3*f.readInt()];for(int i=0;i<p.length;i++)p[i]=f.readFloat();}
   for(int j=0;j<14;j++)stops[j]=new Stop(f.readInt(),f.readInt(),f.readInt(),f.readInt(),f.readInt(),f.readInt());
   if(f.read()!=-1)throw new IOException("Unexpected track data");
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
  for(int line=0;line<2;line++){
   var a=timetable[line];int width=line==0?5700:1700,branch=line==0?2:4;
   int now=segment(a,0,4100,0,line,line==0?stop(2,3):null);
   now=segment(a,now,width,branch,line,null);now=hold(a,now);
   now=segment(a,now,width,branch+1,line,stop(1,2));
   now=segment(a,now,4100,1,line,null);
   if(hold(a,now)!=a.length)throw new IllegalStateException("Timetable");
   Arrays.fill(departures[line],-1);
   for(int tick=0;tick<a.length;tick++)if(a[tick].at!=null&&a[tick].waitTicks==DWELL){
    int index=Arrays.asList(stops).indexOf(a[tick].at);
    departures[line][index]=Math.floorMod(tick-line*1000,2000);
   }
  }
 }
}
