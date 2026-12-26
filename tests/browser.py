import json, pathlib, os
from playwright.sync_api import sync_playwright
home=pathlib.Path("assets/home.html").read_text()
script=pathlib.Path("assets/shield.js").read_text().replace('__OPTIONS__','{clean:true,video:true,background:true,focus:true}')
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv("CHROMIUM","/usr/bin/chromium"),args=['--no-sandbox'])
 t=b.new_page(viewport=dict(width=360,height=800))
 errors=[]
 t.on('pageerror',lambda e:errors.append(str(e)))
 t.add_init_script("""window.Lume={state:()=>JSON.stringify({enabled:true,video:true,background:true,strict:true,ready:true,favorites:'',history:[],allow:'',deny:'',count:103998,Anúncios:0,Abas:0,Vídeo:0}),send:(k,v)=>window.last=[k,v]}""")
 t.route("**/*",lambda r:r.fulfill(content_type="text/html",body=home))
 t.goto("https://lume.invalid/")
 print(errors)
 assert not errors,errors
 t.get_by_text("Proteção do celular",exact=True).first.click(timeout=2000)
 assert t.evaluate("window.last[0]")=="vpn"
 t.screenshot(path="screen.png")
 t.get_by_text("Aplicativos",exact=True).click(timeout=2000)
 for name,action in [("Exceções por aplicativo","apps"),("Aplicativos sem internet","wallApps"),("Ativar firewall","wall"),("VPN remota • IKEv2","remote")]:
  t.get_by_text(name,exact=True).click(timeout=2000)
  assert t.evaluate("window.last[0]")==action
 t.evaluate("go(0)")
 t.get_by_text("Privado",exact=True).click(timeout=2000)
 assert t.evaluate("window.last[0]")=="private"
 t.get_by_text("YouTube",exact=True).first.click(timeout=2000)
 assert t.evaluate("window.last[0]")=="tube"
 for i in [1,2,3,4,0]:
  t.locator("nav button").nth(i).click(timeout=2000)
  assert t.evaluate("document.documentElement.scrollWidth<=innerWidth")
 assert not errors,errors
 t.close()
 t=b.new_page()
 t.add_init_script(script=script)
 t.on("pageerror",lambda e:errors.append(str(e)))
 body={'videoDetails':{'title':'TEST'},'streamingData':{'formats':[{'itag':22}]},'captions':{'list':[1]},'adPlacements':[1],'playerAds':[1],'adSlots':[1],'adBreakHeartbeatParams':{},'contents':[{'adSlotRenderer':{}},{'videoRenderer':{'id':2}}]}
 def route(r):
  if '/youtubei/' in r.request.url:r.fulfill(json=body)
  else:r.fulfill(content_type="text/html",body='<script>var ytInitialPlayerResponse='+json.dumps(body)+'</script><ytm-ad-slot-renderer>pub</ytm-ad-slot-renderer>')
 t.route("**/*",route)
 t.goto('https://m.youtube.com/watch?v=test')
 for snippet in ['ytInitialPlayerResponse','fetch("/youtubei/v1/player").then(x=>x.json())','new Promise(done=>{let x=new XMLHttpRequest();x.open("GET","/youtubei/v1/next");x.onload=()=>done(JSON.parse(x.responseText));x.send()})','new Promise(done=>{let x=new XMLHttpRequest();x.open("GET","/youtubei/v1/player");x.responseType="json";x.onload=()=>done(x.response);x.send()})']:
  out=t.evaluate(snippet)
  assert 'adPlacements' not in out and 'playerAds' not in out and 'adSlots' not in out and len(out['contents'])==1,out
  for k in ['videoDetails','streamingData','captions']:assert out[k]==body[k]
 assert not t.locator('ytm-ad-slot-renderer').is_visible()
 assert not errors,errors
 print('OK: painel, filtros, player inicial, fetch, XHR, legendas e formatos')
 b.close()
