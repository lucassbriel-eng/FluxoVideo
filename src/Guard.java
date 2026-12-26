package br.app.lumeguard.beta11;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.system.*;
import android.widget.Toast;
import java.io.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

public final class Guard extends VpnService {
 static volatile boolean running,wall;
 static final AtomicLong queries=new AtomicLong(),count=new AtomicLong();
 static volatile Store rules;
 volatile boolean closing; int retries;
 volatile ParcelFileDescriptor tunnel;
 final Semaphore slots=new Semaphore(96);
 final Handler ui=new Handler(Looper.getMainLooper());
 Thread reader;
 static volatile long deadline;
 long alertTime=-600000;
 void threat(){
  if(!rules.p.getBoolean("alerts",false)||SystemClock.elapsedRealtime()-alertTime<600000)return;
  alertTime=SystemClock.elapsedRealtime();
  try{
   NotificationManager nm=getSystemService(NotificationManager.class);
   nm.createNotificationChannel(new NotificationChannel("threat","Ameaças bloqueadas",NotificationManager.IMPORTANCE_DEFAULT));
   nm.notify(84,new Notification.Builder(this,"threat").setSmallIcon(android.R.drawable.ic_lock_lock)
    .setContentTitle("Lume • domínio bloqueado").setContentText("Uma consulta coincidiu com a lista de ameaças.").setAutoCancel(true).build());
  }catch(RuntimeException ignored){}
 }
 static void refresh(){if(Hub.current!=null)Hub.current.refresh();}
 public int onStartCommand(Intent i,int flags,int id){
  if(i!=null&&"off".equals(i.getAction())){stopSelf();return START_NOT_STICKY;}
  if(i!=null&&"schedule".equals(i.getAction())){
   if(!running||wall){if(reader==null&&tunnel==null)stopSelf();return START_NOT_STICKY;}
   int mins=i.getIntExtra("minutes",0);deadline=mins>0?SystemClock.elapsedRealtime()+mins*60000L:0;
   refresh();return mins>0?START_NOT_STICKY:START_STICKY;
  }
  if(reader!=null||tunnel!=null)return wall?START_NOT_STICKY:START_STICKY;
  try{
   wall=i!=null&&"wall".equals(i.getAction());
   String channel="dns";
   getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(channel,"Proteção do celular",NotificationManager.IMPORTANCE_LOW));
   PendingIntent open=PendingIntent.getActivity(this,11,new Intent(this,Hub.class),PendingIntent.FLAG_IMMUTABLE);
   PendingIntent stop=PendingIntent.getService(this,12,new Intent(this,Guard.class).setAction("off"),PendingIntent.FLAG_IMMUTABLE);
   startForeground(82,new Notification.Builder(this,channel).setSmallIcon(android.R.drawable.ic_lock_lock)
    .setContentTitle("Lume • Proteção do celular").setContentText(wall?"Firewall • apps selecionados sem internet":"Filtrando domínios por VPN local")
    .setContentIntent(open).setOngoing(true).addAction(new Notification.Action.Builder(null,"Desligar",stop).build()).build());
   if(prepare(this)!=null)throw new IOException();
   if(rules==null)rules=new Store(this);
   if(wall){
    Builder b=new Builder().setSession("Lume • Firewall").addAddress("192.0.2.1",32).addAddress("fd21::1",128)
     .addRoute("0.0.0.0",0).addRoute("::",0);
    int total=0;
    for(String pkg:rules.p.getStringSet("wallApps",java.util.Collections.emptySet()))
     try{b.addAllowedApplication(pkg);total++;}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
    if(total==0)throw new IOException();
    tunnel=b.establish();if(tunnel==null)throw new IOException();
    queries.set(0);count.set(0);running=true;refresh();return START_NOT_STICKY;
   }
   Builder dns=new Builder().setSession("Lume · DNS local").setMtu(4096)
    .addAddress("192.0.2.1",32).addRoute("192.0.2.2",32).addDnsServer("192.0.2.2")
    .addAddress("fd21::1",128).addRoute("fd21::2",128).addDnsServer("fd21::2").addDisallowedApplication(getPackageName());
   for(String pkg:rules.p.getStringSet("excluded",java.util.Collections.emptySet()))
    try{dns.addDisallowedApplication(pkg);}catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
   tunnel=dns.establish();
   if(tunnel==null)throw new IOException();
   queries.set(0);count.set(0);
   startReader();
  }catch(Exception ex){fail();}
  return START_STICKY;
 }
 void startReader(){
  if(closing||tunnel==null)return;
  reader=new Thread(this::serve,"LumeDNS");reader.start();
 }
 void recover(){
  if(closing)return;
  running=false;refresh();
  if(retries>=3||prepare(this)!=null){fail();return;}
  ui.postDelayed(this::startReader,1000L<<retries++);
 }
 void fail(){
  if(closing)return;
  Toast.makeText(this,"VPN do Lume indisponível. Confira a autorização de VPN.",Toast.LENGTH_LONG).show();
  stopSelf();
 }
 void serve(){
  try{
   Store local=rules;if(!local.ready)local.load();if(!local.healthy())throw new IOException();
   FileDescriptor fd=tunnel.getFileDescriptor();
   FileInputStream in=new FileInputStream(fd);
   FileOutputStream out=new FileOutputStream(fd);
   StructPollfd poll=new StructPollfd();poll.fd=fd;poll.events=(short)OsConstants.POLLIN;
   StructPollfd[] fds={poll};byte[] packet=new byte[4096];
   ui.post(()->{if(!closing){running=true;refresh();}});
   while(!closing){
    if(deadline>0&&SystemClock.elapsedRealtime()>=deadline){ui.post(this::stopSelf);return;}
    if(Os.poll(fds,1000)==0)continue;
    if((poll.revents&(OsConstants.POLLERR|OsConstants.POLLHUP|OsConstants.POLLNVAL))!=0)throw new IOException();
    if(closing)return;
    int length=in.read(packet);
    if(length<0)throw new IOException();
    Dns d=Dns.from(packet,length);
    if(d==null)continue;
    queries.incrementAndGet();Store db=rules;
    if(!db.trusted(d.host)&&db.listed(d.host)){
     count.incrementAndGet();Stats.block(this);if(db.on("safe")&&Engine.matches(db.threats,d.host))threat();send(out,d,d.error(3));continue;
    }
    if(!slots.tryAcquire()){send(out,d,null);continue;}
    try{
     // Lume is excluded from its own tunnel. Use Android's underlying resolver.
     android.os.CancellationSignal cancel=new android.os.CancellationSignal();
     java.util.concurrent.atomic.AtomicBoolean done=new java.util.concurrent.atomic.AtomicBoolean();
     Runnable timeout=()->{if(done.compareAndSet(false,true)){slots.release();cancel.cancel();send(out,d,null);}};
     try{DnsResolver.getInstance().rawQuery(null,d.query,0,Runnable::run,cancel,new DnsResolver.Callback<byte[]>(){
      public void onAnswer(byte[] data,int code){if(done.compareAndSet(false,true)){ui.removeCallbacks(timeout);slots.release();send(out,d,data);}}
      public void onError(DnsResolver.DnsException e){if(done.compareAndSet(false,true)){ui.removeCallbacks(timeout);slots.release();send(out,d,null);}}
     });if(!done.get())ui.postDelayed(timeout,9000);}catch(RuntimeException err){timeout.run();}
    }catch(RuntimeException ex){slots.release();send(out,d,null);}
   }
  }catch(Exception ex){if(!closing)ui.post(this::recover);}
 }
 synchronized void send(FileOutputStream out,Dns d,byte[] a){
  if(!closing)try{out.write(d.reply(a));}catch(IOException ignored){}
 }
 public void onRevoke(){ui.post(this::stopSelf);}
 public synchronized void onDestroy(){
  closing=true;deadline=0;Stats.flush(this);ui.removeCallbacksAndMessages(null);running=false;wall=false;
  try{if(tunnel!=null)tunnel.close();}catch(IOException ignored){}
  stopForeground(STOP_FOREGROUND_REMOVE);refresh();super.onDestroy();
 }
}
