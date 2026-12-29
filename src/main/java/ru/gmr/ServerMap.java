package ru.gmr;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.loader.api.FabricLoader;

/** Explicit opt-in via level-name. The common initializer never edits another world. */
public final class ServerMap implements DedicatedServerModInitializer {
 @Override public void onInitializeServer(){
  Path root=FabricLoader.getInstance().getGameDir();
  Path settings=root.resolve("server.properties");
  if(!Slots.regular(settings)||Files.exists(root.resolve(Slots.TEMPLATE),LinkOption.NOFOLLOW_LINKS))return;
  try{
   var options=new Properties();
   try(var in=Files.newInputStream(settings)){options.load(in);}
   if(Slots.TEMPLATE.equals(options.getProperty("level-name"))){
    Slots.install(root,Slots.TEMPLATE);
    System.out.println("[GMR] Embedded server world prepared");
   }
  }catch(IOException e){throw new UncheckedIOException("Не удалось подготовить мир ГМР",e);}
 }
}
