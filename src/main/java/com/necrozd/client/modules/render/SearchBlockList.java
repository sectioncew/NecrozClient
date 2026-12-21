package com.necrozd.client.modules.render;
import com.google.gson.*;import com.necrozd.client.NecrozDLCClient;import com.necrozd.client.storage.ClientStorage;import com.necrozd.client.util.SafeFiles;import net.minecraft.block.Block;import net.minecraft.registry.Registries;import net.minecraft.util.Identifier;import java.io.IOException;import java.nio.file.Files;import java.nio.file.Path;import java.util.*;
/** RAM-resident block list; disk access only during load and explicit commands. */
public final class SearchBlockList{
 private static final Gson G=new GsonBuilder().setPrettyPrinting().create();private static final Path FILE=ClientStorage.root().resolve("data/search_blocks.json");private static final Set<String> IDS=new LinkedHashSet<>();private static final Set<Block> BLOCKS=new HashSet<>();private static boolean loaded;private static int revision;
 private SearchBlockList(){}
 public static synchronized void load(){if(loaded)return;loaded=true;IDS.clear();BLOCKS.clear();if(!Files.isRegularFile(FILE)){defaults(false);return;}try{JsonObject o=JsonParser.parseString(SafeFiles.readLimited(FILE,65536)).getAsJsonObject();JsonArray a=o.getAsJsonArray("blocks");if(a!=null)for(JsonElement e:a)if(e.isJsonPrimitive())add0(e.getAsString());}catch(Exception e){NecrozDLCClient.LOGGER.warn("[necrozd] invalid search block list",e);defaults(false);}revision++;}
 private static void add0(String s){Identifier id=Identifier.tryParse(s);if(id!=null&&Registries.BLOCK.containsId(id)){Block b=Registries.BLOCK.get(id);if(IDS.add(id.toString()))BLOCKS.add(b);}}
 public static synchronized boolean add(String s){ensure();int n=IDS.size();add0(s);if(n==IDS.size())return false;revision++;save();return true;}
 public static synchronized boolean remove(String s){ensure();Identifier id=Identifier.tryParse(s);if(id==null||!IDS.remove(id.toString()))return false;BLOCKS.remove(Registries.BLOCK.get(id));revision++;save();return true;}
 public static synchronized void clear(){ensure();IDS.clear();BLOCKS.clear();revision++;save();}
 public static synchronized void reset(){ensure();defaults(true);}
 private static void defaults(boolean save){IDS.clear();BLOCKS.clear();add0("minecraft:chest");add0("minecraft:trapped_chest");add0("minecraft:barrel");add0("minecraft:ender_chest");add0("minecraft:shulker_box");revision++;if(save)save();}
 public static synchronized boolean contains(Block b){ensure();return BLOCKS.contains(b);}public static synchronized int revision(){ensure();return revision;}public static synchronized String[] snapshot(){ensure();return IDS.toArray(String[]::new);}
 public static synchronized void clearMemory(){IDS.clear();BLOCKS.clear();loaded=false;revision++;}private static void ensure(){if(!loaded)load();}
 private static void save(){JsonObject o=new JsonObject();o.addProperty("schema",1);JsonArray a=new JsonArray();for(String id:IDS)a.add(id);o.add("blocks",a);try{SafeFiles.atomicWrite(FILE,G.toJson(o));}catch(IOException e){NecrozDLCClient.LOGGER.error("[necrozd] search_blocks save failed",e);}}
}