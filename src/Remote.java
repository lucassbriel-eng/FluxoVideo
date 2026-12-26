package br.app.lumeguard.beta11;
import android.net.*;
import android.app.*;
import android.content.Intent;
import android.widget.*;

final class Remote{
 static void show(Hub h){
  if(Guard.running){h.say("Desligue o modo local antes de conectar");return;}
  VpnManager manager=h.getSystemService(VpnManager.class);
  if(manager==null){h.say("VPN de plataforma indisponível");return;}
  LinearLayout box=new LinearLayout(h);box.setOrientation(1);box.setPadding(48,0,48,0);
  EditText[] f=new EditText[4];int n=0;
  for(String hint:new String[]{"Servidor (domínio)","Identidade IKE","Usuário","Senha"}){
   EditText v=new EditText(h);v.setSingleLine();v.setHint(hint);v.setInputType(n==3?129:145);box.addView(v);f[n++]=v;
  }
  AlertDialog dialog=new AlertDialog.Builder(h).setTitle("VPN IKEv2 • EAP-MSCHAPv2")
   .setMessage("Use seu provedor com certificado público. O Android guarda o perfil. Substitui a VPN atual e não aplica os filtros DNS locais. Confira a conexão nos ajustes de VPN.")
   .setView(box).setNegativeButton("Voltar",null).setNeutralButton("Remover perfil",(d,i)->{
    try{manager.deleteProvisionedVpnProfile();h.say("Perfil removido");}catch(Exception e){h.say("Nenhum perfil disponível");}
   }).setPositiveButton("Conectar",(d,i)->{
    try{
     Ikev2VpnProfile p=new Ikev2VpnProfile.Builder(f[0].getText().toString().trim(),f[1].getText().toString().trim())
      .setAuthUsernamePassword(f[2].getText().toString(),f[3].getText().toString(),null).build();
     Intent request=manager.provisionVpnProfile(p);
     if(request==null)start(h);else h.startActivityForResult(request,98);
    }catch(Exception e){h.say("Confira o servidor e os dados IKEv2");}
   }).create();
  dialog.getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
 }
 static void start(Hub h){
  try{h.getSystemService(VpnManager.class).startProvisionedVpnProfile();h.say("Conexão solicitada. Confira em VPN no Android.");}
  catch(Exception e){h.say("Não foi possível iniciar a conexão");}
 }
}
