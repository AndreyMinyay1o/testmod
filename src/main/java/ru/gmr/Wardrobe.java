package ru.gmr;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.model.*;
import net.minecraft.client.render.entity.model.PlayerEntityModel;

final class Wardrobe {
 record Fit(float w,float h,Set<String> parts){}
 static final Fit[] FIT=new Fit[87];
 static {
  try(var r=new BufferedReader(new InputStreamReader(Wardrobe.class.getResourceAsStream("/wardrobe.csv"),StandardCharsets.UTF_8))){
   for(String row:r.lines().toList()){
    var a=row.split(";",-1);FIT[Integer.parseInt(a[0])]=new Fit(Float.parseFloat(a[1]),Float.parseFloat(a[2]),Set.of(a[3].split(",")));
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 static ModelPartBuilder cube(int tex,float x,float y,float z,float w,float h,float depth){
  return ModelPartBuilder.create().uv((tex%2)*32,64+(tex/2)*10).cuboid(x,y,z,w,h,depth);
 }
 static void part(ModelPartData p,String n,int m,float x,float y,float z,float w,float h,float d){
  p.addChild(n,cube(m,x,y,z,w,h,d),ModelTransform.NONE);
 }
 static PlayerEntityModel<Actor> make(int skin){
  var flags=FIT[skin].parts;var data=PlayerEntityModel.getTexturedModelData(Dilation.NONE,false);
  var root=data.getRoot();var head=root.getChild("head");var body=root.getChild("body");
  if(flags.contains("cap")){
   part(head,"cap",1,-4.65f,-8.93f,-4.65f,9.3f,2.4f,9.3f);
   part(head,"peak",1,-4.17f,-6.92f,-7.65f,8.34f,.62f,3.8f);
   part(head,"badge",4,-.9f,-8.62f,-4.74f,1.8f,1.13f,.19f);
  }
  if(flags.contains("beanie")){
   part(head,"hatband",1,-4.76f,-8.04f,-4.76f,9.52f,1.88f,9.52f);
   part(head,"top",1,-4.41f,-9.6f,-4.41f,8.82f,1.85f,8.82f);
   part(head,"tab",4,1.68f,-7.79f,-4.84f,1.54f,1.21f,.16f);
  }
  if(flags.contains("tuft")){
   for(int i=0;i<5;i++){
    float u=1.38f+((skin+i*3)%5)*.24f;
    part(head,"curl"+i,0,-4.3f+i*1.72f,-8.86f+i%2*.22f,-4.87f-.08f*(i%3),1.85f,u,2.3f);
   }
   part(head,"tuft",0,-3.15f,-9.13f,-3.3f,6.1f,1.2f,6.2f);
  }
  if(flags.contains("hair")){
   part(head,"backhair",0,-4.22f,-7.12f,3.59f,8.44f,9.5f,1.6f);
   for(int i:new int[]{-1,1})part(head,"strand"+i,0,i*3.92f-.68f,-6.07f,-1.34f,1.36f,8.73f,2.7f);
  }
  if(flags.contains("hood")){
   part(body,"cowl",1,-4.35f,-.2f,2.08f,8.7f,3.2f,2.3f);
   for(int i:new int[]{-1,1})part(body,"drawstring"+i,4,i*1.53f-.11f,.63f,-2.62f,.22f,3.84f,.38f);
  }
  if(flags.contains("scarf")){
   part(body,"scarf",4,-4.22f,-.62f,-2.98f,8.44f,1.9f,5.96f);
   part(body,"tail",4,-2.77f,1.18f,-2.73f,1.95f,4.76f,.81f);
  }
  if(flags.contains("pack")){
   part(body,"bag",2,-3.8f,1.3f,2.05f,7.6f,9.3f,3.54f);
   part(body,"zip",3,-3.21f,5.3f,5.12f,6.42f,4.8f,1.39f);
   part(body,"label",4,-1.1f,2.5f,5.48f,2.2f,1.1f,.24f);
   for(int i:new int[]{-1,1})part(body,"strap"+i,2,i*3-.55f,-.12f,-2.4f,1.1f,8,.6f);
  }
  if(flags.contains("pouch")){
   part(body,"pouch",2,-1.23f,7.47f,-3.66f,5.28f,3.5f,1.92f);
   part(body,"tag",4,.07f,8.7f,-3.74f,2.84f,.46f,.23f);
  }
  if(flags.contains("phones")){
   for(int i:new int[]{-1,1}){
    part(head,"cup"+i,3,i*4.74f-.83f,-4.66f,-1.36f,1.66f,3.5f,2.94f);
    part(head,"cable"+i,3,i*4.46f-.32f,-8.72f,-.45f,.64f,4.44f,1f);
   }
   part(head,"arc",3,-4.66f,-8.79f,-.62f,9.32f,.74f,1.36f);
  }
  if(flags.contains("shades")||flags.contains("glasses")){
   part(head,"bridge",3,-3.96f,-4.19f,-4.49f,7.92f,.27f,.47f);
   for(int i:new int[]{-1,1}){
    float x=i*2.08f-1.42f;
    if(flags.contains("shades"))part(head,"lens"+i,3,x,-4.05f,-4.42f,2.84f,1.54f,.56f);
    else{
     part(head,"rim"+i,2,x,-2.7f,-4.32f,2.84f,.25f,.37f);
     for(int k=0;k<2;k++)part(head,"side"+i+"_"+k,2,x+k*2.62f,-4.12f,-4.37f,.22f,1.68f,.39f);
    }
   }
  }
  if(flags.contains("beard"))part(head,"beard",0,-2.61f,-.77f,-4.32f,5.22f,1.53f,2.19f);
  if(flags.contains("watch")){
   var arm=root.getChild("left_arm");
   part(arm,"band",3,-1.2f,7.1f,-2.2f,4.4f,1.25f,4.4f);
   part(arm,"watchface",2,3.04f,6.82f,-1.01f,.56f,1.88f,2.02f);
  }
  if(flags.contains("collar"))for(int i:new int[]{-1,1})part(body,"collar"+i,1,i*1.73f-1.3f,-.13f,-2.6f,2.6f,1.28f,1.1f);
  if(flags.contains("apron")){
   part(body,"apron",4,-3.18f,9.47f,-2.38f,6.36f,4.73f,.36f);
   part(body,"pocket",1,-2.07f,8.18f,-2.69f,4.14f,2.71f,.64f);
  }
  if(skin==76){
   var arm=root.getChild("right_arm");
   part(arm,"prop",3,-2.16f,8.35f,-2.64f,2.4f,6.18f,2.04f);
   part(arm,"grip",2,-1.92f,8.6f,-1.87f,1.92f,2.05f,3.98f);
  }
  return new Stance(root.createPart(64,96),skin);
 }
 static class Stance extends PlayerEntityModel<Actor> {
  final boolean grad;
  Stance(ModelPart root,int skin){super(root,false);grad=skin==76;
   if(grad){rightArm.getChild("prop").visible=false;rightArm.getChild("grip").visible=false;}
  }
  @Override public void setAngles(Actor a,float walk,float pace,float age,float yaw,float pitch){
   head.roll=0;super.setAngles(a,walk,pace,age,yaw,pitch);
   if(grad){rightArm.getChild("prop").visible=rightArm.getChild("grip").visible=a.poseCode==109&&a.poseLeft>0;}
   if(a.poseLeft<=0)return;
   float t=Math.clamp((a.poseLength-a.poseLeft+age-a.age)/a.poseLength,0f,1f);
   float ease=Math.min(1,Math.min(t*5,(1-t)*6)),snap=(float)Math.sin(t*Math.PI);
   switch(a.poseCode){
    case 103->{rightArm.pitch=-2.95f*ease;rightArm.roll=-.24f*ease;body.yaw=-.48f*snap;leftArm.pitch=-1.42f*snap;}
    case 104->{head.pitch=.48f*snap;body.pitch=.36f*snap;leftArm.roll=.48f*snap;rightArm.roll=-.48f*snap;}
    case 105->{leftArm.pitch=rightArm.pitch=-1.87f*ease;leftArm.yaw=.59f*ease;rightArm.yaw=-.59f*ease;head.pitch=.35f*ease;}
    case 106->{body.yaw=-.85f*snap;body.pitch=.18f*snap;leftArm.roll=1.1f*ease;rightLeg.pitch=-.78f*snap;}
    case 107->{body.pitch=.59f*snap;rightArm.pitch=1.04f*snap;leftArm.pitch=-1.42f*snap;rightLeg.pitch=-.66f*snap;}
    case 108->{rightLeg.pitch=-1.27f*snap;rightLeg.roll=-.65f*snap;leftArm.roll=1.18f*snap;rightArm.roll=-1.18f*snap;}
    case 109->{float recoil=(float)Math.exp(-Math.pow((t-.75)*21,2));rightArm.pitch=-1.54f*ease-.39f*recoil;rightArm.yaw=-.12f*ease;leftArm.pitch=-1.31f*ease;leftArm.yaw=.52f*ease;head.roll=-.09f*ease;}
   }
   jacket.copyTransform(body);hat.copyTransform(head);leftPants.copyTransform(leftLeg);rightPants.copyTransform(rightLeg);leftSleeve.copyTransform(leftArm);rightSleeve.copyTransform(rightArm);
  }
 }
}
