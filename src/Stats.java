package br.app.lumeguard.beta11;
import android.content.*;
import java.time.LocalDate;
import org.json.JSONArray;

// Local counts only. No domains, applications, or packet contents.
final class Stats {
 private static long pending,day=-1;
 static synchronized void block(Context c){
  long today=LocalDate.now().toEpochDay();
  if(day!=today){flush(c);day=today;}
  if(++pending>=25)flush(c);
 }
 static synchronized void flush(Context c){
  if(pending==0)return;
  SharedPreferences p=c.getSharedPreferences("dnsTotals",0);
  String key=Long.toString(day);
  SharedPreferences.Editor e=p.edit().putLong(key,p.getLong(key,0)+pending);
  for(String k:p.getAll().keySet())if(Long.parseLong(k)<day-29)e.remove(k);
  e.apply();pending=0;
 }
 static synchronized JSONArray report(Context c){
  flush(c);
  long day=LocalDate.now().toEpochDay(),total=0;
  SharedPreferences p=c.getSharedPreferences("dnsTotals",0);
  JSONArray result=new JSONArray();
  for(int n=0;n<30;n++){
   total+=p.getLong(Long.toString(day-n),0);
   if(n==0||n==6||n==29)result.put(total);
  }
  return result;
 }
 static synchronized void reset(Context c){
  pending=0;c.getSharedPreferences("dnsTotals",0).edit().clear().apply();
 }
}
