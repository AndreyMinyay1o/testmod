package ru.gmr;
import java.util.*;

public final class SkillBook {
 public int xp,mask,damageRemainder=5;
 public int[] bars={-1,-1,-1},ranks=new int[7];
 public long[] ends=new long[30];
 public long gate;
 public static final String[] PATH={"Напор","Манёвр","Улица","Бонусы"};

 public static final int[] PARENT={-1,0,0,1,2,3,4,5,6,7};
 public static final String[] PASSIVE={"Авторитет","Быстрый шаг","Тяжёлые руки","Деловая хватка","Выносливость","Ритм","Практика"};
 public static final String[] TRAIT={"+5% респекта за победы и дела группы.","+2% к скорости ходьбы.","+10% к силе ударов и приёмов.","+5% за работу и вторсырьё.","−2% входящего урона в драке.","−3% времени отката приёмов.","+4% получаемого опыта."};
 public static final String[] NAMES={"Двойка","Подсечка","Плечо","Встречный","Разворот","Второй темп","Таран","Бетон","Форсаж","Последний звонок","Отскок","Фальстарт","Наскок","Обманка","Вираж","Финишная прямая","Отбой","Догони","Тяжёлый шаг","Чёрный лёд","Плевок","Стеклянный дождь","Заслон","Рикошет","Глухой блок","Зажим","Размен","Зеркало","Отсечка","Пустой двор"};
 static final String[] HINT={
 "Два быстрых удара. Держи цель рядом до второго.","Сбей темп и задержи соперника на месте.","Оттолкни соперника ударом плеча.","Парируй следующий удар за 1 с и ответь автоматически.","Задень всех врагов в радиусе четырёх блоков.","После паузы нанеси усиленный удар, если цель рядом.","Рывок вперёд. Сбей с ног всех на своём пути.","Сломай блок и сорви подготовку приёма.","На 5 с обычные удары проходят чаще.","Удар по кругу. Двойной урон по раненым.",
 "Отпрыгни назад и выйди из окружения.","Ускорься вперёд и на миг избегай ударов.","Подпрыгни и обрушь удар на точку приземления.","Шаг влево и отмена замаха цели.","Рывок вправо с ударом на выходе.","Четыре секунды ускоренного бега.","Оттолкни толпу, сам отступи назад.","Рывок к выбранному сопернику с короткой защитой.","Удар по земле. Задержи врагов вблизи.","Ледяное кольцо на 4 с. Замедляет входящих врагов.",
 "На время сбей прицел соперника и прерви замах.","Брось бутылку в отмеченную точку. Осколки ранят ещё три раза.","Снизь урон по команде рядом на 4 с.","Удар переходит на двух соседних противников.","Закройся на 2 с. Удары наносят четверть урона.","Перекрой движение цели и подтяни её к себе.","Прими ослабленный удар и верни часть урона.","Повтори особый приём врага против него самого.","На 5 с запрети цели применять способности.","Мощная волна рассеивает толпу и прерывает все замахи."};
 public static final int[] SECS={5,7,6,9,10,7,11,12,17,22,4,7,9,7,7,12,12,9,14,21,6,11,16,12,12,10,14,16,15,23};
 public record View(int xp,int mask,int[] bars,int[] ranks,int[] rest,int points,boolean fighting){}
 public static boolean valid(int i){return i>=0&&i<30;}
 public static boolean has(int mask,int i){return valid(i)&&(mask&(1<<i))!=0;}
 public static boolean open(int mask,int i){
  if(!valid(i))return false;
  int root=i/10*10,j=i%10;
  return j==0||has(mask,root+PARENT[j])&&(j!=9||has(mask,root+8));
 }
 public int free(int level){return Math.max(0,level-Integer.bitCount(mask)-Arrays.stream(ranks).sum());}
 public boolean learn(int i,int level){
  if(free(level)<1)return false;
  if(i>=30&&i<37&&ranks[i-30]<10){ranks[i-30]++;return true;}
  if(!open(mask,i)||has(mask,i))return false;
  mask|=1<<i;
  for(int j=0;j<3;j++)if(bars[j]<0){bars[j]=i;break;}
  return true;
 }
 public boolean bind(int i,int slot){
  if(!has(mask,i)||slot<0||slot>=3)return false;
  for(int j=0;j<3;j++)if(bars[j]==i)bars[j]=bars[slot];
  bars[slot]=i;return true;
 }
 int seconds(int i){return (int)Math.ceil(SECS[i]*(1-.03*ranks[5]));}
 void used(int i,long now){gate=now+12;ends[i]=now+Math.round(20*SECS[i]*(1-.03*ranks[5]));}
 public View view(int level,long now,boolean combat){
  int[] rest=new int[3];
  for(int j=0;j<3;j++)if(valid(bars[j]))rest[j]=(int)Math.max(0,(ends[bars[j]]-now+19)/20);
  return new View(xp,mask,bars,ranks,rest,free(level),combat);
 }
}
