from playwright.sync_api import sync_playwright
from pathlib import Path
import os
with sync_playwright() as p:
 b=p.chromium.launch(executable_path=os.getenv("CHROMIUM","/usr/bin/chromium"),args=['--no-sandbox'])
 t=b.new_page()
 t.add_init_script(script=Path('assets/shield.js').read_text().replace('__OPTIONS__','{strict:true}'))
 def serve(r):
  r.fulfill(content_type='text/html',body="""<a href="/ok" target="_blank">Link</a><button onclick="window.open('https://ad.test');location.assign('/ad')">Play</button><form method="POST" action="https://ad.test"></form>""")
 t.route('**/*',serve)
 t.goto('https://site.test/')
 for x in ["location.replace('/ad')","location.href='https://ad.test'","document.querySelector('a').click()","document.forms[0].submit()", """document.head.insertAdjacentHTML('beforeend','<meta http-equiv="refresh" content="0;url=/ad">')""","play"]:
  if x=='play':t.locator('button').click()
  else:t.evaluate('()=>{'+x+'}')
  t.wait_for_timeout(180)
  print(x,t.url)
  assert len(t.context.pages)==1 and t.url=='https://site.test/'
 t.locator('a').click()
 assert t.url=='https://site.test/ok',t.url
 print('Link OK')
 b.close()
