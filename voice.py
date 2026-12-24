from pathlib import Path
import json
stations=[
 ["107 FM","107,5","Belo Horizonte","MG","stm3.srvif.com:8304/;"],
 ["Melodia FM","97,5","Rio de Janeiro","RJ","server01.ouvir.radio.br:8033/stream"],
 ["93 FM","93,3","Rio de Janeiro","RJ","8136.brasilstream.com.br/stream"],
 ["Gospel FM","90,1","São Paulo","SP","shoutcast2.s12.com.br:16002/;stream.nsv&type=mp3"],
 ["Rede Aleluia","99,5","São Paulo","SP","azrmcsoftbroadcast.com.br/listen/rd99fm/rd99fm.aac"],
 ["Sara Brasil","99,7","Brasília","DF","hts07.brascast.com:13482/live"],
 ["Melodia Gospel","96,7","Foz do Iguaçu","PR","srv2.braudio.com.br/7598"]]
stations+=[["Rádio Globo","88,1","Rio de Janeiro","RJ","playerservices.streamtheworld.com/api/livestream-redirect/RADIO_GLOBO_RJAAC.aac?dist=site"],["Bandeirantes","90,9","São Paulo","SP","playerservices.streamtheworld.com/api/livestream-redirect/RadioBandeirantesAAC"],["TMC BH","88,7","Belo Horizonte","MG","playerservices.streamtheworld.com/api/livestream-redirect/RT_BHAAC.aac"],["TMC SP","100,1","São Paulo","SP","playerservices.streamtheworld.com/api/livestream-redirect/RT_SPAAC.aac"],["Metropolitana","98,5","São Paulo","SP","ice.fabricahost.com.br/metropolitana985sp"],["Rádio Disney","91,3","São Paulo","SP","playerservices.streamtheworld.com/api/livestream-redirect/DISNEY_BRA_SP_ADP.aac"],["89 A Rádio Rock","89,1","São Paulo","SP","playerservices.streamtheworld.com/api/livestream-redirect/RADIO_89FM_ADP.aac"],["Kiss FM","92,5","São Paulo","SP","playerservices.streamtheworld.com/api/livestream-redirect/RADIO_KISSFM_ADP.aac"],["JB FM","99,9","Rio de Janeiro","RJ","playerservices.streamtheworld.com/api/livestream-redirect/JBFMAAC1.aac"],["NovaBrasil","89,7","São Paulo","SP","playerservices.streamtheworld.com/api/livestream-redirect/NOVABRASIL_SPAAC.aac"],["Clube FM","105,5","Brasília","DF","8157.brasilstream.com.br/stream"]]
root=Path('orig')
air=root/'smali/br/app/radio/Air.smali'
s=air.read_text()
assert 'const/16 v0, 0xc' in s
s=s.replace('const/16 v0, 0xc','const/16 v0, '+hex(12+len(stations)),1)
anchor='    sput-object v0, Lbr/app/radio/Air;->list:[[Ljava/lang/String;'
assert s.count(anchor)==1
for idx,row in enumerate(stations,12):
 block=''.join('    const-string v%d, %s\n'%(i,json.dumps(x)) for i,x in enumerate(row,1))
 block+='    filled-new-array {v1, v2, v3, v4, v5}, [Ljava/lang/String;\n    move-result-object v1\n    const/16 v2, '+hex(idx)+'\n    aput-object v1, v0, v2\n'
 s=s.replace(anchor,block+anchor)
air.write_text(s)
m=root/'AndroidManifest.xml'
m.write_text(m.read_text().replace('package="br.app.radio"','package="br.app.radio.voz"').replace('android:label="Rádio"','android:label="Rádio Voz"'))

screen=air.with_name("Main$Screen.smali")
t=screen.read_text()
assert 'const/16 p1, 0xc' in t
t=t.replace('const/16 p1, 0xc','const/16 p1, '+hex(12+len(stations)),1)
colors=['-0xe38777','-0x406983','-0x7295e0','-0x86543b','-0xb28320','-0x54a190','-0xa1a350']
colors=(colors*5)[:len(stations)]
t=t.replace('    .end array-data',''.join('        '+c+'\n' for c in colors)+'    .end array-data',1)
screen.write_text(t)

xml=m.read_text().replace('<application ', '<uses-permission android:name="com.amazon.permission.media.session.voicecommandcontrol"/><application ',1).replace('</application>', '''<meta-data android:name="com.amazon.voice.supports_background_media_session" android:value="true"/>
<activity android:exported="true" android:name="br.app.radio.Voice" android:taskAffinity="" android:noHistory="true" android:excludeFromRecents="true">
<intent-filter><action android:name="android.media.action.MEDIA_PLAY_FROM_SEARCH"/><category android:name="android.intent.category.DEFAULT"/></intent-filter>
</activity></application>''')
m.write_text(xml)
air.write_text(air.read_text().replace('v8, 0x237','v8, 0xa37'))
callback=air.with_name('Air$1.smali')
callback.write_text(callback.read_text()+'''
.method public onPlayFromSearch(Ljava/lang/String;Landroid/os/Bundle;)V
    .locals 3
    invoke-static {p1}, Lbr/app/radio/Voice;->match(Ljava/lang/String;)I
    move-result v1
    if-ltz v1, :done
    iget-object v0, p0, Lbr/app/radio/Air$1;->this$0:Lbr/app/radio/Air;
    const/4 v2, 0x1
    invoke-virtual {v0, v1, v2}, Lbr/app/radio/Air;->play(IZ)V
    :done
    return-void
.end method
''')
main=air.with_name('Main.smali')
s=main.read_text()
a=s.index('.method fav(I)Z')
b=s.index('.end method',a)
print(s[a:b])
import re
fav=re.sub(r'(invoke-interface \{[^}]+, (v\d+)\}, Landroid/content/SharedPreferences;->getBoolean)',r'if-nez p1, :voz_default\n    const/4 \2, 0x1\n    :voz_default\n    \1',s[a:b])
main.write_text(s[:a]+fav+s[b:])

s=main.read_text()
parent=re.search(r'^\.super (\S+)',s,re.M).group(1)
s,n=re.subn(r'(invoke-super \{p0, p1\}, [^\n]*->onCreate\(Landroid/os/Bundle;\)V)',r'\1\n    const/4 v0, 0x0\n    invoke-static {p0, v0}, Lbr/app/radio/Espaco;->check(Landroid/app/Activity;Z)V',s,count=1)
assert n==1
sig='dispatchKeyEvent(Landroid/view/KeyEvent;)Z'
hook='''
    invoke-static {p0, p1}, Lbr/app/radio/Espaco;->menu(Landroid/app/Activity;Landroid/view/KeyEvent;)Z
    move-result v0
    if-eqz v0, :normal_menu
    return v0
    :normal_menu
'''
if re.search(r'^\.method .*dispatchKeyEvent\(',s,re.M):
    s,n=re.subn(r'(\.method [^\n]*dispatchKeyEvent\(Landroid/view/KeyEvent;\)Z\s+\.locals )(\d+)',lambda m:m[1]+str(max(1,int(m[2])))+hook,s)
    assert n==1
else:
    s+='\n.method public '+sig+'\n    .locals 1\n'+hook+'    invoke-super {p0, p1}, '+parent+'->'+sig+'\n    move-result v0\n    return v0\n.end method\n'
main.write_text(s)
