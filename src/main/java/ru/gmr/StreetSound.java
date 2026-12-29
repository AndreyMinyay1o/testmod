package ru.gmr;
import net.minecraft.client.render.*;
import net.minecraft.client.util.math.*;
import net.minecraft.util.math.*;
import net.minecraft.client.MinecraftClient;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;

final class StreetSound {
 static final int[][] SIDE={{4,5,7,6},{1,0,2,3},{5,1,3,7},{0,4,6,2},{6,7,3,2},{0,1,5,4}};
 static final int[][] NORMAL={{0,0,1},{0,0,-1},{1,0,0},{-1,0,0},{0,1,0},{0,-1,0}};
 static final int NIGHT=0xff171e28,RIM=0xff464f5c,WHITE=0xffeeeadd;
 MatrixStack m;VertexConsumer v;int light;
 void block(double x,double y,double z,double w,double h,double d,int rgb){
  var e=m.peek();
  for(int j=0;j<6;j++){
   var n=NORMAL[j];
   for(int a:SIDE[j])v.vertex(e,(float)(x+((a&1)-.5)*w),(float)(y+((a>>1&1)-.5)*h),(float)(z+((a>>2)-.5)*d))
    .color(rgb|0xff000000).texture(.5f,.5f).overlay(OverlayTexture.DEFAULT_UV).light((rgb>>>24)==254?LightmapTextureManager.MAX_LIGHT_COORDINATE:light).normal(e,n[0],n[1],n[2]);
  }
 }
 void speaker(boolean playing,double t){
  block(0,.24,0,.79,.43,.305,NIGHT);
  block(0,.465,0,.36,.07,.17,RIM);
  block(0,.488,0,.24,.055,.18,NIGHT);
  for(int sign:new int[]{-1,1}){
   block(.28*sign,.025,0,.14,.05,.22,0xff0f1721);
   block(sign*.39,.245,0,.026,.419,.319,RIM);
   block(.19*sign,.23,.157,.27,.27,.02,0xff0b111c);
   double kick=playing?.012*Math.sin(.82*t+sign):0;
   int neon=playing?(sign>0?0xfe54dbca:0xfef5b944):RIM;
   for(int j=0;j<16;j++){
    double a=Math.PI*j/8;
    block(.19*sign+.133*Math.cos(a),.23+.133*Math.sin(a),.174,.04,.04,.018,neon);
   }
   block(.19*sign,.23,.181+kick,.145,.145,.03,RIM);
   block(.19*sign,.23,.2+kick,.106,.106,.012,NIGHT);
   block(.19*sign,.23,.211+kick,.05,.05,.015,neon);
  }
  for(int j=-1;j<2;j++)block(j*.045,.4,.161,.027,.02,.023,playing?0xfea6e877:RIM);
 }
 void prop(int i,double t){
  if(i==1){
   block(0,.09,0,.46,.18,.32,0xffbb2929);
   block(0,.095,0,.478,.025,.338,0xff571e22);
   block(0,.188,0,.18,.015,.05,WHITE);block(0,.189,0,.05,.016,.18,WHITE);
   block(.245,.12,0,.04,.036,.16,RIM);
  }else if(i==2){
   m.translate(.016*Math.sin(t*2.7),0,0);
   block(0,.03,0,.21,.057,.375,NIGHT);block(0,.061,0,.185,.013,.32,0xfe558de0);
   block(0,.07,0,.06,.008,.055,0xfe92eed4);block(.047,.074,-.105,.075,.007,.012,WHITE);
  }else if(i==3){
   block(0,.16,0,.35,.32,.24,0xffb68345);block(0,.32,0,.36,.038,.255,0xff75472e);
   for(int j:new int[]{-1,1})block(.075*j,.35,0,.025,.14,.03,0xffd5a779);
   block(0,.42,0,.18,.03,.03,0xffd5a779);
  }else{
   for(int j=0;j<2;j++){block(0,.019,0,.75,.03,.105,WHITE);m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(90));}
  }
 }
 static void render(WorldRenderContext ctx){
  var w=MinecraftClient.getInstance().world;var f=GmrClient.f;
  if(w==null||ctx.matrixStack()==null||ctx.consumers()==null||f==null)return;
  var eye=ctx.camera().getPos();StreetSound s=new StreetSound();s.m=ctx.matrixStack();
  int len=Radio.boxes.size();double t=w.getTime();
  for(int i=0;i<=len;i++){
   boolean sign=i==len;
   if(sign&&f.step()!=Story.Stage.FRIENDS.ordinal()&&!f.goal().startsWith("✦"))continue;
   BlockPos dst=new BlockPos(f.x(),f.y(),f.z());
   Vec3d pos=sign?Vec3d.ofBottomCenter(dst):Radio.boxes.get(i);
   if(eye.squaredDistanceTo(pos)>48*48||!w.isChunkLoaded(BlockPos.ofFloored(pos)))continue;
   if(s.v==null)s.v=ctx.consumers().getBuffer(WorldMarker.LAYER);
   s.light=WorldRenderer.getLightmapCoordinates(w,BlockPos.ofFloored(pos));s.m.push();
   s.m.translate(pos.x-eye.x,pos.y-eye.y,pos.z-eye.z);
   if(sign){
    if(dst.equals(Chapter.MED)||dst.equals(Chapter.CELL)||java.util.Arrays.asList(Chapter.CHECK).contains(dst)||f.goal().startsWith("✦")&&!f.goal().contains("вернись"))
     s.prop(dst.equals(Chapter.MED)?1:dst.equals(Chapter.CELL)?2:f.goal().startsWith("✦ Бумажный")?3:0,t);
   }else{s.m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(i*73+25));s.speaker(Radio.mode==10+i,t);}
   s.m.pop();
  }
 }
}
