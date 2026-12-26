package br.app.radiocel;
import android.app.PendingIntent;
import android.content.*;
import android.os.*;
import androidx.media3.common.*;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.session.*;
import java.util.*;
import com.google.common.util.concurrent.*;

public class Air extends MediaSessionService {
 static Air active;
 static long end;
 final Handler h=new Handler(Looper.getMainLooper());
 MediaSession session;ExoPlayer player;
 int attempts;boolean retrying;
 final Runnable retry=()->{retrying=false;if(player.getPlayWhenReady()){player.prepare();player.play();}};
 final Runnable stable=()->{if(player.isPlaying())attempts=0;};
 final Runnable sleep=()->{end=0;player.pause();cancel();};
 void cancel(){h.removeCallbacks(retry);h.removeCallbacks(stable);retrying=false;attempts=0;}
 void timer(int min){h.removeCallbacks(sleep);end=min==0?0:SystemClock.elapsedRealtime()+min*60000L;if(min>0)h.postDelayed(sleep,min*60000L);}
 static synchronized void load(Context c){
  if(Catalog.stations.size()>30)return;
  try{
   org.json.JSONArray data=new org.json.JSONArray(c.getSharedPreferences("tv",0).getString("extra","[]"));
   for(int n=0;n<data.length();n++){
    org.json.JSONArray row=data.getJSONArray(n);
    if(Catalog.cleanURL(row.getString(2))!=null&&Catalog.index(row.getString(0))<0)
     Catalog.stations.add(new Catalog.Station(row.getString(0),row.getString(1),"","Rádio pela internet","Minhas rádios",row.getString(2),""));
   }
  }catch(Exception ignored){}
 }
 static MediaItem item(Catalog.Station s){
  return new MediaItem.Builder().setMediaId(s.id).setUri(s.url)
   .setMediaMetadata(new MediaMetadata.Builder().setTitle(s.name).setArtist(s.detail()).build()).build();
 }
 static List<MediaItem> items(){
  List<MediaItem> l=new ArrayList<>();for(Catalog.Station s:Catalog.stations)l.add(item(s));return l;
 }
 public void onCreate(){
  super.onCreate();load(this);active=this;
  player=new ExoPlayer.Builder(this).setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true).setWakeMode(C.WAKE_MODE_NETWORK).build();
  int last=Catalog.index(getSharedPreferences("tv",0).getString("last","portal"));
  player.setMediaItems(items(),Math.max(last,0),C.TIME_UNSET);
  player.setRepeatMode(Player.REPEAT_MODE_ALL);
  player.addListener(new Player.Listener(){
   @Override public void onPlayerError(PlaybackException e){
    h.removeCallbacks(stable);h.removeCallbacks(retry);retrying=false;
    if(!player.getPlayWhenReady()||attempts>=4)return;
    retrying=true;h.postDelayed(retry,2000L<<attempts++);
   }
   @Override public void onIsPlayingChanged(boolean playing){
    h.removeCallbacks(stable);
    if(playing){h.removeCallbacks(retry);retrying=false;h.postDelayed(stable,30000);
     MediaItem m=player.getCurrentMediaItem();if(m!=null)getSharedPreferences("tv",0).edit().putString("last",m.mediaId).apply();}
   }
   @Override public void onPlayWhenReadyChanged(boolean b,int reason){if(!b)cancel();}
   @Override public void onMediaItemTransition(MediaItem item,int reason){cancel();}
  });
  session=new MediaSession.Builder(this,player).setCallback(new MediaSession.Callback(){
   @Override public ListenableFuture<MediaSession.MediaItemsWithStartPosition> onSetMediaItems(MediaSession s,MediaSession.ControllerInfo info,List<MediaItem> request,int start,long pos){
    if(!request.isEmpty()){
     MediaItem first=request.get(0);int i=Catalog.match(first.requestMetadata.searchQuery);
     if(i<0)i=Catalog.index(first.mediaId);
     if(i>=0)return Futures.immediateFuture(new MediaSession.MediaItemsWithStartPosition(items(),i,C.TIME_UNSET));
    }
    return Futures.immediateFailedFuture(new IllegalArgumentException("Estação desconhecida"));
   }
  }).setSessionActivity(PendingIntent.getActivity(this,0,new Intent(this,Home.class),PendingIntent.FLAG_IMMUTABLE)).build();
 }
 public MediaSession onGetSession(MediaSession.ControllerInfo c){return session;}
 public void onDestroy(){active=null;timer(0);cancel();session.release();player.release();super.onDestroy();}
}
