import requests,concurrent.futures as cf,re,subprocess,json,unicodedata
def norm(s):return unicodedata.normalize("NFKD",s.lower()).encode("ascii","ignore").decode()
def find(server):
 try:
  a=requests.get("https://"+server+".api.radio-browser.info/json/stations/bycountrycodeexact/BR?hidebroken=true&limit=20000",headers={"User-Agent":"RadioBrasil/1.0"},timeout=18).json()
  print(server,len(a))
  return {x['url_resolved']:(x['name'],x['homepage'],x['state'],x['tags'][:40]) for x in a if re.search(r'melodia|93 fm|93fm|novo tempo|trans mundial|aleluia|feliz fm|gospel fm|107 fm|107fm|boas novas|musical fm|nossa radio|rede super|super 100|cidade gospel|sara brasil|rede liberdade|rede crist[aã]|radio rtm|radio ipda|rede boas|rede massa gospel',norm(x['name']))}
 except Exception as e:print(str(e)[:90]);return {}
urls={}
with cf.ThreadPoolExecutor(4) as pool:
 for d in pool.map(find,['de1','at1']):urls.update(d)
print('TOTAL',len(urls))
import imageio_ffmpeg as ff
def probe(u):
 if not u.startswith("https://"):return
 try:
  r=subprocess.run([ff.get_ffmpeg_exe(),'-loglevel','error','-i',u,'-t','1','-map','0:a:0','-f','s16le','-'],capture_output=True,timeout=14)
  if len(r.stdout)>12000:print("LIVE",urls[u],u)
 except Exception:pass
with cf.ThreadPoolExecutor(12) as pool:list(pool.map(probe,list(urls)[:220]))
