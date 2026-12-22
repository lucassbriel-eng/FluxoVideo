from pathlib import Path
import re,xml.etree.ElementTree as ET
root=Path("build-brisa")
p=root/"AndroidManifest.xml"
ET.register_namespace("android","http://schemas.android.com/apk/res/android")
a="{http://schemas.android.com/apk/res/android}"
tree=ET.parse(p)
manifest=tree.getroot()
assert manifest.attrib['package']=='br.app.brisatv'
manifest.set("package","br.app.brisatv.plus")
for node in manifest.iter():
    if node.tag in ("activity","application","service","receiver","provider","activity-alias"):
        name=node.get(a+"name","")
        if name.startswith("."): node.set(a+"name","br.app.brisatv"+name)
app=manifest.find('application')
app.set(a+'label','Brisa TV Plus')
app.set(a+'hardwareAccelerated','true')
tree.write(p,encoding='utf-8',xml_declaration=True)
p=root/'apktool.yml'
data=p.read_text()
data=re.sub(r'(?m)^(\s*versionCode:).*$',r"\1 '3'",data)
data=re.sub(r'(?m)^(\s*versionName:).*$',r"\1 '1.1.0'",data)
p.write_text(data)
assets=root/'assets'
domain=re.compile(r'(?:[a-z0-9-]+\.)+[a-z]{2,24}')
def load(name):
    return set((assets/(name+'.txt')).read_text().splitlines())
known=set.union(*(load(n) for n in ['ads','track','third','adaway']))
rules={}
exceptions=set()
for key in ['easylist','easyprivacy']:
    text=Path('/tmp/'+key+'.txt').read_text()
    assert '[Adblock' in text[:200]
    # Only unqualified host rules. Leave path, site and resource scopes intact.
    rules[key]=set(re.findall(r'(?m)^\|\|([a-z0-9.-]+)\^\s*$',text))
    exceptions.update(re.findall(r'(?m)^@@\|\|([a-z0-9.-]+)',text))
protected={'youtube.com','ytimg.com','googlevideo.com','google.com','gstatic.com','amazon.com','amazon.com.br','primevideo.com','netflix.com','globo.com','instagram.com','facebook.com','cloudflare.com','cloudfront.net','akamaihd.net','googleapis.com','recaptcha.net'}
for src,dest in [('easylist','ads'),('easyprivacy','track')]:
    old=load(dest)
    new={d for d in rules[src]-known if domain.fullmatch(d) and len(d)<160 and not any(d==x or d.endswith('.'+x) for x in protected)}
    for e in exceptions:
        parts=e.split('.')
        for i in range(len(parts)-1): new.discard('.'.join(parts[i:]))
    print('Filtros novos',dest,len(new))
    assert len(new)<50000
    known.update(new)
    (assets/(dest+'.txt')).write_text('\n'.join(sorted(old|new))+'\n')
    assert old<=load(dest)
with (assets/'NOTICE.txt').open('a') as f:
    f.write('\nBrisa TV Plus: regras de domínio adicionais adaptadas de EasyList e EasyPrivacy, EasyList authors, CC BY-SA 3.0. https://easylist.to/ https://creativecommons.org/licenses/by-sa/3.0/\n')
