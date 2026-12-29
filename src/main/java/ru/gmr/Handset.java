package ru.gmr;
import java.util.*;
import java.util.concurrent.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import static ru.gmr.GmrClient.*;
import static org.lwjgl.glfw.GLFW.*;

final class Handset extends Screen {
 static final int LIGHT=0xffeff8fc,BLUE=0xff5fe2ce,GRAY=0xffa4bac8,TILE=0xff22394d,HOT=0xff36566d,RED=0xffff9881;
 static Phone.View view;
 static final int W=184,H=226;
 static final String[] titles={"ГМР","GPS","Контакты","СМС","Курьер","Сообщение","Заказ","Отменить заказ?","Гараж","Стройка","Трамваи","Транспорт","Маршрут"};
 static final String[] areas={"Рынок","Лента","Зал","Гимназия №69","Солнечный остров","Аттракционы","Горки","Автодром","Спавн","Велодвор","Два колеса","Апельсин","Сквер Пограничников","Школа №70","Пляж","Стройка","ТЭЦ","Энергетиков","Октябрьская"};
 static final int[][] coords={{-287,548},{-534,60},{-505,93},{63,299},{-1511,237},{-1706,179},{-1804,190},{-1692,153},{0,-1},{-233,-163},{-242,565},{-249,205},{-67,-85},{-63,346},{-1057,458},{-305,627},{-965,-389},{-418,-462},{670,-909}};
 static int area=-1,zoom=2,goalX,goalZ,routeX,routeZ,lastX,lastZ,refreshAt;
 static String label="";
 static boolean personal=true,calculating;
 static int serial;
 static RouteFinder.Trail track;
 static Phone.Goal previous;
 final List<Tap> buttons=new ArrayList<>();
 record Tap(int x,int y,int w,int h,Runnable fn){}
 int page,left,top,selected,offset,which;
 int mx,my;TextFieldWidget field;
 Handset(int p){super(Text.literal("Смартфон ГМР"));page=p;}
 static void reset(){view=null;track=null;serial++;label="";previous=null;calculating=false;refreshAt=0;personal=true;}
 static void receive(Phone.View data){
  view=data;
  if(f==null||f.line()>=0||mc().player==null||knocked(mc().player.getUuidAsString()))return;
  if(data.open()){
   if(data.page()==1&&data.goal()!=null)personal=true;
   if(mc().currentScreen instanceof Handset ui){ui.go(data.page());}
   else mc().setScreen(new Handset(data.page()));
  }
 }
 static void send(String msg){if(ClientPlayNetworking.canSend(Gmr.Mobile.ID))ClientPlayNetworking.send(new Gmr.Mobile(msg));}
 static void pin(int x,int z,String title){
  if(x!=goalX||z!=goalZ||!title.equals(label)){serial++;calculating=false;refreshAt=0;track=null;}
  goalX=x;goalZ=z;label=title;
 }
 static void navigation(){
  var p=mc().player;if(p==null||f==null)return;
  Phone.Goal job=f.delivery();
  if(!Objects.equals(job,previous)){
   previous=job;personal=job!=null;
   if(job!=null)pin(job.x(),job.z(),job.label());else pin(0,0,"");
  }
  if(personal&&job!=null)pin(job.x(),job.z(),job.label());
  if(!personal&&label.equals("Сюжет"))pin(f.x(),f.z(),"Сюжет");
  if(label.isEmpty()||calculating||p.age<refreshAt)return;
  int x=p.getBlockX(),z=p.getBlockZ();
  if(track!=null&&routeX==goalX&&routeZ==goalZ&&Math.abs(lastX-x)+Math.abs(lastZ-z)<6)return;
  int token=++serial,dx=goalX,dz=goalZ;calculating=true;refreshAt=p.age+26;lastX=x;lastZ=z;
  CompletableFuture.supplyAsync(()->RouteFinder.find(x,z,dx,dz)).whenComplete((t,e)->mc().execute(()->{
   if(token==serial){calculating=false;track=t;routeX=dx;routeZ=dz;}
  }));
 }
 static int ahead(){
  if(track==null)return -1;
  int[] a=track.points();var p=mc().player;int limit=Math.min(a.length,40),best=0;double dist=100000;
  for(int j=0;j<limit;j++){
   double d=Math.hypot(p.getX()-RouteFinder.x(a[j])-.5,p.getZ()-RouteFinder.z(a[j])-.5);
   if(d<dist){dist=d;best=j;}
  }
  return Math.min(a.length-1,best+8);
 }
 static String length(){
  var p=mc().player;
  if(Math.hypot(p.getX()-goalX-.5,p.getZ()-goalZ-.5)<4)return "На месте";
  if(track==null)return calculating?"Расчёт…":"По прямой "+Math.round(Math.hypot(p.getX()-goalX,p.getZ()-goalZ))+" м";
  return Math.max(1,track.meters()-Math.max(0,ahead()-8))+" м";
 }
 static void directions(DrawContext d){
  if(label.isEmpty())return;
  var p=mc().player;int a=goalX,b=goalZ;
  if(track!=null){int v=track.points()[ahead()];a=RouteFinder.x(v);b=RouteFinder.z(v);}
  int angle=Math.floorMod((int)Math.round((Math.toDegrees(Math.atan2(p.getX()-a-.5,b+.5-p.getZ()))-p.getYaw())/45),8);
  String dir=new String[]{"↑","↗","→","↘","↓","↙","←","↖"}[angle];
  int x=d.getScaledWindowWidth()-103,y=d.getScaledWindowWidth()<325?86:7;
  d.fill(x,y,x+96,y+36,0xed0b202e);d.fill(x,y,x+2,y+36,BLUE);
  String t=personal&&f.delivery()!=null?(f.delivery().picked()?"Клиент":"Забрать"):"GPS";
  text(d,dir+"  "+t,x+7,y+4,BLUE);
  text(d,clip(label,83),x+7,y+15,LIGHT);text(d,clip(length(),84),x+7,y+25,GOLD);
 }
 @Override public boolean shouldPause(){return false;}
 @Override protected void init(){
  left=(width-W)/2;top=(height-H)/2;field=new TextFieldWidget(textRenderer,left+10,top+95,W-20,20,Text.literal("Текст сообщения"));
  field.setMaxLength(110);addDrawableChild(field);field.visible=page==5;
 }
 void go(int next){page=next;offset=0;buttons.clear();field.visible=page==5;if(field.visible){field.setText("");setFocused(field);}else setFocused(null);}
 void back(){if(page==0)close();else go(switch(page){case 5->2;case 6,7->4;case 10,11->1;case 12->11;default->0;});}
 static String clip(String s,int w){
  if(mc().textRenderer.getWidth(s)<=w)return s;
  return mc().textRenderer.trimToWidth(s,w-7)+"…";
 }
 @Override public boolean keyPressed(int key,int scan,int mods){
  if(key==GLFW_KEY_ESCAPE){back();return true;}
  if(page==5&&key==GLFW_KEY_ENTER){sms();return true;}
  if(page!=5&&mobile.matchesKey(key,scan)){close();return true;}
  return super.keyPressed(key,scan,mods);
 }
 int stopIndex;
 double stationDistance(int k){
  var s=TramLine.stops[k];return Math.hypot(s.x()+.5-client.player.getX(),s.z()+.5-client.player.getZ());
 }
 void nearestStop(){
  stopIndex=0;
  for(int j=1;j<TramLine.stops.length;j++)if(stationDistance(j)<stationDistance(stopIndex))stopIndex=j;
 }
 void departures(DrawContext d){
  var s=TramLine.stops[stopIndex];String name=TramLine.NAMES[s.id()];
  tile(d,10,29,25,17,"‹",LIGHT,()->stopIndex=Math.floorMod(stopIndex-1,14));
  tile(d,38,29,108,17,"Ближайшая",BLUE,this::nearestStop);
  tile(d,149,29,25,17,"›",LIGHT,()->stopIndex=(stopIndex+1)%14);
  at(d,10,54,name,GOLD);
  boolean reverse=(s.track()&1)!=0;
  at(d,10,68,reverse?"К Супермаркету":"От Супермаркета",GRAY);
  long tick=client.world.getTime();
  for(int route=0;route<2;route++){
   int dy=87+route*25;int eta=TramLine.waitFor(route,stopIndex,tick);
   d.fill(left+10,top+dy,left+174,top+dy+21,TILE);
   at(d,16,dy+6,"№ "+(9+route),route==0?0xffffa780:BLUE);
   at(d,57,dy+6,eta<0?"Здесь не ходит":eta==0?"Посадка":"Через "+((eta+19)/20)+" с",eta==0?GOLD:LIGHT);
  }
  at(d,10,144,"До платформы "+Math.round(stationDistance(stopIndex))+" м",GRAY);
  at(d,10,161,"ПКМ · сесть   Shift · выйти",LIGHT);
  wide(d,180,"Маршрут к платформе",()->{personal=false;pin(s.x(),s.z(),name);go(1);});
 }
 int roadStop,lineIndex;
 void nearRoad(){
  roadStop=0;offset=0;
  for(int j=1;j<RoadLine.stops.size();j++)if(client.player.squaredDistanceTo(RoadLine.stops.get(j).point())<client.player.squaredDistanceTo(RoadLine.stops.get(roadStop).point()))roadStop=j;
 }
 void pinStop(int index){
  var s=RoadLine.stops.get(index);personal=false;pin(s.x(),s.z(),s.name());go(1);
 }
 void roadBoard(DrawContext d){
  var s=RoadLine.stops.get(roadStop);var list=new ArrayList<RoadLine>();
  for(var line:RoadLine.lines)for(int j=0;j+1<line.calls.length;j++)if(line.calls[j].stop()==roadStop){list.add(line);break;}
  int size=RoadLine.stops.size();
  tile(d,10,26,25,17,"‹",LIGHT,()->{roadStop=(roadStop+size-1)%size;offset=0;});
  tile(d,38,26,108,17,"Ближайшая",BLUE,this::nearRoad);
  tile(d,149,26,25,17,"›",LIGHT,()->{roadStop=(roadStop+1)%size;offset=0;});
  at(d,10,48,s.name(),GOLD);
  at(d,10,60,Math.round(Math.sqrt(client.player.squaredDistanceTo(s.point())))+" м  ·  ПКМ  ·  50 ₽",GRAY);
  offset=MathHelper.clamp(offset,0,Math.max(0,list.size()-5));
  for(int j=offset;j<Math.min(offset+5,list.size());j++){
   var l=list.get(j);String kind=l.kind==0?"Тр":l.kind==1?"А":"М";
   tile(d,10,73+17*(j-offset),164,16,kind+" "+l.number+" → "+l.end(),l.kind==0?GOLD:l.kind==1?LIGHT:BLUE,()->{lineIndex=l.id;go(12);});
  }
  if(list.isEmpty()){
   at(d,10,80,"Конечная на карте",LIGHT);
   int other=roadStop==25?26:19;
   tile(d,10,105,164,18,"Обратная остановка",BLUE,()->{roadStop=other;offset=0;});
  }
  tile(d,10,161,39,16,"‹",BLUE,()->offset=Math.max(0,offset-5));
  tile(d,52,161,80,16,"Рейсов "+list.size(),GRAY,()->offset=0);
  tile(d,135,161,39,16,"›",BLUE,()->offset+=5);
  wide(d,181,"К остановке",()->pinStop(roadStop));
 }
 void lineBoard(DrawContext d){
  var line=RoadLine.lines.get(lineIndex);
  at(d,10,29,line.title()+"  ·  50 ₽",GOLD);
  at(d,10,43,"Нажми для GPS",GRAY);
  offset=MathHelper.clamp(offset,0,Math.max(0,line.calls.length-7));
  for(int i=offset;i<Math.min(offset+7,line.calls.length);i++){
   int id=line.calls[i].stop();
   tile(d,10,56+(i-offset)*17,164,16,(i+1)+"  "+RoadLine.stops.get(id).name(),id==roadStop?GOLD:LIGHT,()->pinStop(id));
  }
  tile(d,10,181,37,17,"‹",LIGHT,()->offset=Math.max(0,offset-7));
  tile(d,50,181,84,17,"Обратно",BLUE,()->{lineIndex^=1;offset=0;});
  tile(d,137,181,37,17,"›",LIGHT,()->offset+=7);
 }
 void sms(){if(selected<view.contacts().size()&&!field.getText().isBlank())send("sms "+view.contacts().get(selected).id()+" "+field.getText().trim());}
 @Override public boolean mouseClicked(double x,double y,int button){
  if(button==0)for(Tap t:buttons)if(x>=t.x&&y>=t.y&&x<t.x+t.w&&y<t.y+t.h){t.fn.run();return true;}
  return super.mouseClicked(x,y,button);
 }
 @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
  int delta=vertical>0?-1:1;
  if(page==11||page==12){offset=Math.max(0,offset+delta);return true;}
  if(page==1){zoom=MathHelper.clamp(zoom+delta,1,4);return true;}
  if(page==2||page==3){offset=MathHelper.clamp(offset+delta,0,Math.max(0,(page==2?view.contacts().size():view.inbox().size())-1));return true;}
  return super.mouseScrolled(x,y,horizontal,vertical);
 }
 void tile(DrawContext d,int x,int y,int w,int h,String s,int color,Runnable fn){
  int u=x+left,v=y+top;boolean hover=mx>=u&&mx<u+w&&my>=v&&my<v+h;
  d.fill(u,v,u+w,v+h,hover?HOT:TILE);
  if(!s.isEmpty())center(d,clip(s,w-4),u+w/2,v+(h-8)/2,color);
  buttons.add(new Tap(u,v,w,h,fn));
 }
 void wide(DrawContext d,int y,String s,Runnable action){tile(d,10,y,W-20,17,s,BLUE,action);}
 void at(DrawContext d,int x,int y,String s,int c){text(d,clip(s,W-x-8),left+x,top+y,c);}
 void para(DrawContext d,int y,String s,int col){wrap(d,s,left+12,top+y,W-24,col);}
 void card(DrawContext d,int i,String title,int c,int icon){
  int x=10+i%2*84,y=51+i/2*50;
  tile(d,x,y,80,46,"",LIGHT,()->go(i+1));
  d.drawTexture(Gmr.id("textures/gui/app.png"),left+x+28,top+y+4,24,24,icon*32f,0f,32,32,128,32);
  center(d,title,left+x+40,top+y+32,c);
 }
 @Override public void renderBackground(DrawContext d,int x,int y,float dt){}
 @Override public void render(DrawContext d,int x,int y,float dt){
  if(view==null||f==null)return;
  buttons.clear();mx=x;my=y;
  d.fill(0,0,width,height,0x91020c14);
  d.fill(left+2,top-2,left+W-2,top+H+2,0xff65808a);d.fill(left-2,top+2,left+W+2,top+H-2,0xff65808a);
  d.fillGradient(left,top,left+W,top+H,0xff132c42,0xff0a131d);
  int tm=(int)((client.world.getTimeOfDay()+6000)%24000);
  at(d,10,7,String.format(Locale.ROOT,"%02d:%02d",tm/1000,(tm%1000)*60/1000),GRAY);
  center(d,titles[page],left+W/2,top+7,LIGHT);
  for(int k=0;k<4;k++)d.fill(left+W-24+k*4,top+13-k*2,left+W-21+k*4,top+15,BLUE);
  d.fill(left+8,top+21,left+W-8,top+22,0xff335366);
  switch(page){
   case 0->{
    at(d,12,32,"Общий счёт",GRAY);at(d,93,32,view.balance()+" ₽",GOLD);
    card(d,0,"GPS",BLUE,0);card(d,1,"Контакты",LIGHT,1);card(d,2,"СМС",GOLD,2);card(d,3,"Курьер",LIGHT,3);
    if(view.goal()!=null)wide(d,153,"В пути · "+view.goal().label(),()->{personal=true;go(1);});
    else if(!view.inbox().isEmpty())wide(d,153,"СМС · "+view.inbox().getFirst().split("\n")[0],()->go(3));
    else at(d,14,158,"Новых сообщений нет",GRAY);
    if(view.unlocked()){
     tile(d,10,176,80,18,"Гараж",LIGHT,()->go(8));tile(d,94,176,80,18,"Стройка",GOLD,()->go(9));
    }else wide(d,176,"Гараж  ·  "+Integer.bitCount(view.garage())+" / 8",()->go(8));
   }
   case 1->map(d);
   case 10->departures(d);case 11->roadBoard(d);case 12->lineBoard(d);
   case 2->{
    at(d,10,29,"Чат и точка на карте",GRAY);
    for(int j=offset;j<Math.min(offset+6,view.contacts().size());j++){
     int i=j,y0=44+26*(i-offset);var c=view.contacts().get(i);
     tile(d,10,y0,99,22,c.name(),LIGHT,()->{selected=i;go(5);});
     tile(d,112,y0,62,22,"GPS",BLUE,()->{personal=false;pin(c.x(),c.z(),c.name());go(1);});
    }
   }
   case 3->{
    int y0=31;
    for(int j=offset;j<view.inbox().size();j++){
     var pair=view.inbox().get(j).split("\n",2);var lines=textRenderer.wrapLines(Text.literal(pair.length>1?pair[1]:""),W-29);
     int h=22+lines.size()*10;if(y0+h>180)break;
     d.fill(left+10,top+y0,left+W-10,top+y0+h,TILE);at(d,15,y0+5,pair[0],BLUE);
     int pen=top+y0+17;for(var line:lines){d.drawTextWithShadow(textRenderer,line,left+15,pen,LIGHT);pen+=10;}y0+=h+4;
    }
    wide(d,183,"Написать",()->go(2));
   }
   case 4->work(d);
   case 9->{
    at(d,11,30,"У рынка  /  1000 ₽ за 10",GOLD);
    para(d,50,"Склад 01 → разгрузка 02. Подойди пешком и нажми ПКМ по рабочему или поддону.",LIGHT);
    for(int i=0;i<10;i++)d.fill(left+12+i*16,top+99,left+26+i*16,top+105,i<view.loads()?BLUE:TILE);
    at(d,12,111,"Мешки "+view.loads()+"/10  ·  "+view.paid()+" ₽",LIGHT);
    at(d,12,129,!view.working()?"Смена закрыта":view.carrying()?"Мешок на плече":"Иди к складу 01",GRAY);
    wide(d,155,"GPS · "+(view.carrying()?"Разгрузка":"Склад"),()->{personal=false;pin(view.carrying()?-336:-305,view.carrying()?613:627,"Стройка");go(1);});
    wide(d,179,view.working()?"Закончить смену":"Выйти на смену",()->send("site"));
   }
   case 8->{
    int mask=view.garage();
    if(mask==0)para(d,32,"Транспорт пока не куплен. Найди магазин по кнопкам внизу.",GRAY);
    int line=0;
    for(int j=0;j<Rides.MODELS.length;j++)if(Rides.owns(mask,j)){
     int k=j;var spec=Rides.MODELS[j];
     tile(d,10,26+(line++)*17,164,16,spec.name()+" · "+spec.speed()+" км/ч",spec.color(),()->{close();send("ride "+k);});
    }
    at(d,10,167,"Проложить путь к магазину",GRAY);
    tile(d,10,181,80,18,"Мачуги",BLUE,()->{personal=false;pin(-233,-163,"Велодвор");go(1);});
    tile(d,94,181,80,18,"У рынка",BLUE,()->{personal=false;pin(-242,565,"Два колеса");go(1);});
   }
   case 5->{
    if(selected>=view.contacts().size()){go(2);return;}
    at(d,10,35,"Кому",GRAY);at(d,10,50,view.contacts().get(selected).name(),BLUE);
    at(d,10,77,"СМС · до 110 символов",GRAY);field.render(d,mx,my,dt);
    wide(d,126,"Отправить",this::sms);
    para(d,157,selected<3?"Контакт ответит подсказкой.":"Сообщение увидит только этот игрок в мире ГМР.",GRAY);
   }
   case 6->{
    var o=Delivery.ORDERS.get(which);var sh=District.SHOPS.get(o.store());
    at(d,10,31,sh.name(),BLUE);para(d,49,Phone.product(which),LIGHT);para(d,79,"Клиент · "+o.address(),GRAY);
    at(d,10,129,o.meters()+" м  /  "+o.fee()+" ₽",GOLD);
    wide(d,155,"Принять заказ",()->send("take "+which));
    wide(d,178,"Другой заказ",()->go(4));
   }
   case 7->{para(d,49,"Оплата поступает только за доставленный заказ. При отмене пакет вернётся в магазин.",GRAY);wide(d,139,"Продолжать доставку",()->go(4));tile(d,10,163,W-20,18,"Отменить",RED,()->send("cancel"));}
  }
  tile(d,10,205,W-20,15,page==0?"Убрать телефон":"Назад",GRAY,this::back);
 }
 void work(DrawContext d){
  if(!view.member()){
   at(d,12,34,"Яндекс Еда · ГМР",GOLD);para(d,55,"Забирай еду у продавца и передавай клиенту у подъезда. ПКМ по персонажу.",LIGHT);
   para(d,121,"185 ₽ за заказ и ещё 1 ₽ за каждые 2 метра пути.",BLUE);
   at(d,12,157,"Форма и сумка при выходе",GOLD);
   wide(d,177,"Стать курьером",()->send("join"));
  }else if(view.goal()!=null){
   var goal=view.goal();var o=Delivery.ORDERS.get(goal.order());
   at(d,10,31,goal.picked()?"Отнести клиенту":"Забрать у продавца",BLUE);
   para(d,48,goal.label(),LIGHT);para(d,85,Phone.product(goal.order()),GRAY);
   at(d,10,115,o.meters()+" м  /  "+(o.fee()-(view.rented()?45:0))+" ₽",GOLD);
   wide(d,130,view.rented()?"Яндекс · снова сесть":"Яндекс · прокат 45 ₽",()->{send("rent");close();});wide(d,152,"Показать путь",()->{personal=true;go(1);});tile(d,10,175,W-20,17,"Отменить заказ",RED,()->go(7));
  }else{
   at(d,10,30,"В смене · "+view.done()+"   ·   "+view.earned()+" ₽",BLUE);
   for(int j=0;j<view.choices().size();j++){
    int i=view.choices().get(j),y=45+j*43;var order=Delivery.ORDERS.get(i);
    tile(d,10,y,W-20,39,"",LIGHT,()->{which=i;go(6);});
    at(d,15,y+4,District.SHOPS.get(order.store()).name(),LIGHT);
    at(d,15,y+15,order.address(),GRAY);at(d,15,y+26,order.meters()+" м    "+order.fee()+" ₽",GOLD);
   }
   tile(d,10,180,76,17,"Обновить",BLUE,()->send("refresh"));
   tile(d,89,180,85,17,"Конец смены",GOLD,()->send("leave"));
  }
 }
 void map(DrawContext d){
  int x=left+10,y=top+28,w=W-20,h=78;
  int sc=1<<(zoom-1),cx=client.player.getBlockX(),cz=client.player.getBlockZ();
  int u=MathHelper.clamp((cx+3552)/2-w*sc/2,0,2608-w*sc);
  int v=MathHelper.clamp((cz+1376)/2-h*sc/2,0,2416-h*sc);
  d.enableScissor(x,y,x+w,y+h);
  d.drawTexture(Gmr.id("textures/gui/gps.png"),x,y,w,h,(float)u,(float)v,w*sc,h*sc,2608,2416);
  if(track!=null)for(int t:track.points()){
   int a=x+((RouteFinder.x(t)+3552)/2-u)/sc,b=y+((RouteFinder.z(t)+1376)/2-v)/sc;d.fill(a,b,a+2,b+2,BLUE);
  }
  if(!label.isEmpty()){
   int a=x+MathHelper.clamp(((goalX+3552)/2-u)/sc,2,w-3),b=y+MathHelper.clamp(((goalZ+1376)/2-v)/sc,2,h-3);
   d.fill(a-3,b-3,a+4,b+4,0xff642925);d.fill(a-2,b-2,a+3,b+3,GOLD);
  }
  int a=x+((cx+3552)/2-u)/sc,b=y+((cz+1376)/2-v)/sc;
  d.fill(a-3,b-3,a+4,b+4,0xff213347);d.fill(a-2,b-2,a+3,b+3,LIGHT);d.disableScissor();
  buttons.add(new Tap(x,y,w,h,()->{personal=false;pin((u+(mx-x)*sc)*2-3552,(v+(my-y)*sc)*2-1376,"Моя метка");}));
  at(d,10,110,label.isEmpty()?"Нажми на карту":label+" · "+length(),GOLD);
  tile(d,10,123,51,17,"Сюжет",BLUE,()->{personal=false;pin(f.x(),f.z(),"Сюжет");});
  tile(d,64,123,54,17,"Заказ",view.goal()==null?GRAY:BLUE,()->{if(view.goal()!=null){personal=true;pin(view.goal().x(),view.goal().z(),view.goal().label());}});
  tile(d,121,123,25,17,"+",LIGHT,()->zoom=Math.max(1,zoom-1));tile(d,149,123,25,17,"−",LIGHT,()->zoom=Math.min(4,zoom+1));
  tile(d,10,143,28,17,"‹",LIGHT,()->place(-1));tile(d,41,143,99,17,area<0?"Локации":areas[area],LIGHT,()->place(1));tile(d,143,143,31,17,"›",LIGHT,()->place(1));
  wide(d,163,"Найти ближайший зал",this::nearestGym);
  tile(d,10,183,52,17,"Трамвай",GOLD,()->{nearestStop();go(10);});
  tile(d,64,183,64,17,"Транспорт",GOLD,()->{nearRoad();go(11);});
  tile(d,130,183,44,17,"Сброс",GRAY,()->{personal=false;pin(0,0,"");});
 }
 void nearestGym(){
  personal=false;int token=++serial;
  int x=client.player.getBlockX(),z=client.player.getBlockZ();
  calculating=true;track=null;label="Ищу зал…";goalX=x;goalZ=z;
  CompletableFuture.supplyAsync(()->RouteFinder.closestGym(x,z)).whenComplete((match,error)->mc().execute(()->{
   if(serial!=token)return;
   calculating=false;
   if(match==null){pin(0,0,"");if(mc().player!=null)mc().player.sendMessage(Text.literal("Подойди к ближайшей улице и повтори поиск."),true);return;}
   var gym=match.gym();pin(gym.x(),gym.z(),gym.name());
   track=match.trail();lastX=x;lastZ=z;routeX=gym.x();routeZ=gym.z();
   if(mc().player!=null)mc().player.sendMessage(Text.literal("§b"+gym.name()+" §f· "+gym.address()+" · "+track.meters()+" м"),false);
  }));
 }
 void place(int step){area=Math.floorMod(area+step,areas.length);personal=false;pin(coords[area][0],coords[area][1],areas[area]);}
}
