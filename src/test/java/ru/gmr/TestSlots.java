package ru.gmr;
import java.nio.file.*;
import java.util.Comparator;
public class TestSlots{
 public static void main(String[] args)throws Exception{
  var root=Files.createTempDirectory("slot-check-");
  try{
   for(int i=1;i<=Slots.COUNT;i++){
    var dir=root.resolve(Slots.prepare(root,i));assert Slots.ready(dir);
    try(var files=Files.list(dir.resolve("region"))){assert files.count()==75;}
    var src=Path.of("pack/saves/KRD_Circle");
    if(Files.isDirectory(src))try(var all=Files.walk(dir)){
     for(var f:all.filter(Files::isRegularFile).toList())assert Files.mismatch(f,src.resolve(dir.relativize(f)))==-1;
    }
    assert !Files.exists(root.resolve(Slots.TEMPLATE));
    Files.writeString(dir.resolve("region/r.0.0.mca"),"world"+i);
    Files.writeString(dir.resolve("gmr-story.json"),"phase"+i);
    Files.setLastModifiedTime(dir.resolve("level.dat"),java.nio.file.attribute.FileTime.fromMillis(4000*i));
    // Keep a valid slot marker but release the large test payload before the next extraction.
    try(var files=Files.list(dir.resolve("region"))){for(var f:files.toList())if(!f.endsWith("r.0.0.mca"))Files.delete(f);}
   }
   assert Slots.latest(root)==3;
   for(int i=1;i<=3;i++){
    var dir=root.resolve(Slots.prepare(root,i));assert Files.readString(dir.resolve("gmr-story.json")).equals("phase"+i);
    assert Files.readString(dir.resolve("region/r.0.0.mca")).equals("world"+i);
   }
   var v12=Path.of("build/gmr-1.2.0.jar");
   if(Files.isRegularFile(v12)){
    try(var old=new java.util.zip.ZipFile(v12.toFile())){
     var first=root.resolve(Slots.key(1));var live=first.resolve("resources.zip");
     var updated=Files.readAllBytes(live);
     byte[] original;
     try(var in=old.getInputStream(old.getEntry("gmr-world/resources.zip"))){original=in.readAllBytes();}
     assert !java.util.Arrays.equals(original,updated);
     Files.write(live,original);
     Slots.prepare(root,1);Slots.prepare(root,1);
     assert java.util.Arrays.equals(Files.readAllBytes(live),updated);
     assert java.util.Arrays.equals(Files.readAllBytes(first.resolve("resources-1.2.bak")),original);
     assert Files.readString(first.resolve("gmr-story.json")).equals("phase1");
     assert Files.readString(first.resolve("region/r.0.0.mca")).equals("world1");
     System.out.println("OK — v1.2 resources upgraded, backed up, reopening idempotent");
    }
   }
   var third=root.resolve(Slots.key(3));Files.writeString(third.resolve("resources.zip"),"personal");
   Slots.prepare(root,3);
   assert Files.readString(third.resolve("resources.zip")).equals("personal");
   assert !Files.exists(third.resolve("resources-1.2.bak"));
   assert Files.readString(third.resolve("gmr-story.json")).equals("phase3");
   System.out.println("OK — personal resources and story preserved");
   Files.delete(root.resolve(Slots.key(2)).resolve("level.dat"));boolean failed=false;
   try{Slots.prepare(root,2);}catch(java.io.IOException ex){failed=true;}
   assert failed&&Files.readString(root.resolve(Slots.key(2)).resolve("gmr-story.json")).equals("phase2");
   try{Slots.archive(root,2);throw new AssertionError("archived a foreign world");}catch(java.io.IOException expected){}
   try(var channel=java.nio.channels.FileChannel.open(third.resolve("session.lock"),StandardOpenOption.CREATE,StandardOpenOption.WRITE);var lock=channel.lock()){
    try{Slots.archive(root,3);throw new AssertionError("archived an open world");}catch(java.io.IOException expected){}
   }
   var moved=Slots.archive(root,3);assert !Files.exists(third)&&Files.readString(moved.resolve("gmr-story.json")).equals("phase3");
   assert Files.readString(root.resolve(Slots.key(1)).resolve("gmr-story.json")).equals("phase1");
   assert Slots.ready(root.resolve(Slots.prepare(root,3)))&&!Files.exists(third.resolve("gmr-story.json"));
   System.out.println("OK — archive, occupied/locked slot protection and relaunch");
   System.out.println("OK — embedded 75 regions x 3, independent worlds, reopen, newest slot, no overwrite on invalid data");
  }finally{try(var q=Files.walk(root)){for(var p:q.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}
 }
}
