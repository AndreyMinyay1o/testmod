package ru.gmr;

/** The profile is part of the JAR. Save IDs, registry IDs and packets are shared. */
final class CityView {
 static final boolean ULTRA=CityView.class.getResource("/gmr-distance.bin")!=null;
 static final String LABEL=ULTRA?"Ultra":"Standard";
 static final int CHUNKS=ULTRA?32:16, VEHICLE=ULTRA?544:248, NPC=ULTRA?192:120;
 static final int PARK=ULTRA?320:240, FAR=ULTRA?544:240, GROUP=(FAR+31)/32;
 static float range(float original){
  if(original==122)return ULTRA?352:240;
  if(ULTRA)return original<25?85:original<40?150:Math.min(FAR,original*4.15f);
  return Math.min(FAR,original*1.82f);
 }
}
