package ru.gmr;
import net.minecraft.client.model.*;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.*;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.fabricmc.fabric.api.client.rendering.v1.LivingEntityFeatureRendererRegistrationCallback;

/** Cosmetic layer rigged to the existing player's limbs. The server never replaces inventory stacks. */
public final class CourierOutfit extends FeatureRenderer<AbstractClientPlayerEntity,PlayerEntityModel<AbstractClientPlayerEntity>> {
 public static final Identifier IMAGE=Identifier.of("gmr","textures/entity/courier.png");
 static final ModelPart KIT=make();
 static ModelPartBuilder box(int u,int v,float x,float y,float z,float w,float h,float d){
  return ModelPartBuilder.create().uv(u,v).cuboid(x,y,z,w,h,d);
 }
 static void part(ModelPartData base,String key,ModelPartBuilder mesh){
  base.addChild(key,mesh,ModelTransform.NONE);
 }
 public static ModelPart make(){
  ModelData data=new ModelData();var root=data.getRoot();
  var torso=root.addChild("torso",ModelPartBuilder.create(),ModelTransform.NONE);
  part(torso,"jacket",ModelPartBuilder.create().uv(0,0).cuboid(-4,0,-2,8,12,4,new Dilation(.44f)));
  part(torso,"hood",box(32,0,-4.58f,-.41f,-.77f,9.16f,1.52f,3.8f));
  part(torso,"zip",box(0,94,-.122f,.55f,-2.524f,.244f,11.46f,.088f));
  part(torso,"pull",box(0,112,-.17f,1.01f,-2.609f,.34f,.78f,.11f));
  for(int s:new int[]{-1,1}){
   part(torso,"strap"+s,box(0,94,3.25f*s-.484f,-.46f,-2.63f,.968f,9.36f,5.32f));
   part(torso,"clip"+s,box(0,112,3.25f*s-.57f,5.66f,-2.75f,1.14f,.788f,.28f));
   part(torso,"pocket"+s,box(64,94,s*2.15f-1.6f,8.48f,-2.616f,3.2f,2.38f,.18f));
   part(torso,"anchor"+s,box(0,94,s*5.7f-.35f,-.58f,2.49f,.7f,13.63f,.63f));
  }
  part(torso,"thermal_bag",box(0,28,-7,-1,2.93f,14,14,9));
  part(torso,"lid",box(0,54,-7.21f,-1.34f,2.8f,14.42f,1.52f,9.3f));
  part(torso,"seal",box(0,94,-7.16f,.18f,2.85f,14.32f,.242f,9.24f));
  part(torso,"bottom",box(0,94,-7.08f,12.57f,2.86f,14.16f,.523f,9.18f));
  for(int s:new int[]{-1,1}){
   part(torso,"binding"+s,box(0,94,s*6.99f-.138f,.42f,11.77f,.276f,12.16f,.268f));
   part(torso,"tab"+s,box(0,94,s*4.82f-.329f,-.19f,11.979f,.658f,1.563f,.226f));
   part(torso,"buckle"+s,box(0,112,s*4.82f-.38f,.712f,12.089f,.76f,.495f,.216f));
   part(torso,"loop"+s,box(0,94,s*1.52f-.14f,-2.04f,6.52f,.28f,.8f,.42f));
   var leg=root.addChild(s==1?"trouserL":"trouserR",ModelPartBuilder.create(),ModelTransform.NONE);
   part(leg,"leg",ModelPartBuilder.create().uv(80,40).cuboid(-2,0,-2,4,10,4,new Dilation(.32f)));
   part(leg,"pouch",box(80,40,s>0?2.3f:-2.61f,2.38f,-1.62f,.31f,2.73f,3.24f));
   part(leg,"welt",box(0,94,s>0?2.305f:-2.67f,2.33f,-1.65f,.365f,.57f,3.3f));
   part(leg,"gold",box(64,94,-2.36f,8.05f,-2.36f,4.72f,.28f,4.72f));
   part(leg,"tape",box(0,112,-2.36f,8.56f,-2.36f,4.72f,.5f,4.72f));
   var sleeve=root.addChild(s==1?"left":"right",ModelPartBuilder.create(),ModelTransform.NONE);
   float x=s==1?-1:-3;
   part(sleeve,"sleeve",ModelPartBuilder.create().uv(64,0).cuboid(x,-2,-2,4,10,4,new Dilation(.43f)));
   part(sleeve,"cuff",box(0,94,x-.48f,7.236f,-2.488f,4.96f,1.027f,4.976f));
   part(sleeve,"tape",box(0,112,x-.47f,5.83f,-2.471f,4.94f,.403f,4.942f));
  }
  part(torso,"handle",box(0,94,-1.62f,-2.099f,6.518f,3.24f,.28f,.433f));
  var head=root.addChild("hat",ModelPartBuilder.create(),ModelTransform.NONE);
  part(head,"crown",box(0,70,-4.71f,-9.12f,-4.72f,9.42f,3.01f,9.44f));
  part(head,"brim",box(64,94,-4.18f,-6.42f,-7.32f,8.36f,.42f,3.03f));
  part(head,"visor",box(0,94,-4.178f,-6.08f,-7.304f,8.356f,.19f,2.89f));
  part(head,"stud",box(0,94,-.36f,-9.32f,-.36f,.72f,.24f,.72f));
  return root.createPart(128,128);
 }
 static boolean active(AbstractClientPlayerEntity p){
  var frame=GmrClient.f;
  return frame!=null&&frame.couriers()!=null&&frame.couriers().contains(p.getUuidAsString())&&!p.isInvisible()&&!p.isSpectator();
 }
 public CourierOutfit(PlayerEntityRenderer p){super(p);}
 static void register(){
  LivingEntityFeatureRendererRegistrationCallback.EVENT.register((kind,renderer,helper,ctx)->{
   if(renderer instanceof PlayerEntityRenderer player)helper.register(new CourierOutfit(player));
  });
 }
 static void drawPart(ModelPart target,String name,MatrixStack matrices,VertexConsumerProvider layers,int light,int uv){
  matrices.push();target.rotate(matrices);
  KIT.getChild(name).render(matrices,layers.getBuffer(RenderLayer.getEntityCutoutNoCull(IMAGE)),light,uv);
  matrices.pop();
 }
 public static void sleeve(AbstractClientPlayerEntity p,ModelPart part,boolean left,MatrixStack matrices,VertexConsumerProvider layers,int light){
  if(active(p))drawPart(part,left?"left":"right",matrices,layers,light,OverlayTexture.DEFAULT_UV);
 }
 @Override public void render(MatrixStack m,VertexConsumerProvider b,int light,AbstractClientPlayerEntity p,float angle,float speed,float dt,float time,float yaw,float pitch){
  var frame=GmrClient.f;
  if(frame!=null&&frame.carriers()!=null&&frame.carriers().contains(p.getUuidAsString())&&!p.isInvisible()&&!p.isSpectator()){
   m.push();getContextModel().body.rotate(m);
   m.translate(-.41,-.09,.075);m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_Y.rotationDegrees(90));
   m.multiply(net.minecraft.util.math.RotationAxis.POSITIVE_X.rotationDegrees(180));m.scale(.86f,.86f,.86f);
   net.minecraft.client.MinecraftClient.getInstance().getItemRenderer().renderItem(Chapter.toy(69074,"Мешок"),net.minecraft.client.render.model.json.ModelTransformationMode.NONE,light,OverlayTexture.DEFAULT_UV,m,b,p.getWorld(),p.getId());m.pop();
  }
  if(!active(p))return;
  var model=getContextModel();int uv=LivingEntityRenderer.getOverlay(p,0);
  drawPart(model.body,"torso",m,b,light,uv);drawPart(model.head,"hat",m,b,light,uv);
  drawPart(model.leftLeg,"trouserL",m,b,light,uv);drawPart(model.rightLeg,"trouserR",m,b,light,uv);
  drawPart(model.leftArm,"left",m,b,light,uv);drawPart(model.rightArm,"right",m,b,light,uv);
 }
}
