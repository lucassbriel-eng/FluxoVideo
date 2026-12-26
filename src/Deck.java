package br.app.lumeguard.beta11;
import android.app.*;
import android.os.*;
import android.content.*;
import android.media.*;
import android.media.session.*;
public class Deck extends Service {
 static Deck live;
 MediaSession session;
 BroadcastReceiver unplug=new BroadcastReceiver(){public void onReceive(Context c,Intent i){command("pause");}};
 public IBinder onBind(Intent intent){return null;}
 void command(String cmd){Hub h=Hub.current;if(h!=null)h.control(cmd);else stopSelf();}
 public void onCreate(){
  super.onCreate();live=this;
  NotificationManager nm=getSystemService(NotificationManager.class);
  nm.createNotificationChannel(new NotificationChannel("audio","Player do Lume",NotificationManager.IMPORTANCE_LOW));
  session=new MediaSession(this,"Lume");
  session.setCallback(new MediaSession.Callback(){
   public void onPlay(){command("play");}
   public void onPause(){command("pause");}
   public void onStop(){command("stop");}
   public void onSeekTo(long t){command("seek:"+t);}
  });
  session.setActive(true);
  IntentFilter f=new IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY);
  if(Build.VERSION.SDK_INT>=33)registerReceiver(unplug,f,Context.RECEIVER_NOT_EXPORTED);else registerReceiver(unplug,f);
 }
 PendingIntent action(String a){return PendingIntent.getService(this,0,new Intent(this,Deck.class).setAction(a),PendingIntent.FLAG_IMMUTABLE);}
 public int onStartCommand(Intent i,int f,int id){
  Hub h=Hub.current;if(h==null){stopSelf();return START_NOT_STICKY;}
  show(h.title,h.playing,h.pos,h.length);
  if(i!=null&&i.getAction()!=null)command(i.getAction());
  return START_NOT_STICKY;
 }
 void show(String title,boolean play,long pos,long length){
  session.setMetadata(new MediaMetadata.Builder().putString(MediaMetadata.METADATA_KEY_TITLE,title).putString(MediaMetadata.METADATA_KEY_ARTIST,"Lume • YouTube").putLong(MediaMetadata.METADATA_KEY_DURATION,length).build());
  session.setPlaybackState(new PlaybackState.Builder().setActions(PlaybackState.ACTION_PAUSE|PlaybackState.ACTION_PLAY|PlaybackState.ACTION_STOP|PlaybackState.ACTION_PLAY_PAUSE|PlaybackState.ACTION_SEEK_TO)
   .setState(play?PlaybackState.STATE_PLAYING:PlaybackState.STATE_PAUSED,pos,play?1:0).build());
  Notification n=new Notification.Builder(this,"audio").setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(title)
   .setContentText("Lume • YouTube").setOnlyAlertOnce(true).setOngoing(play).setVisibility(Notification.VISIBILITY_PUBLIC)
   .setContentIntent(PendingIntent.getActivity(this,0,new Intent(this,Hub.class).setAction("player"),PendingIntent.FLAG_IMMUTABLE))
   .addAction(play?android.R.drawable.ic_media_pause:android.R.drawable.ic_media_play,play?"Pausar":"Reproduzir",action(play?"pause":"play"))
   .addAction(android.R.drawable.ic_menu_close_clear_cancel,"Encerrar",action("stop"))
   .setStyle(new Notification.MediaStyle().setMediaSession(session.getSessionToken()).setShowActionsInCompactView(0,1)).build();
  startForeground(83,n);
 }
 public void onDestroy(){live=null;unregisterReceiver(unplug);session.release();super.onDestroy();}
}
