package br.app.lumeguard.beta11;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.util.*;

final class Apps {
 static void show(Hub h,boolean wall){
  if(Guard.running){h.say("Desligue o modo atual para mudar os aplicativos");return;}
  SharedPreferences prefs=h.db.p;
  String key=wall?"wallApps":"excluded";
  Set<String> chosen=new HashSet<>(prefs.getStringSet(key,Collections.emptySet()));
  PackageManager pm=h.getPackageManager();
  h.say("Consultando aplicativos…");
  new Thread(()->{
   Map<Integer,List<ApplicationInfo>> groups=new HashMap<>();
   for(ApplicationInfo a:pm.getInstalledApplications(0)){
    if(a.uid==android.os.Process.myUid()||!a.enabled)continue;
    if(pm.checkPermission("android.permission.INTERNET",a.packageName)!=PackageManager.PERMISSION_GRANTED)continue;
    groups.computeIfAbsent(a.uid,k->new ArrayList<>()).add(a);
   }
   TreeMap<String,List<ApplicationInfo>> entries=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
   Set<String> valid=new HashSet<>();
   for(List<ApplicationInfo> group:groups.values()){
    List<String> names=new ArrayList<>(),packages=new ArrayList<>();boolean sys=false;
    for(ApplicationInfo a:group){
     names.add(a.loadLabel(pm).toString().replaceAll("[\\p{Cntrl}]"," "));
     packages.add(a.packageName);valid.add(a.packageName);
     sys|=(a.flags&ApplicationInfo.FLAG_SYSTEM)!=0;
    }
    entries.put(String.join(", ",names)+(sys?"  ·  Sistema":"")+"\n"+String.join(", ",packages),group);
   }
   chosen.retainAll(valid);
   h.runOnUiThread(()->{
    if(h.isFinishing()||h.isDestroyed())return;
    LinearLayout body=new LinearLayout(h);body.setOrientation(1);
    TextView info=new TextView(h);info.setPadding(h.dp(20),10,h.dp(20),10);
    info.setText(wall?"Marque os apps que ficarão sem rede no modo Firewall. Evite serviços do sistema.":"Marque os apps que ficarão fora do filtro DNS. Apps com o mesmo identificador aparecem juntos.");
    body.addView(info);
    EditText search=new EditText(h);search.setHint("Buscar por nome ou pacote");search.setSingleLine();body.addView(search);
    ListView list=new ListView(h);body.addView(list,-1,h.dp(340));
    List<String> rows=new ArrayList<>(entries.keySet());
    BaseAdapter adapter=new BaseAdapter(){
     public int getCount(){return rows.size();}
     public String getItem(int i){return rows.get(i);}
     public long getItemId(int i){return i;}
     public View getView(int i,View old,ViewGroup parent){
      CheckBox b=old==null?new CheckBox(h):(CheckBox)old;
      String name=getItem(i);List<ApplicationInfo> apps=entries.get(name);
      b.setPadding(12,26,18,26);b.setTextSize(14);b.setText(name);
      b.setOnCheckedChangeListener(null);b.setChecked(chosen.contains(apps.get(0).packageName));
      b.setOnCheckedChangeListener((v,on)->{for(ApplicationInfo a:apps)if(on)chosen.add(a.packageName);else chosen.remove(a.packageName);});
      return b;
     }
    };
    list.setAdapter(adapter);
    search.addTextChangedListener(new TextWatcher(){
     public void beforeTextChanged(CharSequence s,int a,int b,int c){}
     public void afterTextChanged(Editable e){}
     public void onTextChanged(CharSequence s,int a,int b,int c){
      rows.clear();for(String n:entries.keySet())if(n.toLowerCase(Locale.ROOT).contains(s.toString().toLowerCase(Locale.ROOT)))rows.add(n);
      adapter.notifyDataSetChanged();
     }
    });
    new AlertDialog.Builder(h).setTitle(wall?"Bloquear internet":"Excluir da proteção DNS").setView(body).setNegativeButton("Cancelar",null)
     .setPositiveButton("Salvar",(d,i)->{prefs.edit().putStringSet(key,chosen).apply();h.refresh();}).show();
   });
  }).start();
 }
}
