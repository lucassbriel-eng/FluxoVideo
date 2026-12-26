package br.app.lumeguard.beta11;
import android.app.*;
import android.os.*;
import android.widget.*;
import android.content.*;
import android.view.*;
import android.net.Uri;
import android.graphics.*;
import android.webkit.*;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;
import androidx.webkit.ScriptHandler;
import java.io.*;
import java.util.*;
import org.json.*;

public class Hub extends Activity {
 static Hub current;
 Store db; FrameLayout scene;LinearLayout surface,bar;
 WebView panel,web,tube;TextView caption;View full;WebChromeClient.CustomViewCallback endFull;
 final Handler main=new Handler(Looper.getMainLooper());
 int page;String title="YouTube",pending;boolean playing,visible,starting,early,updating;long pos,length,deadline;
 final Map<WebView,Client> clients=new HashMap<>();
 final Runnable sleep=()->{deadline=0;control("pause");refresh();};
 int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
 void say(String text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
 TextView button(String label,String alt,Runnable task){
  TextView v=new TextView(this);v.setText(label);v.setContentDescription(alt);v.setTextColor(0xff3e3267);
  v.setTextSize(22);v.setGravity(17);v.setOnClickListener(x->task.run());bar.addView(v,dp(47),dp(51));return v;
 }
 public void onCreate(Bundle b){
  super.onCreate(b);current=this;if(Guard.rules==null)Guard.rules=new Store(this);db=Guard.rules;
  getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  scene=new FrameLayout(this);scene.setBackgroundColor(0xfff7f6fc);scene.setFitsSystemWindows(true);setContentView(scene);
  surface=new LinearLayout(this);surface.setOrientation(1);scene.addView(surface);
  bar=new LinearLayout(this);bar.setGravity(16);surface.addView(bar,-1,dp(52));
  button("‹","Voltar",this::onBackPressed).setTextSize(32);
  button("⌂","Painel",()->show(0));
  caption=button("","Endereço",this::address);caption.setTextSize(14);caption.setSingleLine();caption.setEllipsize(android.text.TextUtils.TruncateAt.END);
  caption.setLayoutParams(new LinearLayout.LayoutParams(0,-1,1));
  button("↻","Recarregar",()->active().reload());button("⋮","Opções",this::menu);
  panel=new WebView(this);surface.addView(panel,new LinearLayout.LayoutParams(-1,0,1));
  WebSettings set=panel.getSettings();set.setJavaScriptEnabled(true);set.setAllowContentAccess(false);set.setAllowFileAccess(false);set.setBlockNetworkLoads(true);
  panel.addJavascriptInterface(new Local(),"Lume");
  panel.setWebViewClient(new WebViewClient(){
   public void onPageFinished(WebView w,String url){
    w.evaluateJavascript("!!(document.querySelector('main') && document.querySelector('main').innerText.includes('YouTube') && document.querySelectorAll('nav button').length===5)",ok->android.util.Log.i("LumePanel","ready="+ok));
   }
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){return true;}});
  try{String html=new Scanner(getAssets().open("home.html"),"UTF-8").useDelimiter("\\A").next();
   panel.loadDataWithBaseURL("https://lume.invalid/",html,"text/html","UTF-8",null);
  }catch(Exception e){say("Falha ao carregar o painel");}
  try{early=WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT);}catch(LinkageError|RuntimeException unsupported){early=false;}
  PrivateTab.cleanup();show(0);handle(getIntent());
  new Thread(()->{db.load();Guard.rules=db;main.post(()->{if(current!=this)return;refresh();if(pending!=null){String u=pending;pending=null;open(u);}if(db.on("auto")&&System.currentTimeMillis()-db.p.getLong("updated",0)>86400000L)update(false);});}).start();
  main.post(monitor);
 }
 void handle(Intent i){if(Intent.ACTION_VIEW.equals(i.getAction())&&!Engine.host(i.getDataString()).isEmpty())open(i.getDataString());else if("player".equals(i.getAction())&&tube!=null)show(2);}
 protected void onNewIntent(Intent i){super.onNewIntent(i);handle(i);}
 void refresh(){if(panel!=null)panel.evaluateJavascript("window.render&&render()",null);}
 void update(boolean manual){
  if(updating)return;updating=true;if(manual)say("Atualizando filtros…");
  new Thread(()->{boolean ok=db.update();main.post(()->{updating=false;if(current!=this)return;if(manual)say(ok?"Filtros atualizados":"Falha ao atualizar uma ou mais listas");refresh();});}).start();
 }
 class Local {
  @JavascriptInterface public String state(){return db.state();}
  @JavascriptInterface public void send(String k,String v){main.post(()->{if(current==Hub.this)dispatch(k,v);});}
 }
 void vpn(){
  if(Guard.running){stopService(new Intent(this,Guard.class));return;}
  if(!db.ready||!db.healthy()){say("Atualize as listas antes de ativar o DNS. Aguarde o carregamento dos filtros");return;}
  new AlertDialog.Builder(this).setTitle("Ativar proteção do celular?")
   .setMessage("O Lume usa uma VPN local para filtrar consultas DNS do Chrome e de outros apps deste perfil. Os pedidos permitidos usam o resolvedor do Android. O Lume só conta os bloqueios, sem guardar os domínios da VPN. Outra VPN será desconectada. DNS próprio de apps pode escapar. Alguns links legítimos podem parar de abrir.")
   .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,n)->{
    try{Intent ask=android.net.VpnService.prepare(this);
     if(ask==null)startGuard();else startActivityForResult(ask,91);
    }catch(Exception e){say("VPN indisponível neste aparelho");}
   }).show();
 }
 void startGuard(){
  try{Guard.rules=db;startForegroundService(new Intent(this,Guard.class).setAction("dns"));}
  catch(RuntimeException e){say("Não foi possível ativar a VPN");}
 }
 protected void onActivityResult(int r,int code,Intent data){
  super.onActivityResult(r,code,data);
  if(Options.result(this,r,code,data))return;
  if(r==98&&code==RESULT_OK&&Build.VERSION.SDK_INT>=30)Remote.start(this);
  if(r==97&&code==RESULT_OK)try{startForegroundService(new Intent(this,Guard.class).setAction("wall"));}catch(RuntimeException ex){say("Firewall indisponível");}
  if(r==91){if(code==RESULT_OK)startGuard();else say("Proteção do celular desligada");}
 }
 protected void onResume(){super.onResume();refresh();}
 void dispatch(String k,String v){
  if(k.equals("apps")||k.equals("wallApps")){Apps.show(this,k.equals("wallApps"));return;}
  if(k.equals("private")){if(db.ready)startActivity(new Intent(this,PrivateTab.class));else say("Carregando filtros");return;}
  if(k.equals("remote")){if(Build.VERSION.SDK_INT>=30)Remote.show(this);else say("Requer Android 11 ou superior");return;}
  if(k.equals("wall")){
   if(Guard.running){if(Guard.wall)stopService(new Intent(this,Guard.class));else say("Desligue a VPN local primeiro");return;}
   if(db.p.getStringSet("wallApps",Collections.emptySet()).isEmpty()){Apps.show(this,true);return;}
   new AlertDialog.Builder(this).setTitle("Bloquear a rede dos apps marcados?").setMessage("O firewall substitui outra VPN e descarta o tráfego dos aplicativos escolhidos até você desligar ou o serviço parar. Os outros apps ficam sem o filtro DNS do Lume.")
    .setNegativeButton("Cancelar",null).setPositiveButton("Ativar",(d,n)->{try{
     Intent ask=android.net.VpnService.prepare(this);
     if(ask!=null)startActivityForResult(ask,97);else startForegroundService(new Intent(this,Guard.class).setAction("wall"));
    }catch(Exception ex){say("Firewall indisponível");}}).show();return;
  }
  if(k.equals("alerts")){
   boolean on=v.equals("1");db.p.edit().putBoolean("alerts",on).apply();
   if(on&&Build.VERSION.SDK_INT>=33&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
   refresh();return;
  }
  if(k.equals("schedule")){
   if(!Guard.running||Guard.wall){say("Ative o DNS para programar a parada");return;}
   new AlertDialog.Builder(this).setTitle("Desligar o DNS nesta sessão").setItems(new String[]{"Em 30 minutos","Em 1 hora","Em 2 horas","Em 8 horas","Cancelar agendamento"},(d,i)->{
    startService(new Intent(this,Guard.class).setAction("schedule").putExtra("minutes",new int[]{30,60,120,480,0}[i]));}).show();return;
  }
  if(Options.handle(this,k))return;
  if(k.equals("vpn")){vpn();return;}
  if(k.equals("open")){open(v);return;}
  if(k.equals("tube")){if(tube==null)open("https://m.youtube.com/");else show(2);return;}
  if(k.equals("web")){if(web!=null)show(1);else address();return;}
  if(k.equals("update")){update(true);return;}
  if(k.equals("clear")){wipe();return;}
  if(k.equals("reset")){Stats.reset(this);Guard.queries.set(0);Guard.count.set(0);db.clearLog();db.flush();db.p.edit().remove("Anúncios").remove("Abas").remove("Vídeo").apply();refresh();return;}
  if(k.equals("clock")){timer();return;}
  if(k.equals("license")){licenses();return;}
  if(k.equals("allow")||k.equals("deny")){
   Set<String> hosts=Engine.domains(v);db.p.edit().putString(k,String.join("\n",hosts)).apply();db.rules();say(hosts.size()+" domínios salvos");
  }else if(k.equals("unstar")){favorite(v);refresh();return;}
  else if(Arrays.asList("enabled lists clean banners focus video background strict log cookies auto scripts links pro allTikTok safe widgets promos trackers".split(" ")).contains(k)){
   db.p.edit().putBoolean(k,v.equals("1")).apply();
   if(k.equals("log"))db.clearLog();
   if(k.equals("background")&&!db.on(k)){control("pause");stopDeck();}
   if(k.equals("pro")&&db.on(k))db.p.edit().putBoolean("lists",true).apply();
   if((k.equals("auto")||k.equals("pro"))&&db.on(k))update(true);
  }else return;
  for(Client client:clients.values())client.prepare(client.site);
  if(!clients.isEmpty())say("Recarregue as páginas abertas para aplicar tudo");
  refresh();
 }
 void licenses(){
  String[] names={"HaGeZi Multi Light, Pro, TIF e Gambling Mini • GPL 3.0","AndroidX WebKit e Core • Apache 2.0"};
  new AlertDialog.Builder(this).setTitle("Fontes e licenças").setItems(names,(d,i)->{
   try{String text=new Scanner(getAssets().open(i==0?"LICENSE-list":"LICENSE-androidx"),"UTF-8").useDelimiter("\\A").next();
    new AlertDialog.Builder(this).setTitle(names[i]).setMessage(text).setPositiveButton("Fechar",null).show();
   }catch(Exception ignored){}
  }).show();
 }
 void wipe(){
  new AlertDialog.Builder(this).setTitle("Apagar dados de navegação?").setMessage("Fecha as páginas e apaga cookies, sessões, cache e armazenamento dos sites. Os favoritos e filtros ficam salvos.")
   .setNegativeButton("Cancelar",null).setPositiveButton("Apagar",(d,i)->{
    close(1);close(2);panel.clearCache(true);WebStorage.getInstance().deleteAllData();
    CookieManager.getInstance().removeAllCookies(x->{CookieManager.getInstance().flush();say("Dados de navegação apagados");});
   }).show();
 }
 void timer(){
  new AlertDialog.Builder(this).setTitle("Pausar o YouTube em…").setItems(new String[]{"15 minutos","30 minutos","45 minutos","1 hora","Desativar"},(d,i)->{
   main.removeCallbacks(sleep);deadline=0;
   if(i<4){deadline=SystemClock.elapsedRealtime()+900000L*(i+1);main.postDelayed(sleep,900000L*(i+1));}
   say(i==4?"Temporizador desligado":"Pausa em "+15*(i+1)+" min");
  }).show();
 }
 WebView active(){return page==1?web:page==2?tube:panel;}
 void address(){
  EditText t=new EditText(this);t.setSingleLine();t.setHint("Endereço ou pesquisa");if(page!=0)t.setText(active().getUrl());t.selectAll();
  new AlertDialog.Builder(this).setTitle("Navegar").setView(t).setPositiveButton("Ir",(d,i)->open(t.getText().toString())).setNegativeButton("Cancelar",null).show();
 }
 void open(String value){
  if(!db.ready){pending=value;return;}
  if(value==null)return;String u=value.trim();if(u.isEmpty())return;
  if(!u.contains("://"))u=u.contains(".")&&!u.contains(" ")?"https://"+u:"https://duckduckgo.com/?q="+Uri.encode(u);
  if(u.startsWith("http://"))u="https://"+u.substring(7);
  String h=Engine.host(u);if(h.isEmpty()){say("Use um endereço HTTPS válido");return;}
  if(db.filter(h)&&db.listed(h)){db.hit("Abas",h);say("Destino bloqueado pelo Lume");return;}
  boolean movie=Engine.yt(h)||h.equals("youtu.be");
  if(movie&&Build.VERSION.SDK_INT>=33&&db.on("background")&&!db.p.getBoolean("asked",false)&&checkSelfPermission("android.permission.POST_NOTIFICATIONS")!=0){
   db.p.edit().putBoolean("asked",true).apply();
   new AlertDialog.Builder(this).setTitle("Controles de mídia").setMessage("Permitir notificações para acessar os controles do player em segundo plano?").setNegativeButton("Agora não",null).setPositiveButton("Continuar",(d,i)->requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7)).show();
  }
  if(movie&&tube==null)tube=create(true);if(!movie&&web==null)web=create(false);
  show(movie?2:1);WebView w=active();Client c=clients.get(w);c.visit(u,h);
 }
 String clean(String u){
  if(!db.on("enabled")||!db.on("links")||!u.contains("?"))return u;
  Uri a=Uri.parse(u);String q=a.getEncodedQuery();if(q==null||q.contains("signature=")||q.contains("X-Amz-"))return u;
  ArrayList<String> keep=new ArrayList<>();
  for(String val:q.split("&",-1))if(!val.matches("(?i)(utm_[^=]*|fbclid|gclid|msclkid|mc_eid|igshid)=.*"))keep.add(val);
  return a.buildUpon().encodedQuery(keep.isEmpty()?null:String.join("&",keep)).build().toString();
 }
 void show(int next){
  if(full!=null)hideFull();
  if(web!=null&&next!=1&&page==1)web.evaluateJavascript("document.querySelectorAll('video,audio').forEach(v=>v.pause())",null);
  if(page==2&&next!=2&&!db.on("background"))control("pause");
  page=next;panel.setVisibility(next==0?0:8);bar.setVisibility(next==0?8:0);
  if(web!=null)web.setVisibility(next==1?0:8);
  if(tube!=null)tube.setVisibility(next==2?0:8);
  if(page==0)refresh();else caption.setText(Engine.host(active().getUrl()));
 }
 void close(int n){
  WebView w=n==1?web:tube;if(w==null)return;
  if(page==n)show(0);
  if(n==2){stopDeck();main.removeCallbacks(sleep);deadline=0;tube=null;playing=false;}else web=null;
  clients.remove(w);surface.removeView(w);w.stopLoading();w.destroy();
 }
 void favorite(String url){
  if(Engine.host(url).isEmpty()||url.length()>2048||Engine.providers.contains(Engine.host(url)))return;
  LinkedHashSet<String> f=new LinkedHashSet<>(Arrays.asList(db.p.getString("favorites","").split("\n")));f.remove("");
  if(!f.remove(url)){f.add(url);say("Favorito salvo");}else say("Favorito removido");
  db.p.edit().putString("favorites",String.join("\n",f)).apply();
 }
 void menu(){
  int n=page;WebView w=active();String u=w.getUrl(),h=Engine.host(u);
  String[] opts={db.trusted(h)?"Reativar filtros aqui":"Liberar este domínio",Arrays.asList(db.p.getString("favorites","").split("\n")).contains(u)?"Remover favorito":"Salvar favorito","Compartilhar link limpo","Temporizador do YouTube","Janela flutuante","Fechar página"};
  new AlertDialog.Builder(this).setTitle(h).setItems(opts,(d,i)->{
   if(i==0){Set<String> copy=new HashSet<>(db.allow);if(db.trusted(h))copy.removeIf(x->x.equals(h)||h.endsWith("."+x));else copy.add(h);
    dispatch("allow",String.join("\n",copy));w.reload();}
   if(i==1)favorite(u);
   if(i==2&&u!=null)startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,clean(u)),"Compartilhar"));
   if(i==3)timer();
   if(i==4){try{if(!enterPictureInPictureMode(new PictureInPictureParams.Builder().build()))say("Janela indisponível");}catch(Exception e){say("Janela indisponível");}}
   if(i==5)close(n);
  }).show();
 }
 WebView create(boolean movie){
  WebView w=new WebView(this){
   protected void onWindowVisibilityChanged(int state){super.onWindowVisibilityChanged(movie&&db.on("background")?VISIBLE:state);}
  };
  WebSettings s=w.getSettings();s.setJavaScriptEnabled(true);s.setDomStorageEnabled(true);s.setSupportMultipleWindows(true);
  s.setAllowFileAccess(false);s.setAllowContentAccess(false);s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);s.setMediaPlaybackRequiresUserGesture(false);
  Client client=new Client(w,movie);clients.put(w,client);w.setWebViewClient(client);
  w.setWebChromeClient(new WebChromeClient(){
   public boolean onCreateWindow(WebView view,boolean dialog,boolean gesture,Message result){
    if(client.locked()||!gesture||view!=active()||client.busy){db.hit("Abas",client.site);return false;}
    client.busy=true;
    WebView child=new WebView(Hub.this);child.getSettings().setBlockNetworkLoads(true);child.getSettings().setAllowFileAccess(false);child.getSettings().setAllowContentAccess(false);
    Runnable finish=()->{client.busy=false;child.destroy();};
    child.setWebViewClient(new WebViewClient(){
     boolean read;
     void capture(String u){
      if(read||"about:blank".equals(u))return;read=true;main.removeCallbacks(finish);main.post(finish);
      String dest=Engine.host(u);
      if(dest.isEmpty()||view!=active())return;
      if(db.filter(client.site)&&db.filter(dest)&&db.listed(dest)){db.hit("Abas",dest);return;}
      client.ask(u,dest);
     }
     public boolean shouldOverrideUrlLoading(WebView x,WebResourceRequest r){if(r.isForMainFrame())capture(r.getUrl().toString());return true;}
     public void onPageStarted(WebView x,String url,Bitmap b){capture(url);}
    });
    main.postDelayed(finish,3500);((WebView.WebViewTransport)result.obj).setWebView(child);result.sendToTarget();return true;
   }
   public void onShowCustomView(View v,CustomViewCallback cb){
    if(full!=null||w!=active()){cb.onCustomViewHidden();return;}
    full=v;endFull=cb;scene.addView(v,-1,-1);scene.setSystemUiVisibility(5894);
   }
   public void onHideCustomView(){hideFull();}
  });
  surface.addView(w,new LinearLayout.LayoutParams(-1,0,1));return w;
 }
 void hideFull(){if(full!=null){scene.removeView(full);full=null;scene.setSystemUiVisibility(0);endFull.onCustomViewHidden();}}
 class Client extends WebViewClient{
  final WebView view;final boolean movie;
  volatile String site="";String previous="";volatile String loginOrigin="";boolean busy,asking;ScriptHandler handler;
  Client(WebView w,boolean y){view=w;movie=y;}
  boolean locked(){return db.on("strict")&&db.filter(site);}
  boolean blockedDestination(String h){
   if(h.isEmpty())return true;
   if(!db.on("enabled")||db.trusted(site)||db.trusted(h))return false;
   return db.listed(h)||db.on("strict")&&Engine.route(site,h,loginOrigin,false,true,false,false)!=0;
  }
  void visit(String u,String h){
   if(Engine.providers.contains(h)&&!Engine.providers.contains(site))loginOrigin=site;
   site=h;prepare(h);view.loadUrl(clean(u));
  }
  void prepare(String domain){
   CookieManager.getInstance().setAcceptThirdPartyCookies(view,!db.on("cookies")||!db.filter(domain));
   if(handler!=null){handler.remove();handler=null;}
   if(!early||!db.filter(domain))return;
   try{
    String js="if(!"+new JSONArray(Engine.providers)+".includes(location.hostname)){"+db.injection(movie)+"}";
    handler=WebViewCompat.addDocumentStartJavaScript(view,js,Collections.singleton("*"));
   }catch(RuntimeException error){early=false;}
  }
  void ask(String u,String dest){
   if(asking||active()!=view||isFinishing()||isDestroyed())return;
   asking=true;new AlertDialog.Builder(Hub.this).setTitle("Abrir nesta página?").setMessage(dest)
    .setPositiveButton("Abrir",(d,i)->{if(clients.containsKey(view)){visit(u,dest);}})
    .setNegativeButton("Bloquear",(d,i)->db.hit("Abas",dest)).setOnDismissListener(d->asking=false).show();
  }
  public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
   String u=r.getUrl().toString();if(!r.isForMainFrame())return !"https".equals(r.getUrl().getScheme())&&!"about:blank".equals(u);
   String h=Engine.host(u);if(h.isEmpty()){db.hit("Abas",site);return true;}
   if(db.filter(h)&&(db.listed(h)||((h.equals("tiktok.com")||h.endsWith(".tiktok.com"))&&
    (!Engine.same(site,h)||Uri.decode(u).toLowerCase(Locale.ROOT).contains("/shop"))))){db.hit("Abas",h);return true;}
   int mode=db.filter(site)||Engine.providers.contains(site)&&db.on("enabled")?
    Engine.route(site,h,loginOrigin,r.hasGesture()&&!r.isRedirect(),db.on("strict"),db.trusted(h),db.listed(h)):0;
   if(mode==2){db.hit("Abas",h);return true;}
   if(mode==1){ask(u,h);return true;}
   if(locked()&&Engine.same(site,h)&&!Engine.yt(h)&&!r.hasGesture()&&!r.isRedirect()){
    db.hit("Abas",h);return true;
   }
   if(!site.equals(h)){
    if(Engine.providers.contains(h)&&!Engine.providers.contains(site))loginOrigin=site;
    site=h;prepare(h);
   }
   return false;
  }
  public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
   if(r.isForMainFrame()){
    String target=Engine.host(r.getUrl().toString());
    if(!blockedDestination(target))return null;
    db.hit("Abas",target);
    return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
   }
   Uri uri=r.getUrl();String h=uri.getHost(),origin=site;
   if(h==null||!db.filter(origin))return null;h=h.toLowerCase(Locale.ROOT);if(!db.filter(h))return null;
   String path=uri.getPath();if(path==null)return null;
   boolean video=db.on("video")&&Engine.videoAd(h,path,uri.getEncodedQuery());
   boolean script=db.on("scripts")&&!Engine.yt(origin)&&!Engine.same(origin,h)&&path.endsWith(".js");
   if(video||script||db.listed(h)){
    db.hit(video?"Vídeo":"Anúncios",h);
    return new WebResourceResponse("text/plain","UTF-8",204,"No Content",Collections.emptyMap(),new ByteArrayInputStream(new byte[0]));
   }return null;
  }
  public boolean onRenderProcessGone(WebView w,RenderProcessGoneDetail detail){
   if(clients.containsKey(w)){if(full!=null)hideFull();if(movie){stopDeck();tube=null;playing=false;main.removeCallbacks(sleep);deadline=0;}else web=null;
    clients.remove(w);surface.removeView(w);w.destroy();show(0);say("A página foi encerrada. Abra novamente.");}
   return true;
  }
  public void onPageStarted(WebView w,String u,Bitmap icon){
   String h=Engine.host(u);
   if(blockedDestination(h)){w.stopLoading();db.hit("Abas",h);return;}
   if(!site.equals(h))prepare(h);
   previous=site;site=h;if(active()==w)caption.setText(h);
   if(handler==null&&db.filter(h))w.evaluateJavascript(db.injection(movie),null);
  }
  public void doUpdateVisitedHistory(WebView w,String u,boolean reload){
   if(active()==w)caption.setText(Engine.host(u));
  }
  public void onPageFinished(WebView w,String u){
   if(active()==w)caption.setText(Engine.host(u));CookieManager.getInstance().flush();
   if(handler==null&&db.filter(Engine.host(u)))w.evaluateJavascript(db.injection(movie),null);
  }
 }
 void stopDeck(){starting=false;stopService(new Intent(this,Deck.class));}
 void control(String cmd){
  if(tube==null)return;
  if(cmd.equals("stop")){close(2);return;}
  String op=cmd.startsWith("seek:")?"v.currentTime="+(Long.parseLong(cmd.substring(5))/1000.0):cmd.equals("play")?"v.play().catch(()=>{})":"v.pause()";
  tube.evaluateJavascript("(()=>{const v=document.querySelector('video');if(v){"+op+"}})()",null);
 }
 long lastQueries=-1;
 Runnable monitor=new Runnable(){public void run(){
  if(current!=Hub.this)return;
  if(deadline!=0&&SystemClock.elapsedRealtime()>=deadline){main.removeCallbacks(sleep);sleep.run();}
  WebView w=tube;
  if(w!=null){
   w.evaluateJavascript("(()=>{const v=document.querySelector('video');return v?[!v.paused&&!v.ended&&!!v.currentSrc,Math.trunc(v.currentTime*1000),Math.trunc(v.duration*1000)]:[false,0,0]})()",raw->{
    if(w!=tube||current!=Hub.this)return;
    try{
     JSONArray a=new JSONArray(raw);boolean now=a.optBoolean(0);String t=Engine.yt(Engine.host(w.getUrl()))?w.getTitle():"Lume";
     if(t==null||t.isEmpty())t="YouTube";
     long next=a.optLong(1),dur=a.optLong(2);
     boolean changed=playing!=now||!title.equals(t)||Math.abs(pos-next)>2500||length!=dur;
     playing=now;title=t;pos=next;length=dur;
     if(playing&&db.on("background")&&visible&&!starting&&Deck.live==null){
      try{startForegroundService(new Intent(Hub.this,Deck.class));starting=true;}catch(RuntimeException fail){say("O Android não liberou o player em segundo plano");}
     }
     if(Deck.live!=null&&db.on("background")){starting=false;if(changed)Deck.live.show(title,playing,pos,length);}
    }catch(Exception ignored){}
   });
  }
  if(visible&&page==0&&Guard.running&&lastQueries!=Guard.queries.get()){
   lastQueries=Guard.queries.get();panel.evaluateJavascript("window.live&&live("+lastQueries+","+Guard.count.get()+")",null);
  }
  db.flush();main.postDelayed(this,w!=null&&(visible||playing)?800:3000);
 }};
 public void onPictureInPictureModeChanged(boolean pip,android.content.res.Configuration config){super.onPictureInPictureModeChanged(pip,config);bar.setVisibility(pip||page==0?8:0);}
 public void onBackPressed(){
  if(full!=null){hideFull();return;}
  if(page==0){panel.evaluateJavascript("backHome()",s->{if("false".equals(s))moveTaskToBack(true);});return;}
  if(active()!=null&&active().canGoBack()){
   WebView w=active();WebBackForwardList history=w.copyBackForwardList();
   String h=Engine.host(history.getItemAtIndex(history.getCurrentIndex()-1).getUrl());
   Client c=clients.get(w);c.site=h;c.prepare(h);w.goBack();
  }else show(0);
 }
 protected void onStart(){super.onStart();visible=true;}
 protected void onStop(){visible=false;if(!db.on("background"))control("pause");if(web!=null)web.evaluateJavascript("document.querySelectorAll('video,audio').forEach(v=>v.pause())",null);db.flush();super.onStop();}
 protected void onDestroy(){
  if(current==this)current=null;main.removeCallbacksAndMessages(null);stopDeck();db.flush();
  for(WebView w:new WebView[]{web,tube,panel})if(w!=null){surface.removeView(w);w.destroy();}
  super.onDestroy();
 }
}
