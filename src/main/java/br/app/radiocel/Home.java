package br.app.radiocel;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;
import org.json.*;

public class Home extends Activity {
 static final boolean MOBILE="mobile".equals(BuildConfig.FLAVOR);
 static final int PAPER=0xfffbfaff, MUTED=0xffc1bed6, MINT=0xff88f7cf, INK=0xff131226, LILAC=0xffc8baff;
 SharedPreferences prefs;
 final Handler handler=new Handler(Looper.getMainLooper());
 final List<Integer> visible=new ArrayList<>();
 String[] filters={"Todas","Favoritas","Minas Gerais","Evangélicas","Notícias e esportes","Música","Minhas rádios"};
 int tab,selected,current,pending=-1;
 String query="",lastSignal="";
 long lastInput;
 boolean paused=true;
 TextView station,frequency,signal,track,subtitle,filter,clock,buttons,empty,screen;
 LinearLayout list;
 FrameLayout root;
 MediaController player;ListenableFuture<MediaController> link;
 int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int c,int r){GradientDrawable g=new GradientDrawable();g.setColor(c);g.setCornerRadius(dp(r));return g;}
 LinearLayout layout(boolean vertical){
  LinearLayout l=new LinearLayout(this);l.setOrientation(vertical?1:0);l.setGravity(Gravity.CENTER_VERTICAL);return l;
 }
 TextView text(String s,int size,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER_VERTICAL);
  t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);return t;
 }
 void flex(LinearLayout row,View v){row.addView(v,new LinearLayout.LayoutParams(0,-1,1));}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 Catalog.Station at(int i){return Catalog.stations.get(i);}
 boolean fav(int i){return prefs.getBoolean("star:"+at(i).id,at(i).id.equals("portal"));}
 int focus(){return visible.isEmpty()?-1:visible.get(selected);}
 public void onCreate(Bundle b){
  super.onCreate(b);prefs=getSharedPreferences("tv",0);Air.load(this);
  current=Catalog.index("portal");
  root=new FrameLayout(this);root.setBackgroundColor(0xff0e0d1c);setContentView(root);
  if(MOBILE)phone();
  else{
  LinearLayout page=layout(true);page.setPadding(dp(36),dp(18),dp(36),dp(16));root.addView(page,-1,-1);
  LinearLayout bar=layout(false);ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.radio);bar.addView(logo,dp(40),dp(40));
  flex(bar,text("  Rádio Voz",22,PAPER,true));clock=text("",16,MUTED,false);bar.addView(clock);page.addView(bar,-1,dp(48));
  LinearLayout split=layout(false);split.setPadding(0,dp(12),0,dp(12));page.addView(split,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout hero=layout(true);hero.setGravity(Gravity.CENTER_VERTICAL);hero.setPadding(dp(22),dp(12),dp(18),dp(12));
  GradientDrawable ink=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff583ca4,0xff302665,0xff211d40});ink.setCornerRadius(dp(24));hero.setBackground(ink);
  split.addView(hero,new LinearLayout.LayoutParams(0,-1,.95f));split.addView(new View(this),dp(28),1);
  signal=text("",14,MINT,true);signal.setLetterSpacing(.06f);hero.addView(signal,-1,dp(36));
  frequency=text("",42,PAPER,true);hero.addView(frequency,-1,dp(65));
  station=text("",26,PAPER,true);hero.addView(station,-1,dp(42));
  subtitle=text("",16,0xffdfdcfa,false);hero.addView(subtitle,-1,dp(30));
  track=text("",14,MINT,false);hero.addView(track,-1,dp(35));
  buttons=text("",16,INK,true);buttons.setBackground(box(0xffe4dcff,24));buttons.setGravity(Gravity.CENTER);hero.addView(buttons,dp(190),dp(46));
  LinearLayout right=layout(true);flex(split,right);
  filter=text("",18,LILAC,true);right.addView(filter,-1,dp(44));
  list=layout(true);right.addView(list,new LinearLayout.LayoutParams(-1,0,1));
  page.addView(text("↑ ↓  Escolher      ◀ ▶  Categoria      OK  Ouvir      Segure OK  Favoritar      ☰  Menu",14,MUTED,false),-1,dp(32));
  screen=text("",22,0xffaaa6c4,true);screen.setGravity(17);screen.setBackgroundColor(0xff050509);root.addView(screen,-1,-1);screen.setVisibility(8);
  }
  rebuild(current);render();
  if(b==null && !Intent.ACTION_MAIN.equals(getIntent().getAction()))handle(getIntent());
  else if(b==null)pending=current;
  link=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,Air.class))).buildAsync();
  link.addListener(()->{if(isDestroyed()||isFinishing())return;try{
   player=link.get();player.addListener(new Player.Listener(){public void onEvents(Player p,Player.Events e){render();}});
   if(pending>=0){int n=pending;pending=-1;tune(n);}else render();
  }catch(Exception e){signal.setText("FALHA AO INICIAR");}},this::runOnUiThread);
 }
 void handle(Intent i){
  if(i==null)return;
  if(Intent.ACTION_MAIN.equals(i.getAction())){
   tab=0;query="";int portal=Catalog.index("portal");rebuild(portal);tune(portal);return;
  }
  if(!("android.media.action.MEDIA_PLAY_FROM_SEARCH".equals(i.getAction())||Intent.ACTION_SEARCH.equals(i.getAction())))return;
  String q=i.getStringExtra("query");int id=Catalog.match(q);
  tab=0;query="";if(id>=0){rebuild(id);tune(id);}
  else{query=Catalog.norm(q==null?"":q);rebuild(-1);toast("Selecione a estação pelo controle");}
 }
 public void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);handle(i);}
 void rebuild(int target){
  visible.clear();
  for(int j=0;j<Catalog.stations.size();j++){
   Catalog.Station s=at(j);
   if(tab==1&&!fav(j)||tab==2&&!s.city.endsWith("MG")||tab>=3&&!filters[tab].equals(s.group))continue;
   if(!Catalog.norm(s.name+" "+s.city+" "+s.freq+" "+s.aliases).contains(query))continue;
   visible.add(j);
  }
  selected=Math.max(0,visible.indexOf(target));drawRows();
 }
 void drawRows(){
  if(MOBILE){phoneRows();return;}
  list.removeAllViews();int count=visible.size();
  filter.setText("‹   "+(query.isEmpty()?filters[tab]:query)+"   ›      "+(count==0?0:selected+1)+" / "+count);
  if(count==0){list.addView(text(tab==1?"Segure OK em uma estação para salvar.":tab==6?"Abra Menu para adicionar uma rádio.":"Nenhuma rádio encontrada.",15,MUTED,false));return;}
  int start=Math.max(0,Math.min(selected-2,count-6));
  for(int i=start;i<Math.min(start+6,count);i++){
   int n=visible.get(i);boolean on=i==selected;Catalog.Station s=at(n);
   LinearLayout row=layout(false);row.setPadding(dp(14),0,dp(12),0);row.setBackground(box(on?0xffe4ddff:n==current?0xff292441:0xff18182c,13));
   TextView freq=text(s.freq.isEmpty()?"Web":s.freq,16,on?0xff55359f:LILAC,true);row.addView(freq,dp(65),-1);
   LinearLayout names=layout(true);names.addView(text(s.name,16,on?INK:PAPER,true));names.addView(text(s.city,12,on?0xff534e66:MUTED,false));flex(row,names);
   row.addView(text((n==current?"●  ":"")+(fav(n)?"♥":""),17,on?0xff603baa:MINT,true));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,0,1);lp.bottomMargin=dp(5);list.addView(row,lp);
  }
  for(int i=count;i<6;i++)list.addView(new View(this),new LinearLayout.LayoutParams(-1,0,1));
 }
 void render(){
  int before=current;
  if(player!=null&&player.getCurrentMediaItem()!=null){
   int id=Catalog.index(player.getCurrentMediaItem().mediaId);if(id>=0)current=id;
  }
  if(before!=current)drawRows();
  Catalog.Station s=at(current);frequency.setText(s.freq.isEmpty()?"Web":s.freq+" FM");station.setText(s.name);subtitle.setText(s.city);
  Air svc=Air.active;boolean error=player!=null&&player.getPlayerError()!=null,playing=player!=null&&player.isPlaying();
  boolean trying=svc!=null&&svc.retrying;
  paused=player==null||!player.getPlayWhenReady()||(error&&!trying);
  String state=playing?"●  AO VIVO":trying?"RECONECTANDO "+svc.attempts+"/4":error?"SINAL INDISPONÍVEL":!paused?"CONECTANDO…":"PRONTA PARA OUVIR";
  signal.setText(state);buttons.setText(error&&!trying?"↻  Tentar outra vez":paused?"▶  Ouvir":"Ⅱ  Pausar");
  CharSequence title=player==null?null:player.getMediaMetadata().title;
  track.setText(playing&&title!=null&&!title.toString().equals(s.name)?title:s.group);
  if(playing&&!MOBILE)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
 }
 void tune(int i){
  if(i<0)return;
  if(player==null){pending=i;return;}
  if(Air.active!=null)Air.active.cancel();
  player.seekToDefaultPosition(i);player.prepare();player.play();
 }
 void toggle(){if(player==null){pending=current;return;}if(paused)tune(current);else player.pause();}
 void step(int sign){
  if(visible.isEmpty())return;
  int n=visible.indexOf(current);selected=n<0?0:(n+sign+visible.size())%visible.size();drawRows();tune(focus());
 }
 void star(){
  int i=focus();if(i<0)return;boolean add=!fav(i);
  prefs.edit().putBoolean("star:"+at(i).id,add).apply();rebuild(i);toast(add?"Favorita salva":"Removida das favoritas");
 }
 LinearLayout chips;
 ScrollView scroll;
 TextView action(String value,String label,int size,int fg,int bg,Runnable click){
  TextView t=text(value,size,fg,true);t.setGravity(Gravity.CENTER);t.setBackground(box(bg,22));
  t.setMinHeight(dp(48));t.setMinWidth(dp(48));t.setFocusable(true);
  t.setContentDescription(label);t.setOnClickListener(v->click.run());return t;
 }
 void phone(){
  root.setOnApplyWindowInsetsListener((v,insets)->{
   v.setPadding(insets.getSystemWindowInsetLeft(),insets.getSystemWindowInsetTop(),insets.getSystemWindowInsetRight(),insets.getSystemWindowInsetBottom());return insets;
  });
  LinearLayout frame=layout(true);frame.setPadding(dp(16),dp(4),dp(16),0);root.addView(frame,-1,-1);
  LinearLayout top=layout(false);ImageView icon=new ImageView(this);icon.setImageResource(R.drawable.radio);top.addView(icon,dp(36),dp(36));
  flex(top,text("  Rádio Voz",20,PAPER,true));
  top.addView(action("Buscar","Buscar rádio",14,LILAC,0,this::search),dp(70),dp(48));
  top.addView(action("☰","Menu",22,PAPER,0,this::menu),dp(48),dp(48));frame.addView(top,-1,dp(56));
  scroll=new ScrollView(this);scroll.setVerticalScrollBarEnabled(false);frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  LinearLayout page=layout(true);scroll.addView(page,-1,-2);
  LinearLayout hero=layout(true);hero.setPadding(dp(18),dp(14),dp(18),dp(16));
  GradientDrawable ink=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff553da2,0xff302665,0xff211d40});ink.setCornerRadius(dp(24));hero.setBackground(ink);
  LinearLayout status=layout(false);signal=text("",12,MINT,true);flex(status,signal);clock=text("",12,MUTED,false);status.addView(clock);hero.addView(status,-1,dp(24));
  station=text("",28,PAPER,true);hero.addView(station,-1,dp(42));
  LinearLayout info=layout(false);frequency=text("",15,LILAC,true);info.addView(frequency);subtitle=text("",14,PAPER,false);subtitle.setPadding(dp(10),0,0,0);flex(info,subtitle);hero.addView(info,-1,dp(24));
  track=text("",13,MUTED,false);hero.addView(track,-1,dp(32));
  LinearLayout controls=layout(false);
  controls.addView(action("◀","Estação anterior",18,PAPER,0x22000000,()->step(-1)),dp(48),dp(48));
  controls.addView(new View(this),dp(8),1);
  buttons=action("Ouvir","Reproduzir ou pausar",15,INK,0xffe4dcff,this::toggle);flex(controls,buttons);
  controls.addView(new View(this),dp(8),1);
  controls.addView(action("▶","Próxima estação",18,PAPER,0x22000000,()->step(1)),dp(48),dp(48));
  hero.addView(controls,-1,dp(48));page.addView(hero,-1,-2);
  HorizontalScrollView h=new HorizontalScrollView(this);h.setHorizontalScrollBarEnabled(false);
  chips=layout(false);h.addView(chips,-2,-1);page.addView(h,-1,dp(68));
  filter=text("",14,MUTED,true);page.addView(filter,-1,dp(32));
  list=layout(true);page.addView(list,-1,-2);
 }
 void phoneStar(int n){
  boolean add=!fav(n);prefs.edit().putBoolean("star:"+at(n).id,add).apply();
  rebuild(n);toast(add?"Favorita salva":"Removida das favoritas");
 }
 void phoneRows(){
  chips.removeAllViews();
  for(int j=0;j<filters.length;j++){
   int k=j;boolean on=tab==j&&query.isEmpty();
   TextView chip=action(filters[k],filters[k],14,on?INK:PAPER,on?MINT:0xff27243e,()->{tab=k;query="";rebuild(current);scroll.scrollTo(0,0);});
   chip.setPadding(dp(16),0,dp(16),0);chip.setSelected(on);chips.addView(chip,-2,dp(48));chips.addView(new View(this),dp(8),1);
  }
  filter.setText((query.isEmpty()?filters[tab]:"Busca • "+query)+"   ·   "+visible.size());
  list.removeAllViews();
  if(visible.isEmpty())list.addView(text(tab==1?"Toque no coração para favoritar.":tab==6?"Adicione uma rádio pelo Menu.":"Nenhuma rádio encontrada.",14,MUTED,false),-1,dp(54));
  for(int n:visible){
   Catalog.Station s=at(n);boolean on=n==current;
   LinearLayout row=layout(false);row.setBackground(box(on?0xff342858:0xff19182e,16));row.setPadding(dp(12),0,dp(4),0);
   LinearLayout names=layout(true);names.addView(text(s.name,16,on?MINT:PAPER,true));names.addView(text(s.detail(),13,MUTED,false));flex(row,names);
   row.setFocusable(true);row.setOnClickListener(v->{selected=visible.indexOf(n);tune(n);scroll.smoothScrollTo(0,0);});
   row.setOnLongClickListener(v->{selected=visible.indexOf(n);if(s.group.equals("Minhas rádios"))remove();else phoneStar(n);return true;});
   row.addView(action(fav(n)?"♥":"♡",(fav(n)?"Desfavoritar ":"Favoritar ")+s.name,24,fav(n)?MINT:LILAC,0,()->phoneStar(n)),dp(52),dp(54));
   LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(68));lp.bottomMargin=dp(6);list.addView(row,lp);
  }
 }
 void search(){EditText e=new EditText(this);e.setSingleLine();e.setHint("Nome, cidade ou frequência");
     new AlertDialog.Builder(this).setTitle("Buscar").setView(e).setPositiveButton("Buscar",(a,n)->{tab=0;query=Catalog.norm(e.getText().toString());rebuild(-1);if(MOBILE)scroll.scrollTo(0,0);}).setNegativeButton("Cancelar",null).show();}
 void menu(){
  String[] actions={"Buscar rádio ou cidade","Categorias","Adicionar ou remover favorito","Temporizador","Adicionar rádio por link HTTPS","Remover rádio pessoal","Protetor de tela","Diagnóstico","Parar e sair"};
  if(MOBILE){actions[2]="Favorito da rádio atual";actions[6]="Compartilhar nome da rádio";}
  new AlertDialog.Builder(this).setTitle("Rádio Voz 2.1").setItems(actions,(d,i)->{
   switch(i){
    case 0:search();break;
    case 1:new AlertDialog.Builder(this).setTitle("Categorias").setItems(filters,(a,n)->{tab=n;query="";rebuild(current);}).show();break;
    case 2:if(MOBILE)phoneStar(current);else star();break;
    case 3:new AlertDialog.Builder(this).setTitle("Pausar em").setItems(new String[]{"15 minutos","30 minutos","45 minutos","1 hora","2 horas","Desativar"},(a,n)->{if(Air.active!=null)Air.active.timer(new int[]{15,30,45,60,120,0}[n]);}).show();break;
    case 4:custom();break;
    case 5:if(MOBILE){if(!at(current).group.equals("Minhas rádios")){toast("Toque e segure uma rádio pessoal na lista para remover");break;}tab=6;query="";rebuild(current);}remove();break;
    case 6:if(MOBILE){startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,at(current).name+" • "+at(current).detail()),"Compartilhar"));break;}
    new AlertDialog.Builder(this).setTitle("Escurecer durante a reprodução").setItems(new String[]{"Após 2 minutos","Após 5 minutos","Após 15 minutos","Desativar"},(a,n)->prefs.edit().putInt("dim",new int[]{2,5,15,0}[n]).apply()).show();break;
    case 7:diagnose();break;
    case 8:if(player!=null)player.stop();if(Air.active!=null){Air.active.cancel();Air.active.timer(0);Air.active.player.pause();Air.active.stopSelf();}finish();break;
   }
  }).show();
 }
 void diagnose(){
  String error=player!=null&&player.getPlayerError()!=null?player.getPlayerError().getErrorCodeName():"Nenhum erro informado";
  new AlertDialog.Builder(this).setTitle(at(current).name).setMessage(signal.getText()+"\n"+error+"\nTentativas: "+(Air.active==null?0:Air.active.attempts)+"/4\nEspaço livre: "+getCacheDir().getUsableSpace()/1048576+" MiB\nSem cache de áudio em disco.")
   .setNegativeButton("Fechar",null).setPositiveButton("Reconectar",(d,i)->tune(current)).show();
 }
 void custom(){
  LinearLayout l=layout(true);l.setPadding(dp(22),0,dp(22),0);
  EditText name=new EditText(this),url=new EditText(this);name.setHint("Nome da rádio");url.setHint("https://… endereço direto de áudio");name.setSingleLine();url.setSingleLine();l.addView(name);l.addView(url);
  new AlertDialog.Builder(this).setTitle("Rádio pessoal").setView(l).setNegativeButton("Cancelar",null).setPositiveButton("Salvar",(d,n)->{
   String label=name.getText().toString().trim(),u=Catalog.cleanURL(url.getText().toString());
   if(label.isEmpty()||label.length()>48||u==null||Catalog.stations.size()>=130||Air.active==null){toast("Confira nome, link HTTPS e limite de 100 rádios pessoais");return;}
   Catalog.Station s=new Catalog.Station(UUID.randomUUID().toString(),label,"","Rádio pela internet","Minhas rádios",u,"");
   Catalog.stations.add(s);Air.active.player.addMediaItem(Air.item(s));save();tab=6;query="";rebuild(Catalog.stations.size()-1);
  }).show();
 }
 void remove(){
  int i=focus();if(i<0||!at(i).group.equals("Minhas rádios")){toast("Selecione uma rádio pessoal primeiro");return;}
  String id=at(i).id;
  new AlertDialog.Builder(this).setTitle("Remover "+at(i).name+"?").setNegativeButton("Cancelar",null).setPositiveButton("Remover",(d,n)->{
   if(Air.active==null||!id.equals(at(i).id))return;
   if(i==current){Air.active.player.pause();Air.active.player.seekToDefaultPosition(0);current=0;}else if(current>i)current--;
   Catalog.stations.remove(i);Air.active.player.removeMediaItem(i);prefs.edit().remove("star:"+id).apply();save();rebuild(current);render();
  }).show();
 }
 void save(){
  JSONArray data=new JSONArray();
  for(Catalog.Station s:Catalog.stations)if(s.group.equals("Minhas rádios"))data.put(new JSONArray().put(s.id).put(s.name).put(s.url));
  prefs.edit().putString("extra",data.toString()).apply();
 }
 boolean held,consume;
 @Override public boolean dispatchKeyEvent(KeyEvent e){
  int k=e.getKeyCode();boolean down=e.getAction()==0;
  lastInput=SystemClock.elapsedRealtime();
  if(!MOBILE&&screen.getVisibility()==0&&down){screen.setVisibility(8);consume=true;}
  if(consume){if(!down)consume=false;return true;}
  if(!MOBILE&&(k==23||k==66)){
   if(down){if(e.getRepeatCount()==0)held=false;else if(!held){held=true;star();}}
   else if(!held&&!e.isCanceled()){if(focus()==current){toggle();}else tune(focus());}
   return true;
  }
  if(k==82||(!MOBILE&&(k==19||k==20||k==21||k==22))||k==85||k==87||k==88){
   if(!down)return true;
   if(k==19||k==20){if(!visible.isEmpty()){selected=(selected+(k==19?-1:1)+visible.size())%visible.size();drawRows();}}
   else if(e.getRepeatCount()==0){
    if(k==82)menu();else if(k==85)toggle();else if(k==87||k==88)step(k==87?1:-1);
    else{tab=(tab+(k==21?-1:1)+filters.length)%filters.length;query="";rebuild(current);}
   }return true;
  }
  return super.dispatchKeyEvent(e);
 }
 public void onBackPressed(){if(!query.isEmpty()||tab!=0){tab=0;query="";rebuild(current);}else super.onBackPressed();}
 public void onWindowFocusChanged(boolean has){super.onWindowFocusChanged(has);lastInput=SystemClock.elapsedRealtime();}
 final Runnable tick=new Runnable(){public void run(){
  long now=SystemClock.elapsedRealtime(),left=Air.end-now;int dim=prefs.getInt("dim",5);
  String time=android.text.format.DateFormat.format("HH:mm",System.currentTimeMillis()).toString();
  clock.setText((left>0?"Pausa em "+((left+59999)/60000)+" min     ":"")+time);
  if(Air.end>0&&left<=0&&Air.active!=null){Air.active.timer(0);Air.active.player.pause();}
  if(!MOBILE&&dim>0&&player!=null&&player.isPlaying()&&hasWindowFocus()&&now-lastInput>=dim*60000L){
   screen.setVisibility(0);screen.setText(at(current).name+"    •    "+time);screen.setTranslationY(0);
   int n=(int)(now/30000%5)-2;screen.setPadding(0,dp(60+30*n),0,dp(60-30*n));
  }else if(!MOBILE)screen.setVisibility(8);
  if(player!=null)render();handler.postDelayed(this,1500);
 }};
 protected void onResume(){super.onResume();lastInput=SystemClock.elapsedRealtime();handler.post(tick);}
 protected void onPause(){handler.removeCallbacks(tick);super.onPause();}
 protected void onDestroy(){if(link!=null)MediaController.releaseFuture(link);super.onDestroy();}
}
