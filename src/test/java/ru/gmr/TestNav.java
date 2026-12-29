package ru.gmr;
import java.io.*;
import java.util.*;
public class TestNav {
 public static void main(String[] args)throws Exception{
  var r=new BufferedReader(new InputStreamReader(TestNav.class.getResourceAsStream("/shops.csv")));
  var shops=r.lines().map(t->t.split(";")).toList();
  assert RouteFinder.GYMS.size()==25;
  for(var gym:RouteFinder.GYMS){
   var d=RouteFinder.closestGym(gym.x(),gym.z());
   assert d!=null&&d.trail().meters()==0;
  }
  for(int[] start:new int[][]{{0,0},{-555,75},{-245,210},{-265,565},{-1511,237},{800,580},{-1400,-500},{-220,2100}}){
   var d=RouteFinder.closestGym(start[0],start[1]);assert d!=null;
   System.out.println(Arrays.toString(start)+" -> "+d.gym().name()+" "+d.trail().meters());
   for(int i=1;i<d.trail().points().length;i++){
    int u=d.trail().points()[i-1],v=d.trail().points()[i];
    assert Math.abs(RouteFinder.x(u)-RouteFinder.x(v))+Math.abs(RouteFinder.z(u)-RouteFinder.z(v))==1&&Math.abs(RouteFinder.y(u)-RouteFinder.y(v))<=1;
   }
  }
  var entrance=RouteFinder.find(-606,10,-605,19);
  assert entrance!=null;
  assert Arrays.stream(entrance.points()).anyMatch(v->RouteFinder.x(v)==-537&&(RouteFinder.z(v)==59||RouteFinder.z(v)==60));
  for(int[] t:new int[][]{{-233,-167},{-245,565},{-256,205},{-256,199},{63,299}})assert RouteFinder.find(0,0,t[0],t[1])!=null;
  int[][] steps={{198,312},{-233,-163},{-1509,237},{198,312},{-67,-85}};
  for(int i=1;i<steps.length;i++){
   var start=steps[i-1];var end=steps[i];
   var path=RouteFinder.find(start[0],start[1],end[0],end[1]);
   assert path!=null;
   int q=path.points()[path.points().length-1];assert RouteFinder.x(q)==end[0]&&RouteFinder.z(q)==end[1];
   System.out.println("Chapter 2 "+Arrays.toString(end)+" length "+path.meters());
  }
  int[][] chapters={{-67,-85},{-63,346},{-253,572},{-306,546},{-253,572},{-515,77},{-228,-161},{-1510,250},{-415,-465},{-418,-462},{29,423},{-305,627},{-336,613},{-499,87},{-253,572},{-415,-465},{-528,71},{367,902},{-227,570},{-248,-148},{-59,-84},{-57,-80},{-1057,458},{-1053,461}};
  for(int j=1;j<chapters.length;j++){
   var start=chapters[j-1];var end=chapters[j];
   var path=RouteFinder.find(start[0],start[1],end[0],end[1]);
   assert path!=null:Arrays.toString(end);
   int q=path.points()[path.points().length-1];assert RouteFinder.x(q)==end[0]&&RouteFinder.z(q)==end[1]:Arrays.toString(end);
   System.out.println("Chapter 3-4 "+Arrays.toString(end)+" length "+path.meters());
  }
  long count=0;int misses=0;int max=0;
  for(Delivery.Order o:Delivery.ORDERS){
   String[] shop=shops.get(o.store());
   int x=Integer.parseInt(shop[2]),z=Integer.parseInt(shop[4]);
   var route=RouteFinder.find(x,z,o.x(),o.z());
   if(route==null){System.out.println("failed "+o.store()+" "+o.address());misses++;continue;}
   max=Math.max(max,route.meters());
   int prev=-1;
   for(int v:route.points()){
    assert RouteFinder.y(v)>0;
    if(prev>=0)assert Math.abs(RouteFinder.x(v)-RouteFinder.x(prev))+Math.abs(RouteFinder.z(v)-RouteFinder.z(prev))==1&&Math.abs(RouteFinder.y(v)-RouteFinder.y(prev))<=1;
    prev=v;count++;
   }
  }
  System.out.println("GPS checks "+Delivery.ORDERS.size()+" orders, "+count+" steps, max "+max+", missed "+misses);
  assert misses==0;
 }
}
