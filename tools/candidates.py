# Builds candidate word lists for Czech and English from frequency lists, Wiktionary and WordNet.
# Usage: python tools/candidates.py <data folder> <output cand.json>
import json,sys,re,collections
D=sys.argv[1]; O=sys.argv[2]
LEX="Tops act animal artifact attribute body cognition communication event feeling food group location motive object person phenomenon plant possession process quantity relation shape state substance time".split()
GOOD={'animal','artifact','food','plant','object','body','person','phenomenon','substance'}
off={}; low=set()
for l in open(D+'/wn/dict/data.noun',encoding='latin1'):
    if l[0]==' ':continue
    p=l.split(' ',3); off[p[0]]=LEX[int(p[1])-3]
    q=l.split(); n=int(q[3],16)
    if ' @i ' not in l: low|={x for x in q[4:4+2*n:2]}
wn={}
for l in open(D+'/wn/dict/index.noun',encoding='latin1'):
    if l[0]==' ':continue
    p=l.split(); n=int(p[2]); wn[p[0].replace('_',' ')]=[off[o] for o in p[-n:]]
def pos(f):
    s=set()
    for l in open(D+'/wn/dict/'+f,encoding='latin1'):
        if l[0]!=' ': s.add(l.split()[0])
    return s
exc=collections.defaultdict(list)
for l in open(D+'/wn/dict/noun.exc'):
    p=l.split()
    for b in p[1:]: exc[b].append(p[0])
def freq(f): return {a:int(b) for a,b in (l.split() for l in open(D+'/'+f,encoding='utf8') if len(l.split())==2)}
fe=freq('en_50k.txt')
en=[]
for w,s in wn.items():
    if not re.fullmatch('[a-z]{3,}',w) or s[0] not in GOOD or w not in low: continue
    pl=[w+'s']+exc[w]+([w[:-1]+'ies'] if w[-1]=='y' else [])+([w+'es'] if w[-1] in 'sxh' else [])
    f=fe.get(w,0)+sum(fe.get(x,0) for x in set(pl))
    if w in fe and f>=250: en.append((f,w,s[0]))
en.sort(reverse=True)
fc=freq('cs_full.txt'); cs={}
formsum=collections.Counter()
for l in open(D+'/kaikki_cs.jsonl',encoding='utf8'):
    e=json.loads(l)
    if e.get('pos')!='noun': continue
    w=e['word']
    if not re.fullmatch('[a-záčďéěíňóřšťúůýž]{3,}',w): continue
    g=[]
    for s in e.get('senses',[]):
        if 'form_of' in s or set(s.get('tags',[]))&{'form-of','obsolete','archaic','vulgar','dated','alt-of','derogatory'}: continue
        g+=[x for x in s.get('glosses',[])[:1]]
    if not g: continue
    cat=None
    for part in re.split('[,;]',re.sub(r'\([^)]*\)','',g[0])):
        k=re.sub(r'^(a|an|the) ','',part.strip().lower())
        if k in wn: cat=wn[k][0]; break
    fs={w}|{x['form'] for x in e.get('forms',[]) if ' ' not in x['form']}
    f=sum(fc.get(x,0) for x in fs)
    if f<60: continue
    if cat is None: cat='?'
    if cat in GOOD or cat=='?':
        o=cs.get(w)
        if not o or f>o[0]: cs[w]=(f,w,cat,g[0][:40])
c=sorted(cs.values(),reverse=True)
json.dump({'en':en,'cs':c},open(O,'w',encoding='utf8'),ensure_ascii=False)
for n,x in(('en',en),('cs',c)): print(n,len(x),collections.Counter(i[2] for i in x))

