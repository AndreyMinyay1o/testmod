package ru.gmr;
import net.minecraft.client.gui.DrawContext;
import static ru.gmr.GmrClient.*;

/** A six-piece tabletop puzzle. The same geometry turns over in the last conversation. */
final class CrocUI {
 static final int IVORY=0xfff0e2bb,SHADOW=0xff9f946e,EDGE=0xff142831,DIM=0xff305063;
 static final String[] PART={"Хвост","Задние лапы","Рёбра","Передние лапы","Глаза","Челюсть"};
 static void box(DrawContext d,int x,int y,int w,int h,int c){d.fill(x,y,x+w,y+h,c);}
 static void figure(DrawContext d,int cx,int cy,int n,boolean toy,boolean under,float scale){
  var m=d.getMatrices();m.push();m.translate(cx,cy,0);m.scale(1,scale,1);m.translate(-96,-20,0);
  for(int i=0;i<6;i++){
   int c=i>=n?DIM:toy?(under?0xffead98f:0xff629a43):IVORY;
   int edge=i>=n?EDGE:toy?(under?0xff958b56:0xff345b37):SHADOW;
   switch(i){
    case 0->{
     for(int j=0;j<6;j++){
      int y=21-j+(5-j)*(5-j)/3;
      box(d,4+j*7,y,7,5+j*2,edge);box(d,4+j*7,y,6,3+j*2,c);
     }
    }
    case 1,3->{
     int x=i==1?46:105;
     box(d,x,12,22,18,edge);box(d,x+1,12,21,15,c);
     for(int s:new int[]{0,1}){
      int a=s==0?2:27;
      box(d,x+5,a,9,13,edge);box(d,x+5,a,7,11,c);
      box(d,x+9,s==0?0:34,11,6,c);
      for(int k=0;k<3;k++)box(d,x+19,s==0?k*2:34+k*2,3,1,edge);
     }
    }
    case 2->{
     box(d,68,16,37,8,edge);box(d,68,16,37,5,c);
     if(toy){box(d,67,10,39,20,edge);box(d,67,9,39,19,c);}
     for(int k=0;k<5;k++){
      int x=69+k*7;
      if(!toy){box(d,x,11,4,19,edge);box(d,x,11,3,17,c);}
      else if(!under)for(int j=0;j<2;j++)box(d,x,12+j*8,4,5,edge);
     }
    }
    case 4->{
     box(d,127,11,23,20,edge);box(d,127,10,23,18,c);
     if(!under)for(int y:new int[]{8,23}){
      box(d,133,y,11,10,c);box(d,135,y+1,8,8,EDGE);
      if(i<n){box(d,137,y+2,4,5,toy?GOLD:SHADOW);box(d,139,y+2,1,5,EDGE);}
     }
    }
    case 5->{
     box(d,150,13,36,16,edge);box(d,150,12,36,14,c);box(d,186,15,4,10,c);
     for(int k=0;k<6;k++)for(int y:new int[]{10,28})box(d,151+k*6,y,3,3,i<n?IVORY:DIM);
     for(int y:new int[]{15,21})box(d,179,y,4,3,edge);
    }
   }
  }
  if(under){box(d,57,13,69,14,0xff86784d);box(d,58,14,67,12,0xffecdfaa);center(d,"КБ-69",92,16,EDGE);}
  m.pop();
 }
 static void assemble(DrawContext d,int x,int y,int w,District.Panel p,float time){
  int cx=x+w/2,i=p.n();boolean left=p.seq().charAt(i)=='1';
  text(d,"СТАРАЯ КУБАНЬ",x+13,y+12,GOLD);text(d,"Сборка  "+i+"/6",x+w-90,y+12,MINT);
  center(d,"Вставь деталь со стороны метки",cx,y+37,PAPER);
  center(d,PART[i],cx,y+53,MINT);
  figure(d,cx,y+97,i,false,false,1);
  int marker=cx+new int[]{-73,-40,-10,20,42,73}[i];
  center(d,"▼",marker,y+66,GOLD);
  for(int k=-1;k<=1;k+=2){
   int off=cx+k*45;boolean match=(k==-1)==left;
   box(d,off-38,y+129,76,23,match?GOLD:DIM);
   center(d,k==-1?"A   →":"←   D",off,y+136,match?EDGE:PAPER);
  }
  box(d,x+12,y+164,w-24,3,DIM);box(d,x+12,y+164,Math.max(0,(int)((w-24)*(1-time/500))),3,MINT);
  text(d,"Ошибки "+p.mistakes()+" / 4",x+13,y+180,GREY);text(d,"Esc · отложить",x+w-100,y+180,GREY);
 }
 static int previous=-1;
 static long start;
 static void reveal(DrawContext d,int width,int h,int line){
  if(previous!=line){start=net.minecraft.util.Util.getMeasuringTimeMs();previous=line;}
  float t=line<2?0:line==2?Math.min(1,(net.minecraft.util.Util.getMeasuringTimeMs()-start)/940f):1;
  float c=(float)Math.cos(Math.PI*t);int cy=(h+16)/2;
  var m=d.getMatrices();m.push();m.translate(width/2f,cy,0);
  float zoom=Math.max(.4f,Math.min(1.45f,Math.min((h-24)/76f,(width-20)/224f)));m.scale(zoom,zoom,1);
  box(d,-110,-37,220,74,0xef11222a);box(d,-110,-37,220,2,GOLD);
  figure(d,0,-5,6,true,c<0,Math.abs(c));
  center(d,c<0?"ИГРУШКА   /   КБ-69   /   6 ДЕТАЛЕЙ":"УЛОВ  ·  СТАРАЯ КУБАНЬ",0,21,c<0?GOLD:MINT);
  m.pop();
 }
}
