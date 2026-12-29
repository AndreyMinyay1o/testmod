package ru.gmr;
import java.util.ArrayList;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import static ru.gmr.SkillBook.*;
import static ru.gmr.GmrClient.*;

final class TalentScreen extends Screen {
 static final int W=448,H=270,INK=0xFF0D1521,SURFACE=0xFF182534,RAIL=0xFF43556A,CYAN=0xFF8FCEFF;
 static final int[] ACCENT={0xFFFF986C,CYAN,0xFFC1A5FF,MINT};
 static int last;
 int selected=last,mx,my;
 record Region(int x,int y,int w,int h,Runnable fn){
  boolean contains(double a,double b){return a>=x&&a<x+w&&b>=y&&b<y+h;}
 }
 final ArrayList<Region> hits=new ArrayList<>();
 TalentScreen(){super(Text.literal("Дерево навыков"));}
 float scale(){return Math.min(1.35f,Math.min((width-6f)/W,(height-6f)/H));}
 float ox(){return (width-W*scale())*.5f;}
 float oy(){return (height-H*scale())*.5f;}
 void choose(int i){selected=i;last=i;}
 boolean zone(int x,int y,int w,int h,Runnable fn){var a=new Region(x,y,w,h,fn);hits.add(a);return a.contains(mx,my);}
 static String cap(String s,int w){
  var tr=mc().textRenderer;return tr.getWidth(s)>w?tr.trimToWidth(s,w-7)+"…":s;
 }
 static String hot(int slot){return moves[slot].getBoundKeyLocalizedText().getString();}
 static String name(int i){return i>=30?PASSIVE[i-30]:NAMES[i];}
 @Override public boolean shouldPause(){return false;}
 @Override public boolean keyPressed(int key,int scan,int mods){
  if(talents.matchesKey(key,scan)){close();return true;}
  if(key==262||key==263){choose(Math.floorMod(selected/10+(key==262?1:-1),4)*10);return true;}
  if(key==264||key==265){choose(selected/10*10+Math.floorMod(selected%10+(key==264?1:-1),selected>=30?7:10));return true;}
  if(key==257||key==335){Handset.send("skill learn "+selected);return true;}
  if(selected<30)for(int j=0;j<3;j++)if(moves[j].matchesKey(key,scan)){Handset.send("skill bind "+selected+" "+j);return true;}
  return super.keyPressed(key,scan,mods);
 }
 @Override public boolean mouseClicked(double x,double y,int button){
  if(button!=0)return false;
  for(var box:hits)if(box.contains((x-ox())/scale(),(y-oy())/scale())){box.fn.run();return true;}
  return false;
 }
 static int nx(int j){return j==0||j==9?131:j%2==1?70:192;}
 static int ny(int j){return 69+((j+1)/2)*26;}
 void edge(DrawContext d,int j,int parent,int c){
  int x=nx(parent),y=ny(parent)+8,a=nx(j),b=ny(j)-8;
  d.fill(x-1,y,x+1,y+6,c);
  d.fill(Math.min(x,a)-1,y+4,Math.max(x,a)+1,y+6,c);
  d.fill(a-1,y+5,a+1,b+1,c);
 }
 void branches(DrawContext d,int path,View v){
  if(path==3){
   for(int i=0;i<7;i++){
    int id=i+30,yy=58+i*22,rank=v.ranks()[i];
    boolean over=zone(12,yy,238,19,()->choose(id));int col=selected==id?MINT:over?PAPER:RAIL;
    d.fill(12,yy,250,yy+19,selected==id?0xFF1F443F:SURFACE);
    d.fill(12,yy,15,yy+19,col);text(d,PASSIVE[i],20,yy+6,rank==0?GREY:PAPER);
    for(int k=0;k<10;k++)d.fill(132+k*9,yy+6,139+k*9,yy+14,k<rank?MINT:RAIL);
    center(d,""+rank,235,yy+6,col==RAIL?GREY:col);
   }
   return;
  }
  int root=path*10,accent=ACCENT[path];
  for(int j=1;j<=9;j++){
   int c=has(v.mask(),root+j)?MINT:open(v.mask(),root+j)?accent:RAIL;
   edge(d,j,PARENT[j],c);if(j==9)edge(d,9,8,c);
  }
  for(int j=0;j<10;j++){
   int id=root+j,x=nx(j),y=ny(j);
   boolean over=zone(x-57,y-9,114,18,()->choose(id)),known=has(v.mask(),id),ready=open(v.mask(),id);
   int border=selected==id?GOLD:over?PAPER:known?MINT:ready?accent:RAIL;
   d.fill(x-57,y-9,x+57,y+9,border);
   d.fill(x-56,y-8,x+56,y+8,selected==id?0xFF473824:known?0xFF163637:SURFACE);
   if(known)d.fill(x-56,y-8,x-53,y+8,MINT);
   center(d,cap(name(id),105),x,y-4,known?MINT:ready?PAPER:GREY);
  }
 }
 void card(DrawContext d,View v,int path){
  int i=selected,x=269;boolean bonus=i>=30;
  boolean known=!bonus&&has(v.mask(),i),full=known||bonus&&v.ranks()[i-30]>=10,open=bonus||open(v.mask(),i);
  int c=ACCENT[path];
  d.fill(258,56,436,210,SURFACE);d.fill(258,56,436,58,c);
  text(d,name(i),x,67,PAPER);
  int[] rates={5,2,10,5,2,3,4};
  String sub=bonus?"Ранг "+v.ranks()[i-30]+"/10   ·   "+(i==34||i==35?"−":"+")+(rates[i-30]*v.ranks()[i-30])+"% всего":"Откат  "+(int)Math.ceil(SECS[i]*(1-.03*v.ranks()[5]))+" с";
  text(d,sub,x,83,c);wrap(d,bonus?"За ранг  "+TRAIT[i-30]:HINT[i],x,101,156,PAPER);
  String need=full?(bonus?"Высший ранг":"Выбери ячейку внизу"):open?"Стоимость  1 очко":"Сначала   "+name(path*10+PARENT[i%10])+(i%10==9?" + "+name(i-1):"");
  wrap(d,need,x,147,156,GREY);
  boolean can=!full&&open&&v.points()>0;
  boolean over=can&&zone(x,178,156,22,()->Handset.send("skill learn "+i));
  d.fill(x,178,x+156,200,can?(over?PAPER:c):0xFF2A3A4B);
  center(d,full?(known?"Изучено":"Максимум"):!open?"Закрыто":!can?"Нужен уровень":bonus?"Улучшить  +1":"Изучить",x+78,185,can?INK:full?MINT:GREY);
 }
 @Override public void render(DrawContext d,int x,int y,float dt){
  if(f==null){close();return;}
  hits.clear();mx=(int)((x-ox())/scale());my=(int)((y-oy())/scale());
  d.fill(0,0,width,height,0xB3090D14);var mat=d.getMatrices();mat.push();mat.translate(ox(),oy(),0);mat.scale(scale(),scale(),1);
  int path=selected/10,c=ACCENT[path];var v=f.skills();
  d.fill(0,0,W,H,INK);d.fill(0,0,W,2,c);
  text(d,"ГМР  /  НАВЫКИ",13,13,PAPER);
  text(d,"УР. "+f.power(),120,13,GOLD);
  d.fill(169,15,243,19,RAIL);d.fill(169,15,169+(f.power()==100?74:74*v.xp()/100),19,c);
  text(d,f.power()==100?"MAX":v.xp()+" / 100 XP",250,13,GREY);
  text(d,"Очки  "+v.points(),339,13,GOLD);
  center(d,"×",427,13,zone(416,6,21,19,this::close)?GOLD:GREY);
  for(int j=0;j<4;j++){
   int l=12+j*107,k=j;boolean over=zone(l,30,103,19,()->choose(k*10));
   d.fill(l,30,l+103,49,over?RAIL:SURFACE);if(j==path)d.fill(l,47,l+103,49,c);
   center(d,PATH[j],l+51,35,j==path?c:PAPER);
  }
  branches(d,path,v);card(d,v,path);
  for(int j=0;j<3;j++){
   int l=12+j*143,k=j,id=v.bars()[j],sel=selected;
   boolean over=zone(l,218,138,22,()->{if(has(v.mask(),sel))Handset.send("skill bind "+sel+" "+k);else if(valid(id))choose(id);});
   d.fill(l,218,l+138,240,over?RAIL:id==sel?0xFF28524D:SURFACE);
   center(d,cap("["+hot(j)+"]  "+(valid(id)?name(id):"Свободно"),132),l+69,225,id>=0?PAPER:GREY);
  }
  center(d,"100 XP за уровень    ·    Зал, драки и задания    ·    1 очко за уровень",224,250,GREY);
  mat.pop();
 }
 static void hudSkills(DrawContext d){
  View v=f.skills();if(v==null)return;
  boolean show=v.fighting();
  for(int j:v.rest())if(j>0)show=true;if(!show)return;
  int x=d.getScaledWindowWidth()-119,y=d.getScaledWindowHeight()-99;
  for(int j=0;j<3;j++,y+=16){
   int id=v.bars()[j];if(!valid(id))continue;
   boolean ready=v.rest()[j]<=0;int col=ready?MINT:GOLD;
   d.fill(x,y,x+113,y+14,PANEL);d.fill(x,y,x+2,y+14,col);
   text(d,cap("["+hot(j)+"] "+name(id),ready?103:82),x+6,y+3,ready?PAPER:GREY);
   if(!ready)center(d,v.rest()[j]+"с",x+99,y+3,col);
  }
 }
}
