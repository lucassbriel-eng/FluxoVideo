package br.com.fluxovideo;

import android.app.PendingIntent;
import android.content.Intent;
import androidx.media3.common.AudioAttributes;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.util.UnstableApi;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.MergingMediaSource;
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider;
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy;
import androidx.media3.session.MediaSession;
import androidx.media3.session.MediaSessionService;
import androidx.annotation.NonNull;
import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.ArrayList;
import java.util.List;

@UnstableApi public class PlaybackService extends MediaSessionService {
    private MediaSession session;
    @Override public void onCreate() {
        super.onCreate();
        DefaultMediaSourceFactory delegate = new DefaultMediaSourceFactory(this);
        MediaSource.Factory factory = new MediaSource.Factory() {
            @Override public MediaSource createMediaSource(MediaItem item) {
                MediaSource video = delegate.createMediaSource(item);
                String audio = item.mediaMetadata.extras==null ? null : item.mediaMetadata.extras.getString("audioUrl");
                return audio==null ? video : new MergingMediaSource(video,delegate.createMediaSource(MediaItem.fromUri(audio)));
            }
            @Override public int[] getSupportedTypes(){return delegate.getSupportedTypes();}
            @Override public MediaSource.Factory setDrmSessionManagerProvider(DrmSessionManagerProvider p){delegate.setDrmSessionManagerProvider(p);return this;}
            @Override public MediaSource.Factory setLoadErrorHandlingPolicy(LoadErrorHandlingPolicy p){delegate.setLoadErrorHandlingPolicy(p);return this;}
        };
        ExoPlayer player = new ExoPlayer.Builder(this).setMediaSourceFactory(factory).build();
        player.setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true);
        player.setHandleAudioBecomingNoisy(true);
        PendingIntent intent=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        session=new MediaSession.Builder(this,player).setSessionActivity(intent).setCallback(new MediaSession.Callback(){
            @Override public ListenableFuture<List<MediaItem>> onAddMediaItems(MediaSession s, MediaSession.ControllerInfo controller, List<MediaItem> items){
                List<MediaItem> resolved=new ArrayList<>();
                for(MediaItem item:items){if(item.localConfiguration!=null)resolved.add(item);else if(item.requestMetadata.mediaUri!=null)resolved.add(item.buildUpon().setUri(item.requestMetadata.mediaUri).build());}
                return Futures.immediateFuture(resolved);
            }
        }).build();
    }
    @Override public MediaSession onGetSession(@NonNull MediaSession.ControllerInfo controllerInfo){return session;}
    @Override public void onDestroy(){if(session!=null){session.getPlayer().release();session.release();session=null;}super.onDestroy();}
}
