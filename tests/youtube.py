from pathlib import Path
from playwright.sync_api import sync_playwright
import os,json
shield=Path(os.getenv("SHIELD","assets/shield.js")).read_text()
data={'adBreaks':[1],'adPlacements':[2],'videoDetails':{'title':'abc'},'streamingData':{'formats':[22]}}
prefix=")]}'\n"
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv("CHROMIUM","/usr/bin/chromium"),args=['--no-sandbox'])
 for enabled in [True,False]:
  t=b.new_page()
  t.add_init_script(script=shield.replace('__OPTIONS__',json.dumps({'video':enabled})))
  def serve(r):
   if '/youtubei/' in r.request.url:
    r.fulfill(content_type='application/json',body=prefix+json.dumps(data))
   else:
    r.fulfill(content_type='text/html',body='<script>window.hits=0;window.ytInitialData='+json.dumps({'args':{'player_response':json.dumps(data)}})+'</script><div id="movie_player"><video></video><button disabled onclick="hits++" class="ytp-skip-ad-button">Pular</button></div>')
  t.route('**/*',serve)
  t.goto('https://m.youtube.com/watch?v=test')
  nested=json.loads(t.evaluate('ytInitialData.args.player_response'))
  assert ('adPlacements' in nested)!=enabled,nested
  raw=t.evaluate("fetch('/youtubei/v1/reel/reel_watch_sequence').then(r=>r.text())")
  assert raw.startswith(prefix)
  for value in [nested,json.loads(raw[len(prefix):]),t.evaluate('x=>JSON.parse(x)',json.dumps(data))]:
   assert ('adBreaks' in value)!=enabled
   assert value['streamingData']==data['streamingData']
  t.evaluate("movie_player.className='ad-showing'")
  t.wait_for_timeout(200)
  assert t.evaluate('hits')==0
  t.evaluate("document.querySelector('button').disabled=false")
  t.wait_for_timeout(300)
  assert t.evaluate('hits')==int(enabled)
  t.evaluate("movie_player.className='';hits=0")
  t.wait_for_timeout(250)
  assert t.evaluate('hits')==0
  assert t.evaluate("document.querySelector('video').playbackRate")==1
  t.close()
 b.close()
print('OK: dados aninhados, Shorts, JSON, botão de pular e filtro desligado')
