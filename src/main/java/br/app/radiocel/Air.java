package br.app.radiocel;
import android.app.*;
import android.content.*;
import android.os.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.*;
import androidx.media3.session.*;
import java.util.*;
public class Air extends MediaSessionService {
 static String[][] all={
 {"Portal FM","100,5","Corinto • MG","stm1.matutos.com.br:10918/;"},
 {"Itatiaia","95,7","Belo Horizonte • MG","8903.brasilstream.com.br/stream"},
 {"Alpha FM","101,7","São Paulo • SP","RADIO_ALPHAFM_ADP"},
 {"Nativa FM","95,3","São Paulo • SP","NATIVA_SPAAC"},
 {"BH FM","102,1","Belo Horizonte • MG","BHFMAAC"},
 {"Jovem Pan","99,1","Belo Horizonte • MG","8062.brasilstream.com.br/stream"},
 {"BandNews","89,5","Belo Horizonte • MG","BANDNEWSFM_BHAAC"},
 {"Antena 1","94,7","São Paulo • SP","antenaone.crossradio.com.br/stream/1"},
 {"Band FM","96,1","São Paulo • SP","BANDFM_SPAAC"},
 {"CBN","90,5","São Paulo • SP","CBN_SPAAC"},
 {"Liberdade","101,1","Patos de Minas • MG","8148.brasilstream.com.br/stream"},
 {"Mix FM","107,1","Porto Alegre • RS","MIXFM_POAAAC"},
 {"107 FM","107,5","Belo Horizonte • MG","stm3.srvif.com:8304/;"},
 {"Melodia FM","97,5","Rio de Janeiro • RJ","server01.ouvir.radio.br:8033/stream"},
 {"93 FM","93,3","Rio de Janeiro • RJ","8136.brasilstream.com.br/stream"},
 {"Gospel FM","90,1","São Paulo • SP","shoutcast2.s12.com.br:16002/;stream.nsv&type=mp3"},
 {"Rede Aleluia","99,5","São Paulo • SP","azrmcsoftbroadcast.com.br/listen/rd99fm/rd99fm.aac"},
 {"Sara Brasil","99,7","Brasília • DF","hts07.brascast.com:13482/live"},
 {"Melodia Gospel","96,7","Foz do Iguaçu • PR","srv2.braudio.com.br/7598"},
 {"Rádio Globo","88,1","Rio de Janeiro • RJ","playerservices.streamtheworld.com/api/livestream-redirect/RADIO_GLOBO_RJAAC.aac?dist=site"},
 {"Bandeirantes","90,9","São Paulo • SP","playerservices.streamtheworld.com/api/livestream-redirect/RadioBandeirantesAAC"},
 {"TMC BH","88,7","Belo Horizonte • MG","playerservices.streamtheworld.com/api/livestream-redirect/RT_BHAAC.aac"},
 {"TMC SP","100,1","São Paulo • SP","playerservices.streamtheworld.com/api/livestream-redirect/RT_SPAAC.aac"},
 {"Metropolitana","98,5","São Paulo • SP","ice.fabricahost.com.br/metropolitana985sp"},
 {"Rádio Disney","91,3","São Paulo • SP","playerservices.streamtheworld.com/api/livestream-redirect/DISNEY_BRA_SP_ADP.aac"},
 {"89 A Rádio Rock","89,1","São Paulo • SP","playerservices.streamtheworld.com/api/livestream-redirect/RADIO_89FM_ADP.aac"},
 {"Kiss FM","92,5","São Paulo • SP","playerservices.streamtheworld.com/api/livestream-redirect/RADIO_KISSFM_ADP.aac"},
 {"JB FM","99,9","Rio de Janeiro • RJ","playerservices.streamtheworld.com/api/livestream-redirect/JBFMAAC1.aac"},
 {"NovaBrasil","89,7","São Paulo • SP","playerservices.streamtheworld.com/api/livestream-redirect/NOVABRASIL_SPAAC.aac"},
 {"Clube FM","105,5","Brasília • DF","8157.brasilstream.com.br/stream"}};
 MediaSession session;ExoPlayer player;
 static Air active;static long end;Handler h=new Handler(Looper.getMainLooper());
 Runnable sleep=()->{end=0;player.pause();};
 void timer(int min){h.removeCallbacks(sleep);end=min==0?0:SystemClock.elapsedRealtime()+min*60000L;if(min>0)h.postDelayed(sleep,min*60000L);}
 public void onCreate(){
 super.onCreate();active=this;
 player=new ExoPlayer.Builder(this).setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_NETWORK).build();
 List<MediaItem> items=new ArrayList<>();int j=0;
 for(String[] a:all){String u=a[3];if(!u.contains("/"))u="playerservices.streamtheworld.com/api/livestream-redirect/"+u+".aac";
 items.add(new MediaItem.Builder().setMediaId(""+j++).setUri("https://"+u).setMediaMetadata(new MediaMetadata.Builder().setTitle(a[0]).setArtist(a[1]+" FM • "+a[2]).build()).build());}
 player.setMediaItems(items,0,C.TIME_UNSET);
 player.setRepeatMode(Player.REPEAT_MODE_ALL);

 session=new MediaSession.Builder(this,player).setSessionActivity(PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE)).build();
 }
 public MediaSession onGetSession(MediaSession.ControllerInfo c){return session;}
 public void onDestroy(){active=null;timer(0);session.release();player.release();super.onDestroy();}
}