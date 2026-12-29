package ru.gmr;
import java.util.*;
import java.util.zip.InflaterInputStream;
import java.io.*;

/** The navigation grid stores walkable feet height in metres. Only the spawn component is included. */
public final class RouteFinder {
 public static final int W=5216,H=4832,X=3552,Z=1376;
 static final int[] OFF={1,W,-1,-W};
 static byte[] surface,from;
 static int[] dirty;
 static int used;
 record Step(int at,int walked,int score) implements Comparable<Step>{
  public int compareTo(Step s){int d=score-s.score;return d!=0?d:s.walked-walked;}
 }
 public record Trail(int[] points,int meters){}
 static int index(int x,int z){return (z+Z)*W+(x+X);}
 public static int x(int i){return i%W-X;}
 public static int z(int i){return i/W-Z;}
 public static int y(int i){return surface[i]&255;}
 static int snap(int x,int z){
  for(int r=0;r<=28;r++)for(int j=-r;j<=r;j++)for(int i=-r;i<=r;i++){
   if(Math.max(Math.abs(j),Math.abs(i))!=r)continue;
   if(x+i+X<0||x+i+X>=W||z+j+Z<0||z+j+Z>=H)continue;
   int t=index(x+i,z+j);if(y(t)!=0)return t;
  }
  return -1;
 }
 public static synchronized Trail find(int ax,int az,int bx,int bz){
  clear();
  int start=snap(ax,az),end=snap(bx,bz);if(start<0||end<0)return null;
  var q=new PriorityQueue<Step>();q.add(new Step(start,0,0));from[start]=5;dirty[used++]=start;
  int tx=x(end),tz=z(end);
  while(!q.isEmpty()&&used<dirty.length-5){
   var s=q.poll();int at=s.at;
   if(at==end){
    int[] path=new int[s.walked+1];int n=end;
    for(int i=s.walked;i>0;i--){path[i]=n;n-=OFF[from[n]-1];}path[0]=start;
    return new Trail(path,s.walked);
   }
   for(int j=0;j<4;j++){
    int t=at+OFF[j];
    if(t<0||t>=surface.length||from[t]!=0||y(t)==0||Math.abs(y(t)-y(at))>1||Math.abs(x(at)-x(t))>1)continue;
    int h=Math.abs(x(t)-tx)+Math.abs(z(t)-tz);
    from[t]=(byte)(j+1);dirty[used++]=t;
    q.add(new Step(t,s.walked+1,(s.walked+1)*10+h*12+(from[at]==j+1?0:4)));
   }
  }
  return null;
 }

 static void clear(){
  if(surface==null){
   try(var stream=new InflaterInputStream(RouteFinder.class.getResourceAsStream("/footgrid.z"))){
    byte[] data=stream.readNBytes(W*H);if(data.length!=W*H)throw new IOException("Incomplete walk grid");
    from=new byte[data.length];dirty=new int[1500000];surface=data;
   }catch(IOException e){throw new UncheckedIOException(e);}
  }
  for(int i=0;i<used;i++)from[dirty[i]]=0;used=0;
 }
 public record Gym(String name,int x,int z,String address){}
 public record Destination(Gym gym,Trail trail){}
 public static final List<Gym> GYMS;
 static {
  try(var r=new BufferedReader(new InputStreamReader(RouteFinder.class.getResourceAsStream("/gyms.csv"),java.nio.charset.StandardCharsets.UTF_8))){
   GYMS=r.lines().map(t->{var a=t.split(";");return new Gym(a[0],Integer.parseInt(a[1]),Integer.parseInt(a[2]),a[3]);}).toList();
  }catch(IOException e){throw new UncheckedIOException(e);}
 }
 // Search all entrances at once, in increasing walking distance. The queue also records visited cells.
 public static synchronized Destination closestGym(int ax,int az){
  clear();
  int start=snap(ax,az);if(start<0)return null;
  Map<Integer,Gym> dest=new HashMap<>();
  for(var g:GYMS){int i=snap(g.x,g.z);if(i>=0)dest.putIfAbsent(i,g);}
  int next=0;from[start]=5;dirty[used++]=start;
  while(next<used){
   int at=dirty[next++];
   if(dest.containsKey(at)){
    int len=0,n=at;
    while(n!=start){len++;n-=OFF[from[n]-1];}
    int[] path=new int[len+1];n=at;
    for(int k=len;k>0;k--){path[k]=n;n-=OFF[from[n]-1];}path[0]=start;
    return new Destination(dest.get(at),new Trail(path,len));
   }
   if(used+4>=dirty.length)dirty=Arrays.copyOf(dirty,dirty.length+500000);
   for(int j=0;j<4;j++){
    int t=at+OFF[j];
    if(t<0||t>=surface.length||from[t]!=0||y(t)==0||Math.abs(y(t)-y(at))>1||Math.abs(x(at)-x(t))>1)continue;
    from[t]=(byte)(j+1);dirty[used++]=t;
   }
  }
  return null;
 }
}
