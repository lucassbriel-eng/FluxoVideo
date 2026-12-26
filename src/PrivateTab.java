package br.app.lumeguard.beta11;
import android.app.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.webkit.*;
import androidx.webkit.*;
import java.io.*;
import java.util.*;

public final class PrivateTab extends Activity{
 WebView web;String profile;Store db;
 static void cleanup(){
  try{if(WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)){
   ProfileStore ps=ProfileStore.getInstance();
   for(String p:ps.getAllProfileNames())if(p.startsWith("private-"))try{ps.deleteProfile(p);}catch(Exception ignored){}
  }}catch(Exception|LinkageError ignored){}
 }
 public void onCreate(Bundle b){
  super.onCreate(b);getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
  db=Guard.rules;
  if(db==null||!db.ready){finish();return;}
  LinearLayout box=new LinearLayout(this);box.setOrientation(1);box.setFitsSystemWindows(true);setContentView(box);
  LinearLayout top=new LinearLayout(this);box.addView(top);
  EditText field=new EditText(this);field.setSingleLine();field.setHint("Pesquisa privada ou site");field.setImeOptions(2);
  top.addView(field,new LinearLayout.LayoutParams(0,-2,1));
  Button end=new Button(this);end.setText("Encerrar");top.addView(end);end.setOnClickListener(v->finish());
  try{
   if(!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE))throw new IllegalStateException();
   cleanup();profile="private-"+UUID.randomUUID();web=new WebView(this);WebViewCompat.setProfile(web,profile);
  }catch(Exception|LinkageError e){Toast.makeText(this,"Atualize o Android System WebView para isolar a sessão",1).show();finish();return;}
  box.addView(web,new LinearLayout.LayoutParams(-1,0,1));
  WebSettings s=web.getSettings();s.setAllowContentAccess(false);s.setAllowFileAccess(false);s.setJavaScriptEnabled(true);s.setSupportMultipleWindows(true);s.setCacheMode(WebSettings.LOAD_NO_CACHE);
  CookieManager.getInstance().setAcceptThirdPartyCookies(web,false);
  if(WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT))WebViewCompat.addDocumentStartJavaScript(web,db.injection(false),Collections.singleton("*"));
  web.setWebViewClient(new WebViewClient(){
   public boolean shouldOverrideUrlLoading(WebView w,WebResourceRequest r){
    String h=Engine.host(r.getUrl().toString());
    return h.isEmpty()||(!db.trusted(h)&&db.listed(h))||r.isForMainFrame()&&!r.hasGesture()&&!Engine.same(Engine.host(w.getUrl()),h);
   }
   public WebResourceResponse shouldInterceptRequest(WebView w,WebResourceRequest r){
    String h=Engine.host(r.getUrl().toString());
    return !h.isEmpty()&&!db.trusted(h)&&db.listed(h)?new WebResourceResponse("text/plain","UTF-8",new ByteArrayInputStream(new byte[0])):null;
   }
   public void onPageFinished(WebView w,String u){field.setText(u);w.evaluateJavascript(db.injection(false),null);}
  });
  field.setOnEditorActionListener((v,id,event)->{
   String u=v.getText().toString().trim();
   if(!u.contains("://"))u=u.contains(".")&&!u.contains(" ")?"https://"+u:"https://duckduckgo.com/?q="+android.net.Uri.encode(u);
   String host=Engine.host(u);if(host.isEmpty()||!db.trusted(host)&&db.listed(host))Toast.makeText(this,"Endereço inválido ou bloqueado",0).show();
   else{web.loadUrl(u);web.requestFocus();}return true;
  });
 }
 public void onBackPressed(){if(web!=null&&web.canGoBack())web.goBack();else finish();}
 protected void onDestroy(){if(web!=null){if(web.getParent()!=null)((ViewGroup)web.getParent()).removeView(web);web.destroy();}if(profile!=null)try{ProfileStore.getInstance().deleteProfile(profile);}catch(Exception ignored){}super.onDestroy();}
}
