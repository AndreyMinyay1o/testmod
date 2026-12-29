package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.util.math.*;

/** Directional stop lists, metre samples and a trapezoidal speed profile for each leg. */
final class RoadLine {
 static final int FARE=50,DWELL=146;
 static final List<Stop> stops=new ArrayList<>();
 static final List<RoadLine> lines=new ArrayList<>();
 static final String[] types={"Троллейбус","Автобус","Маршрутка"};
 record Stop(String name,int x,int y,int z){
  Vec3d point(){return new Vec3d(x+.5,y,z+.5);}
 }
 record Call(int metre,int stop,int arrive){}
 record Pose(double x,double y,double z,float yaw,float pitch,int at,int next,int remaining,boolean terminal){}
 final String number;final int kind,id,duration;final float[] xyz;final Call[] calls;
 RoadLine(DataInputStream in,int idx)throws IOException{
  id=idx;number=in.readUTF();kind=in.readInt();xyz=new float[in.readInt()*3];
  for(int j=0;j<xyz.length;j++)xyz[j]=in.readFloat();
  calls=new Call[in.readInt()];int t=0,last=0;
  for(int i=0;i<calls.length;i++){
   int m=in.readInt(),stop=in.readInt();
   t+=travel(m-last);calls[i]=new Call(m,stop,t);last=m;t+=DWELL;
  }
  duration=t+travel(xyz.length/3-1-last);
 }
 int travel(int len){return len<1?0:(int)Math.ceil(len/(kind==2?.505:.436))+Math.min(52,len);}
 String title(){return types[kind]+" №"+number;}
 String end(){return stops.get(calls[calls.length-1].stop).name;}
 double at(double m,int k){
  m=Math.clamp(m,0,xyz.length/3-1);
  int a=Math.min((int)m,xyz.length/3-2),i=a*3+k;
  return xyz[i]+(m-a)*(xyz[i+3]-xyz[i]);
 }
 static double ramp(int tick,int length){
  if(length==0)return 1;
  double a=Math.min(52,length*.34);
  return (tick<a?.5*tick*tick/a:tick>length-a?length-a-.5*(length-tick)*(length-tick)/a:tick-.5*a)/(length-a);
 }
 Pose pose(int clock){
  int from=0,start=0,next=-1,stop=-1,remain=0;boolean terminal=false;
  double m=0;
  for(int j=0;j<=calls.length;j++){
   var c=j==calls.length?null:calls[j];
   int to=c==null?xyz.length/3-1:c.metre,arrival=c==null?duration:c.arrive;
   if(clock<arrival||c==null){
    m=from+(to-from)*ramp(clock-start,arrival-start);next=c==null?-1:c.stop;remain=arrival-clock;break;
   }
   if(clock<arrival+DWELL){
    m=to;stop=c.stop;remain=arrival+DWELL-clock;terminal=j==calls.length-1;
    next=terminal?-1:calls[j+1].stop;break;
   }
   from=to;start=arrival+DWELL;
  }
  double dx=at(m+2.6,0)-at(m-2.6,0),dz=at(m+2.6,2)-at(m-2.6,2);
  double dy=at(m+2.6,1)-at(m-2.6,1);
  return new Pose(at(m,0),at(m,1),at(m,2),(float)Math.toDegrees(Math.atan2(-dx,dz)),(float)Math.clamp(-Math.toDegrees(Math.atan2(dy,Math.hypot(dx,dz))),-9,9),stop,next,remain,terminal);
 }
 static RoadLine of(int style){return lines.get((style-200)/2);}
 static {
  try(var f=new DataInputStream(new BufferedInputStream(RoadLine.class.getResourceAsStream("/roadline.bin")))){
   for(int i=f.readInt();i>0;i--)stops.add(new Stop(f.readUTF(),f.readInt(),f.readInt(),f.readInt()));
   int n=f.readInt();for(int i=0;i<n;i++)lines.add(new RoadLine(f,i));
   if(n%2!=0||f.read()!=-1)throw new IOException("Incomplete route pairs");
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
}
