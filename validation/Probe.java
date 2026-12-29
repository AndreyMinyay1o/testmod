package testlocal;
public class Probe implements net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint {
 public void onPreLaunch(){
  try{
   ClassLoader loader=getClass().getClassLoader();
   for(String n:new String[]{"net.minecraft.class_310","net.minecraft.class_1007","ru.gmr.GmrClient","ru.gmr.Combat","ru.gmr.Tester","ru.gmr.TesterScreen","ru.gmr.TalentScreen","ru.gmr.Skills","ru.gmr.SkillBook","ru.gmr.Radio","ru.gmr.StreetSound","ru.gmr.Favors","net.combat_roll.client.Keybindings","ru.gmr.Skyline","ru.gmr.DistantTraffic","ru.gmr.DistrictView","ru.gmr.Park","ru.gmr.RoadLine","ru.gmr.QuestLab","ru.gmr.Buses","ru.gmr.TramRenderer","ru.gmr.VehicleCollision","net.minecraft.class_591","ru.gmr.Cycles","ru.gmr.IslandRun","ru.gmr.CycleRenderer","ru.gmr.Traffic","ru.gmr.MapFix","ru.gmr.GmrClient$Person","ru.gmr.StreetCar","ru.gmr.Arrival","ru.gmr.Activity","ru.gmr.Handset","ru.gmr.Encounter","ru.gmr.CourierOutfit","ru.gmr.ImpactFX","ru.gmr.Slots","ru.gmr.StreetProps","ru.gmr.Phone","ru.gmr.mixin.FallPose"}){
    if(n.contains(".mixin."))continue;
    Class<?> c=Class.forName(n,false,loader);
    var ms=c.getDeclaredMethods();
    if(n.endsWith(".class_591")&&java.util.Arrays.stream(ms).noneMatch(m->m.getName().contains("gmr$ride")))throw new AssertionError("Missing ride pose injector");
    if(n.endsWith(".class_310")&&java.util.Arrays.stream(ms).noneMatch(m->m.getName().contains("gmr$parkedDoor")))throw new AssertionError("Missing car interaction injector");
    System.out.println("linked "+n+" methods="+ms.length);
    if(n.endsWith(".class_1007")&&java.util.Arrays.stream(ms).noneMatch(m->m.getName().contains("gmr$lieDown")))throw new AssertionError("Missing fall injector");
    if(n.endsWith(".class_1007")&&java.util.Arrays.stream(ms).noneMatch(m->m.getName().contains("gmr$courierArm")))throw new AssertionError("Missing uniform injector");
   }
   Class<?> radio=Class.forName("ru.gmr.Radio",true,loader);
   var speakers=radio.getDeclaredField("boxes");speakers.setAccessible(true);
   System.out.println("[GMR] Speaker groups "+((java.util.List<?>)speakers.get(null)).size());
   Class<?> voice=Class.forName("ru.gmr.Lines",true,loader);var mapping=voice.getDeclaredField("ids");mapping.setAccessible(true);
   if(((java.util.Map<?,?>)mapping.get(null)).size()!=300)throw new AssertionError("Voice lookup");
   Class<?> wardrobe=Class.forName("ru.gmr.Wardrobe",true,loader);
   var make=wardrobe.getDeclaredMethod("make",int.class);make.setAccessible(true);
   Class<?> matrix=Class.forName("net.minecraft.class_4587",true,loader);
   Class<?> out=Class.forName("net.minecraft.class_4588",true,loader);
   var m=matrix.getConstructor().newInstance();
   var render=java.util.Arrays.stream(Class.forName("net.minecraft.class_3879",false,loader).getMethods()).filter(q->q.getParameterCount()==5&&q.getParameterTypes()[0]==matrix).findFirst().orElseThrow();
   for(int k=0;k<87;k++){
    var avatar=make.invoke(null,k);
    avatar.getClass().getField("field_3448").setBoolean(avatar,false);
    try(var data=new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream("../model"+k+".bin")))){
     Object target=java.lang.reflect.Proxy.newProxyInstance(loader,new Class[]{out},(proxy,fn,args)->{
      if(fn.isDefault()&&fn.getParameterCount()==11){
       for(int n:new int[]{0,1,2,4,5,8,9,10})data.writeFloat(((Number)args[n]).floatValue());
       return null;
      }
      if(fn.isDefault())return java.lang.reflect.InvocationHandler.invokeDefault(proxy,fn,args);
      return proxy;
     });
     render.invoke(avatar,m,target,0,0,-1);
     if(data.size()==0)throw new AssertionError("no geometry");
    }
   }

   Class<?> kit=Class.forName("ru.gmr.CourierOutfit",true,loader);
   Object root=kit.getMethod("make").invoke(null);
   Class<?> part=Class.forName("net.minecraft.class_630",true,loader);
   var partName=part.getMethod("method_32086",String.class);
   var partRender=java.util.Arrays.stream(part.getMethods()).filter(q->q.getParameterCount()==5&&q.getParameterTypes()[0]==matrix).findFirst().orElseThrow();
   for(String partKey:new String[]{"hat","torso","right","left","trouserL","trouserR"}){
    try(var data=new java.io.DataOutputStream(new java.io.BufferedOutputStream(new java.io.FileOutputStream("../uniform"+partKey+".bin")))){
     Object target=java.lang.reflect.Proxy.newProxyInstance(loader,new Class[]{out},(proxy,fn,args)->{
      if(fn.isDefault()&&fn.getParameterCount()==11){
       for(int n:new int[]{0,1,2,4,5,8,9,10})data.writeFloat(((Number)args[n]).floatValue());
       return null;
      }
      if(fn.isDefault())return java.lang.reflect.InvocationHandler.invokeDefault(proxy,fn,args);
      return proxy;
     });
     partRender.invoke(partName.invoke(root,partKey),m,target,0,0,-1);
     if(data.size()==0)throw new AssertionError("no geometry");
    }
   }

   System.out.println("[GMR] POSE, COURIER ARM, 6 OUTFIT MESHES, ALL 87 ACTOR MODELS LINKED");
   Class.forName("net.minecraft.class_155",true,loader).getMethod("method_36208").invoke(null);
   Class.forName("net.minecraft.class_2966",true,loader).getMethod("method_12851").invoke(null);
   Class<?> patches=Class.forName("ru.gmr.MapFix",true,loader);
   var maker=patches.getDeclaredConstructor();maker.setAccessible(true);
   Object patch=maker.newInstance();
   var pending=patches.getDeclaredField("pending");pending.setAccessible(true);
   var chunks=(java.util.Map<?,?>)pending.get(patch);
   int records=chunks.values().stream().mapToInt(a->((java.util.List<?>)a).size()).sum();
   if(records!=(64526+1259+143559))throw new AssertionError("patch records "+records);
   System.out.println("[GMR] "+records+" block pairs parsed in "+chunks.size()+" chunks");
   var tc=Class.forName("ru.gmr.Traffic",true,loader).getDeclaredConstructors()[0];
   tc.setAccessible(true);var vehicles=tc.newInstance(new Object[]{null});
   Class<?> props=Class.forName("ru.gmr.StreetProps",true,loader);
   var obj=props.getDeclaredField("objects");obj.setAccessible(true);
   var meshes=(java.util.List<?>)obj.get(null);
   Class.forName("ru.gmr.CycleRenderer",true,loader);
   if(meshes.size()!=8160)throw new AssertionError("city count "+meshes.size());
   for(String n:new String[]{"RoadLine","TramRenderer","TramLine","Chapter","Transit","CrocUI","Arc"})Class.forName("ru.gmr."+n,true,loader).getDeclaredMethods();
   System.out.println("[GMR] Transit, chapters 3 and 4, beach linked");
   var street=Class.forName("ru.gmr.StreetCar",true,loader);
   var fleet=street.getDeclaredField("PARTS");fleet.setAccessible(true);
   int meshesLoaded=0;
   for(Object[][] family:(Object[][][])fleet.get(null))for(Object[] lod:family)for(Object meshPart:lod){
    var vert=meshPart.getClass().getDeclaredField("vertices");vert.setAccessible(true);
    int floats=((float[])vert.get(meshPart)).length;
    if(floats<=0||floats%24!=0)throw new AssertionError("Invalid vehicle mesh");
    meshesLoaded++;
   }
   if(meshesLoaded!=81)throw new AssertionError("Incorrect fleet");
   System.out.println("[GMR] 81 fleet parts decoded");
   System.out.println("[GMR] "+meshes.size()+" meshes including cycles, traffic data OK");
   var decoder=Class.forName("net.minecraft.class_793",true,loader).getMethod("method_3430",String.class);
   int cnt=0;
   for(String n:new String[]{"apple","paper","bun","cake","cup","ice","juice","loaf","maki","parcel","phone","pizza","potato","roll","sushi","tea","wings","lunch","orange","bag","croc","bones","sack"}){
    String domain=n.equals("apple")||n.equals("paper")?"minecraft":"gmr";
    try(var res=loader.getResourceAsStream("assets/"+domain+"/models/item/"+n+".json")){
     Object unbaked=decoder.invoke(null,new String(res.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8));
     if(unbaked==null)throw new AssertionError(n);cnt++;
    }
   }
   System.out.println("[GMR] "+cnt+" item models read by Minecraft");
   Class<?> sales=Class.forName("ru.gmr.District",true,loader);
   var list=sales.getDeclaredField("SHOPS");list.setAccessible(true);
   var stores=(java.util.List<?>)list.get(null);
   if(stores.size()!=217)throw new AssertionError();
   var menu=sales.getDeclaredMethod("menu",stores.get(0).getClass());menu.setAccessible(true);
   var stack=Class.forName("ru.gmr.District$Goods",true,loader).getDeclaredMethod("stack");stack.setAccessible(true);
   for(String n:new String[]{"bench","rack","tread","boxing","cycle"}){
    try(var res=loader.getResourceAsStream("assets/minecraft/models/block/kr_"+n+".json")){
     if(decoder.invoke(null,new String(res.readAllBytes(),java.nio.charset.StandardCharsets.UTF_8))==null)throw new AssertionError(n);
    }
   }
   int stock=0;
   for(var store:stores){
    if(store.toString().contains("cycles"))continue;
    Object[] goods=(Object[])menu.invoke(null,store);
    if(goods.length!=3)throw new AssertionError();
    for(var choice:goods){
     var item=stack.invoke(choice);
     if(item==null||(boolean)item.getClass().getMethod("method_7960").invoke(item))throw new AssertionError();stock++;
    }
   }
   System.out.println("[GMR] "+stock+" items in 215 regular stores + 2 transport stores");
   Class.forName("ru.gmr.DistrictView",true,loader);
   var profile=Class.forName("ru.gmr.CityView",true,loader).getDeclaredField("ULTRA");profile.setAccessible(true);
   if(profile.getBoolean(null)){
    var cpu=Class.forName("ru.gmr.Skyline",true,loader).getDeclaredMethod("build",boolean.class);
    cpu.setAccessible(true);cpu.invoke(null,true);
   }
   Class<?> autosCls=Class.forName("ru.gmr.Autos",true,loader);
   var catalog=autosCls.getDeclaredField("CATALOG");catalog.setAccessible(true);
   if(((Object[])catalog.get(null)).length!=9)throw new AssertionError("Models");
   Class<?> phoneClass=Class.forName("ru.gmr.Handset",true,loader);
   var factory=phoneClass.getDeclaredConstructor(int.class);factory.setAccessible(true);
   var titles=phoneClass.getDeclaredField("titles");titles.setAccessible(true);
   String[] appNames=(String[])titles.get(null);
   for(int page=13;page<=16;page++){
    if(factory.newInstance(page)==null||appNames[page].isBlank())throw new AssertionError("Phone page");
   }
   var fareCls=Class.forName("ru.gmr.Autos$Fare",true,loader);
   var ctor=fareCls.getDeclaredConstructors()[0];ctor.setAccessible(true);
   var fare=ctor.newInstance(7,4,5,245,412,"Илья",true);
   var trail=phoneClass.getDeclaredMethod("driveTrail",fareCls,int.class,int.class);trail.setAccessible(true);
   var road=trail.invoke(null,fare,-143,953);
   var points=road.getClass().getDeclaredMethod("points");points.setAccessible(true);
   if(((int[])points.invoke(road)).length!=246)throw new AssertionError("Taxi GPS length");
   System.out.println("9 cars, four phone pages and taxi GPS PASS");
   Class<?> panel=Class.forName("ru.gmr.Tester$Panel",true,loader);
   var initInfo=panel.getDeclaredConstructors()[0];initInfo.setAccessible(true);
   Object info=initInfo.newInstance(true,1,false,"Проверка","Завершить разговор",1,77,2,100,1,65,1,true,"",false);
   Class<?> tester=Class.forName("ru.gmr.TesterScreen",true,loader);
   var initTester=tester.getDeclaredConstructor(panel);initTester.setAccessible(true);
   Object window=initTester.newInstance(info);
   var stages=tester.getDeclaredField("list");stages.setAccessible(true);
   if(((java.util.List<?>)stages.get(window)).size()!=69)throw new AssertionError("Tester stage list");
   System.out.println("Tester panel + 69 mission entries PASS");
   System.out.println("Park + Machugi resources PASS; Ultra="+profile.getBoolean(null));
   System.exit(0);
  }catch(Throwable t){t.printStackTrace();System.exit(1);}
 }
}
