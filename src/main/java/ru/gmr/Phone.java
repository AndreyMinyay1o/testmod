package ru.gmr;
import java.util.*;
import net.minecraft.component.*;
import net.minecraft.component.type.*;
import net.minecraft.item.*;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.*;
import net.minecraft.util.math.*;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

final class Phone {
 record Contact(String id,String name,int x,int z){}
 record Goal(int order,boolean picked,String label,int x,int y,int z){}
 record View(boolean open,int page,int balance,int done,int earned,boolean member,Goal goal,List<Integer> choices,List<Contact> contacts,List<String> inbox,int garage,boolean unlocked,boolean working,boolean carrying,int loads,int paid,boolean rented,String feedback,Autos.Info auto){}
 final Game g;
 final Map<String,List<Integer>> offers=new HashMap<>();
 final Map<String,Integer> sent=new HashMap<>();
 final Map<String,Actor> customers=new HashMap<>();
 final Random random=new Random();
 static final int SMART=69069,PARCEL=69070;
 Phone(Game game){g=game;}
 Delivery.Account account(ServerPlayerEntity p){return g.s.phone.get(g.id(p));}
 static boolean tagged(ItemStack st,int model){return st.isOf(Items.PAPER)&&new CustomModelDataComponent(model).equals(st.get(DataComponentTypes.CUSTOM_MODEL_DATA));}
 void supply(ServerPlayerEntity p,int model,String title){
  for(int i=0;i<p.getInventory().size();i++)if(tagged(p.getInventory().getStack(i),model))return;
  var st=new ItemStack(Items.PAPER);st.set(DataComponentTypes.CUSTOM_MODEL_DATA,new CustomModelDataComponent(model));
  st.set(DataComponentTypes.CUSTOM_NAME,Text.literal(title).formatted(Formatting.AQUA));
  if(model==SMART&&p.getInventory().getStack(8).isEmpty()){p.getInventory().setStack(8,st);return;}
  if(!p.getInventory().insertStack(st))g.msg(p,"Освободи место в инвентаре. Телефон доступен по V.");
 }
 void removeParcel(ServerPlayerEntity p){
  for(int i=0;i<p.getInventory().size();i++)if(tagged(p.getInventory().getStack(i),PARCEL))p.getInventory().setStack(i,ItemStack.EMPTY);
 }
 void welcome(ServerPlayerEntity p){
  supply(p,SMART,"Смартфон ГМР");
  var a=account(p);if(!a.picked)removeParcel(p);else supply(p,PARCEL,"Заказ · "+a.job().address());
  if(a.messages.isEmpty())a.note("Аким","Я у сквера. Если потеряешься, открой GPS и выбери «Сюжет».");
 }
 static String product(int i){
  var shop=District.SHOPS.get(Delivery.ORDERS.get(i).store());
  if(shop.name().equals("Апельсин · Игнатова 10/1"))return "Апельсины и свежий хлеб";
  return switch(shop.group()){
   case "coffee"->"Кофе и круассан";
   case "chicken"->"Крылышки с картофелем";
   case "sushi"->"Набор роллов";
   case "deli"->"Горячее мясо";
   case "milk"->"Молоко и сырники";
   case "bake"->"Пирожки";
   case "fruit"->"Свежие фрукты";
   case "cafe"->"Обед из кафе";
   default->"Пакет продуктов";
  };
 }
 Goal goal(ServerPlayerEntity p){
  var a=account(p);var job=a.job();if(job==null)return null;
  if(a.picked)return new Goal(a.order,true,job.address(),job.x(),job.y(),job.z());
  var shop=District.SHOPS.get(job.store());var b=shop.pos();
  return new Goal(a.order,false,shop.name(),b.getX(),b.getY(),b.getZ());
 }
 List<Integer> choose(ServerPlayerEntity p){
  List<Integer> selected=new ArrayList<>();
  for(int j=0;j<Delivery.ORDERS.size();j++)selected.add(j);
  Collections.shuffle(selected,random);
  selected.sort(Comparator.comparingDouble(n->{
   var shop=District.SHOPS.get(Delivery.ORDERS.get(n).store());return p.squaredDistanceTo(Vec3d.ofCenter(shop.pos()));
  }));
  Set<Integer> stores=new HashSet<>();List<Integer> out=new ArrayList<>();
  for(int i:selected){if(stores.add(Delivery.ORDERS.get(i).store()))out.add(i);if(out.size()==3)break;}
  return out;
 }
 void show(ServerPlayerEntity p,boolean open,int page,String msg){
  if(!ServerPlayNetworking.canSend(p,Gmr.Mobile.ID))return;
  var list=new ArrayList<Contact>();var akim=g.akim();
  if(!g.chapter.hideAkim())list.add(new Contact("akim","Аким",akim.getX(),akim.getZ()));
  if(g.s.stage.ordinal()>=Story.Stage.FRIENDS.ordinal()){
   for(int i=0;i<Math.min(5,g.s.arc.friend+1);i++){
    var pos=Chapter.FRIEND[i];list.add(new Contact("crew"+i,Arc.CAST[i],pos.getX(),pos.getZ()));
   }
  }
  list.add(new Contact("market","Продавщица",-287,546));
  list.add(new Contact("order","Диспетчер",-522,64));
  for(var q:g.players())if(q!=p&&g.here(q)&&list.size()<14)list.add(new Contact(g.id(q),q.getName().getString(),q.getBlockX(),q.getBlockZ()));
  var a=account(p);
  var v=new View(open,page,g.s.balance(g.id(p)),a.completed,a.revenue,a.member,goal(p),
   a.member&&a.job()==null?offers.computeIfAbsent(g.id(p),key->choose(p)):List.of(),list,a.messages,g.cycles.mask(p),g.chapter.jobOpen(),g.chapter.shift(p).working,g.chapter.loaded(p),g.chapter.shift(p).loads,g.chapter.shift(p).paid,a.rented,msg,g.autos.info(p));
  ServerPlayNetworking.send(p,new Gmr.Mobile(Game.JSON.toJson(v)));
 }
 boolean available(ServerPlayerEntity p){return g.here(p)&&g.s.line<0&&!g.encounters.down(p)&&!g.district.open.containsKey(p.getUuid());}
 void action(ServerPlayerEntity p,String cmd){
  if(!available(p)||cmd==null||cmd.length()>225)return;
  String id=g.id(p);var a=account(p);
  if(cmd.startsWith("skill ")){g.skills.action(p,cmd);return;}
  if(cmd.equals("sense")){g.chapter.sense(p);return;}
  if(cmd.length()==6&&cmd.startsWith("ride ")){g.cycles.mount(p,cmd.charAt(5)-'0');return;}
  int tick=g.tick;if(tick<sent.getOrDefault(id,0))return;sent.put(id,tick+3);
  if(cmd.startsWith("auto ")){g.autos.action(p,cmd.substring(5));return;}
  if((cmd.startsWith("take ")||cmd.equals("site"))&&g.autos.info(p).fare()!=null){show(p,true,14,"Сначала заверши рейс");return;}
  String[] args=cmd.split(" ",3);
  String reply="";int page=4;
  switch(args[0]){
   case "open"->{welcome(p);page=0;offers.remove(id);}
   case "site"->{page=9;reply=g.chapter.job(p);}
   case "join"->{
    if(a.join()){a.note("Диспетчер","Форма и термокороб выданы. Выбери заказ, забери пакет у продавца и передай его клиенту у подъезда.");}
   }
   case "leave"->{
    if(!a.leave())return;
    offers.remove(id);a.note("Диспетчер","Смена закрыта. Твои деньги на счёте. Возвращайся, когда захочешь.");
    reply="Смена завершена";
   }
   case "rent"->{
    if(a.job()==null||!a.member)return;
    g.cycles.rent(p,a);show(p,false,-1,"");return;
   }
   case "refresh"->{offers.remove(id);}
   case "take"->{
    if(args.length!=2)return;
    int n;try{n=Integer.parseInt(args[1]);}catch(NumberFormatException e){return;}
    if(!offers.getOrDefault(id,List.of()).contains(n)||!a.accept(n))return;
    offers.remove(id);var shop=District.SHOPS.get(a.job().store());
    a.note("Диспетчер",shop.name()+" · "+product(n)+". Забери заказ у продавца. Получатель ждёт по адресу "+a.job().address()+".");
    reply="Заказ принят";page=1;
   }
   case "cancel"->{if(a.job()==null)return;drop(id);a.cancel();removeParcel(p);offers.remove(id);reply="Заказ отменён";}
   case "sms"->{
    if(args.length!=3)return;
    String body=args[2].replaceAll("[\\p{Cntrl}§]","").trim();
    if(body.isEmpty()||body.length()>110)return;
    sent.put(id,tick+26);page=3;String recipient=args[1];
    if(recipient.matches("crew[0-4]")&&g.s.stage.ordinal()>=Story.Stage.FRIENDS.ordinal()){
     int i=recipient.charAt(4)-48;
     if(i>g.s.arc.friend)return;
     String name=Arc.CAST[i];a.note("Вы → "+name,body);
     a.note(name,g.s.stage==Story.Stage.FRIENDS&&g.s.arc.friend==i?g.s.objective():new String[]{"Я у ворот. Слышал, как они угрожают мелким.","Не забывай про ритм. Видишь паузу, действуй.","На поле держись рядом.","Аптечку взял, выход к дороге свободен.","Запись в надёжном месте."}[i]);
    }else if(recipient.equals("akim")){
     a.note("Вы → Аким",body);a.note("Аким",g.s.stage==Story.Stage.GASSIA?"Осваивайся. Выполняй просьбы местных, заслужишь респект.":g.s.objective());
    }else if(recipient.equals("market")){
     a.note("Вы → Продавщица",body);a.note("Продавщица","На рынке ищи красную вывеску «Продукты». Вход со стороны вещевых рядов.");
    }else if(recipient.equals("order")){
     a.note("Вы → Диспетчер",body);a.note("Диспетчер",a.job()==null?"Смена открыта. Заявки в разделе «Курьер».":"Твоя точка — "+goal(p).label()+". За доставку "+a.job().fee()+" ₽.");
    }else{
     var target=g.players().stream().filter(q->q!=p&&g.id(q).equals(recipient)&&g.here(q)).findFirst().orElse(null);
     if(target==null){show(p,true,2,"Игрок не в сети");return;}
     a.note("Вы → "+target.getName().getString(),body);account(target).note(p.getName().getString(),body);
     target.sendMessage(Text.literal("§bСМС · "+p.getName().getString()+"   §f[V]"),true);
     show(target,false,-1,"Новое сообщение");
    }
   }
   default->{return;}
  }
  g.save();show(p,true,page,reply);if(cmd.equals("join")||cmd.equals("leave"))g.syncAll();else g.sync(p);
 }
 boolean pickup(ServerPlayerEntity p,int store){
  var a=account(p);
  if(!available(p)||a.job()==null||a.job().store()!=store||a.picked)return false;
  if(!g.close(p,District.SHOPS.get(store).pos(),5.3))return false;
  if(!a.pickup(store))return false;
  Lines.say(g,Vec3d.ofCenter(District.SHOPS.get(store).pos()),"Продавец",store%2==0?"Заказ собран, держи. Адрес в телефоне.":"Заказ готов. Хорошей дороги!",false);
  supply(p,PARCEL,"Заказ · "+a.job().address());
  a.note("Клиент","Я у подъезда. Адрес — "+a.job().address()+".");g.save();g.sync(p);show(p,false,-1,"");
  g.msg(p,"Заказ получен. Неси по адресу "+a.job().address()+" · "+a.job().fee()+" ₽.");return true;
 }
 void drop(String key){Actor c=customers.remove(key);if(c!=null)c.discard();}
 void hand(ServerPlayerEntity p,Actor a){
  String key=g.id(p);var user=account(p);var job=user.job();
  if(customers.get(key)!=a){g.msg(p,"Этот заказ у другого курьера.");return;}
  if(job==null||!available(p)||!user.picked||!p.canSee(a)||!g.close(p,new BlockPos(job.x(),job.y(),job.z()),4.7))return;
  int fee=user.finish(user.order);if(fee<=0)return;
  Lines.say(g,a,"Клиент",a.getId()%2==0?"Спасибо! Отличного вечера!":"Оставь пакет здесь. Спасибо, что так быстро!");
  int base=fee;fee=g.s.credit(key,fee);user.revenue+=fee-base;g.skills.award(p,35);drop(key);removeParcel(p);offers.remove(key);
  
  user.note("Диспетчер","Доставка завершена. "+job.meters()+" м · +"+fee+" ₽.");
  g.save();g.msg(p,"§aДоставлено · +"+fee+" ₽. §fБаланс "+g.s.balance(key)+" ₽.");g.syncAll();show(p,false,-1,"");
 }
 void clear(){for(var c:customers.values())c.discard();customers.clear();offers.clear();sent.clear();}
 void tick(){
  if(g.tick%10!=0)return;
  for(var key:new ArrayList<>(customers.keySet()))if(g.players().stream().noneMatch(p->key.equals(g.id(p))&&g.here(p)))drop(key);
  for(var p:g.players()){
   String id=g.id(p);var a=account(p);var job=a.job();
   if(!g.here(p)||job==null||!a.picked){drop(id);continue;}
   var pos=new BlockPos(job.x(),job.y(),job.z());
   if(!g.close(p,pos,65)||!g.w.isChunkLoaded(pos)){drop(id);continue;}
   Actor c=customers.get(id);
   if(c==null||c.isRemoved()){
    c=Gmr.spawn(g.w,40+a.order%30,job.x()+.5,job.y(),job.z()+.5);
    if(c==null)continue;
    customers.put(id,c);c.customer=true;c.setAiDisabled(true);
    c.setCustomName(Text.literal("Заказчик · "+p.getName().getString()));c.setCustomNameVisible(true);
   }
   c.face(p.getX()-c.getX(),p.getZ()-c.getZ());
  }
 }
}
