package ru.gmr;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import static org.lwjgl.glfw.GLFW.*;
import static ru.gmr.GmrClient.*;
public final class Activity extends Screen {
 District.Panel data;int local,lock;boolean held;
 Activity(District.Panel a){super(Text.literal("Гидрострой"));data=a;}
 static void update(District.Panel a){
  var c=mc();
  if(a.index()==-2){if(c.currentScreen instanceof Activity)c.setScreen(null);return;}
  if(f==null||f.line()>=0)return;
  if(c.currentScreen instanceof Activity ui){ui.data=a;ui.local=0;}
  else c.setScreen(new Activity(a));
 }
 @Override public boolean shouldPause(){return false;}
 @Override public void tick(){local++;if(lock>0)lock--;}
 @Override public void close(){send(-1);super.close();}
 void send(int k){
  if(k>=0&&lock>0)return;
  if(k>=0)lock=3;
  ClientPlayNetworking.send(new Gmr.Press(data.token(),k));
 }
 int w(){return Math.min(width-20,336);}
 int x(){return (width-w())/2;}
 int y(){return Math.max(3,(height-205)/2);}
 @Override public boolean mouseClicked(double mx,double my,int key){
  if(data.type()==-3){
   int row=(int)(my-y()-48)/17;
   if(key==0&&mx>=x()+9&&mx<x()+w()-9&&my>=y()+48&&my<y()+184&&Rides.valid(row))select(row);
   return true;
  }
  if((key==0||key==1)&&data.type()<0&&mx>=x()+10&&mx<x()+w()-10&&my>=y()+46&&my<y()+157){
   int j=(int)((my-y()-46)/37);if(j<3&&District.menu(District.SHOPS.get(data.index()))[j].cost()<=data.bank())send(j+(key==1?10:0));
   return true;
  }
  return super.mouseClicked(mx,my,key);
 }
 @Override public boolean keyReleased(int k,int scan,int mods){held=false;return super.keyReleased(k,scan,mods);}
 @Override public boolean keyPressed(int k,int scan,int mods){
  if(k==GLFW_KEY_ESCAPE)return super.keyPressed(k,scan,mods);
  if(held)return true;held=true;
  if(data.type()==-3){if(k>=GLFW_KEY_1&&k<=GLFW_KEY_8)select(k-GLFW_KEY_1);return true;}
  if(data.type()<0){
   if(k>=GLFW_KEY_1&&k<=GLFW_KEY_3){
    int i=k-GLFW_KEY_1;if(District.menu(District.SHOPS.get(data.index()))[i].cost()<=data.bank())send(i);
   }
  }else{
   int i=switch(k){case GLFW_KEY_W,GLFW_KEY_UP->0;case GLFW_KEY_A,GLFW_KEY_LEFT->1;case GLFW_KEY_S,GLFW_KEY_DOWN->2;case GLFW_KEY_D,GLFW_KEY_RIGHT->3;case GLFW_KEY_SPACE->4;default->-1;};
   if(i>=0)send(i);
  }
  return true;
 }
 int choice=-1;
 void select(int row){
  if(Rides.owns(data.n(),row)||Rides.MODELS[row].price()>data.bank())return;
  if(choice==row){send(row);choice=-1;}else choice=row;
 }
 void cycles(DrawContext d,int x,int y,int w,int mx,int my){
  text(d,District.SHOPS.get(data.index()).name(),x+10,y+10,MINT);
  text(d,data.bank()+" ₽",x+w-70,y+10,GOLD);
  text(d,"1–5 Велосипеды     6–8 Самокаты",x+10,y+23,PAPER);
  text(d,"Модель",x+13,y+36,GREY);text(d,"км/ч",x+w-176,y+36,GREY);text(d,"Поворот",x+w-138,y+36,GREY);text(d,"Цена",x+w-65,y+36,GREY);
  for(int j=0;j<8;j++){
   int ty=y+48+17*j;var o=Rides.MODELS[j];boolean got=Rides.owns(data.n(),j);
   boolean active=mx>=x+9&&mx<x+w-9&&my>=ty&&my<ty+17;
   d.fill(x+9,ty,x+w-9,ty+16,choice==j?0xff285463:active?0xff294159:0xff1a3142);
   d.fill(x+9,ty,x+12,ty+16,o.color());
   text(d,(j+1)+"  "+o.name(),x+16,ty+4,PAPER);
   text(d,o.speed()+"",x+w-171,ty+4,PAPER);
   d.fill(x+w-138,ty+6,x+w-84,ty+10,0xff425569);
   d.fill(x+w-138,ty+6,x+w-138+(int)(5.25*o.turn()),ty+10,o.color());
   text(d,got?"Куплен":o.price()+" ₽",x+w-66,ty+4,got?MINT:data.bank()>=o.price()?GOLD:0xffff8c78);
  }
  center(d,choice<0?"Выбери модель · Покупки в телефоне": "Ещё раз для покупки · "+Rides.MODELS[choice].price()+" ₽",x+w/2,y+188,GOLD);
 }
 @Override public void render(DrawContext d,int mx,int my,float delta){
  int x=x(),y=y(),w=w();
  d.fill(0,0,width,height,0x85121922);
  d.fill(x,y,x+w,y+202,0xFA111D29);d.fill(x,y,x+w,y+3,GOLD);
  if(data.type()==-3){cycles(d,x,y,w,mx,my);return;}
  if(data.type()<0){
   var shop=District.SHOPS.get(data.index());
   int brand=switch(shop.name().toLowerCase(java.util.Locale.ROOT)){
    case "апельсин · игнатова 10/1"->0xffc54517;
    case "апрель · игнатова 10/1"->0xff153874;
    case "лента"->0xff1a468c;
    case "магнит"->0xffbf2536;
    case "пятёрочка"->0xff256042;
    case "rostic’s"->0xffbb2925;
    case "ozon"->0xff2054c7;
    case "апрель"->0xff3f4196;
    case "wildberries","wb"->0xff942480;
    case "булочная №2"->0xff184e53;
    default->switch(shop.group()){
     case "bake","coffee"->0xff784329;
     case "aid","fruit","flower"->0xff1e6a51;
     case "care","cloth"->0xff7c365e;
     default->0xff254260;
    };
   };
   d.fill(x,y,x+w,y+24,brand);d.fill(x,y+24,x+w,y+25,0xffdccc92);
   text(d,shop.name(),x+12,y+8,PAPER);text(d,"ГМР",x+w-30,y+8,0xfff8d064);
   text(d,"Кошелёк    "+data.bank()+" руб.",x+12,y+29,MINT);
   var offers=District.menu(shop);
   for(int j=0;j<3;j++){
    int t=y+46+37*j;var o=offers[j];boolean enough=o.cost()<=data.bank();
    boolean hot=enough&&mx>=x+10&&mx<x+w-10&&my>=t&&my<t+34;
    d.fill(x+10,t,x+w-10,t+34,hot?0xff385a58:0xff203241);
    text(d,(j+1)+"",x+16,t+13,GREY);d.drawItem(o.stack(),x+29,t+8);text(d,o.label(),x+54,t+(o.food()?6:12),PAPER);
    if(o.food())text(d,"+"+o.hp()+" ХП",x+54,t+19,MINT);
    text(d,o.cost()+" руб.",x+w-63,t+12,enough?MINT:0xffff8c7d);
   }
   wrap(d,f.step()<5?"Общий счёт · доставка в телефоне [V]. Деньги на обед отдельно.":"ЛКМ · купить и поесть при ранении. ПКМ · взять с собой.",x+12,y+166,w-24,GREY);
  }else{
   int kind=data.type(),n=data.n();float t=data.age()+local+delta;
   if(data.index()==-5){CrocUI.assemble(d,x,y,w,data,t);return;}
   text(d,data.index()==-4?(kind==4?"Даня · раунд на лапах":"Макс · код на память"):data.index()==-3?switch(kind){case 1->"Бокс  1/3 · связка";case 2->"Бокс  2/3 · ритм";default->"Бокс  3/3 · реакция";}:Drill.TITLE[kind],x+13,y+13,GOLD);
   text(d,"Повторы   "+n+" / "+Drill.SIZE[kind],x+13,y+32,MINT);
   text(d,"Ошибки   "+data.mistakes()+" / 4",x+w-95,y+32,0xffff8777);
   wrap(d,Drill.HELP[kind],x+13,y+49,w-24,PAPER);
   int cx=x+w/2,cy=y+116,key=data.seq().charAt(n)-48;
   if(kind==2){
    d.fill(x+23,cy-7,x+w-23,cy+7,0xff3d495b);d.fill(cx-(w-46)/6,cy-7,cx+(w-46)/6,cy+7,0xff398a67);
    int xx=x+23+(int)((w-46)*Drill.pointer(t));d.fill(xx-2,cy-14,xx+2,cy+14,GOLD);
    center(d,"ПРОБЕЛ",cx,cy+24,PAPER);
   }else if(kind==3||kind==4){
    for(int j=0;j<4;j++){
     int bx=cx+new int[]{0,-35,0,35}[j],by=cy+new int[]{-27,0,27,0}[j];
     tile(d,bx,by,j==key,(kind==4?new String[]{"↑","←","↓","→"}:new String[]{"W","A","S","D"})[j]);
    }
   }else{
    for(int j=0;j<data.seq().length();j++){
     int bx=cx+(2*j+1-data.seq().length())*16;
     tile(d,bx,cy,j==n,j<n?"·":data.index()==-4&&kind==1&&t>58?"?":data.seq().charAt(j)=='1'?"A":"D");
    }
    center(d,data.index()==-4&&kind==1?(t<=58?"Запомни за 3 секунды":"Повтори по памяти"):kind==0?"Держи темп":"Левая  /  правая",cx,cy+24,GREY);
   }
   d.fill(x+12,y+167,x+w-12,y+170,0xff354859);
   d.fill(x+12,y+167,x+12+Math.max(0,(int)((w-24)*(1-t/500))),y+170,MINT);
   text(d,"Esc — отменить",x+13,y+182,GREY);text(d,data.index()< -1?"Раунд":"База  +65 XP",x+w-106,y+182,GOLD);
  }
 }
 void tile(DrawContext d,int x,int y,boolean hot,String key){
  d.fill(x-13,y-12,x+13,y+12,hot?GOLD:0xff263846);center(d,key,x,y-4,hot?0xff162534:PAPER);
 }
}
