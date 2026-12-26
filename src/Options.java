package br.app.lumeguard.beta11;
import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import org.json.*;
import java.io.*;
import java.util.*;

final class Options {
 static final String[] FLAGS="enabled lists clean banners focus video background strict log cookies auto scripts links pro allTikTok safe widgets promos trackers".split(" ");
 static boolean handle(Hub h,String k){
  if(k.equals("profile")){
   new AlertDialog.Builder(h).setTitle("Perfil de proteção").setItems(new String[]{"Padrão • filtros e redirecionamentos","Família • também oculta Shorts e bloqueia TikTok","Compatibilidade • confirma links entre sites"},(d,n)->{
    h.db.p.edit().putBoolean("enabled",true).putBoolean("lists",true).putBoolean("safe",true)
     .putBoolean("trackers",true).putBoolean("strict",n!=2).putBoolean("scripts",false)
     .putBoolean("focus",n==1).putBoolean("allTikTok",n==1).apply();
    changed(h);
   }).show();return true;
  }
  if(k.equals("diagnostic")){
   ConnectivityManager cm=h.getSystemService(ConnectivityManager.class);
   NetworkCapabilities caps=cm.getNetworkCapabilities(cm.getActiveNetwork());
   String msg="Proteção local: "+(Guard.running?(Guard.wall?"Firewall":"DNS IPv4 e IPv6"):"desligada")+
    "\nConsultas DNS na sessão: "+Guard.queries.get()+"\nListas: "+(h.db.healthy()?"carregadas":"verifique a atualização")+
    "\nRede validada pelo Android: "+(caps!=null&&caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)?"sim":"não")+
    "\nEconomia de bateria: "+(h.getSystemService(PowerManager.class).isPowerSaveMode()?"ligada":"desligada")+
    "\n\nDNS próprio ou criptografado pode escapar do filtro. O YouTube interno usa regras separadas.";
   new AlertDialog.Builder(h).setTitle("Diagnóstico local").setMessage(msg).setPositiveButton("OK",null).show();return true;
  }
  boolean save=k.equals("export");
  if(!save&&!k.equals("import"))return false;
  Intent i=new Intent(save?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE);
  if(save)i.putExtra(Intent.EXTRA_TITLE,"Lume-config.json");
  try{h.startActivityForResult(i,save?111:112);}catch(Exception e){h.say("Seletor indisponível");}return true;
 }
 static void changed(Hub h){
  h.db.rules();for(Hub.Client x:h.clients.values())x.prepare(x.site);
  if(!h.db.on("background")){h.control("pause");h.stopDeck();}
  if(!h.db.on("log"))h.db.clearLog();
  if(h.db.on("pro")&&h.db.proList.isEmpty())h.update(false);
  h.refresh();h.say("Configurações aplicadas. Recarregue as páginas abertas.");
 }
 static boolean result(Hub h,int r,int code,Intent data){
  if(r!=111&&r!=112)return false;
  if(code!=Activity.RESULT_OK||data==null||data.getData()==null)return true;
  Uri uri=data.getData();if(!"content".equals(uri.getScheme()))return true;
  new Thread(()->{
   try{
    if(r==111){
     JSONObject o=new JSONObject().put("lume",1);
     for(String key:FLAGS)o.put(key,h.db.on(key));
     for(String key:new String[]{"allow","deny","favorites"})o.put(key,h.db.p.getString(key,""));
     byte[] bytes=o.toString().getBytes("UTF-8");if(bytes.length>524288)throw new IOException();
     try(OutputStream out=h.getContentResolver().openOutputStream(uri,"wt")){out.write(bytes);}
     h.runOnUiThread(()->h.say("Arquivo salvo. Guarde seus links em local privado."));return;
    }
    ByteArrayOutputStream buf=new ByteArrayOutputStream();
    try(InputStream in=h.getContentResolver().openInputStream(uri)){
     int n;byte[] b=new byte[4096];while((n=in.read(b))!=-1){if(buf.size()+n>524288)throw new IOException();buf.write(b,0,n);}
    }
    JSONObject o=new JSONObject(buf.toString("UTF-8"));if(o.getInt("lume")!=1)throw new IOException();
    SharedPreferences.Editor edit=h.db.p.edit();
    for(String key:FLAGS)edit.putBoolean(key,o.getBoolean(key));
    for(String key:new String[]{"allow","deny"})edit.putString(key,String.join("\n",Engine.domains(o.getString(key))));
    LinkedHashSet<String> fav=new LinkedHashSet<>();
    for(String u:o.getString("favorites").split("\n"))if(!Engine.host(u).isEmpty()&&u.length()<=2048)fav.add(u);
    edit.putString("favorites",String.join("\n",fav));
    h.runOnUiThread(()->{if(!h.isDestroyed()&&!h.isFinishing())new AlertDialog.Builder(h).setTitle("Substituir filtros e favoritos?")
     .setMessage("Use somente um arquivo seu. Ele pode desativar filtros ou permitir domínios. Favoritos: "+fav.size())
     .setNegativeButton("Cancelar",null).setPositiveButton("Restaurar",(d,n)->{edit.apply();changed(h);}).show();});
   }catch(Exception e){h.runOnUiThread(()->h.say("Não foi possível usar o arquivo. Limite de 512 KB."));}
  }).start();return true;
 }
}
