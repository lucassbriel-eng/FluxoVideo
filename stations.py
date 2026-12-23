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
m.write_text(m.read_text().replace('package="br.app.radio"','package="br.app.radio.gospel"').replace('android:label="Rádio"','android:label="Rádio +"'))

screen=air.with_name("Main$Screen.smali")
t=screen.read_text()
assert 'const/16 p1, 0xc' in t
t=t.replace('const/16 p1, 0xc','const/16 p1, 0x13',1)
colors=['-0xe38777','-0x406983','-0x7295e0','-0x86543b','-0xb28320','-0x54a190','-0xa1a350']
t=t.replace('    .end array-data',''.join('        '+c+'\n' for c in colors)+'    .end array-data',1)
screen.write_text(t)
