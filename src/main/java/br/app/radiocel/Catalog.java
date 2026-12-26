package br.app.radiocel;
import java.util.*;
import java.text.Normalizer;
import java.net.URI;
final class Catalog {
 static final class Station {
  final String id,name,freq,city,group,url,aliases;
  Station(String id,String name,String freq,String city,String group,String url,String aliases){
   this.id=id;this.name=name;this.freq=freq;this.city=city;this.group=group;this.url=url;this.aliases=aliases;
  }
  String detail(){return freq.isEmpty()?city:freq+" FM  •  "+city;}
 }
 static final List<Station> stations=new ArrayList<>();
 static {
  stations.add(new Station("portal", "Portal FM", "100,5", "Corinto • MG", "Música", "https://stm1.matutos.com.br:10918/;", "portal|corinto|100 5"));
  stations.add(new Station("itatiaia", "Itatiaia", "95,7", "Belo Horizonte • MG", "Notícias e esportes", "https://8903.brasilstream.com.br/stream", "itatiaia"));
  stations.add(new Station("alpha", "Alpha FM", "101,7", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_ALPHAFM_ADP.aac", "alpha|alfa fm"));
  stations.add(new Station("nativa", "Nativa FM", "95,3", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/NATIVA_SPAAC.aac", "nativa"));
  stations.add(new Station("bhfm", "BH FM", "102,1", "Belo Horizonte • MG", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/BHFMAAC.aac", "bh fm"));
  stations.add(new Station("jovem-pan", "Jovem Pan", "99,1", "Belo Horizonte • MG", "Notícias e esportes", "https://8062.brasilstream.com.br/stream", "jovem pan"));
  stations.add(new Station("bandnews", "BandNews", "89,5", "Belo Horizonte • MG", "Notícias e esportes", "https://playerservices.streamtheworld.com/api/livestream-redirect/BANDNEWSFM_BHAAC.aac", "bandnews|band news"));
  stations.add(new Station("antena1", "Antena 1", "94,7", "São Paulo • SP", "Música", "https://antenaone.crossradio.com.br/stream/1", "antena 1|antena um"));
  stations.add(new Station("bandfm", "Band FM", "96,1", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/BANDFM_SPAAC.aac", "band fm"));
  stations.add(new Station("cbn", "CBN", "90,5", "São Paulo • SP", "Notícias e esportes", "https://playerservices.streamtheworld.com/api/livestream-redirect/CBN_SPAAC.aac", "cbn"));
  stations.add(new Station("liberdade", "Liberdade", "101,1", "Patos de Minas • MG", "Música", "https://8148.brasilstream.com.br/stream", "liberdade"));
  stations.add(new Station("mix", "Mix FM", "107,1", "Porto Alegre • RS", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/MIXFM_POAAAC.aac", "mix fm"));
  stations.add(new Station("107fm", "107 FM", "107,5", "Belo Horizonte • MG", "Evangélicas", "https://stm3.srvif.com:8304/;", "107 fm|107 5|cento e sete"));
  stations.add(new Station("melodia-rj", "Melodia FM", "97,5", "Rio de Janeiro • RJ", "Evangélicas", "https://server01.ouvir.radio.br:8033/stream", "melodia fm|97 5"));
  stations.add(new Station("93fm", "93 FM", "93,3", "Rio de Janeiro • RJ", "Evangélicas", "https://8136.brasilstream.com.br/stream", "93 fm|noventa e tres"));
  stations.add(new Station("gospel", "Gospel FM", "90,1", "São Paulo • SP", "Evangélicas", "https://shoutcast2.s12.com.br:16002/;stream.nsv&type=mp3", "gospel fm"));
  stations.add(new Station("aleluia", "Rede Aleluia", "99,5", "São Paulo • SP", "Evangélicas", "https://azrmcsoftbroadcast.com.br/listen/rd99fm/rd99fm.aac", "rede aleluia|aleluia"));
  stations.add(new Station("sara", "Sara Brasil", "99,7", "Brasília • DF", "Evangélicas", "https://hts07.brascast.com:13482/live", "sara brasil"));
  stations.add(new Station("melodia-pr", "Melodia Gospel", "96,7", "Foz do Iguaçu • PR", "Evangélicas", "https://srv2.braudio.com.br/7598", "melodia gospel"));
  stations.add(new Station("globo", "Rádio Globo", "88,1", "Rio de Janeiro • RJ", "Notícias e esportes", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_GLOBO_RJAAC.aac?dist=site", "globo"));
  stations.add(new Station("bandeirantes", "Bandeirantes", "90,9", "São Paulo • SP", "Notícias e esportes", "https://playerservices.streamtheworld.com/api/livestream-redirect/RadioBandeirantesAAC", "bandeirantes"));
  stations.add(new Station("tmc-bh", "TMC BH", "88,7", "Belo Horizonte • MG", "Notícias e esportes", "https://playerservices.streamtheworld.com/api/livestream-redirect/RT_BHAAC.aac", "tmc bh|tmc belo horizonte"));
  stations.add(new Station("tmc-sp", "TMC SP", "100,1", "São Paulo • SP", "Notícias e esportes", "https://playerservices.streamtheworld.com/api/livestream-redirect/RT_SPAAC.aac", "tmc sp|tmc sao paulo"));
  stations.add(new Station("metropolitana", "Metropolitana", "98,5", "São Paulo • SP", "Música", "https://ice.fabricahost.com.br/metropolitana985sp", "metropolitana"));
  stations.add(new Station("disney", "Rádio Disney", "91,3", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/DISNEY_BRA_SP_ADP.aac", "disney"));
  stations.add(new Station("rock89", "89 A Rádio Rock", "89,1", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_89FM_ADP.aac", "89 fm|radio rock"));
  stations.add(new Station("kiss", "Kiss FM", "92,5", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/RADIO_KISSFM_ADP.aac", "kiss"));
  stations.add(new Station("jbfm", "JB FM", "99,9", "Rio de Janeiro • RJ", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/JBFMAAC1.aac", "jb fm"));
  stations.add(new Station("novabrasil", "NovaBrasil", "89,7", "São Paulo • SP", "Música", "https://playerservices.streamtheworld.com/api/livestream-redirect/NOVABRASIL_SPAAC.aac", "novabrasil|nova brasil"));
  stations.add(new Station("clube", "Clube FM", "105,5", "Brasília • DF", "Música", "https://8157.brasilstream.com.br/stream", "clube fm"));
 }
 static String norm(String s){
  return Normalizer.normalize(s.toLowerCase(Locale.ROOT),Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^a-z0-9]+"," ").trim();
 }
 static String cleanURL(String value){
  try{URI u=new URI(value.trim());if(value.length()<=2048&&"https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&u.getFragment()==null)return u.toASCIIString();}catch(Exception ignored){}
  return null;
 }
 static int index(String id){for(int i=0;i<stations.size();i++)if(stations.get(i).id.equals(id))return i;return -1;}
 static int match(String raw){
  if(raw==null||raw.length()>220)return -1;
  String q=" "+norm(raw)+" ";
  int best=-1,score=0;boolean tied=false;
  for(int i=0;i<stations.size();i++){
   Station st=stations.get(i);
   int points=0;
   for(String word:(st.name+"|"+st.freq+"|"+st.aliases).split("[|]")){
    String k=norm(word);if(k.isEmpty())continue;
    if(q.contains(" "+k+" "))points=Math.max(points,k.length());
   }
   if(points>0&&q.contains(" "+norm(st.city.split(" • ")[0])+" "))points+=25;
   if(points>score){best=i;score=points;tied=false;}else if(points>0&&points==score)tied=true;
  }
  if(tied)return -1;
  if(best>=0)return best;
  if(q.contains(" evangelica ")||q.contains(" gospel "))return index("107fm");
  if(q.contains(" melodia ")&&q.contains(" rio "))return index("melodia-rj");
  if(q.contains(" melodia ")&&q.contains(" foz "))return index("melodia-pr");
  return -1;
 }
}
