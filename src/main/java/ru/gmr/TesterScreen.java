package ru.gmr;
import java.util.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;
import static ru.gmr.GmrClient.*;

final class TesterScreen extends Screen {
 static final int W=438,H=272,INK=0xFF0D1521,SURFACE=0xFF182534,BUTTON=0xFF293C50,HOVER=0xFF38516C,SKY=0xFF8FCEFF;
 static final int[] CASH={500,2000,5000}, XP={100,500,1000};
 record Area(int x,int y,int w,int h,Runnable fn){
  boolean inside(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
 }
 final List<Area> areas=new ArrayList<>();
 record Choice(String id,String label){}
 final List<Choice> list=new ArrayList<>();
 Tester.Panel view;
 int mx,my,tab,page,focus=-1,wait;
 String[] typed={"",""};
 String confirm="",prompt="",notice="";
 boolean pending,exiting;
 static void send(String msg){if(ClientPlayNetworking.canSend(Gmr.Lab.ID))ClientPlayNetworking.send(new Gmr.Lab(msg));}
 static void receive(Tester.Panel info){
  var c=mc();if(c.player==null||c.world==null||knocked(c.player.getUuidAsString()))return;
  if(info.open()&&(c.currentScreen==null||c.currentScreen instanceof GmrClient.Pages||c.currentScreen instanceof TesterScreen)){
   c.setScreen(new TesterScreen(info));return;
  }
  if(!(c.currentScreen instanceof TesterScreen screen))return;
  if(info.exit()){screen.exiting=true;screen.close();return;}
  screen.set(info);
 }
 TesterScreen(Tester.Panel data){
  super(Text.literal("Меню тестера"));set(data);
  QuestLab.ALL.forEach((name,j)->{
   Story s=QuestLab.prepare(j,"");
   String note=s.objective();
   if(j.stage()==Story.Stage.BOUT)note="Бой с боссом · "+Arc.CAST[7+j.variant()];
   if(j.stage()==Story.Stage.FRIENDS)note="Собрать команду · "+Arc.CAST[j.variant()];
   if(j.stage()==Story.Stage.LEADS)note="Расспросить · "+Arc.CAST[j.variant()==0?0:4];
   if(j.stage()==Story.Stage.FOUND)note="Сумку заметили · разговор";
   list.add(new Choice(name,note));
  });
 }
 void set(Tester.Panel v){view=v;notice=v.reply();confirm="";pending=false;focus=-1;areas.clear();}
 void run(String command){if(pending)return;pending=true;wait=0;focus=-1;notice="";confirm="";send(view.token()+" "+command);}
 void ask(String command,String title){confirm=command;prompt=title;focus=-1;areas.clear();}
 void give(int i,int amount){
  if(amount<=0||amount>(i==0?10000:1000000)){notice=i==0?"Введи число от 1 до 10 000":"Введи число от 1 до 1 000 000";return;}
  run((i==0?"xp ":"cash ")+amount);
 }
 void custom(int i){if(typed[i].isEmpty())focus=i;else give(i,Integer.parseInt(typed[i]));}
 @Override public boolean shouldPause(){return false;}
 @Override public void tick(){
  if(pending&&++wait>=100){pending=false;notice="Нет ответа. Обнови данные.";}
 }
 @Override public void close(){if(!exiting)send(view.token()+" close -");super.close();}
 @Override public void renderBackground(DrawContext d,int x,int y,float t){}
 float scale(){return Math.min(1.35f,Math.min((width-6f)/W,(height-6f)/H));}
 float ox(){return (width-W*scale())*.5f;}
 float oy(){return (height-H*scale())*.5f;}
 boolean zone(int x,int y,int w,int h,Runnable fn){
  Area a=new Area(x,y,w,h,fn);areas.add(a);return a.inside(mx,my);
 }
 void button(DrawContext d,int x,int y,int w,int h,String label,int color,boolean enabled,Runnable fn){
  boolean over=enabled&&zone(x,y,w,h,fn);
  d.fill(x,y,x+w,y+h,!enabled?0xFF1E2B38:over?HOVER:BUTTON);
  if(over)d.fill(x,y+h-2,x+w,y+h,color);
  center(d,TalentScreen.cap(label,w-6),x+w/2,y+(h-8)/2,enabled?color:0xFF708395);
 }
 void resources(DrawContext d,int i,int y){
  int c=i==0?SKY:MINT;
  d.fill(12,y,426,y+43,SURFACE);d.fill(12,y,15,y+43,c);
  text(d,i==0?"Опыт  /  себе":"Деньги  /  всем",22,y+8,c);
  String read=i==0?"Ур. "+view.level()+"   "+(view.level()>=100?"MAX":view.xp()+"/100")+"   ·   "+view.points()+" очк.":String.format(Locale.ROOT,"%,d",view.cash()).replace(',',' ')+" ₽";
  text(d,TalentScreen.cap(read,126),22,y+25,PAPER);
  boolean enabled=i>0||view.level()<100;
  for(int j=0;j<3;j++){
   int a=(i==0?XP:CASH)[j];
   button(d,152+44*j,y+10,41,23,"+"+a,c,enabled,()->give(i,a));
  }
  int x=289;
  boolean over=enabled&&zone(x,y+10,65,23,()->focus=i);
  d.fill(x,y+10,x+65,y+33,INK);d.fill(x,y+32,x+65,y+33,focus==i?c:over?PAPER:BUTTON);
  String num=typed[i];
  text(d,num.isEmpty()&&focus!=i?"Сумма":num+(focus==i?"_":""),x+6,y+17,num.isEmpty()?GREY:PAPER);
  button(d,359,y+10,58,23,"Выдать",c,enabled,()->custom(i));
 }
 void dashboard(DrawContext d){
  d.fill(12,56,426,132,SURFACE);
  text(d,"ТЕКУЩАЯ ЦЕЛЬ",21,64,GOLD);
  if(view.y()!=-999){
   String pos="X "+view.x()+"    Y "+view.y()+"    Z "+view.z();
   text(d,pos,415-mc().textRenderer.getWidth(pos),64,GREY);
  }
  text(d,TalentScreen.cap(view.objective(),394),21,81,PAPER);
  button(d,20,99,117,24,"К точке миссии",MINT,view.y()!=-999,()->run("tp -"));
  button(d,141,99,177,24,view.step().isEmpty()?"Условий нет":view.step(),GOLD,!view.step().isEmpty(),()->ask("step -",view.step()));
  button(d,322,99,95,24,"К заказу",SKY,view.courier(),()->run("order -"));
  resources(d,0,138);resources(d,1,187);
  bottom(d,"Выдача денег не засчитывает заработок по сюжету.");
 }
 void bottom(DrawContext d,String def){
  String message=pending?"Запрос отправлен…":notice.isBlank()?def:notice;
  text(d,TalentScreen.cap(message,335),13,246,notice.isBlank()?GREY:MINT);
  button(d,357,239,69,21,"Обновить",PAPER,true,()->run("refresh -"));
 }
 int pages(){return (list.size()+7)/8;}
 void scroll(int delta){page=Math.clamp(page+delta,0,pages()-1);areas.clear();}
 void picker(DrawContext d){
  for(int i=0;i<8;i++){
   int idx=page*8+i;if(idx>=list.size())break;
   var e=list.get(idx);int y=56+i*22;
   boolean over=zone(12,y,414,20,()->ask("jump "+e.id(),e.label()));
   d.fill(12,y,426,y+20,over?HOVER:SURFACE);
   text(d,""+(idx+1),19,y+6,over?GOLD:GREY);
   text(d,TalentScreen.cap(e.label(),276),41,y+6,PAPER);
   text(d,e.id(),416-mc().textRenderer.getWidth(e.id()),y+6,SKY);
  }
  button(d,12,238,58,21,"Назад",PAPER,page>0,()->scroll(-1));
  center(d,(page+1)+" / "+pages(),101,245,GOLD);
  button(d,131,238,58,21,"Далее",PAPER,page+1<pages(),()->scroll(1));
  text(d,TalentScreen.cap(notice.isBlank()?"Запускает тест для всей группы":notice,219),205,245,notice.isBlank()?GREY:MINT);
 }
 void modal(DrawContext d){
  areas.clear();d.fill(0,0,W,H,0xC5091019);
  d.fill(44,68,394,202,INK);d.fill(44,68,394,71,GOLD);
  center(d,"ПОДТВЕРЖДЕНИЕ",219,82,GOLD);
  center(d,TalentScreen.cap(prompt,320),219,101,PAPER);
  String msg=confirm.startsWith("jump")?(view.testing()?"Текущий тест заменится выбранной сценой. Основная история останется на месте.":"Вся группа перейдёт в тест. Вернуться можно кнопкой «Вернуть игру»."):
   confirm.startsWith("restore")?"Все участники вернутся к основному прохождению. Изменения теста будут потеряны.":
   confirm.startsWith("copy")?"Текущая история, позиции и инвентари сохранятся. Дальше группа будет играть в копии задания.":
   view.testing()?"Засчитать текущее условие для всей группы в тестовом прохождении?":"Условие будет выполнено у всей группы в основном прохождении. Для проверки можно начать тест в копии.";
  wrap(d,msg,61,120,316,GREY);
  button(d,61,166,151,23,"Отмена",PAPER,true,()->{confirm="";areas.clear();});
  button(d,222,166,155,23,"Подтвердить",GOLD,true,()->run(confirm));
 }
 @Override public void render(DrawContext d,int x,int y,float dt){
  if(f==null){close();return;}
  areas.clear();mx=(int)((x-ox())/scale());my=(int)((y-oy())/scale());
  d.fill(0,0,width,height,0xA2091019);
  var m=d.getMatrices();m.push();m.translate(ox(),oy(),0);m.scale(scale(),scale(),1);
  int c=view.testing()?MINT:GOLD;
  d.fill(0,0,W,H,INK);d.fill(0,0,W,2,c);
  text(d,"ГМР   /   МЕНЮ ТЕСТЕРА",13,12,PAPER);
  String mode=view.testing()?"ТЕСТОВАЯ КОПИЯ":"ОСНОВНАЯ ИГРА";
  text(d,mode,392-mc().textRenderer.getWidth(mode),12,c);
  center(d,"×",416,12,zone(406,5,21,21,this::close)?GOLD:GREY);
  for(int i=0;i<2;i++){
   int k=i,left=12+i*126;
   button(d,left,29,121,20,i==0?"Управление":"Этапы  ·  "+list.size(),tab==i?PAPER:GREY,true,()->{tab=k;focus=-1;notice="";areas.clear();});
   if(i==tab)d.fill(left,47,left+121,49,c);
  }
  button(d,264,29,162,20,view.testing()?"Вернуть игру":"Тест с текущей точки",c,true,()->ask(view.testing()?"restore -":"copy -",view.testing()?"Вернуть основное прохождение":"Создать тестовую копию"));
  if(tab==0)dashboard(d);else picker(d);
  if(!confirm.isEmpty())modal(d);
  if(pending){areas.clear();d.fill(0,0,W,H,0x66081019);}
  m.pop();
 }
 @Override public boolean mouseClicked(double x,double y,int key){
  if(key!=0||pending)return false;
  focus=-1;
  for(var a:areas)if(a.inside((x-ox())/scale(),(y-oy())/scale())){a.fn().run();return true;}
  return true;
 }
 @Override public boolean mouseScrolled(double x,double y,double horizontal,double vertical){
  if(tab==1&&confirm.isEmpty()&&!pending&&vertical!=0)scroll(vertical>0?-1:1);
  return true;
 }
 @Override public boolean charTyped(char c,int mods){
  if(!pending&&focus>=0&&c>='0'&&c<='9'&&typed[focus].length()<(focus==0?5:7))typed[focus]+=c;
  return true;
 }
 @Override public boolean keyPressed(int key,int scan,int mods){
  if(key==GLFW.GLFW_KEY_ESCAPE&&!confirm.isEmpty()){confirm="";areas.clear();return true;}
  if(lab.matchesKey(key,scan)){close();return true;}
  if(pending||!confirm.isEmpty())return true;
  if(focus>=0){
   if(key==GLFW.GLFW_KEY_BACKSPACE&&!typed[focus].isEmpty())typed[focus]=typed[focus].substring(0,typed[focus].length()-1);
   if(key==GLFW.GLFW_KEY_ENTER||key==GLFW.GLFW_KEY_KP_ENTER)custom(focus);
  }
  if(tab==1&&(key==GLFW.GLFW_KEY_LEFT||key==GLFW.GLFW_KEY_RIGHT))scroll(key==GLFW.GLFW_KEY_LEFT?-1:1);
  return super.keyPressed(key,scan,mods);
 }
}
