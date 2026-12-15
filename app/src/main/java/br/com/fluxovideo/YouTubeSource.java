package br.com.fluxovideo;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.RequestBody;
import org.schabi.newpipe.extractor.NewPipe;
import org.schabi.newpipe.extractor.InfoItem;
import org.schabi.newpipe.extractor.ServiceList;
import org.schabi.newpipe.extractor.downloader.Downloader;
import org.schabi.newpipe.extractor.downloader.Request;
import org.schabi.newpipe.extractor.downloader.Response;
import org.schabi.newpipe.extractor.search.SearchInfo;
import org.schabi.newpipe.extractor.stream.*;

final class YouTubeSource {
    record Video(String url, String title, String channel, String thumbnail) {}
    record Resolved(String url, String audioUrl, String title, String channel, String thumbnail, boolean audioOnly) {}
    private static boolean initialized;
    static synchronized void init() {
        if (initialized) return;
        NewPipe.init(new Downloader() {
            final OkHttpClient client = new OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build();
            @Override public Response execute(Request request) throws IOException {
                okhttp3.Request.Builder b = new okhttp3.Request.Builder().url(request.url());
                request.headers().forEach((k, vals) -> vals.forEach(v -> b.addHeader(k, v)));
                byte[] bytes = request.dataToSend();
                String method = request.httpMethod();
                RequestBody body = bytes == null ? null : RequestBody.create(bytes, null);
                if (body == null && (method.equals("POST") || method.equals("PUT") || method.equals("PATCH"))) body = RequestBody.create(new byte[0], null);
                try (okhttp3.Response r = client.newCall(b.method(method, body).build()).execute()) {
                    return new Response(r.code(), r.message(), r.headers().toMultimap(), r.body() == null ? "" : r.body().string(), r.request().url().toString());
                }
            }
        });
        initialized = true;
    }
    static List<Video> search(String query) throws Exception {
        init();
        var service = ServiceList.YouTube;
        SearchInfo result = SearchInfo.getInfo(service.getSearchExtractor(query));
        List<Video> list = new ArrayList<>();
        for (InfoItem item : result.getRelatedItems()) if (item instanceof StreamInfoItem v) {
            var thumbs = v.getThumbnails();
            list.add(new Video(v.getUrl(), v.getName(), v.getUploaderName(), thumbs.isEmpty() ? "" : thumbs.get(thumbs.size()-1).getUrl()));
        }
        return list;
    }
    static boolean validUrl(String url) {
        try { java.net.URI u=java.net.URI.create(url); String h=u.getHost(); return "https".equals(u.getScheme()) && h!=null && (h.equals("youtu.be") || h.equals("youtube.com") || h.endsWith(".youtube.com")); } catch(Exception e) { return false; }
    }
    static boolean playable(Stream s) { return s.isUrl() && s.getContent()!=null && s.getContent().startsWith("https://") && s.getDeliveryMethod()==DeliveryMethod.PROGRESSIVE_HTTP; }
    static int height(VideoStream v) { try { return Integer.parseInt(v.getResolution().replaceAll("[^0-9]", "")); } catch(Exception e) { return 0; } }
    static Resolved resolve(String url, boolean audioOnly) throws Exception {
        if (!validUrl(url)) throw new IOException("Link do YouTube inválido.");
        init(); StreamInfo info = StreamInfo.getInfo(ServiceList.YouTube, url);
        String art = info.getThumbnails().isEmpty() ? "" : info.getThumbnails().get(0).getUrl();
        AudioStream audio = info.getAudioStreams().stream().filter(YouTubeSource::playable).max(java.util.Comparator.comparingInt(AudioStream::getAverageBitrate)).orElse(null);
        if (!audioOnly) {
            VideoStream video = info.getVideoStreams().stream().filter(YouTubeSource::playable).max(java.util.Comparator.comparingInt(YouTubeSource::height)).orElse(null);
            VideoStream separate = info.getVideoOnlyStreams().stream().filter(YouTubeSource::playable).filter(v->height(v)<=1080).max(java.util.Comparator.comparingInt(YouTubeSource::height)).orElse(null);
            if (separate!=null && audio!=null && (video==null || height(separate)>height(video))) return new Resolved(separate.getContent(),audio.getContent(),info.getName(),info.getUploaderName(),art,false);
            if (video!=null) return new Resolved(video.getContent(),null,info.getName(),info.getUploaderName(),art,false);
            String hls=info.getHlsUrl(); if(hls!=null && hls.startsWith("https://")) return new Resolved(hls,null,info.getName(),info.getUploaderName(),art,false);
            String dash=info.getDashMpdUrl(); if(dash!=null && dash.startsWith("https://")) return new Resolved(dash,null,info.getName(),info.getUploaderName(),art,false);
            throw new IOException("Vídeo indisponível. Tente o modo áudio.");
        }
        if(audio==null) throw new IOException("Faixa de áudio indisponível.");
        return new Resolved(audio.getContent(),null,info.getName(),info.getUploaderName(),art,true);
    }
}
