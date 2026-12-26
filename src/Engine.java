package br.app.lumeguard.beta11;
import java.io.*;
import java.util.*;
import java.net.*;
final class Engine {
 static final Set<String> providers=new HashSet<>(Arrays.asList("accounts.google.com","login.live.com","login.microsoftonline.com","appleid.apple.com","sso.acesso.gov.br","auth.openai.com"));
 static final Set<String> ads=new HashSet<>(Arrays.asList("doubleclick.net","googleadservices.com","googlesyndication.com","adservice.google.com","popads.net","popcash.net","adsterra.com","propellerads.com","adnxs.com","ads.youtube.com","ads.google.com","adservice.google.com.br","imasdk.googleapis.com","ad.doubleclick.net","2mdn.net","ads.tiktok.com","ads-api.tiktok.com","ads.spotify.com","ads-fa.spotify.com","ads.yahoo.com","ads.twitter.com","ads.reddit.com","ads.pinterest.com","ads.snapchat.com","ads.linkedin.com","ads.twitch.tv","amazon-adsystem.com","unityads.unity3d.com","ads.mopub.com","ads.facebook.com","ads.pubmatic.com","adform.net","outbrain.com","taboola.com"));
 static String host(String s){
  if(s==null)return "";
  try{
   URI u=new URI(s.trim());String h=u.getHost();
   if(!"https".equalsIgnoreCase(u.getScheme())||h==null||u.getRawUserInfo()!=null)return "";
   h=h.toLowerCase(Locale.ROOT);return h.endsWith(".")?h.substring(0,h.length()-1):h;
  }catch(Exception e){return "";}
 }
 static Set<String> domains(String text){
  Set<String> out=new HashSet<>();
  for(String s:text.split("[,\\s]+")){
   String h=host(s.contains("://")?s:"https://"+s);
   if(h.indexOf('.')>0&&!h.equals("com.br")&&!h.equals("co.uk"))out.add(h);
  }return out;
 }
 static boolean matches(Set<String> list,String h){
  int i;while((i=h.indexOf('.'))>0){if(list.contains(h))return true;h=h.substring(i+1);}return false;
 }
 static final Set<String> bets=new HashSet<>(Arrays.asList("bet.br","bet365.com","betano.com","betfair.com","blaze.com","stake.com","1xbet.com","sportingbet.com","betway.com","betnacional.com","betsul.com","superbet.com","bet7k.com","pixbet.com","kto.com","betsson.com","betano.bet","bet","casino","poker"));
 static final Set<String> commerce=new HashSet<>(Arrays.asList("tiktokshop.com","tiktokshopglobal.com","shop.tiktok.com","seller.tiktok.com","shopping.tiktok.com","shop.tiktokglobalshop.com","tiktokglobalshop.com","vm.tiktok.com","vt.tiktok.com","go.onelink.me","app.link","adjust.com","appsflyer.com","onelink.me"));
 static boolean risk(String host,boolean allTikTok){
  return host.endsWith(".bet")||host.endsWith(".casino")||host.endsWith(".poker")||matches(bets,host)||matches(commerce,host)||allTikTok&&(host.equals("tiktok.com")||host.endsWith(".tiktok.com"));
 }
 static boolean yt(String h){return h.equals("youtube.com")||h.endsWith(".youtube.com");}
 static boolean same(String a,String b){return a.equals(b)||yt(a)&&yt(b)||("www."+a).equals(b)||("www."+b).equals(a);}
 static boolean videoAd(String h,String path,String query){
  return yt(h)&&(path.startsWith("/api/stats/ads")||path.startsWith("/pagead/")||path.startsWith("/api/stats/atr")||path.startsWith("/youtubei/v1/ad_break/")||path.startsWith("/youtubei/v1/player/get_midroll_info")||path.startsWith("/get_midroll_info")||path.startsWith("/youtubei/v1/player/ad_break")||path.startsWith("/youtubei/v1/ads/")||path.startsWith("/ptracking"))
    ||h.endsWith(".googlevideo.com")&&query!=null&&Arrays.asList(query.split("&")).contains("source=yt_ads");
 }
 static int route(String from,String to,String origin,boolean click,boolean strict,boolean allowed,boolean denied){
  if(to.isEmpty())return 2;
  if(allowed)return 0;
  if(denied)return 2;
  if(from.isEmpty())return 2;
  if(providers.contains(to))return !strict||click||providers.contains(from)||yt(from)&&to.equals("accounts.google.com")?0:2;
  if(same(from,to)||providers.contains(from)&&same(origin,to)||from.equals("youtu.be")&&yt(to))return 0;
  if(providers.contains(from))return 1;
  if(click)return 1;
  return strict?2:1;
 }
 static Set<String> parse(InputStream in)throws IOException{
  Set<String> set=new HashSet<>(150000);
  try(BufferedReader r=new BufferedReader(new InputStreamReader(in,"UTF-8"))){
   String s;int bytes=0;
   while((s=r.readLine())!=null){
    if((bytes+=s.length()+1)>10000000)throw new IOException();
    if(s.length()<254&&s.indexOf('.')>0&&!s.startsWith("#")&&s.indexOf(' ')==-1)set.add(s.toLowerCase(Locale.ROOT));
   }
  }
  if(set.size()<30000||!Collections.disjoint(set,Arrays.asList("youtube.com","google.com","googlevideo.com","com.br","github.com","ytimg.com","accounts.google.com","m.youtube.com","www.youtube.com")))throw new IOException();
  return set;
 }
}
