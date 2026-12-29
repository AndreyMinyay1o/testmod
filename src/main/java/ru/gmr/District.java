package ru.gmr;
import java.util.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import net.minecraft.component.*;
import net.minecraft.component.type.*;
import net.minecraft.item.*;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import static ru.gmr.Story.Stage.*;

public final class District {
 record Goods(Item item,String label,int cost,boolean food){
  int hp(){return food?StreetRules.meal(cost):0;}
  ItemStack stack(){
   int model=switch(label){
   case "Апельсин"->69413;
   case "Ролл с курицей","Врап с курицей"->69400;
   case "Хрустящие крылышки"->69401;
   case "Картофель по-деревенски"->69402;
   case "Капучино","Кофе с молоком"->69403;
   case "Морс","Клюквенный морс"->69404;
   case "Зелёный чай"->69405;
   case "Слойка","Пирожок","Круассан","Слойка с яблоком"->69406;
   case "Горячий батон","Свежий хлеб","Пшеничный батон","Лаваш из печи"->69407;
   case "Сырники"->69408;
   case "Пломбир"->69409;
   case "Кусок пиццы","Пицца с сыром"->69410;
   case "Ролл с лососем"->69411;
   case "Ролл с огурцом"->69412;
   default->0;
   };
   var st=new ItemStack(model==0?item:Items.APPLE);
   if(model!=0)st.set(DataComponentTypes.CUSTOM_MODEL_DATA,new CustomModelDataComponent(model));
   st.set(DataComponentTypes.CUSTOM_NAME,Text.literal(label).formatted(Formatting.GOLD));
   if(food)st.set(DataComponentTypes.FOOD,new FoodComponent.Builder().nutrition(5).saturationModifier(.6f).alwaysEdible().statusEffect(new net.minecraft.entity.effect.StatusEffectInstance(net.minecraft.entity.effect.StatusEffects.INSTANT_HEALTH,1,hp()==8?1:0),1f).build());
   return st;
  }
 }
 record Shop(String name,String group,BlockPos pos){}
 record Session(int store,int token,BlockPos pos,Drill drill){}
 public record Panel(int index,int token,int bank,int type,int age,int n,int mistakes,String seq){}
 static Goods item(Item i,String label,int cost){return new Goods(i,label,cost,false);}
 static Goods food(Item i,String label,int cost){return new Goods(i,label,cost,true);}
 static Goods[] menu(Shop shop){
  return switch(shop.name.toLowerCase(Locale.ROOT)){
   case "апельсин · игнатова 10/1"->new Goods[]{food(Items.APPLE,"Апельсин",18),food(Items.BREAD,"Свежий хлеб",22),food(Items.APPLE,"Клюквенный морс",32)};
   case "лента"->new Goods[]{food(Items.BREAD,"Пшеничный батон",24),food(Items.MELON_SLICE,"Нарезка арбуза",26),food(Items.PUMPKIN_PIE,"Пицца с сыром",64)};
   case "магнит"->new Goods[]{food(Items.APPLE,"Яблоко",14),food(Items.BREAD,"Врап с курицей",79),food(Items.PUMPKIN_PIE,"Слойка с яблоком",31)};
   case "пятёрочка"->new Goods[]{food(Items.APPLE,"Яблоко",16),food(Items.BREAD,"Горячий батон",23),food(Items.COOKIE,"Пломбир",29)};
   case "лаваш"->new Goods[]{food(Items.BREAD,"Лаваш из печи",29),food(Items.BREAD,"Врап с курицей",85),food(Items.APPLE,"Клюквенный морс",35)};
   case "булочная №2"->new Goods[]{food(Items.BREAD,"Горячий батон",20),food(Items.PUMPKIN_PIE,"Круассан",45),food(Items.COOKIE,"Слойка с яблоком",28)};
   case "доминос пицца"->new Goods[]{food(Items.APPLE,"Пицца с сыром",68),food(Items.APPLE,"Картофель по-деревенски",45),food(Items.APPLE,"Морс",30)};
   default->menu(shop.group);
  };
 }
 static Goods[] menu(String category){
  return switch(category){
   case "chicken"->new Goods[]{food(Items.COOKED_CHICKEN,"Хрустящие крылышки",89),food(Items.BAKED_POTATO,"Картофель по-деревенски",45),food(Items.BREAD,"Ролл с курицей",99)};
   case "coffee"->new Goods[]{food(Items.HONEY_BOTTLE,"Капучино",55),food(Items.COOKIE,"Овсяное печенье",20),food(Items.PUMPKIN_PIE,"Круассан",45)};
   case "press"->new Goods[]{item(Items.WRITABLE_BOOK,"Блокнот",38),item(Items.PAPER,"Районная газета",12),item(Items.BOOK,"Сборник рассказов",65)};
   case "flower"->new Goods[]{item(Items.RED_TULIP,"Красный тюльпан",25),item(Items.OXEYE_DAISY,"Ромашка",15),item(Items.ROSE_BUSH,"Букет роз",85)};
   case "fruit"->new Goods[]{food(Items.APPLE,"Яблоко",15),food(Items.MELON_SLICE,"Арбуз",20),food(Items.SWEET_BERRIES,"Свежие ягоды",30)};
   case "bake"->new Goods[]{food(Items.BREAD,"Горячий батон",20),food(Items.PUMPKIN_PIE,"Пирожок",30),food(Items.COOKIE,"Слойка",25)};
   case "milk"->new Goods[]{food(Items.HONEY_BOTTLE,"Молоко",60),food(Items.COOKIE,"Пломбир",30),food(Items.CAKE,"Сырники",55)};
   case "ticket"->new Goods[]{item(Items.PAPER,"Билет на память",10),item(Items.SUNFLOWER,"Сувенир острова",35),item(Items.SPYGLASS,"Бинокль",100)};
   case "cafe"->new Goods[]{food(Items.COOKED_BEEF,"Шашлык",80),food(Items.PUMPKIN_PIE,"Кусок пиццы",45),food(Items.HONEY_BOTTLE,"Морс",30)};
   case "sushi"->new Goods[]{food(Items.DRIED_KELP,"Ролл с огурцом",55),food(Items.COOKED_SALMON,"Ролл с лососем",90),food(Items.HONEY_BOTTLE,"Зелёный чай",30)};
   case "pet"->new Goods[]{item(Items.BONE,"Лакомство для пса",35),item(Items.COD,"Корм для кошек",25),item(Items.LEAD,"Поводок",60)};
   case "phone"->new Goods[]{item(Items.COMPASS,"Навигатор",85),item(Items.CLOCK,"Смарт-часы",90),item(Items.LIGHTNING_ROD,"Антенна",50)};
   case "aid"->new Goods[]{item(Items.WHITE_WOOL,"Перевязочный материал",25),item(Items.PAPER,"Салфетки",10),food(Items.HONEY_BOTTLE,"Цветочный мёд",55)};
   case "tackle"->new Goods[]{item(Items.FISHING_ROD,"Удочка",65),item(Items.STRING,"Леска",15),item(Items.TRIPWIRE_HOOK,"Крючок",10)};
   case "tools"->new Goods[]{item(Items.IRON_NUGGET,"Гайка",12),item(Items.CHAIN,"Цепь",30),item(Items.LANTERN,"Фонарь",60)};
   case "photo"->new Goods[]{item(Items.ITEM_FRAME,"Фоторамка",30),item(Items.PAINTING,"Картина",75),item(Items.PAPER,"Фотобумага",15)};
   case "cloth"->new Goods[]{item(Items.LEATHER_CHESTPLATE,"Ветровка",95),item(Items.LEATHER_BOOTS,"Кроссовки",70),item(Items.LEATHER_HELMET,"Кепка",35)};
   case "deli"->new Goods[]{food(Items.COOKED_BEEF,"Ростбиф",70),food(Items.COOKED_CHICKEN,"Запечённое филе",50),food(Items.COOKED_MUTTON,"Шашлык",80)};
   case "parcel"->new Goods[]{item(Items.LEATHER_CHESTPLATE,"Джинсовая куртка",80),item(Items.CHEST,"Коробка с заказом",40),item(Items.PAPER,"Упаковка",15)};
   case "care"->new Goods[]{item(Items.PINK_DYE,"Румяна",25),item(Items.BRUSH,"Кисть",35),item(Items.GLASS_BOTTLE,"Флакон",15)};
   case "things"->new Goods[]{item(Items.CLOCK,"Часы",80),item(Items.WHITE_CANDLE,"Свеча",25),item(Items.BUCKET,"Ведро",35)};
   default->new Goods[]{food(Items.BREAD,"Свежий хлеб",25),food(Items.APPLE,"Яблоко",15),food(Items.COOKED_CHICKEN,"Курица гриль",80)};
  };
 }
 static final List<Shop> SHOPS=new ArrayList<>();
 static {
  try(var r=new BufferedReader(new InputStreamReader(District.class.getResourceAsStream("/shops.csv"),StandardCharsets.UTF_8))){
   for(String row:r.lines().toList()){
    String[] t=row.split(";");SHOPS.add(new Shop(t[0],t[1],new BlockPos(Integer.parseInt(t[2]),Integer.parseInt(t[3]),Integer.parseInt(t[4]))));
   }
  }catch(IOException e){throw new ExceptionInInitializerError(e);}
 }
 final Game game;
 final Map<UUID,Session> open=new HashMap<>();
 final Actor[] staff=new Actor[SHOPS.size()];
 int nonce=1;
 District(Game g){game=g;}
 void show(ServerPlayerEntity p,Session s){
  var d=s.drill;
  if(s.store>=0&&SHOPS.get(s.store).group.equals("cycles")){
   send(p,new Panel(s.store,s.token,game.s.balance(game.id(p)),-3,0,game.cycles.mask(p),0,""));return;
  }
  send(p,new Panel(s.store,s.token,game.s.balance(game.id(p)),d==null?-1:d.kind,d==null?0:game.tick-d.start,d==null?0:d.reps,d==null?0:d.misses,d==null?"":d.sequence));
 }
 void send(ServerPlayerEntity p,Panel panel){
  if(ServerPlayNetworking.canSend(p,Gmr.Window.ID))ServerPlayNetworking.send(p,new Gmr.Window(Game.JSON.toJson(panel)));
 }
 void close(ServerPlayerEntity p){
  if(open.remove(p.getUuid())!=null)send(p,new Panel(-2,-1,0,-1,0,0,0,""));
 }
 void store(ServerPlayerEntity p,int i){
  if(game.s.line>=0||!game.here(p)||i<0||i>=SHOPS.size())return;
  var shop=SHOPS.get(i);
  if(!game.close(p,shop.pos,5.25))return;
  if(shop.pos.equals(Game.MARKET)&&(game.s.stage==SHOP||game.s.stage==BUY)){game.talk(p);return;}
  if(game.phone.pickup(p,i))return;
  if(staff[i]!=null)Lines.say(game,staff[i].getEyePos(),shop.name,i%2==0?"Привет! Выбирай, что тебе нужно.":"Добрый день! У нас всё свежее.",false);
  Session s=new Session(i,++nonce,shop.pos,null);open.put(p.getUuid(),s);show(p,s);
 }
 void train(ServerPlayerEntity p,BlockPos b,int kind){
  Session s=new Session(-1,++nonce,b,new Drill(kind,game.tick,b.asLong()^game.tick^nonce));
  open.put(p.getUuid(),s);show(p,s);
 }
 void special(ServerPlayerEntity p,BlockPos b,int index,int kind){
  Session s=new Session(index,++nonce,b,new Drill(kind,game.tick,b.asLong()^game.tick^nonce));
  open.put(p.getUuid(),s);show(p,s);
 }
 boolean valid(ServerPlayerEntity p,Session s){return game.s.line<0&&game.close(p,s.pos,s.drill==null?5.25:5.75);}
 void input(ServerPlayerEntity p,int token,int key){
  Session s=open.get(p.getUuid());
  if(s==null||s.token!=token)return;
  if(key<0||!valid(p,s)){close(p);return;}
  if(s.drill!=null){
   Drill d=s.drill;
   if(!d.press(key,game.tick))return;
   if(d.complete()){
    close(p);
    if(s.store< -1){game.chapter.completeDrill(p,s.store,d.kind);return;}

    int beforeLevel=game.s.strength(game.id(p)),prior=game.s.book(game.id(p)).xp;
    if(game.s.train(game.id(p),s.pos.asLong(),System.currentTimeMillis())){
     if(game.s.strength(game.id(p))==StreetRules.MIN_POWER)game.msg(p,"§aУровень 24. Теперь можно пробить защиту уличной компании.");

     if(beforeLevel<100)game.skills.level(p,beforeLevel,prior);game.save();game.syncAll();
    }
   }else if(d.failed(game.tick)){close(p);game.msg(p,"Попробуй ещё раз. Тренажёр свободен.");}else show(p,s);
   return;
  }
  if(SHOPS.get(s.store).group.equals("cycles")){
   if(!Rides.valid(key))return;
   game.cycles.buy(p,key);
   var next=new Session(s.store,++nonce,s.pos,null);open.put(p.getUuid(),next);show(p,next);return;
  }
  Goods[] offers=menu(SHOPS.get(s.store));
  boolean pack=key>=10&&key<13;if(pack)key-=10;
  if(key>=offers.length)return;
  String id=game.id(p);var g=offers[key];var item=g.stack();
  if(game.s.balance(id)<g.cost){game.msg(p,"Не хватает денег. После доставки обеда сдавай вторсырьё у зелёных контейнеров.");close(p);return;}
  boolean eat=g.food&&!pack&&p.getHealth()<p.getMaxHealth();
  if(!eat&&!p.giveItemStack(item)){game.msg(p,"Освободи место в инвентаре.");close(p);return;}
  game.s.spend(id,g.cost);
  for(var member:game.players())game.s.phone.get(game.id(member));
  if(eat){p.heal(g.hp());p.getHungerManager().add(5,.6f);}
  for(String nick:new ArrayList<>(game.s.phone.accounts.keySet()))if(!id.equals(nick))
   game.s.parcels.computeIfAbsent(nick,z->new ArrayList<>()).add(s.store*10+key);
  for(var other:game.players())if(other!=p)claim(other);

  game.save();game.msg(p,g.label+(eat?" · здоровье "+(int)Math.ceil(p.getHealth())+"/"+(int)p.getMaxHealth():" · в инвентаре")+" · −"+g.cost+" ₽");
  Session next=new Session(s.store,++nonce,s.pos,null);open.put(p.getUuid(),next);show(p,next);game.syncAll();
 }
 boolean counter(ServerPlayerEntity p,BlockPos clicked){
  if(!game.here(p)||game.s.line>=0)return false;
  for(int i=0;i<staff.length;i++){
   var sh=SHOPS.get(i);if(sh.pos.equals(Game.MARKET))continue;
   if(Math.abs(sh.pos.getY()-clicked.getY())<=1&&Math.abs(sh.pos.getX()-clicked.getX())+Math.abs(sh.pos.getZ()-clicked.getZ())<=1&&game.close(p,sh.pos,4.7)){
    store(p,i);return true;
   }
  }
  return false;
 }
 void claim(ServerPlayerEntity p){
  var queue=game.s.parcels.get(game.id(p));if(queue==null||queue.isEmpty()||!game.here(p))return;
  boolean changed=false;
  while(!queue.isEmpty()){
   int k=queue.get(0);var entry=menu(SHOPS.get(k/10))[k%10];
   if(!p.giveItemStack(entry.stack()))break;
   queue.remove(0);changed=true;game.msg(p,"§aПокупка напарника · "+entry.label);
  }
  if(changed)game.save();
 }
 void tick(){
  if(game.tick%40==0)for(var player:game.players())claim(player);
  if(game.tick%10==0){
   for(int i=0;i<staff.length;i++){
    var s=SHOPS.get(i);if(s.pos.equals(Game.MARKET))continue;
    var a=staff[i];var player=game.nearest(s.pos,CityView.NPC);
    if(a!=null&&a.isRemoved())staff[i]=a=null;
    if(player==null){if(a!=null){a.discard();staff[i]=null;}continue;}
    if(a==null&&game.w.isChunkLoaded(s.pos)){
     a=Gmr.spawn(game.w,30+i%8,s.pos.getX()+.5,s.pos.getY(),s.pos.getZ()+.5);
     if(a!=null){a.vendor=i;a.setAiDisabled(true);a.setCustomName(Text.literal("Продавец · "+s.name));a.setCustomNameVisible(false);staff[i]=a;}
    }
    if(a!=null)a.face(player.getX()-a.getX(),player.getZ()-a.getZ());
   }
   open.keySet().removeIf(id->game.server.getPlayerManager().getPlayer(id)==null);
  }
  for(var p:game.players()){
   Session s=open.get(p.getUuid());if(s==null)continue;
   if(!valid(p,s)){close(p);continue;}
   if(s.drill!=null){
    if(s.drill.failed(game.tick)){close(p);game.msg(p,"Время вышло. Можешь сразу повторить.");}
    else if(game.tick%10==0){show(p,s);}
   }
  }
 }
}
