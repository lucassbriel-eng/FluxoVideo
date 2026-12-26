package br.app.lumeguard.beta11;
import android.content.*;
import android.util.AtomicFile;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;
final class Store {
 final SharedPreferences p;
 final Context c;
 final AtomicFile disk;
 volatile Set<String> list=Collections.emptySet(),allow=Collections.emptySet(),deny=Collections.emptySet();
 volatile Set<String> proList=Collections.emptySet();
 volatile Set<String> gambling=Collections.emptySet();
 volatile Set<String> threats=Collections.emptySet();
 volatile String script="";
 volatile boolean ready;
 private final LinkedList<String> log=new LinkedList<>();
 private final Map<String,Integer> hits=new HashMap<>();
 Store(Context context){
  c=context.getApplicationContext();p=c.getSharedPreferences("settings",0);disk=new AtomicFile(new File(c.getFilesDir(),"light"));
  rules();
 }
 void rules(){allow=Engine.domains(p.getString("allow",""));deny=Engine.domains(p.getString("deny",""));}
 boolean on(String k){return p.getBoolean(k,!Arrays.asList("focus","banners","log","scripts","auto","pro","allTikTok").contains(k));}
 synchronized void load(){
  if(ready)return;
  try{
   script=new Scanner(c.getAssets().open("shield.js"),"UTF-8").useDelimiter("\\A").next();
   try{list=Engine.parse(disk.openRead());}catch(Exception bad){list=Engine.parse(c.getAssets().open("light.txt"));}
  }catch(Exception ignored){}
  try{gambling=Engine.parse(new AtomicFile(new File(c.getFilesDir(),"gambling")).openRead());}
  catch(Exception e){try{gambling=Engine.parse(c.getAssets().open("gambling.txt"));}catch(IOException ignored){}}
  if(on("pro"))try{proList=Engine.parse(new AtomicFile(new File(c.getFilesDir(),"pro")).openRead());}catch(IOException ignored){}
  try{threats=Engine.parse(new AtomicFile(new File(c.getFilesDir(),"threat")).openRead());}
  catch(Exception e){try{threats=Engine.parse(c.getAssets().open("threat.txt"));}catch(IOException ignored){}}
  ready=true;
 }
 boolean healthy(){return !list.isEmpty()&&!gambling.isEmpty()&&!threats.isEmpty()&&!script.isEmpty();}
 synchronized boolean update(){
  if(!ready)load();
  boolean a=on("pro")?download(new AtomicFile(new File(c.getFilesDir(),"pro")),"pro",false):download(disk,"light",false);
  boolean b=download(new AtomicFile(new File(c.getFilesDir(),"gambling")),"gambling.mini",true);
  b=download(new AtomicFile(new File(c.getFilesDir(),"threat")),"tif.mini",false)&&b;
  if(a&&b)p.edit().putLong("updated",System.currentTimeMillis()).apply();
  return a&&b;
 }
 boolean download(AtomicFile disk,String file,boolean bets){
  FileOutputStream out=null;
  try{
   URLConnection cx=new URL("https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/wildcard/"+file+"-onlydomains.txt").openConnection();
   cx.setConnectTimeout(9000);cx.setReadTimeout(18000);
   ByteArrayOutputStream raw=new ByteArrayOutputStream();
   try(InputStream in=cx.getInputStream()){int n;byte[] buf=new byte[16384];while((n=in.read(buf))!=-1){if(raw.size()+n>10000000)return false;raw.write(buf,0,n);}}
   Set<String> next=Engine.parse(new ByteArrayInputStream(raw.toByteArray()));
   Set<String> before=bets?gambling:file.equals("tif.mini")?threats:file.equals("pro")?proList:list;
   if(next.size()<before.size()*.70||!cx.getURL().getProtocol().equals("https"))return false;
   if(file.equals("pro")&&next.size()<list.size())return false;
   out=disk.startWrite();raw.writeTo(out);disk.finishWrite(out);out=null;if(file.equals("tif.mini"))threats=next;else if(bets)gambling=next;else if(file.equals("pro"))proList=next;else list=next;
   return true;
  }catch(Exception e){if(out!=null)disk.failWrite(out);return false;}
 }
 boolean trusted(String h){return Engine.matches(allow,h);}
 boolean filter(String h){return on("enabled")&&!trusted(h)&&!Engine.providers.contains(h);}
 Set<String> activeList(){return on("pro")&&!proList.isEmpty()?proList:list;}
 static final Set<String> trackers=Engine.domains("google-analytics.com analytics.google.com googletagmanager.com hotjar.com hotjar.io mixpanel.com segment.io segment.com amplitude.com clarity.ms branch.io adjust.io scorecardresearch.com facebook.net quantserve.com fullstory.com app-measurement.com crashlytics.com flurry.com");
 boolean listed(String h){return on("trackers")&&Engine.matches(trackers,h)||on("safe")&&Engine.matches(threats,h)||Engine.matches(gambling,h)||Engine.risk(h,on("allTikTok"))||Engine.matches(deny,h)||Engine.matches(Engine.ads,h)||on("lists")&&Engine.matches(activeList(),h);}
 String injection(boolean movie){
  JSONObject flags=new JSONObject();
  try{for(String k:new String[]{"strict","clean","banners","focus","widgets","promos","video","background"})flags.put(k,on(k)&&(!k.equals("background")||movie));}catch(Exception ignored){}
  return script.replace("__OPTIONS__",flags.toString());
 }
 void hit(String type,String host){
  synchronized(hits){
   hits.put(type,hits.getOrDefault(type,0)+1);
   if(on("log")){log.addFirst(type+" · "+host);if(log.size()>40)log.removeLast();}
  }
 }
 void flush(){
  synchronized(hits){
   if(hits.isEmpty())return;
   SharedPreferences.Editor e=p.edit();
   for(String k:hits.keySet())e.putInt(k,p.getInt(k,0)+hits.get(k));
   e.apply();hits.clear();
  }
 }
 void clearLog(){synchronized(hits){log.clear();}}
 String state(){
  flush();JSONObject o=new JSONObject();
  try{
   for(String k:"enabled lists clean banners focus video background strict log cookies auto scripts links pro allTikTok safe widgets promos trackers".split(" "))o.put(k,on(k));
   for(String k:new String[]{"Anúncios","Abas","Vídeo"})o.put(k,p.getInt(k,0));
   for(String k:new String[]{"allow","deny","favorites"})o.put(k,p.getString(k,""));
   synchronized(hits){o.put("history",new JSONArray(log));}
   o.put("queries",Guard.queries.get());
   o.put("wall",Guard.running&&Guard.wall);o.put("wallApps",p.getStringSet("wallApps",Collections.emptySet()).size());o.put("excluded",p.getStringSet("excluded",Collections.emptySet()).size());o.put("threats",threats.size());
   o.put("bets",gambling.size());
   o.put("alerts",p.getBoolean("alerts",false));o.put("left",Math.max(0,(Guard.deadline-android.os.SystemClock.elapsedRealtime()+59999)/60000));o.put("healthy",healthy());o.put("totals",Stats.report(c));
   o.put("vpn",Guard.running);o.put("dnsCount",Guard.count.get());o.put("proReady",!proList.isEmpty());o.put("count",activeList().size());o.put("updated",p.getLong("updated",0));o.put("ready",ready);
  }catch(Exception ignored){}
  return o.toString();
 }
}
