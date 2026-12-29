package ru.gmr;
import com.google.gson.Gson;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.*;
import net.fabricmc.fabric.api.client.rendering.v1.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.*;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.*;
import net.minecraft.client.render.block.entity.BeaconBlockEntityRenderer;
import net.minecraft.client.render.entity.*;
import net.minecraft.client.render.entity.model.*;
import net.minecraft.client.util.math.*;
import net.minecraft.text.*;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import java.util.Locale;
import org.lwjgl.glfw.GLFW;
public class GmrClient implements ClientModInitializer {
 static final int PAPER=0xFFFFF2DF,GOLD=0xFFFFC45B,MINT=0xFF76E4BD,GREY=0xFFBAC7CC,PANEL=0xEE121C28;
 static Gmr.Frame f;
 static KeyBinding key,mobile,sense,talents,lab,car;
 static KeyBinding[] moves=new KeyBinding[3];
 static final Gson JSON=new Gson();
 static MinecraftClient mc(){return MinecraftClient.getInstance();}
 public static boolean knocked(String id){return f!=null&&f.down()!=null&&f.down().getOrDefault(id,0)>0;}
 static class Person extends BipedEntityRenderer<Actor,PlayerEntityModel<Actor>> {
  final java.util.Map<Integer,PlayerEntityModel<Actor>> looks=new java.util.HashMap<>();
  @Override public void render(Actor actor,float yaw,float dt,MatrixStack m,VertexConsumerProvider b,int light){
   if(actor.getVehicle() instanceof Actor vehicle&&vehicle.getType()==Gmr.CAR)return;
   int skin=Actor.texture(actor.style());
   model=looks.computeIfAbsent(skin,Wardrobe::make);
   model.sneaking=actor.isSneaking()&&actor.style()!=0;
   m.push();
   if(actor.poseCode==108&&actor.poseLeft>0)m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(360*(actor.poseLength-actor.poseLeft+dt)/actor.poseLength));
   super.render(actor,yaw,dt,m,b,light);
   m.pop();
  }
  @Override protected void scale(Actor a,MatrixStack m,float dt){
   if(a.style()==0&&a.isSneaking()){
    m.translate(0,-.29f,-.89f);
    m.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-90));
   }
   var fit=Wardrobe.FIT[Actor.texture(a.style())];m.scale(fit.w(),fit.h(),fit.w());
  }
  Person(EntityRendererFactory.Context ctx){super(ctx,new PlayerEntityModel<>(ctx.getPart(EntityModelLayers.PLAYER),false),.4f);}
  public Identifier getTexture(Actor p){return Gmr.id("textures/entity/person"+Actor.texture(p.style())+".png");}
 }
 public void onInitializeClient(){
  CourierOutfit.register();
  EntityRendererRegistry.register(Gmr.RIDE,DistrictView::new);
  EntityRendererRegistry.register(Gmr.PERSON,Person::new);
  EntityRendererRegistry.register(Gmr.TRAM,TramRenderer::new);
  EntityRendererRegistry.register(Gmr.CAR,StreetCar::new);
  EntityRendererRegistry.register(Gmr.CYCLE,CycleRenderer::new);
  key=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.journal",GLFW.GLFW_KEY_G,"category.gmr"));
  sense=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.senseH",GLFW.GLFW_KEY_H,"category.gmr"));
  mobile=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.mobile",GLFW.GLFW_KEY_V,"category.gmr"));
  car=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.car",GLFW.GLFW_KEY_B,"category.gmr"));
  lab=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.tester",GLFW.GLFW_KEY_F8,"category.gmr"));
  ClientPlayNetworking.registerGlobalReceiver(Gmr.Lab.ID,(msg,ctx)->{
   var v=JSON.fromJson(msg.json(),Tester.Panel.class);ctx.client().execute(()->TesterScreen.receive(v));
  });
  talents=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.talents",GLFW.GLFW_KEY_K,"category.gmr"));
  int[] keys={GLFW.GLFW_KEY_Z,GLFW.GLFW_KEY_X,GLFW.GLFW_KEY_C};
  for(int i=0;i<3;i++)moves[i]=KeyBindingHelper.registerKeyBinding(new KeyBinding("key.gmr.move"+i,keys[i],"category.gmr"));
  Skyline.init();
  ClientPlayNetworking.registerGlobalReceiver(Gmr.RoadFrame.ID,(packet,ctx)->{
   if(CityView.ULTRA)ctx.client().execute(()->Skyline.receive(packet.data()));
  });
  ClientPlayNetworking.registerGlobalReceiver(Gmr.Splash.ID,(packet,ctx)->ctx.client().execute(()->{Radio.quiet=Radio.ticks+130;ImpactFX.start(packet);}));
  ClientPlayNetworking.registerGlobalReceiver(Gmr.Mobile.ID,(packet,ctx)->{
   var v=JSON.fromJson(packet.json(),Phone.View.class);ctx.client().execute(()->Handset.receive(v));
  });
  ClientPlayNetworking.registerGlobalReceiver(Gmr.Sync.ID,(packet,ctx)->{
   Gmr.Frame incoming=JSON.fromJson(packet.json(),Gmr.Frame.class);
   ctx.client().execute(()->{f=incoming;VehicleCollision.clientMissing=java.util.Set.copyOf(f.dash().hidden());VehicleCollision.client=true;Skyline.enter(ctx.client());});
  });
  ClientPlayNetworking.registerGlobalReceiver(Gmr.Window.ID,(msg,ctx)->{
   var data=JSON.fromJson(msg.json(),District.Panel.class);
   ctx.client().execute(()->Activity.update(data));
  });
  ClientPlayConnectionEvents.DISCONNECT.register((h,c)->{Skyline.leave(c);VehicleCollision.client=false;VehicleCollision.clientMissing=java.util.Set.of();f=null;Handset.reset();ImpactFX.dots.clear();});
  ClientTickEvents.END_CLIENT_TICK.register(c->{
   Radio.tick(c,f);Handset.camera(c);
   if(c.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen && c.world==null && c.getOverlay()==null){c.setScreen(new Arrival());return;}
   if(c.player==null||f==null)return;
   CycleRenderer.controls(c);ImpactFX.tick();
   if(knocked(c.player.getUuidAsString())){
    c.player.setVelocity(Vec3d.ZERO);
    if(c.currentScreen==null||c.currentScreen instanceof Pages||c.currentScreen instanceof Activity||c.currentScreen instanceof Handset||c.currentScreen instanceof InventoryScreen||c.currentScreen instanceof TalentScreen||c.currentScreen instanceof TesterScreen)c.setScreen(new Blackout());
    return;
   }
   if(c.currentScreen instanceof Blackout)c.setScreen(null);
   if(f.line()>=0&&c.player.isAlive()&&!(c.currentScreen instanceof Pages)&&!(c.currentScreen instanceof TesterScreen)){
    c.setScreen(new Pages(true));
   }else if(c.currentScreen instanceof Pages book && book.dialog!=(f.line()>=0)){
    c.setScreen(f.line()>=0?new Pages(true):null);
   }
   while(car.wasPressed())if(c.currentScreen==null&&f.line()<0){if(!useParked())Handset.send("auto near");}
   while(lab.wasPressed())if(c.currentScreen==null||c.currentScreen instanceof Pages)TesterScreen.send("open");
   while(talents.wasPressed())if(c.currentScreen==null&&f.line()<0)c.setScreen(new TalentScreen());
   for(int i=0;i<3;i++)while(moves[i].wasPressed())if(c.currentScreen==null&&f.line()<0)Handset.send("skill use "+i);
   while(sense.wasPressed())if(c.currentScreen==null&&f.line()<0&&!f.training().isEmpty())Handset.send("sense");
   while(mobile.wasPressed())if(c.currentScreen==null&&f.line()<0)Handset.send("open");
   Handset.navigation();
   while(key.wasPressed())if(c.currentScreen==null&&f.line()<0)c.setScreen(new Pages(false));
  });
  HudRenderCallback.EVENT.register((d,t)->{if(f!=null&&mc().player!=null&&mc().currentScreen==null&&!mc().options.hudHidden)hud(d);});
  ScreenEvents.AFTER_INIT.register((c,screen,w,h)->{
   if(screen instanceof InventoryScreen)ScreenEvents.afterRender(screen).register((sc,d,mx,my,dt)->{
    if(f!=null&&h>207){d.fill(w/2-124,2,w/2+124,22,PANEL);bar(d,w/2-120,4,114,"РЕСПЕКТ",f.respect(),true);bar(d,w/2+6,4,114,"УР. "+f.power()+" · XP",f.power()==100?100:f.skills().xp(),false);}
   });
  });
  WorldRenderEvents.AFTER_ENTITIES.register(ctx->{
   if(f!=null){StreetCar.parked(ctx);StreetProps.render(ctx);StreetSound.render(ctx);DistrictView.render(ctx);ImpactFX.render(ctx);}
   if(f==null||!f.goal().startsWith("✦")&&(f.step()==Story.Stage.EARN.ordinal()||f.step()==Story.Stage.GASSIA.ordinal())||f.line()>=0||ctx.matrixStack()==null||ctx.consumers()==null||mc().world==null)return;
   Vec3d eye=ctx.camera().getPos();
   double dx=f.x()+.5-eye.x,dy=f.y()-eye.y,dz=f.z()+.5-eye.z;
   if(!mc().world.isChunkLoaded(new BlockPos(f.x(),f.y(),f.z())))return;
   MatrixStack m=ctx.matrixStack();m.push();
   // Place the beam on the target, above eye level. EntitySolid uses the world depth buffer.
   m.translate(dx,dy+2.55,dz);
   int col=f.step()==6?0xFFFF553A:f.step()==2?0xFF45F88F:0xFFFFC04C;
   WorldMarker.draw(m,ctx.consumers(),col,mc().world.getTime());
   m.pop();
  });
 }
 static void text(DrawContext d,String s,int x,int y,int c){d.drawTextWithShadow(mc().textRenderer,s,x,y,c);}
 static void center(DrawContext d,String s,int x,int y,int c){text(d,s,x-mc().textRenderer.getWidth(s)/2,y,c);}
 static int wrap(DrawContext d,String s,int x,int y,int max,int col){
  for(OrderedText t:mc().textRenderer.wrapLines(Text.literal(s),max)){d.drawTextWithShadow(mc().textRenderer,t,x,y,col);y+=12;}return y;
 }
 static void bar(DrawContext d,int x,int y,int w,String label,int val,boolean r){
  int c=r?GOLD:MINT;String num=val+"/100";
  text(d,label,x,y,c);text(d,num,x+w-mc().textRenderer.getWidth(num),y,PAPER);y+=11;
  d.fill(x,y,x+w,y+4,0xFF354454);
  if(r){
   int a=x+w/2,b=a+val*w/200;d.fill(Math.min(a,b),y,Math.max(a,b),y+4,val<0?0xFFDF725B:c);d.fill(a,y-1,a+1,y+5,PAPER);
  }else if(val>0)d.fill(x,y,x+Math.max(1,val*w/100),y+4,c);
 }
 static String distance(){
  var p=mc().player;double dx=f.x()+.5-p.getX(),dz=f.z()+.5-p.getZ();
  double a=Math.toDegrees(Math.atan2(-dx,dz))-p.getYaw();
  String dir=new String[]{"ВПЕРЁД","ВПЕРЁД ВПРАВО","НАПРАВО","НАЗАД ВПРАВО","НАЗАД","НАЗАД ВЛЕВО","НАЛЕВО","ВПЕРЁД ВЛЕВО"}[Math.floorMod((int)Math.round(a/45),8)];
  return Math.hypot(dx,dz)<3?"ТЫ НА МЕСТЕ":dir+"  "+Math.round(Math.hypot(dx,dz))+" м";
 }
 static VehicleCollision.Space pointedCar(){
  var c=mc();var p=c.player;
  if(f==null||p==null||c.currentScreen!=null||p.hasVehicle()||p.isSpectator()||p.isSneaking()||f.line()>=0||knocked(p.getUuidAsString()))return null;
  var eye=p.getEyePos();double reach=4.4;
  if(c.crosshairTarget!=null&&c.crosshairTarget.getType()!=net.minecraft.util.hit.HitResult.Type.MISS)reach=Math.min(reach,eye.distanceTo(c.crosshairTarget.getPos()));
  var s=VehicleCollision.aimed(eye,eye.add(p.getRotationVec(1).multiply(reach)),VehicleCollision.clientMissing);
  return s!=null&&p.squaredDistanceTo(s.pos())<20?s:null;
 }
 static int nextDoor;
 public static boolean useParked(){
  var s=pointedCar();if(s==null)return false;
  int tick=mc().player.age;
  if(tick>=nextDoor||nextDoor>tick+9){Handset.send("auto parked "+s.id());nextDoor=tick+9;}
  return true;
 }
 static void hud(DrawContext d){
  var spot=pointedCar();
  if(spot!=null){
   String msg=Autos.CATALOG[spot.model()].name()+"  ·  ПКМ / "+car.getBoundKeyLocalizedText().getString()+"  ·  Отмычка";
   int x=d.getScaledWindowWidth()/2,y=d.getScaledWindowHeight()/2+18,rx=mc().textRenderer.getWidth(msg)/2+7;
   d.fill(x-rx,y-4,x+rx,y+12,PANEL);center(d,msg,x,y,GOLD);
  }
  Handset.directions(d);TalentScreen.hudSkills(d);Handset.dashboard(d);
  if(!f.training().isEmpty()){
   int t=f.trainTime(),x=8,y=d.getScaledWindowHeight()-52;
   int color=t>200?MINT:t==0?GOLD:GREY;
   d.fill(x,y,x+105,y+19,PANEL);
   text(d,"["+sense.getBoundKeyLocalizedText().getString()+"] Чутьё "+(t==0?"готово":((t>200?t-200:t)+19)/20+" с"),x+4,y+4,color);
   d.fill(x,y+16,x+(t>200?(t-200)*105/100:(300-t)*105/300),y+18,color);
  }
  if(f.step()==Story.Stage.BOUT.ordinal())return;
  int width=d.getScaledWindowWidth(),height=d.getScaledWindowHeight();
  int w=Math.min(210,width-20);int n=mc().textRenderer.wrapLines(Text.literal(f.goal()),w-16).size();
  d.fill(7,7,7+w,40+n*12,PANEL);d.fill(7,7,9,40+n*12,GOLD);
  text(d,"ГМР   /   "+(f.step()>=Story.Stage.BEACH.ordinal()?"ПЛЯЖ":f.step()>=Story.Stage.WORK.ordinal()?"04":f.step()>=Story.Stage.PUMP.ordinal()?"03":f.step()>=Story.Stage.BIKE.ordinal()?"02":"01"),15,13,GOLD);
  String money=f.step()==4?"ОБЕД В ПАКЕТЕ":f.money()+" руб.";
  text(d,money,w-mc().textRenderer.getWidth(money),13,MINT);
  int y=wrap(d,f.goal(),15,26,w-16,PAPER);
  GmrClient.text(d,f.goal().startsWith("✦")?distance():f.step()==Story.Stage.EARN.ordinal()?"V · Работа курьером":f.step()==Story.Stage.GASSIA.ordinal()?"Свободная игра":distance(),15,y+1,GOLD);text(d,"[G]  [V]",w-42,y+1,GREY);
 }
 static final class Blackout extends Screen {
  Blackout(){super(Text.literal("Без сознания"));}
  @Override public boolean shouldPause(){return false;}
  @Override public boolean shouldCloseOnEsc(){return false;}
  @Override public boolean keyPressed(int key,int sc,int m){
   if(key==GLFW.GLFW_KEY_ESCAPE)client.openGameMenu(false);
   return true;
  }
  @Override public void render(DrawContext d,int x,int y,float dt){
   if(f==null||client.player==null)return;
   int t=f.down().getOrDefault(client.player.getUuidAsString(),0);
   d.fill(0,0,width,height,0xF40C111A);
   boolean lesson=f.step()==Story.Stage.DUEL.ordinal();
   center(d,lesson?"ПЕРЕРЫВ · НОКДАУН":"БЕЗ СОЗНАНИЯ",width/2,height/2-26,GOLD);
   center(d,"До пробуждения  "+((t+999)/1000)+" с",width/2,height/2-6,PAPER);
   d.fill(width/2-80,height/2+12,width/2+80,height/2+15,0xFF40454E);
   d.fill(width/2-80,height/2+12,width/2-80+(10000-t)*160/10000,height/2+15,MINT);
   center(d,lesson?"Спарринг · респект сохраняется":"Респект команды  −5",width/2,height/2+25,GREY);
  }
 }
 static class Pages extends Screen {
  final boolean dialog;int sent=-1;
  Pages(boolean b){super(Text.literal(b?"Разговор":"Журнал ГМР"));dialog=b;}
  public boolean shouldPause(){return false;}
  public boolean shouldCloseOnEsc(){return !dialog;}
  @Override public void renderBackground(DrawContext d,int x,int y,float t){}
  boolean advance(){
   if(f!=null&&dialog&&f.control()&&sent!=f.serial()&&mc().getNetworkHandler()!=null){
    sent=f.serial();mc().getNetworkHandler().sendChatCommand("gmr next "+sent);
   }return true;
  }
  @Override public boolean mouseClicked(double x,double y,int b){return dialog&&b==0?advance():super.mouseClicked(x,y,b);}
  @Override public boolean keyPressed(int k,int scan,int mods){
   if(lab.matchesKey(k,scan)){TesterScreen.send("open");return true;}
   if(!dialog&&key.matchesKey(k,scan)){close();return true;}
   if(dialog&&(k==GLFW.GLFW_KEY_SPACE||k==GLFW.GLFW_KEY_ENTER))return advance();
   return super.keyPressed(k,scan,mods);
  }
  @Override public void render(DrawContext d,int mx,int my,float dt){
   if(f==null)return;
   if(dialog){
    int w=Math.min(428,width-18),x=(width-w)/2,h=76+12*mc().textRenderer.wrapLines(Text.literal(f.words()),w-79).size(),y=height-h-13;
    d.fill(0,0,width,16,0xD0000000);d.fill(x,y,x+w,y+h,0xF5121B25);d.fill(x,y,x+w,y+2,GOLD);
    if(f.step()==Story.Stage.REVEAL.ordinal())CrocUI.reveal(d,width,y,f.line());
    String who=f.speaker();int style=who.equals("Аким")?0:who.equals("Продавщица")?1:who.startsWith("Школьник")?2:Arc.portrait(who);
    Identifier skin=style>=0?Gmr.id("textures/entity/person"+style+".png"):mc().player.getSkinTextures().texture();
    d.fill(x+10,y+13,x+58,y+61,0xFF3B505B);
    d.drawTexture(skin,x+14,y+17,40,40,8f,8f,8,8,64,style>=0?96:64);d.drawTexture(skin,x+14,y+17,40,40,40f,8f,8,8,64,style>=0?96:64);
    text(d,who,x+68,y+14,GOLD);text(d,(f.line()+1)+"/"+f.count(),x+w-34,y+14,GREY);
    wrap(d,f.words(),x+68,y+31,w-79,PAPER);
    d.fill(x+10,y+h-25,x+w-10,y+h-24,0xFF344350);
    text(d,f.control()?"[Пробел] или ЛКМ  ·  дальше":"Наблюдаешь  ·  отвечает "+f.leader(),x+12,y+h-16,MINT);
   }else{
    d.fill(0,0,width,height,0x99061118);int w=Math.min(width-20,344),x=(width-w)/2,y=Math.max(2,height/2-97);
    d.fill(x,y,x+w,y+194,0xFB13202C);d.fill(x,y,x+w,y+3,GOLD);
    text(d,"ВЫЖИТЬ НА ГИДРОСТРОЕ",x+13,y+13,GOLD);text(d,f.step()>=Story.Stage.BEACH.ordinal()?"Эпилог":f.step()>=Story.Stage.WORK.ordinal()?"Глава 04":f.step()>=Story.Stage.PUMP.ordinal()?"Глава 03":f.step()>=Story.Stage.BIKE.ordinal()?"Глава 02":"Глава 01",x+w-61,y+13,GREY);
    text(d,"Общий счёт    "+f.money()+" руб.",x+13,y+34,MINT);
    text(d,"Характеристики открываются в инвентаре",x+13,y+54,GREY);
    d.fill(x+13,y+75,x+w-13,y+76,0xFF425667);
    int yy=wrap(d,f.goal(),x+13,y+86,w-25,PAPER);
    wrap(d,f.tip(),x+13,yy+5,w-25,GREY);
    text(d,"Цель    X "+f.x()+"   Y "+f.y()+"   Z "+f.z(),x+13,y+145,GOLD);
    text(d,distance(),x+13,y+161,MINT);text(d,"[G] Закрыть",x+w-81,y+177,GREY);
   }
  }
 }
}
