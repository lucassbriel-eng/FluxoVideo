package br.app.centralsala2;
import android.app.*;
import android.content.*;
import android.os.*;
import java.net.*;
import org.json.JSONObject;
public class Link extends Service{
 static String state="Alexa desconectada • atalhos disponíveis";
 Handler main=new Handler(Looper.getMainLooper());volatile boolean active;Thread loop;SharedPreferences prefs;
 public IBinder onBind(Intent i){return null;}
 Notification note(String t){
 Notification.Builder n=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"central"):new Notification.Builder(this);
 return n.setSmallIcon(R.drawable.icon).setContentTitle("Central Sala 2").setContentText(t).setContentIntent(PendingIntent.getActivity(this,1,new Intent(this,Main.class),PendingIntent.FLAG_IMMUTABLE)).setOngoing(true).build();}
 void show(String s){state=s;if(Main.shown!=null)Main.shown.status.setText(s);}
 public void onCreate(){
 super.onCreate();prefs=getSharedPreferences("local",0);if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel("central","Pedidos da Alexa",3));
 startForeground(1,note("Aguardando pedidos da Alexa"));active=true;loop=new Thread(this::run);loop.start();}
 public int onStartCommand(Intent i,int flags,int id){return START_NOT_STICKY;}
 void run(){
 while(active){
 int delay=6;HttpURLConnection h=null;
 try{h=(HttpURLConnection)new URL(prefs.getString("url","")).openConnection();h.setInstanceFollowRedirects(false);h.setConnectTimeout(6000);h.setReadTimeout(8000);h.setUseCaches(false);h.setRequestProperty("Authorization","Bearer "+prefs.getString("key",""));
 int code=h.getResponseCode();if(code==403){main.post(()->{show("Código recusado");stopSelf();});return;}
 if(code!=200&&code!=204)throw new java.io.IOException();
 String s=code==200?new java.io.BufferedReader(new java.io.InputStreamReader(h.getInputStream(),"UTF-8")).readLine():"";
 main.post(()->{if(!active)return;show("Alexa conectada");if(s==null||s.isEmpty())return;
 try{JSONObject j=new JSONObject(s);if(j.getLong("exp")<=System.currentTimeMillis()/1000||j.getString("id").equals(prefs.getString("last","")))return;
 Intent intent=Main.route(this,j.getString("kind"),j.getString("q")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
 prefs.edit().putString("last",j.getString("id")).putString("pending",s).apply();
 if(Main.shown!=null)prefs.edit().remove("pending").apply();
 getSystemService(NotificationManager.class).notify(1,note("Se o pedido não abrir, toque aqui em até 1 minuto"));
 startActivity(intent);
 }catch(Exception e){show("Confira se a edição de voz está instalada");}});
 }catch(Exception e){delay=30;main.post(()->{if(active)show("Conexão indisponível • tentando novamente");});}finally{if(h!=null)h.disconnect();}
 try{Thread.sleep(delay*1000);}catch(InterruptedException e){return;}
 }}
 public void onDestroy(){active=false;loop.interrupt();show("Alexa desconectada • atalhos disponíveis");super.onDestroy();}
}