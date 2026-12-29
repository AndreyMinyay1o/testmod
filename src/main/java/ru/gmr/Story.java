package ru.gmr;
import java.util.*;
import com.google.gson.Gson;

public final class Story {
 public enum Stage { INTRO, SHOP, SEARCH, BUY, DELIVER, SCHOOL, FIGHT, RETURN, PARKING, WALK, TRAIN, AFTER, EARN, REUNION, BIKE, ISLAND, FOUND, ESCAPE, BRING, DUEL, LESSON, SQUARE, TEAM, PRAISE, DONE, PUMP,GATE,FRIENDS,RALLY,RUMBLE,EVAC,LOSS,WORK,COACH,BOX,LEADS,RIVAL,BOUT,NEXT,FINALE,BEACH,TALE,SEARCH_WATER,ASSEMBLE,REVEAL,GASSIA }
 public Map<String,SkillBook> skills=new HashMap<>();
 public SkillBook book(String user){return skills.computeIfAbsent(user,k->new SkillBook());}
 // A rank adds 1/20 of a reward. Only a payout advances the fractional balance.
 public int repRemainder=10,lastSchool=10;
 private int repUnits(int amount){
  int rank=skills.values().stream().mapToInt(b->b.ranks[0]).max().orElse(0);
  return amount*(20+rank)+repRemainder;
 }
 public int prestige(int amount){return repUnits(amount)/20;}
 public int grantRespect(int amount){
  int units=repUnits(amount),delta=Math.min(100-respect,units/20);
  repRemainder=units%20;respect+=delta;return delta;
 }
 public int earnXP(String user,int amount){
  if(amount<=0||strength(user)>=100)return 0;
  return exactXP(user,(int)Math.round(amount*(1+.04*book(user).ranks[6])));
 }
 int exactXP(String user,int amount){
  if(amount<=0||strength(user)>=100)return 0;
  var b=book(user);int gain=Math.min((100-strength(user))*100-b.xp,amount);
  b.xp+=gain;power.put(user,strength(user)+b.xp/100);b.xp%=100;return gain;
 }
 public int punch(String user){
  var b=book(user);
  int units=(1+Math.min(strength(user),24)/4)*(10+b.ranks[2])+b.damageRemainder;
  b.damageRemainder=units%10;
  return units/10;
 }
 public int favor=-1,leg,left;
 public Map<Integer,Long> favorAt=new HashMap<>();
 public Arc arc=new Arc();
 public boolean late(){return stage.ordinal()>=Stage.PUMP.ordinal();}
 public Stage stage=Stage.INTRO;
 public int bins=0, respect=-50, defeated=0, walk=0, line=-1, serial=0;
 public int[] hp={14,14,14,14};
 public String leader="";
 public Map<String,Integer> garage=new HashMap<>();
 public Map<String,Integer> power=new HashMap<>();
 public Map<String,Long> cooldown=new HashMap<>();
 public Set<String> received=new HashSet<>();
 public static final long WAIT=1_200_000L;
 public StreetRules street=new StreetRules();
 public int autoMask,taxiTrips,taxiRevenue;
 public Delivery phone=new Delivery();
 public int cleanup=0;
 public Set<Long> mastered=new HashSet<>();
 public int mood(){return respect<=-45?0:respect<0?1:respect<35?2:3;}
 public int money(){return stage==Stage.SEARCH||stage==Stage.BUY?Integer.bitCount(bins)*20:0;}
 public Map<String,Integer> wallets=new HashMap<>();
 public Map<String,Long> recycling=new HashMap<>();
 public Map<String,List<Integer>> parcels=new HashMap<>();
 public int sharedMask(){int bits=0;for(int mask:garage.values())bits|=mask;return bits;}
 // Fold old ledgers once, retaining each established player's original lunch bonus.
 void consolidate(){
  if(wallets.containsKey("@team"))return;
  long total=wallets.values().stream().mapToLong(i->i).sum();
  if(stage.ordinal()>=Stage.SCHOOL.ordinal())total+=180L*Math.max(0,wallets.size()-1);
  wallets.clear();wallets.put("@team",(int)Math.clamp(total,-180L,999_999_000L));
 }
 public int balance(String user){consolidate();return wallets.get("@team")+(stage.ordinal()>=Stage.SCHOOL.ordinal()?180:0);}
 public static final int GOAL=2000;
 public int teamEarned=0;
 public boolean freeTime(){return stage.ordinal()>=Stage.EARN.ordinal();}
 public void grant(String user,int amount){
  consolidate();if(amount>0)wallets.put("@team",(int)Math.min(999_999_000L,(long)wallets.get("@team")+amount));
 }
 public int credit(String user,int count){
  if(count<=0)return 0;
  count=(int)Math.round(count*(1+.05*book(user).ranks[3]));
  grant(user,count);
  if(stage==Stage.WORK){arc.earned=(int)Math.min(5000L,(long)arc.earned+count);if(arc.earned==5000)stage=Stage.COACH;}
  if(stage==Stage.EARN){
   teamEarned=(int)Math.min(GOAL,(long)teamEarned+count);
   if(teamEarned==GOAL)stage=Stage.REUNION;
  }return count;
 }
 public boolean spend(String user,int price){
  if(price<=0||balance(user)<price)return false;
  wallets.merge("@team",-price,Integer::sum);return true;
 }
 public long recycle(String user,int bin,long now){
  if(stage.ordinal()<Stage.SCHOOL.ordinal()||bin<0||bin>=5)return -1;
  String key=user+"#"+bin;long delay=recycling.getOrDefault(key,0L)-now;
  if(delay>0)return delay;
  recycling.put(key,now+120000L);credit(user,90);return 0;
 }
 public int strength(String id){return power.getOrDefault(id,0);}
 public boolean search(int i){
  if(stage!=Stage.SEARCH || i<0 || i>=5 || (bins & 1<<i)!=0)return false;
  bins|=1<<i;
  if(bins==31)stage=Stage.BUY;
  return true;
 }
 public long remaining(String id,long machine,long now){return Math.max(0,cooldown.getOrDefault(id+":"+machine,0L)-now);}
 public boolean train(String id,long machine,long now){
  if(stage.ordinal()<Stage.TRAIN.ordinal() || remaining(id,machine,now)>0||strength(id)>=100&&stage!=Stage.TRAIN)return false;
  cooldown.put(id+":"+machine,now+WAIT);
  earnXP(id,65);
  mastered.add(machine);
  if(stage==Stage.TRAIN)stage=Stage.AFTER;
  return true;
 }
 public boolean hit(int n,int amount){
  if(stage!=Stage.FIGHT || n<0||n>=4||hp[n]==0||amount<=0)return false;
  hp[n]=Math.max(0,hp[n]-amount);
  if(hp[n]==0)defeated|=1<<n;
  if(defeated==15){lastSchool=grantRespect(10);stage=Stage.RETURN;}
  return true;
 }
 // Chapter 2 persists quest state independently of temporary world entities.
 public boolean bagIssued,completed,arrivedByBike,resting,helped,backedUp;
 public int awarded=0,round=1,blows=0;
 public int[] rivals={60,60,60};
 public String bearer="",trainee="";
 public static final int PRIZE=15;
 public void resume(){
  if(line>=0&&line>=script().length){line=-1;leader="";serial++;}
  if(stage==Stage.DONE&&completed){stage=arc.ready(this);line=-1;leader="";serial++;}
  if(stage==Stage.DONE&&!completed){stage=Stage.REUNION;line=-1;leader="";serial++;}
 }
 public boolean hasCity(){return garage.values().stream().anyMatch(mask->Rides.owns(mask,0));}
 public boolean readyBike(){
  if(stage!=Stage.BIKE||!hasCity())return false;
  stage=Stage.ISLAND;return true;
 }
 public boolean takeBag(String owner){
  if(stage!=Stage.ISLAND||!arrivedByBike||line>=0)return false;
  bagIssued=false;bearer=owner;stage=Stage.FOUND;return talk(owner);
 }
 public boolean loseBag(){
  if(stage!=Stage.ESCAPE&&stage!=Stage.BRING)return false;
  bearer="";stage=Stage.ISLAND;return true;
 }
 public boolean getAway(String owner,double fromPark,double gap){
  if(stage!=Stage.ESCAPE||!owner.equals(bearer)||fromPark<52||gap<16)return false;
  stage=Stage.BRING;return true;
 }
 public int required(){return round==3?3:1;}
 public boolean coachHit(String owner,long now){
  if(stage!=Stage.DUEL||resting||!owner.equals(trainee)||street.down(owner,now))return false;
  blows++;
  if(blows==required()){
   resting=true;
   street.downUntil.put(owner,now+StreetRules.REST);
   street.safeUntil.put(owner,now+StreetRules.REST+2000);
  }
  return true;
 }
 public boolean resumeRound(long now){
  if(stage!=Stage.DUEL||!resting||street.down(trainee,now))return false;
  resting=false;blows=0;
  if(round==3)stage=Stage.LESSON;else round++;
  return true;
 }
 public int beaten(){int n=0;for(int hp:rivals)if(hp==0)n++;return n;}
 public int jointHit(int index,int power,boolean ally){
  if(stage!=Stage.TEAM||index<0||index>=3||rivals[index]<=0)return 0;
  int hp=rivals[index];
  // Akim breaks the guard for a novice. Both partners must participate.
  int guard=ally?(helped?0:30):(backedUp?0:1);
  int loss=ally?9:Math.max(3,StreetRules.strike(power));
  rivals[index]=Math.max(Math.min(hp,guard),hp-loss);
  if(hp>rivals[index]){if(ally)backedUp=true;else helped=true;}
  if(beaten()==3&&helped&&backedUp)stage=Stage.PRAISE;
  return hp-rivals[index];
 }
 public boolean talk(String player){
  if(line>=0||script().length==0)return false;
  leader=player;line=0;serial++;return true;
 }
 public boolean next(String player,int token){
  if(line<0||token!=serial||!leader.equals(player))return false;
  serial++;
  if(++line>=script().length){
   if(stage==Stage.BRING){trainee=leader;bearer="";}
   if(stage==Stage.PRAISE&&!completed){awarded=grantRespect(PRIZE);completed=true;}
   if(late())stage=arc.advance(this,player);else stage=switch(stage){
    case INTRO -> Stage.SHOP;
    case SHOP -> Stage.SEARCH;
    case BUY -> Stage.DELIVER;
    case DELIVER -> Stage.SCHOOL;
    case SCHOOL -> Stage.FIGHT;
    case RETURN -> Stage.PARKING;
    case PARKING -> Stage.WALK;
    case AFTER -> Stage.EARN;
    case REUNION -> hasCity()?Stage.ISLAND:Stage.BIKE;
    case FOUND -> Stage.ESCAPE;
    case BRING -> Stage.DUEL;
    case LESSON -> Stage.SQUARE;
    case SQUARE -> Stage.TEAM;
    case PRAISE -> arc.ready(this);
    default -> stage;
   };
   leader="";line=-1;
  }
  return true;
 }
 public String objective(){return switch(stage){
  case INTRO->"Подойди к Акиму у спавна";
  case SHOP->"Рынок на Игнатова · зайди в «Продукты»";
  case SEARCH->"Обыщи мусорки у рынка  "+Integer.bitCount(bins)+"/5";
  case BUY->"Заплати продавщице 100 ₽ за обед";
  case DELIVER->"Отнеси обед Акиму на спавн";
  case SCHOOL->"Поговори с ребятами на поле 69-й";
  case FIGHT->"Победи в спарринге  "+Integer.bitCount(defeated)+"/4";
  case RETURN->"Вернись к Акиму · +"+lastSchool+" респекта";
  case PARKING->"Найди Акима на парковке «Ленты»";
  case WALK->"Иди за Акимом до зала";
  case TRAIN->"Зайди в зал и нажми ПКМ по тренажёру";
  case AFTER->"Расскажи Акиму у входа о тренировке";
  case EARN->"Заработайте вместе  "+teamEarned+" / 2 000 ₽";
  case REUNION->"Найди Акима у крыльца 69-й";
  case BIKE->"Купи велосипед «Сити» за 2 000 ₽";
  case ISLAND->arrivedByBike?"Забери сумку на острове · ПКМ":"На велосипеде до Солнечного острова";
  case FOUND->"Сумку заметили!";
  case ESCAPE->"Оторвись от погони с сумкой";
  case BRING->"Верни сумку Акиму у 69-й";
  case DUEL->"Спарринг с Акимом  "+round+"/3 · "+(resting?"перерыв":"удары "+blows+"/"+required());
  case LESSON->"Выслушай Акима после спарринга";
  case SQUARE->"Найди Акима в сквере Пограничников";
  case TEAM->"Помоги Акиму в сквере  "+beaten()+"/3";
  case PRAISE->"Поговори с Акимом у памятника";
  case DONE->"Две главы пройдены · свободная игра";
  default->arc.objective(this);
 };}
 public String[] script(){return switch(stage){
  case INTRO -> new String[]{"Аким|Эй, иди сюда! Да, я тебе. Ты тут впервые?","Вы|А что, так заметно?","Аким|Привет, ты попал на Гидрострой. Поздравляю! Или соболезную. Пока не решил.","Аким|Отсюда ты теперь не выберешься. Осталось только выжить.","Аким|Хочешь, чтобы я помог? Сходи на рынок на Игнатова. В «Продуктах» возьми мне обед. Я тут подожду."};
  case SHOP -> new String[]{"Вы|Здравствуйте. У вас есть что-нибудь поесть?","Продавщица|Горячий пирожок и чай. С тебя сто рублей.","Вы|А если денег вообще нет? Мне для Акима...","Продавщица|Аким опять за своё?! Иди отсюда. Как будут деньги, так и приходи.","Вы|Ладно. Проверю пять мусорок вокруг рынка. Вдруг повезёт."};
  case BUY -> new String[]{"Вы|Вот сотня. Теперь можно пирожок с чаем?","Продавщица|Ну, другое дело. Держи пакет. Акиму скажи, что в долг больше не даю."};
  case DELIVER -> new String[]{"Вы|Твой обед. За ним пришлось побегать.","Аким|О, горячий ещё! Спасибо. С голоду теперь точно не помру.","Аким|Слушай, на ГМР без респекта никуда. У тебя его пока минус пятьдесят.","Аким|Держи палку. Без неё тебе этих четверых на стадионе 69-й не одолеть. Спарринг до сдачи. Потом вернёшь."};
  case SCHOOL -> new String[]{"Школьник с 69-й|Эй, а ты вообще откуда? Чего на нашем поле забыл?","Вы|Я не местный. Аким сказал, что с вами можно проверить свои силы.","Школьник с 69-й|Не местный, а уже на наше поле заявился? Ну давай, покажи, на что способен!","Вы|Ладно. До сдачи."};
  case RETURN -> new String[]{"Аким|Всех четверых одолел? Красава. Давай палку обратно, я её тебе на один раз давал.","Аким|Есть у тебя шанс выжить на Гидрострое. Десять очков респекта ты точно заработал.","Аким|Можешь пока осмотреться. Буду ждать на парковке «Ленты», со стороны зала."};
  case PARKING -> new String[]{"Аким|Нашёл меня! Слушай, скажу как есть. Ты пока хлюпик для этого района.","Вы|Я вообще-то только что выиграл спарринг.","Аким|С моей палкой! А сам пока слабоват. Чтобы отбиться от местных, нужен двадцать четвёртый уровень. Идём в Дом физкультурника."};
  case AFTER -> new String[]{"Вы|Готово. Кажется, завтра я рук не подниму.","Аким|Вот теперь ты хоть чуть-чуть готов к этому месту. Добро пожаловать на Гидрострой!","Аким|Тренажёры дают опыт. За каждый уровень выбирай навык. Открой дерево на английскую К. На одном тренажёре отдыхай двадцать минут.","Аким|А теперь попробуй сам заработать две тысячи рублей. Заказы есть в телефоне. Можешь работать с напарником, заработок считаем вместе.","Аким|Как наберёте две тысячи, найди меня у крыльца 69-й. Тратить деньги по пути можно."};
  case REUNION -> new String[]{"Вы|Две тысячи заработали. Что дальше?",
   "Аким|Я вчера на Солнечном острове сумку оставил. Чёрная, с рыжей молнией. Ищи у белого края асфальтовой дорожки.",
   hasCity()?"Аким|«Сити» у вас уже есть. Доставай его через гараж в телефоне.":"Аким|На Мачуги есть «Велодвор». Возьми там «Сити» за две тысячи. Заодно колёса свои появятся.",
   "Аким|Съезди на остров, забери сумку и привези сюда. Точку я тебе в GPS кинул."};
  case FOUND -> new String[]{"Быдло ГМР|Слышь! А сумку ты куда понёс? Давай сюда!","Вы|Аким за ней прислал. Это его вещи.","Быдло ГМР|Ну так пусть сам приходит. Пацаны, держи его!"};
  case BRING -> new String[]{"Вы|Вот твоя сумка. На острове её чуть не отжали. Еле оторвался.",
   "Аким|Всё на месте. Спасибо! А чего такой запыхавшийся?",
   "Вы|Трое за мной гнались. Хорошо хоть велосипед был.",
   "Аким|Слушай, давай три спарринга со мной. Чтобы в следующий раз ты мог за себя постоять. Вставай напротив, начнём."};
  case LESSON -> new String[]{"Аким|Уже пойдёт! Первые два раза ты с одного удара лёг. А в третьем аж три выдержал.",
   "Вы|Можно теперь просто посидеть?",
   "Аким|Пока шли раунды, мне написали. В сквере Пограничников ребята к прохожим цепляются.",
   "Аким|В этот раз идём вместе. Встретимся у памятника, со стороны главной дорожки."};
  case SQUARE -> new String[]{"Аким|Видишь тех троих? Люди уже по газону обходят, чтобы мимо них не идти.",
   "Аким|Парни, дайте людям пройти.",
   "Быдло ГМР|О, защитники пришли. Ну подходите оба!",
   "Аким|Я с тобой. Один другого прикрываем!"};
  case PRAISE -> new String[]{"Аким|Вот теперь другое дело! Помог мне, да и людям наконец пройти можно.",
   "Вы|Получше, чем тогда на острове?",
   "Аким|Ещё как. Красавчик! За такое на Гидрострое респект. Так держать!",
   "Аким|У меня к тебе дело посерьёзнее. Добери пятнадцатый уровень и подходи к семидесятой. Если уже набрал, сразу дуй туда.",
   "Аким|Там есть одно поле. Я всё собирался тебе про него рассказать. Лучше на месте."};
  default -> late()?arc.script(this):new String[0];
 };}
}
