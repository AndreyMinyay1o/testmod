package ru.gmr;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** The map in the archive stays pristine. Only a new save receives its own Anvil files. */
final class Slots {
 static final int COUNT=3;
 static final String TEMPLATE="GMR_Survival";
 static String key(int slot){
  if(slot<1||slot>COUNT)throw new IllegalArgumentException("Номер сохранения");
  return TEMPLATE+"_slot"+slot;
 }
 static boolean regular(Path file){return Files.isRegularFile(file,NOFOLLOW_LINKS);}
 static boolean ready(Path path){
  try{
   return Files.isDirectory(path,NOFOLLOW_LINKS)&&regular(path.resolve("level.dat"))&&regular(path.resolve("gmr-world.txt"))
    &&Files.readString(path.resolve("gmr-world.txt")).strip().equals("gmr1")&&Files.isDirectory(path.resolve("region"),NOFOLLOW_LINKS)
    &&regular(path.resolve("region/r.0.0.mca"))&&regular(path.resolve("resources.zip"));
  }catch(IOException e){return false;}
 }
 static int latest(Path root){
  int best=1;long last=0;
  for(int j=1;j<=COUNT;j++){
   var path=root.resolve(key(j));if(!ready(path))continue;
   try{long ms=Files.getLastModifiedTime(path.resolve("level.dat"),NOFOLLOW_LINKS).toMillis();if(ms>last){best=j;last=ms;}}catch(IOException ignored){}
  }
  return best;
 }
 static synchronized String prepare(Path root,int slot)throws IOException{
  String name=key(slot);
  return install(root,name);
 }
 // Clear by archiving the whole selected world on the same filesystem.
 static synchronized Path archive(Path root,int slot)throws IOException{
  String name=key(slot);
  Path dir=root.resolve(name),lock=dir.resolve("session.lock");
  if(!ready(dir))throw new IOException("Слот пуст, неполон или занят другим миром");
  if(Files.exists(lock,NOFOLLOW_LINKS)){
   if(!regular(lock))throw new IOException("Недопустимый файл блокировки");
   try(var channel=java.nio.channels.FileChannel.open(lock,StandardOpenOption.WRITE,NOFOLLOW_LINKS);
       var guard=channel.tryLock()){
    if(guard==null)throw new IOException("Мир уже открыт");
   }catch(java.nio.channels.OverlappingFileLockException ex){throw new IOException("Мир уже открыт");}
  }
  Path backup=root.resolve("GMR-backups");
  if(!Files.exists(backup,NOFOLLOW_LINKS))Files.createDirectory(backup);
  if(!Files.isDirectory(backup,NOFOLLOW_LINKS))throw new IOException("Проверь папку GMR-backups");
  String stamp=java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS"));
  Path dest=backup.resolve(name+"-"+stamp+"-"+UUID.randomUUID().toString().substring(0,6));
  return Files.move(dir,dest);
 }
 static InputStream resource(String name)throws IOException{
  var in=Slots.class.getResourceAsStream("/gmr-world/"+name);
  if(in==null)throw new IOException("Повреждён мод, отсутствует "+name);
  return in;
 }
 // Replace only our own original v1.2 resource pack. Preserve custom packs and save data.
 static void refreshPack(Path dir)throws IOException{
  Path pack=dir.resolve("resources.zip");
  String previous="2061fdfc75aae8b5ad8144cda99582b9cf3f5fd9038a97001c78b82a67150b01";
  if(!regular(pack)||Files.size(pack)>7_000_000L)return;
  try{
   var digest=java.security.MessageDigest.getInstance("SHA-256");
   if(!HexFormat.of().formatHex(digest.digest(Files.readAllBytes(pack))).equals(previous))return;
   var temp=Files.createTempFile(dir,".gmr-pack-",".zip");
   try(var src=resource("resources.zip")){
    Files.copy(src,temp,StandardCopyOption.REPLACE_EXISTING);
    if(!Files.exists(dir.resolve("resources-1.2.bak"),NOFOLLOW_LINKS))Files.copy(pack,dir.resolve("resources-1.2.bak"));
    try{Files.move(temp,pack,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
    catch(AtomicMoveNotSupportedException unavailable){Files.move(temp,pack,StandardCopyOption.REPLACE_EXISTING);}
   }finally{Files.deleteIfExists(temp);}
  }catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
 }
 static synchronized String install(Path root,String name)throws IOException{
  if(!name.matches("GMR_Survival(_slot[1-3])?"))throw new IOException("Неверное имя мира");
  Files.createDirectories(root);
  Path folder=root.resolve(name);
  if(Files.exists(folder,NOFOLLOW_LINKS)){
   if(!ready(folder))throw new IOException("Слот занят другим или неполным миром");
   refreshPack(folder);return name;
  }
  Path tmp=Files.createTempDirectory(root,".gmr-new-");
  try{
   Files.createDirectory(tmp.resolve("region"));Files.createDirectory(tmp.resolve("data"));
   int regions=0;
   try(var index=new BufferedReader(new InputStreamReader(resource("index.txt"),java.nio.charset.StandardCharsets.UTF_8))){
    java.security.MessageDigest md;
    try{md=java.security.MessageDigest.getInstance("SHA-256");}
    catch(java.security.NoSuchAlgorithmException e){throw new IOException(e);}
    for(String line;(line=index.readLine())!=null;){
     var entry=line.split(" ",2);
     if(entry.length!=2||!entry[1].matches("region/r\\.-?[0-9]+\\.-?[0-9]+\\.mca|level\\.dat|resources\\.zip|icon\\.png|gmr-world\\.txt"))
      throw new IOException("Неверный список регионов");
     String path=entry[1];
     if(path.startsWith("region/"))regions++;
     try(var in=new java.security.DigestInputStream(new BufferedInputStream(resource(path)),md)){
      Files.copy(in,tmp.resolve(path));
     }
     if(!HexFormat.of().formatHex(md.digest()).equals(entry[0]))throw new IOException("Проверь файл мода. Ошибка чтения "+path);
    }
   }
   if(regions!=75||!ready(tmp))throw new IOException("Встроенная карта неполная");
   Files.move(tmp,folder);
   return name;
  }finally{
   if(Files.isDirectory(tmp,NOFOLLOW_LINKS)){
    try(var walk=Files.walk(tmp)){for(var path:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);}
   }
  }
 }
}
