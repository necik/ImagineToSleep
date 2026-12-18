# Writes the single-word nouns from a Wiktionary dump (kaikki.org, JSONL on stdin), one per line.
# Usage: curl -sSfL https://kaikki.org/dictionary/German/kaikki.org-dictionary-German.jsonl | python tools/nouns.py nouns_de.txt
import sys, json

out = open(sys.argv[1], 'w', encoding='utf8', newline='\n')
seen = set()
for line in sys.stdin.buffer:
    try:
        e = json.loads(line)
    except ValueError:
        continue
    w = e.get('word', '')
    if e.get('pos') == 'noun' and w and ' ' not in w and w not in seen:
        seen.add(w)
        out.write(w + '\n')
