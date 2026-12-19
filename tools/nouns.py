# Writes the single-word nouns from a Wiktionary dump (kaikki.org, JSONL on stdin), one per line.
# Usage: curl -sSfL https://kaikki.org/dictionary/German/kaikki.org-dictionary-German.jsonl | python tools/nouns.py nouns_de.txt
# A Wiktionary in another language (kaikki.org/dictionary/downloads/<edition>/<edition>-extract.jsonl.gz, unpacked)
# holds many languages: give the language code as the second argument to keep only that one.
import sys, json

lang = sys.argv[2] if len(sys.argv) > 2 else None
out = open(sys.argv[1], 'w', encoding='utf8', newline='\n')
seen = set()
for line in sys.stdin.buffer:
    try:
        e = json.loads(line)
    except ValueError:
        continue
    w = e.get('word', '')
    if lang and e.get('lang_code') != lang:
        continue
    if e.get('pos') == 'noun' and w and ' ' not in w and w not in seen:
        seen.add(w)
        out.write(w + '\n')
