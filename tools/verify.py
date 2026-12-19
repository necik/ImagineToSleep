# Checks a hand-made selection against the source data and writes the final word list.
# Usage: python tools/verify.py <data folder> <lang> wordlists/<lang>_selection.txt app/src/main/assets/words_<lang>.txt
import sys,json,re,glob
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
try: cand={c[1] for c in json.load(open(D+'/cand.json',encoding='utf8'))[lang]}
except (OSError,KeyError): cand=set()
known=set()
if lang not in ('cs','en'):
    # Wiktionary nouns (kaikki.org), one word per line: nouns_<lang>.txt and optional nouns_<lang>_<edition>.txt
    for f in glob.glob(f'{D}/nouns_{lang}.txt')+glob.glob(f'{D}/nouns_{lang}_*.txt'):
        known|={l.strip() for l in open(f,encoding='utf8')}
elif lang=='cs':
    for l in open(D+'/kaikki_cs.jsonl',encoding='utf8'):
        e=json.loads(l)
        if e.get('pos')=='noun': known.add(e['word'])
else:
    for l in open(D+'/wn/dict/index.noun',encoding='latin1'):
        if l[0]!=' ': known.add(l.split()[0])
no=[w for w in W if w not in known]
lim=60 if lang=='en' else 1
# The Ukrainian and Slovak subtitle lists are small and miss common words (дельфін, вареник, bryndza);
# the Ukrainian one also splits words at the apostrophe. A Wiktionary noun is enough there.
small=lang in ('uk','sk')
rare=[] if small else [w for w in W if w in known and fq.get(w.lower(),0)<lim]
ok=[w for w in W if fq.get(w.lower(),0)>=lim or (small and w in known)]
if lang not in ('cs','en'):
    # new languages: a word missing from Wiktionary must occur at least 20 times in the subtitles (filters out typos)
    ok=[w for w in ok if w in known or fq.get(w.lower(),0)>=20]
print('ONLY IN FREQUENCY LIST',[w for w in no if w in ok]); no=[w for w in no if w not in ok]
print(len(W),'ok',len(ok),'from candidates',len(cand&set(ok)))
print('UNKNOWN (dropped)',no);print('RARE',rare)
open(out,'w',encoding='utf8',newline='\n').write('\n'.join(sorted(ok))+'\n')
