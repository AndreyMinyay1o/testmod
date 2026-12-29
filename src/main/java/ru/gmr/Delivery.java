package ru.gmr;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;

public final class Delivery {
 public record Order(int store,String address,int x,int y,int z,int meters){
  public int fee(){return 185+(meters+1)/2;}
 }
 public static final List<Order> ORDERS=load();
 static List<Order> load(){
  ArrayList<Order> list=new ArrayList<>();
  try(var r=new BufferedReader(new InputStreamReader(Delivery.class.getResourceAsStream("/orders.csv"),StandardCharsets.UTF_8))){
   for(String line:r.lines().toList()){
    var a=line.split(";");
    list.add(new Order(Integer.parseInt(a[0]),a[1],Integer.parseInt(a[2]),Integer.parseInt(a[3]),Integer.parseInt(a[4]),Integer.parseInt(a[5])));
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
  return List.copyOf(list);
 }
 public static class Account {
  public boolean member=false,picked=false;
  public int order=-1,completed=0,revenue=0;
  public ArrayList<String> messages=new ArrayList<>();
  public void note(String sender,String body){
   messages.add(0,sender+"\n"+body);
   while(messages.size()>24)messages.remove(messages.size()-1);
  }
  public boolean join(){if(member)return false;member=true;return true;}
  public boolean leave(){if(!member||order!=-1)return false;member=false;return true;}
  public boolean accept(int n){
   if(!member||order!=-1||n<0||n>=ORDERS.size())return false;
   picked=false;order=n;return true;
  }
  public Order job(){return order>=0&&order<ORDERS.size()?ORDERS.get(order):null;}
  public boolean pickup(int store){
   if(picked||job()==null||job().store!=store)return false;
   picked=true;return true;
  }
  public boolean rented;
  public void cancel(){rented=false;picked=false;order=-1;}
  public int finish(int n){
   if(n!=order||!picked||job()==null)return 0;
   int pay=job().fee()-(rented?45:0);revenue+=pay;completed++;cancel();return pay;
  }
 }
 public final Map<String,Account> accounts=new HashMap<>();
 public Account get(String id){return accounts.computeIfAbsent(id,k->new Account());}
}
