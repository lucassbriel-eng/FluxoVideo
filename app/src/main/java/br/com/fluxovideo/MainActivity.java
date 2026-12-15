package br.com.fluxovideo;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.media3.common.*;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.session.MediaController;
import androidx.media3.session.SessionToken;
import androidx.media3.ui.PlayerView;
import com.bumptech.glide.Glide;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.json.*;

@UnstableApi public class MainActivity extends Activity {
    private final int BG=0xff101216, PANEL=0xff20252c, WHITE=0xffeff4f6, MUTED=0xffa6b0bb, ACCENT=0xff75e5ce;
    private final ExecutorService io=Executors.newFixedThreadPool(2);
    private ListenableFuture<MediaController> connection;
    private MediaController controller;
    private LinearLayout root, feed, now, actions;
    private PlayerView playerView;
    private EditText query;
    private TextView status, nowTitle, nowChannel;
    private int searchSeq, playSeq;
    private String currentUrl;
    private final LinkedHashMap<String,YouTubeSource.Video> saved=new LinkedHashMap<>();
    private int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    private TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);return t;}
    private LinearLayout column(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout row(){LinearLayout l=new LinearLayout(this);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private GradientDrawable bg(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private Button button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setTextColor(ACCENT);b.setOnClickListener(v->action.run());return b;}
    @Override public void onCreate(Bundle state){super.onCreate(state);loadSaved();buildUi();
        connection=new MediaController.Builder(this,new SessionToken(this,new ComponentName(this,PlaybackService.class))).buildAsync();
        connection.addListener(()->{if(isDestroyed())return;try{controller=connection.get();playerView.setPlayer(controller);controller.addListener(new Player.Listener(){@Override public void onPlayerError(PlaybackException e){status.setText("Falha na reprodução. Abra novamente para renovar o link.");}@Override public void onMediaMetadataChanged(MediaMetadata m){nowTitle.setText(m.title);nowChannel.setText(m.artist);now.setVisibility(View.VISIBLE);}});if(controller.getMediaItemCount()>0){now.setVisibility(View.VISIBLE);nowTitle.setText(controller.getMediaMetadata().title);nowChannel.setText(controller.getMediaMetadata().artist);MediaItem current=controller.getCurrentMediaItem();if(current!=null)currentUrl=current.mediaId;}}catch(Exception e){status.setText("Não foi possível conectar ao player.");}},androidx.core.content.ContextCompat.getMainExecutor(this));
        if(android.os.Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},12);
        search("música brasileira");handleIntent(getIntent());
    }
    private void buildUi(){root=column();root.setBackgroundColor(BG);root.setPadding(dp(12),dp(8),dp(12),dp(8));root.setOnApplyWindowInsetsListener((v,insets)->{if(android.os.Build.VERSION.SDK_INT>=30){android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars());v.setPadding(dp(12)+i.left,dp(8)+i.top,dp(12)+i.right,dp(8)+i.bottom);}return insets;});setContentView(root);
        TextView brand=text("▶  FLUXO VÍDEO",22,ACCENT);brand.setTypeface(null,Typeface.BOLD);root.addView(brand);
        TextView sub=text("Seu espaço para descobrir e ouvir",12,MUTED);root.addView(sub);
        LinearLayout searchRow=row();query=new EditText(this);query.setSingleLine(true);query.setHint("Buscar ou colar link do YouTube");query.setTextColor(WHITE);query.setHintTextColor(MUTED);query.setTextSize(14);query.setImeOptions(EditorInfo.IME_ACTION_SEARCH);query.setBackground(bg(PANEL,12));query.setPadding(dp(12),dp(10),dp(12),dp(10));searchRow.addView(query,new LinearLayout.LayoutParams(0,dp(48),1));searchRow.addView(button("Buscar",()->submit()));root.addView(searchRow);query.setOnEditorActionListener((v,id,event)->{if(id==EditorInfo.IME_ACTION_SEARCH){submit();return true;}return false;});
        LinearLayout nav=row();nav.addView(button("Início",()->search("música brasileira")),new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(button("Música",()->search("músicas populares")),new LinearLayout.LayoutParams(0,dp(48),1));nav.addView(button("Salvos",()->showSaved()),new LinearLayout.LayoutParams(0,dp(48),1));root.addView(nav);
        now=column();now.setVisibility(View.GONE);playerView=new PlayerView(this);playerView.setUseController(true);now.addView(playerView,new LinearLayout.LayoutParams(-1,dp(190)));nowTitle=text("",17,WHITE);nowTitle.setTypeface(null,Typeface.BOLD);now.addView(nowTitle);nowChannel=text("",13,MUTED);now.addView(nowChannel);actions=row();actions.addView(button("Só áudio",()->{if(currentUrl!=null)play(currentUrl,true);}),new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(button("Vídeo",()->{if(currentUrl!=null)play(currentUrl,false);}),new LinearLayout.LayoutParams(0,dp(48),1));actions.addView(button("Fechar",()->{playSeq++;if(controller!=null){controller.stop();controller.clearMediaItems();}now.setVisibility(View.GONE);currentUrl=null;}),new LinearLayout.LayoutParams(0,dp(48),1));now.addView(actions);root.addView(now);
        status=text("",13,MUTED);status.setPadding(0,dp(5),0,dp(8));root.addView(status);ScrollView scroll=new ScrollView(this);feed=column();scroll.addView(feed);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
    }
    private void submit(){String s=query.getText().toString().trim();if(s.isEmpty())return;((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);if(YouTubeSource.validUrl(s))play(s,false);else search(s);}
    private void search(String s){int token=++searchSeq;status.setText("Buscando no YouTube…");feed.removeAllViews();io.execute(()->{try{var items=YouTubeSource.search(s);runOnUiThread(()->{if(isDestroyed()||token!=searchSeq)return;render(items);status.setText(items.isEmpty()?"Nenhum vídeo encontrado.":"Resultados • "+s);});}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&token==searchSeq)status.setText("Busca indisponível. Confira a conexão e tente novamente.");});}});}
    private void showSaved(){searchSeq++;render(new ArrayList<>(saved.values()));status.setText(saved.isEmpty()?"Nenhum vídeo salvo.":"Vídeos salvos neste aparelho");}
    private void render(List<YouTubeSource.Video> videos){feed.removeAllViews();for(var item:videos){LinearLayout card=column();card.setPadding(dp(0),dp(8),dp(0),dp(8));ImageView img=new ImageView(this);img.setScaleType(ImageView.ScaleType.CENTER_CROP);img.setBackground(bg(PANEL,8));img.setContentDescription("Miniatura de "+item.title());card.addView(img,new LinearLayout.LayoutParams(-1,dp(190)));if(!item.thumbnail().isEmpty())Glide.with(this).load(item.thumbnail()).into(img);img.setOnClickListener(v->play(item.url(),false));TextView title=text(item.title(),16,WHITE);title.setTypeface(null,Typeface.BOLD);title.setPadding(dp(4),dp(8),0,0);card.addView(title);title.setOnClickListener(v->play(item.url(),false));LinearLayout meta=row();TextView channel=text(item.channel(),13,MUTED);meta.addView(channel,new LinearLayout.LayoutParams(0,-2,1));Button star=button(saved.containsKey(item.url())?"Salvo":"Salvar",()->{});star.setOnClickListener(v->{if(saved.containsKey(item.url())){saved.remove(item.url());star.setText("Salvar");}else{saved.put(item.url(),item);star.setText("Salvo");}persist();});meta.addView(star);meta.addView(button("Áudio",()->play(item.url(),true)));card.addView(meta);feed.addView(card);}}
    private void play(String url,boolean audio){if(controller==null){status.setText("Player ainda conectando. Tente novamente.");return;}int token=++playSeq;status.setText("Abrindo "+(audio?"áudio":"vídeo")+"…");io.execute(()->{try{var media=YouTubeSource.resolve(url,audio);runOnUiThread(()->{if(isDestroyed()||token!=playSeq)return;currentUrl=url;Bundle extra=new Bundle();if(media.audioUrl()!=null)extra.putString("audioUrl",media.audioUrl());MediaMetadata.Builder md=new MediaMetadata.Builder().setTitle(media.title()).setArtist(media.channel()).setExtras(extra);if(!media.thumbnail().isEmpty())md.setArtworkUri(Uri.parse(media.thumbnail()));MediaItem item=new MediaItem.Builder().setMediaId(url).setUri(media.url()).setRequestMetadata(new MediaItem.RequestMetadata.Builder().setMediaUri(Uri.parse(media.url())).build()).setMediaMetadata(md.build()).build();controller.setMediaItem(item);controller.prepare();controller.play();now.setVisibility(View.VISIBLE);playerView.setVisibility(audio?View.GONE:View.VISIBLE);nowTitle.setText(media.title());nowChannel.setText(media.channel());status.setText(audio?"Modo áudio • pode bloquear a tela":"Reproduzindo • pode sair do app");});}catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&token==playSeq)status.setText("Não foi possível abrir. O YouTube pode ter restringido este conteúdo ou alterado o acesso.");});}});}
    private void persist(){JSONArray a=new JSONArray();for(var v:saved.values()){try{a.put(new JSONObject().put("url",v.url()).put("title",v.title()).put("channel",v.channel()).put("thumbnail",v.thumbnail()));}catch(JSONException ignored){}}getSharedPreferences("local",0).edit().putString("saved",a.toString()).apply();}
    private void loadSaved(){try{JSONArray a=new JSONArray(getSharedPreferences("local",0).getString("saved","[]"));for(int i=0;i<a.length();i++){JSONObject o=a.getJSONObject(i);var v=new YouTubeSource.Video(o.getString("url"),o.getString("title"),o.optString("channel"),o.optString("thumbnail"));saved.put(v.url(),v);}}catch(JSONException ignored){}}
    private void handleIntent(Intent intent){if(Intent.ACTION_SEND.equals(intent.getAction())){String s=intent.getStringExtra(Intent.EXTRA_TEXT);if(s!=null){query.setText(s);if(YouTubeSource.validUrl(s.trim()))query.postDelayed(()->play(s.trim(),false),800);}}}
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleIntent(intent);}
    @Override protected void onDestroy(){io.shutdownNow();if(playerView!=null)playerView.setPlayer(null);if(connection!=null)MediaController.releaseFuture(connection);super.onDestroy();}
}
