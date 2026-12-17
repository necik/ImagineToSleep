import sys,json,re
sys.stdout.reconfigure(encoding='utf8')
D,lang,src,out=sys.argv[1:5]
W=[]
for l in open(src,encoding='utf8'):
    if l[0]!='#': W+=l.split()
W=list(dict.fromkeys(W))
fq={}
for l in open(f'{D}/{lang}_full.txt',encoding='utf8'):
    p=l.split()
    if len(p)==2: fq[p[0]]=int(p[1])
cand={c[1] for c in json.load(open(D+'/cand.json',encoding='utf8'))[lang]}
known=set()
if lang=='cs':
    for l in open(D+'/kaikki_cs.jsonl',encoding='utf8'):
        e=json.loads(l)
        if e.get('pos')=='noun': known.add(e['word'])
else:
    for l in open(D+'/wn/dict/index.noun',encoding='latin1'):
        if l[0]!=' ': known.add(l.split()[0])
no=[w for w in W if w not in known]
rare=[w for w in W if w in known and fq.get(w,0)<(1 if lang=='cs' else 60)]
lim=1 if lang=='cs' else 60
ok=[w for w in W if fq.get(w,0)>=lim]
print('JEN V CETNOSTI',[w for w in no if w in ok]); no=[w for w in no if w not in ok]
print(len(W),'ok',len(ok),'z kandidatu',len(cand&set(ok)))
print('NEZNAME',no);print('VZACNE',rare)
open(out,'w',encoding='utf8',newline='\n').write('\n'.join(sorted(ok))+'\n')
