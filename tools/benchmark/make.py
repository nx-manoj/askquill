from pathlib import Path
import sqlite3, random, re, json
root=Path(__file__).resolve().parent
db=sqlite3.connect((root.parent.parent/'app/src/main/assets/wordnet-3.0.sqlite').as_uri()+'?mode=ro',uri=True)
cases=[]
def add(group,w,q,gold=''):
    cases.append(dict(id=len(cases)+1,group=group,word=w,input=q,gold=gold))
for line in (root/'contexts.txt').read_text().splitlines():
    w,*qs=line.split('|')
    for s in qs:
        i,q=s.split(' ',1)
        gold=db.execute('select definition from term_senses join senses on sense_id=id where term=? and ordinal=?',(w,i)).fetchone()[0]
        add('original',w,q,gold)
    for q in ('I noticed the '+w+'.','They mentioned the '+w+'.'):
        add('ambiguous',w,q)
    for q in ('We arrived yesterday.','Can you explain this sentence?'):
        add('absent',w,q)
for pair in 'affect/effect accept/except advice/advise lose/loose principal/principle complement/compliment desert/dessert borrow/lend bring/take imply/infer historic/historical farther/further fewer/less quiet/quite rise/grow price/cost stationary/stationery moral/morale personal/personnel economic/economical empathy/sympathy look/see hear/listen speak/talk say/tell job/work house/home big/large small/tiny quick/fast angry/furious happy/joyful clever/wise cheap/inexpensive refuse/deny rise/raise teach/learn discover/invent journey/trip goal/aim mistake/error story/tale fear/anxiety habit/routine effective/efficient simple/easy lonely/alone assure/ensure ensure/insure continual/continuous'.split():
    a,b=pair.split('/')
    assert all(db.execute('select 1 from terms where term=?',(w,)).fetchone() for w in (a,b)),pair
    add('compare',a,b)
pool=[]
for w,d,examples in db.execute("""select term,definition,examples from term_senses join senses on id=sense_id where examples!='' and term in (select term from term_senses group by term having count(*)>1) order by term,ordinal"""):
    if not re.fullmatch('[a-z]{4,10}',w):continue
    for q in examples.splitlines():
        if 6<=len(q.split())<=14 and w in re.findall('[a-z]+',q.lower()) and w not in q.lower().split()[:1] and q.isascii():
            pool.append((w,q,d))
rng=random.Random(42);rng.shuffle(pool)
used=set(); sentences=set()
for w,q,d in pool:
    if w in used or q in sentences:continue
    used.add(w);sentences.add(q);add('wordnet',w,q,d)
    if len(cases)==500:break
assert len(cases)==500 and len(used)==300
(root/'cases.jsonl').write_text(''.join(json.dumps(x)+'\n' for x in cases),encoding='utf8')

