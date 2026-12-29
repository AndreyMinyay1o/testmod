package ru.gmr;
import java.nio.file.Files;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerWarningScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Entry screen. Let Minecraft own world validation, locking and pack loading. */
final class Arrival extends Screen {
 private String notice="";
 private boolean busy;
 private int chosen;
 private ButtonWidget clear;
 private void confirmClear(){
  if(busy||!occupied[chosen-1])return;
  int n=chosen;var mc=client;var root=mc.getLevelStorage().getSavesDirectory();
  mc.setScreen(new net.minecraft.client.gui.screen.ConfirmScreen(ok->{
   String result="";
   if(ok)try{Slots.archive(root,n);result="Слот "+n+" свободен. Копия в saves/GMR-backups";}
    catch(Exception e){result="Не удалось освободить слот. Закрой мир и проверь доступ.";}
   mc.setScreen(this);notice=result;
  },Text.literal("Освободить слот "+n+"?"),Text.literal("Мир и сюжет этого слота переместятся в saves/GMR-backups. Следующий запуск начнёт новую игру. Другие слоты останутся на месте."),Text.literal("Очистить слот"),Text.literal("Отмена")));
 }
 private final ButtonWidget[] slots=new ButtonWidget[Slots.COUNT];
 private final boolean[] occupied=new boolean[Slots.COUNT];
 private String label(int i){return (chosen==i?"► ":"")+"Слот "+i+(occupied[i-1]?"":" +");}
 private void select(int i){
  if(busy)return;
  chosen=i;notice="";if(clear!=null){clear.active=occupied[i-1];clear.setMessage(Text.literal("Очистить слот "+i).formatted(Formatting.GOLD));}
  for(int j=1;j<=slots.length;j++)slots[j-1].setMessage(Text.literal(label(j)).formatted(j==chosen?Formatting.YELLOW:Formatting.WHITE));
 }
 Arrival(){super(Text.literal("Выжить на Гидрострое"));}
 public boolean shouldCloseOnEsc(){return false;}
 public boolean shouldPause(){return false;}
 private void go(ButtonWidget button){
  if(busy||!button.active)return;
  var root=client.getLevelStorage().getSavesDirectory();
  final int number=chosen;
  busy=true;button.active=false;notice=occupied[number-1]?"Загрузка сохранения…":"Подготовка карты из мода…";
  java.util.concurrent.CompletableFuture.supplyAsync(()->{
   try{return Slots.prepare(root,number);}catch(java.io.IOException e){throw new java.util.concurrent.CompletionException(e);}
  }).whenComplete((id,e)->client.execute(()->{
   busy=false;button.active=true;if(client.currentScreen!=this)return;
   if(e!=null){
    var cause=e.getCause()==null?e:e.getCause();
    notice=cause instanceof java.nio.file.FileSystemException?"Проверь место на диске и доступ к saves":cause.getMessage();
    if(notice==null)notice="Не удалось открыть сохранение";return;
   }
   notice="";client.createIntegratedServerLoader().start(id,()->client.setScreen(new Arrival()));
  }));
 }
 private ButtonWidget add(String label,int x,int y,int w,ButtonWidget.PressAction action){
  return addDrawableChild(ButtonWidget.builder(Text.literal(label),action).dimensions(x,y,w,20).build());
 }
 protected void init(){
  int x=width/2,y=height/2;
  if(height<254)y-=8;
  addDrawableChild(ButtonWidget.builder(Text.literal("Переехать на Гидрострой").formatted(Formatting.YELLOW,Formatting.BOLD),this::go).dimensions(x-110,y-13,220,26).build());
  var root=client.getLevelStorage().getSavesDirectory();
  if(chosen==0)chosen=Slots.latest(root);
  for(int i=1;i<=3;i++){
   final int n=i;occupied[i-1]=Files.exists(root.resolve(Slots.key(i)));
   slots[i-1]=add(label(n),x-110+74*(i-1),y+18,72,b->select(n));
   slots[i-1].setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal(occupied[i-1]?"Продолжить сохранение "+i:"Новая игра в слоте "+i)));
  }
  add("♫",width-50,4,22,b->Radio.mute=!Radio.mute).setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Вкл / выкл · меню и колонки")));
  add("»",width-26,4,22,b->{Radio.mute=false;Radio.skip();}).setTooltip(net.minecraft.client.gui.tooltip.Tooltip.of(Text.literal("Следующий трек")));
  clear=add("Очистить слот",x-110,y+87,220,b->confirmClear());
  select(chosen);
  add("Другие миры",x-110,y+41,108,b->client.setScreen(new SelectWorldScreen(this)));
  var online=add("Сетевая игра",x+2,y+41,108,b->client.setScreen(client.options.skipMultiplayerWarning?new MultiplayerScreen(this):new MultiplayerWarningScreen(this)));
  online.active=client.isMultiplayerEnabled();
  add("Настройки",x-110,y+64,108,b->client.setScreen(new OptionsScreen(this,client.options)));
  add("Выйти",x+2,y+64,108,b->client.scheduleStop());
 }
 @Override public void renderBackground(DrawContext d,int mx,int my,float dt){
  int w=Math.max(width,(height*16+8)/9),h=Math.max(height,(width*9+15)/16);
  d.drawTexture(Gmr.id("textures/gui/district.png"),(width-w)/2,(height-h)/2,w,h,0f,0f,1280,720,1280,720);
  d.fillGradient(0,0,width,height,0x65101B27,0x98233442);
  int t=Math.min((int)(width*.88),Math.min(680,(height/2-36)*5)),v=t/5;
  int top=(height/2-24-v)/2;
  d.drawTexture(Gmr.id("textures/gui/logo.png"),(width-t)/2,top,t,v,0f,0f,1024,205,1024,205);
  int x=width/2,y=height/2;
  if(height<254)y-=8;
  d.fill(x-112,y-15,x+112,y+15,0xFFEEB956);
  if(!notice.isEmpty())GmrClient.center(d,textRenderer.trimToWidth(notice,width-6),x,Math.min(height-11,y+110),0xffffda86);
  else GmrClient.center(d,occupied[chosen-1]?"Продолжить  ·  Слот "+chosen:"Новая игра  ·  Слот "+chosen,x,Math.min(height-11,y+110),0xffdce9ec);
  if(width>470)GmrClient.text(d,Radio.mute?"Музыка выкл.":"Метрополит  /  "+(Radio.track==0?"Гидрострой это":"Гидрострой любит"),8,9,0xFFFFDA86);
  if(width>478&&height>=264)GmrClient.text(d,"ГМР   /   "+CityView.LABEL+"   /   Главы 1–4",8,height-15,0xFFFFDA86);
 }
}
