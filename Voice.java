package br.app.radio;
import android.app.Activity;
import android.content.Intent;
import java.util.*;
public class Voice extends Activity{
 static String norm(String v){return java.text.Normalizer.normalize(v.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").replaceAll("[^a-z0-9]+"," ").trim();}
 public static int match(String s){
 if(s==null||s.length()>220)return -1;
 String q=" "+norm(s)+" ";
 String[] names={"portal|corinto|100 5","itatiaia","alpha|alfa fm","nativa","bh fm","jovem pan","bandnews|band news","antena 1|antena um","band fm","cbn","liberdade","mix fm","107 fm|107 5|cento e sete","melodia fm|97 5","93 fm|noventa e tres","gospel fm","rede aleluia|aleluia","sara brasil","melodia gospel","globo","bandeirantes","tmc bh|tmc belo horizonte","tmc sp|tmc sao paulo","metropolitana","disney","89 fm|radio rock","kiss","jb fm","novabrasil|nova brasil","clube fm"};
 for(int i=0;i<names.length;i++)for(String x:names[i].split("[|]"))if(q.contains(" "+x+" "))return i;
 if(q.contains(" tmc "))return 21;
 if(q.contains(" melodia "))return 13;
 if(q.contains(" evangelica ")||q.contains(" gospel "))return 12;
 return -1;
 }
 public void onCreate(android.os.Bundle b){
 super.onCreate(b);
 int n=match(getIntent().getStringExtra("query"));
 startActivity(new Intent().setClassName(this,"br.app.radio.Main"));
 if(n>=0){
  android.util.Log.i("RadioVoz","Destino "+n);
  final android.content.Context app=getApplicationContext();
  app.startService(new Intent("tune").setClassName(app,"br.app.radio.Air").putExtra("index",n));
  new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(()->app.startService(new Intent("tune").setClassName(app,"br.app.radio.Air").putExtra("index",n)),1100);
 }
 else android.widget.Toast.makeText(this,"Escolha uma estação da lista",0).show();
 finish();
 }
}