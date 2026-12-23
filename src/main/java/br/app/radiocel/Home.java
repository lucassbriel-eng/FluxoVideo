package br.app.radiocel;
import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import androidx.media3.common.*;
import androidx.media3.session.*;
import androidx.media3.session.MediaController;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;
public class Home extends Activity {
 static final int ink=0xff100f1b,light=0xfffaf9ff,muted=0xffb4afc9,lilac=0xffb9acff,panel=0xff211f32;
 SharedPreferences p;LinearLayout tabs,list,hero;TextView play,title,location,state,clock;EditText search;ScrollView scroll;
 MediaController player;ListenableFuture<MediaController> future;int tab,current;boolean compact;
 int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
 GradientDrawable box(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 TextView text(String s,int size,int color,boolean bold){
  TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",0));t.setGravity(17);t.setSingleLine(true);t.setEllipsize(TextUtils.TruncateAt.END);return t;
 }
 LinearLayout line(boolean col){LinearLayout l=new LinearLayout(this);l.setOrientation(col?1:0);l.setGravity(16);return l;}
 void flex(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
 TextView action(String s,int size,String label,Runnable r){
  TextView v=text(s,size,light,true);v.setContentDescription(label);v.setMinHeight(dp(48));v.setOnClickListener(x->r.run());return v;
 }
 void timer(){
  String[] opts={"15 minutos","30 minutos","45 minutos","1 hora","Desativar"};
  new AlertDialog.Builder(this).setTitle("Desligar em").setItems(opts,(d,i)->{if(Air.active!=null){Air.active.timer(new int[]{15,30,45,60,0}[i]);time();}}).show();
 }
 void time(){long left=Air.end-SystemClock.elapsedRealtime();clock.setText(left>0?"◷  "+((left+59999)/60000)+" min":"◷  Timer");}
 Runnable tick=new Runnable(){public void run(){time();clock.postDelayed(this,2000);}};
 public void onCreate(Bundle b){
  super.onCreate(b);p=getSharedPreferences("radio",0);current=0;tab=0;
  compact=getResources().getConfiguration().screenHeightDp<600;
  LinearLayout root=line(true);root.setFitsSystemWindows(true);root.setBackgroundColor(ink);root.setGravity(Gravity.TOP);setContentView(root);
  LinearLayout frame=line(true);frame.setPadding(dp(16),dp(4),dp(16),0);root.addView(frame,-1,-1);
  LinearLayout bar=line(false);bar.addView(new ImageView(this){{setImageResource(R.drawable.radio);}},dp(36),dp(36));
  TextView logo=text("Rádio +",25,light,true);logo.setGravity(16);flex(bar,logo);
  clock=action("◷  Timer",14,"Temporizador",this::timer);clock.setTextColor(lilac);bar.addView(clock,dp(90),dp(48));frame.addView(bar);
  hero=line(true);hero.setPadding(dp(14),dp(compact?4:15),dp(14),dp(compact?4:12));
  GradientDrawable grad=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff6947c3,0xff422a89,0xff28204c});grad.setCornerRadius(dp(24));hero.setBackground(grad);
  LinearLayout head=line(false);LinearLayout info=line(true);
  state=text("PRONTA PARA OUVIR",11,0xffe1dbff,true);state.setLetterSpacing(.08f);title=text("",compact?19:26,light,true);location=text("",13,0xffe0d9ff,false);
  for(TextView v:new TextView[]{state,title,location}){v.setGravity(16);info.addView(v,-1,-2);}flex(head,info);
  View wave=new View(this){
   Paint paint=new Paint(3);
   protected void onDraw(Canvas c){paint.setStrokeWidth(dp(3));paint.setStrokeCap(Paint.Cap.ROUND);boolean on=player!=null&&player.isPlaying();double phase=on?SystemClock.uptimeMillis()/180.:0;
    for(int i=0;i<15;i++){float x=(i+.5f)*getWidth()/15f,y=getHeight()/2f,h=(float)(y*(.08+.79*Math.abs(Math.sin(i*.8+phase)*Math.sin(i*.22))));paint.setColor(i%3==0?0xff99f5dd:0xffd5caff);c.drawLine(x,y-h,x,y+h,paint);}if(on)postInvalidateDelayed(70);}
  };wave.setTag("wave");head.addView(wave,dp(72),dp(54));
  LinearLayout buttons=line(false);TextView prev=action("❮",22,"Estação anterior",()->step(-1)),next=action("❯",22,"Próxima estação",()->step(1));
  play=action("▶  Ouvir",16,"Ouvir ou pausar",()->{if(player==null)return;if(player.getPlayWhenReady()&&player.getPlayerError()==null)player.pause();else tune(current);});
  play.setBackground(box(light,30));play.setTextColor(ink);
  flex(buttons,prev);buttons.addView(play,dp(126),dp(48));flex(buttons,next);
  if(compact&&getResources().getConfiguration().screenWidthDp>550){hero.setOrientation(0);flex(hero,head);hero.addView(buttons,dp(250),-2);}
  else{hero.addView(head);buttons.setPadding(0,dp(compact?3:13),0,0);hero.addView(buttons);}
  frame.addView(hero);
  tabs=line(false);frame.addView(tabs,-1,dp(58));
  search=new EditText(this);search.setContentDescription("Pesquisar");search.setHint("Buscar rádio, cidade ou frequência");search.setSingleLine(true);search.setTextSize(14);search.setTextColor(light);search.setHintTextColor(muted);search.setPadding(dp(16),0,dp(12),0);search.setBackground(box(panel,15));frame.addView(search,-1,dp(46));
  scroll=new ScrollView(this);list=line(true);list.setPadding(0,dp(6),0,dp(20));scroll.addView(list);frame.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int b,int c){}public void onTextChanged(CharSequence s,int a,int b,int c){}public void afterTextChanged(Editable e){rows();scroll.scrollTo(0,0);}});
  filters();render();
  future=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,Air.class))).buildAsync();
  future.addListener(()->{try{if(isDestroyed())return;player=future.get();player.addListener(new Player.Listener(){public void onEvents(Player x,Player.Events e){render();}});render();}catch(Exception e){state.setText("FALHA AO INICIAR");}},this::runOnUiThread);
 }
 protected void onResume(){super.onResume();tick.run();}
 protected void onPause(){clock.removeCallbacks(tick);super.onPause();}
 protected void onDestroy(){MediaController.releaseFuture(future);super.onDestroy();}
 void render(){
  int old=current;if(player!=null&&player.getMediaItemCount()>0)current=player.getCurrentMediaItemIndex();
  String[] a=Air.all[current];title.setText(a[0]);location.setText(a[1]+" FM   •   "+a[2]);
  boolean error=player!=null&&player.getPlayerError()!=null,on=player!=null&&player.isPlaying(),busy=player!=null&&player.getPlayWhenReady()&&!error;
  state.setText(error?"SINAL INDISPONÍVEL":on?"●  AO VIVO":busy?"CONECTANDO…":"RÁDIO VIA INTERNET");state.setTextColor(on?0xff9ff9d4:0xffdfd6ff);play.setText(error?"Tentar de novo":busy?"Ⅱ   Pausar":"▶   Ouvir");hero.findViewWithTag("wave").invalidate();if(old!=current)rows();
 }
 void tune(int id){if(player==null)return;player.seekToDefaultPosition(id);player.prepare();player.play();}
 String key(String s){return java.text.Normalizer.normalize(s.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replace('.',',');}
 boolean visible(int i){return (tab==0||tab==1&&i>=12&&i<19||tab==2&&p.getBoolean("f"+i,i==0))&&key(Air.all[i][0]+" "+Air.all[i][1]+" "+Air.all[i][2]).contains(key(search.getText().toString().trim()));}
 void step(int n){for(int j=1;j<=Air.all.length;j++){int i=(current+n*j+Air.all.length)%Air.all.length;if(visible(i)){tune(i);return;}}}
 void filters(){
  tabs.removeAllViews();for(int j=0;j<3;j++){int i=j;String s=new String[]{"Todas","Evangélicas","Favoritas"}[i];TextView t=action(s,14,s,()->{tab=i;search.setText("");filters();scroll.scrollTo(0,0);});t.setTextColor(tab==j?ink:muted);if(tab==j)t.setBackground(box(lilac,22));t.setMinHeight(dp(40));flex(tabs,t);}rows();
 }
 void rows(){
  list.removeAllViews();for(int j=0;j<Air.all.length;j++){if(!visible(j))continue;int id=j;String[] a=Air.all[id];LinearLayout r=line(false);r.setPadding(dp(9),dp(9),dp(2),dp(9));r.setBackground(box(id==current?0xff342b57:ink,17));r.setOnClickListener(v->tune(id));
   int color=new int[]{0xffb8acff,0xff91e5db,0xffffc79a,0xfff8acca,0xff92cbff}[j%5];TextView freq=text(a[1],15,color,true);freq.setBackground(box(0x22ffffff& (color&0xffffff|0x22_000000),14));r.addView(freq,dp(56),dp(51));
   LinearLayout labels=line(true);labels.setPadding(dp(12),0,0,0);TextView name=text(a[0],16,light,true),place=text(a[2],13,muted,false);name.setGravity(16);place.setGravity(16);labels.addView(name,-1,-2);labels.addView(place,-1,-2);flex(r,labels);
   boolean saved=p.getBoolean("f"+id,id==0);TextView heart=action(saved?"♥":"♡",24,(saved?"Remover dos favoritos ":"Favoritar ")+a[0],()->{p.edit().putBoolean("f"+id,!saved).apply();rows();});heart.setTextColor(saved?0xffff94bb:muted);r.addView(heart,dp(49),dp(49));list.addView(r);
  }if(list.getChildCount()==0)list.addView(text(tab==2?"Toque no coração para salvar uma rádio.":"Nenhuma estação encontrada.",14,muted,false),-1,dp(90));
 }
}