package ru.gmr;
import java.io.*;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.registry.Registries;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.state.property.Property;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;

// An exact-state diff. Process loaded chunks only. Never replace a different block or any block entity.
final class MapFix {
 record Edit(BlockPos pos,BlockState before,BlockState after){}
 final Map<ChunkPos,List<Edit>> pending=new LinkedHashMap<>();
 static <T extends Comparable<T>> BlockState property(BlockState s,Property<T> key,String value){
  return s.with(key,key.parse(value).orElseThrow());
 }
 static BlockState decode(String text){
  int i=text.indexOf('[');
  Identifier key=Identifier.of(i<0?text:text.substring(0,i));
  if(!Registries.BLOCK.containsId(key))throw new IllegalArgumentException(text);
  BlockState s=Registries.BLOCK.get(key).getDefaultState();
  if(i>=0)for(String assignment:text.substring(i+1,text.length()-1).split(",")){
   var a=assignment.split("=");
   s=property(s,s.getBlock().getStateManager().getProperty(a[0]),a[1]);
  }
  return s;
 }
 MapFix()throws IOException {
  Map<String,BlockState> states=new HashMap<>();
  for(String file:List.of("/upgrade.tsv","/crossings.tsv","/district.tsv"))try(var r=new BufferedReader(new InputStreamReader(MapFix.class.getResourceAsStream(file),java.nio.charset.StandardCharsets.UTF_8))){
   String t;
   while((t=r.readLine())!=null){
    var a=t.split("\t");
    BlockPos pos=new BlockPos(Integer.parseInt(a[0]),Integer.parseInt(a[1]),Integer.parseInt(a[2]));
    var e=new Edit(pos,states.computeIfAbsent(a[3],MapFix::decode),states.computeIfAbsent(a[4],MapFix::decode));
    pending.computeIfAbsent(new ChunkPos(pos),k->new ArrayList<>()).add(e);
   }
  }
 }
 void apply(ServerWorld w,ChunkPos c){
  var jobs=pending.remove(c);if(jobs==null)return;
  for(Edit e:jobs){
   BlockState s=w.getBlockState(e.pos);
   if(s==e.after||s.hasBlockEntity())continue;
   if(s!=e.before&&!((s.getBlock() instanceof net.minecraft.block.PaneBlock||s.getBlock() instanceof net.minecraft.block.DoorBlock)&&s.isOf(e.before.getBlock())))continue;
   if(e.after.getBlock() instanceof net.minecraft.block.SlabBlock && s.isAir()&&w.getBlockState(e.pos.down()).isAir())continue;
   w.setBlockState(e.pos,e.after,Block.NOTIFY_LISTENERS|Block.FORCE_STATE);
  }
 }
 void tick(ServerWorld w){
  // Spawn chunks can precede SERVER_STARTED. Drain nearby loaded chunks first.
  if(pending.isEmpty())return;
  int quota=12;
  for(var p:w.getPlayers()){
   ChunkPos center=p.getChunkPos();
   for(int ring=0;ring<=10;ring++)for(int x=-ring;x<=ring;x++)for(int z=-ring;z<=ring;z++){
    if(Math.max(Math.abs(x),Math.abs(z))!=ring)continue;
    ChunkPos c=new ChunkPos(center.x+x,center.z+z);
    if(!pending.containsKey(c)||!w.isChunkLoaded(c.x,c.z))continue;
    apply(w,c);if(--quota<=0)return;
   }
  }
 }
}
