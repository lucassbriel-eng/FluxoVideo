package com.hdmedia.downloader.core.browser


import com.hdmedia.downloader.data.model.CapturedMediaItem
import com.hdmedia.downloader.data.model.MediaType
import com.hdmedia.downloader.data.model.Platform
import org.json.JSONArray

class InstagramBatchBridge(
    private val onItemsCaptured: (List<CapturedMediaItem>) -> Unit
) {
    fun sendBatch(jsonArrayString: String) {
        val items = mutableListOf<CapturedMediaItem>()
        runCatching {
            val array = JSONArray(jsonArrayString)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val url = obj.getString("url")
                val typeStr = obj.optString("type", "video_page")
                if (url.length > 4096 || !url.startsWith("https://") || Platform.detect(url) != Platform.INSTAGRAM) continue
                if (typeStr != "image" && !Session.instagram(url)) continue
                val width = obj.optInt("width", 0)
                val height = obj.optInt("height", 0)
                val label = obj.optString("label", "")

                items.add(
                    CapturedMediaItem(
                        url = url,
                        mediaType = if (typeStr == "image") MediaType.PHOTO else MediaType.VIDEO_OR_POST,
                        platform = Platform.detect(url),
                        width = width,
                        height = height,
                        label = label
                    )
                )
            }
        }
        if (items.isNotEmpty()) {
            onItemsCaptured(items)
        }
    }

    companion object {


        /**
         * Captura:
         * - Links de posts, reels, stories e destaques visiveis na tela (enviados ao yt-dlp).
         * - Fotos em maior resolucao disponivel do srcset / currentSrc.
         */
        val CAPTURE_SCRIPT = """
            (function() {
              const results = [];
              const seen = new Set();

              function addUnique(item) {
                if (!item.url || seen.has(item.url)) return;
                seen.add(item.url);
                results.push(item);
              }

              // 1. Se a URL atual for de destaque/story especifico, adiciona o proprio link
              const currentHref = window.location.href.split('?')[0];
              if (currentHref.includes('/stories/') || currentHref.includes('/reel/') || currentHref.includes('/p/')) {
                addUnique({
                  url: currentHref,
                  type: 'video_page',
                  width: 0,
                  height: 0,
                  label: currentHref.includes('/highlights/') ? 'Destaque atual' : 'Pagina atual'
                });
              }

              // 2. Coleta todos os links de posts, reels, stories e destaques visiveis no grid/perfil
              document.querySelectorAll('a[href*="/p/"], a[href*="/reel/"], a[href*="/stories/"]').forEach(a => {
                const rawHref = a.href || '';
                const cleanHref = rawHref.split('?')[0];
                if (!cleanHref) return;
                const isHighlight = cleanHref.includes('/stories/highlights/');
                const isReel = cleanHref.includes('/reel/');
                const isStory = cleanHref.includes('/stories/');
                addUnique({
                  url: cleanHref,
                  type: 'video_page',
                  width: 0,
                  height: 0,
                  label: isHighlight ? 'Destaque inteiro' : (isReel ? 'Reel' : (isStory ? 'Story' : 'Post'))
                });
              });

              // 3. Coleta imagens em resolucao maxima (srcset ordenado pela maior largura)
              document.querySelectorAll('img[srcset], img[src]').forEach(img => {
                let bestUrl = img.currentSrc || img.src || '';
                let bestW = img.naturalWidth || 0;
                let bestH = img.naturalHeight || 0;

                if (img.srcset) {
                  const candidates = img.srcset.split(',').map(part => {
                    const pieces = part.trim().split(/\s+/);
                    const u = pieces[0];
                    const descriptor = pieces[1] || '0w';
                    const w = parseInt(descriptor.replace(/\D/g, ''), 10) || 0;
                    return { url: u, width: w };
                  }).filter(c => c.url && c.url.startsWith('http'));

                  candidates.sort((a, b) => b.width - a.width);
                  if (candidates.length > 0 && candidates[0].width >= bestW) {
                    bestUrl = candidates[0].url;
                    bestW = candidates[0].width;
                  }
                }

                // Filtra avatares, icones e miniaturas de baixa resolucao
                const lower = bestUrl.toLowerCase();
                const isThumb = lower.includes('s150x150') || lower.includes('s240x240') || lower.includes('s320x320');
                if (bestUrl && bestUrl.startsWith('http') && bestW >= 480 && !isThumb) {
                  addUnique({
                    url: bestUrl,
                    type: 'image',
                    width: bestW,
                    height: bestH,
                    label: 'Foto ' + bestW + 'px'
                  });
                }
              });

              return results.slice(0, 200);
            })();
        """.trimIndent()

        val AUTO_SCROLL_SCRIPT = """
            (function() {
              window.scrollBy({ top: window.innerHeight * 0.85, behavior: 'smooth' });
            })();
        """.trimIndent()
    }
}
