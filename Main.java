package br.app.centralsala2;
import android.app.*;
import android.content.*;
import android.graphics.drawable.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.widget.*;
public class Main extends Activity{
 static Main shown;LinearLayout body;EditText query,host,key,site;TextView status;SharedPreferences p;
 int d(int a){return (int)(a*getResources().getDisplayMetrics().density);}
 TextView label(String s,int sz,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(sz);t.setTextColor(color);t.setPadding(0,d(6),0,d(5));body.addView(t);return t;}
 EditText field(String h,String v){EditText t=new EditText(this);t.setSingleLine(true);t.setHint(h);t.setText(v);t.setTextSize(16);body.addView(t,-1,d(52));return t;}
 void button(LinearLayout l,String name,Runnable run){
 Button b=new Button(this);b.setText(name);b.setAllCaps(false);b.setTextSize(15);b.setTextColor(0xffffffff);Button.OnFocusChangeListener style=(v,on)->{GradientDrawable g=new GradientDrawable();g.setCornerRadius(d(14));g.setColor(on?0xff61e5ca:0xff1a3449);b.setTextColor(on?0xff081721:0xffffffff);v.setBackground(g);};style.onFocusChange(b,false);b.setOnFocusChangeListener(style);b.setOnClickListener(v->run.run());LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,d(51),1);lp.setMargins(0,d(5),d(8),d(5));l.addView(b,lp);}
 LinearLayout row(){LinearLayout r=new LinearLayout(this);body.addView(r);return r;}
 public void onCreate(Bundle state){
 super.onCreate(state);p=getSharedPreferences("local",0);ScrollView sc=new ScrollView(this);sc.setBackgroundColor(0xff0a1624);body=new LinearLayout(this);body.setOrientation(1);body.setPadding(d(38),d(16),d(38),d(40));sc.addView(body);setContentView(sc);
 label("Central Sala 2",30,0xffffffff);status=label("Atalhos do Fire TV",14,0xff63dfc8);
 LinearLayout r=row();button(r,"Portal FM",()->open("radio","Portal FM"));button(r,"Jogo do Galo",()->open("jogo","Galo"));button(r,"Louvores",()->open("video","louvores"));
 r.getChildAt(0).requestFocus();
 query=field("Digite ou dite o nome da estação, jogo, programa ou vídeo","");
 r=row();button(r,"Rádio",()->go("radio"));button(r,"Jogo",()->go("jogo"));button(r,"Programa",()->go("programa"));button(r,"YouTube",()->go("video"));
 label("Transmissões",20,0xffffffff);site=field("Multicanais • deixe vazio para pesquisar em vários sites",p.getString("site",""));
 button(row(),"Salvar site",()->{String s=site.getText().toString().trim().toLowerCase(java.util.Locale.ROOT).replaceFirst("^https?://","").split("/",-1)[0];if(!s.isEmpty()&&!s.matches("[a-z0-9.-]+[.][a-z]{2,}")){say("Confira o domínio");return;}p.edit().putString("site",s).apply();say("Preferência salva");});
 label("Conectar à Alexa",21,0xffffffff);label("Use os dados da sua instalação da skill. A conexão consulta a AWS enquanto estiver ligada.",14,0xffbed2df);
 host=field("Endereço HTTPS da função Lambda",p.getString("url",""));key=field("Código privado",p.getString("key",""));key.setInputType(129);
 r=row();button(r,"Conectar",()->{String u=host.getText().toString().trim(),k=key.getText().toString().trim();if(!u.matches("https://[a-z0-9]+[.]lambda-url[.]us-east-1[.]on[.]aws/?")||!k.matches("[A-Za-z0-9_-]{24,80}")){say("Confira o endereço e o código privado");return;}
 p.edit().putString("url",u).putString("key",k).apply();if(Build.VERSION.SDK_INT>=33)requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},7);
 startService(new Intent(this,Link.class));say("Conectando…");});
 button(r,"Desconectar",()->{stopService(new Intent(this,Link.class));p.edit().remove("key").remove("pending").apply();key.setText("");say("Desconectado");});
 }
 void say(String s){status.setText(s);Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void go(String kind){String s=query.getText().toString().trim();if(s.isEmpty())say("Informe o que deseja abrir");else open(kind,s);}
 void open(String kind,String s){try{startActivity(route(this,kind,s));}catch(Exception e){say("Instale a edição de voz deste aplicativo");}}
 static Intent route(Context c,String kind,String s){
 if(kind.equals("radio"))return new Intent("android.media.action.MEDIA_PLAY_FROM_SEARCH").setClassName("br.app.radio.voz","br.app.radio.Voice").putExtra("query",s);
 if(kind.equals("video"))return new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.youtube.com/results?search_query="+Uri.encode(s))).setPackage("br.com.audiolivre.salafluida");
 if(!kind.equals("jogo")&&!kind.equals("programa"))throw new IllegalArgumentException();
 String host=c.getSharedPreferences("local",0).getString("site","");
 if(kind.equals("jogo"))s=s.replaceAll("(?iu)\\bgalo\\b","Atlético Mineiro")+" jogo hoje onde assistir canal";
 else s+=" ao vivo programação canal";
 return new Intent(Intent.ACTION_SEARCH).setPackage("br.navegador.voz").putExtra("query",host.isEmpty()?"Multicanais "+s:"site:"+host+" "+s);
 }
 protected void onResume(){super.onResume();shown=this;status.setText(Link.state);String q=p.getString("pending","");if(!q.isEmpty()){p.edit().remove("pending").apply();try{org.json.JSONObject j=new org.json.JSONObject(q);if(j.getLong("exp")>System.currentTimeMillis()/1000)open(j.getString("kind"),j.getString("q"));}catch(Exception e){}}}
 protected void onPause(){shown=null;super.onPause();}
}