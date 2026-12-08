"""Collect PhaseOne output from the test emulator. Use --watch to refresh until complete."""
import argparse, json, statistics, subprocess, time, os
from pathlib import Path
root=Path(__file__).resolve().parent
cli=argparse.ArgumentParser()
cli.add_argument('--adb',default='adb')
cli.add_argument('--serial',default='emulator-5554')
cli.add_argument('--watch',action='store_true')
cli.add_argument('--local',action='store_true')
cli.add_argument('--phase', choices=['1','2'],default='1')
args=cli.parse_args()
source=root
remote='files/'
if args.phase=='2':
    root=root/'phase2'
    root.mkdir(exist_ok=True)
    remote+='phase2/'
def write(name,data):
    dest=root/name
    tmp=dest.with_suffix('.tmp')
    tmp.write_text(data,encoding='utf8')
    tmp.replace(dest)
def read(name):
    if args.local:
        raw=(root/name).read_bytes()
    else:
        raw=subprocess.check_output([args.adb,'-s',args.serial,'exec-out','run-as','com.askquill.app','cat',remote+name],timeout=30)
    rows=[json.loads(s) for s in raw.decode('utf-8-sig').splitlines(keepends=True) if s.endswith('\n')]
    assert len(rows)==len({r['id'] for r in rows})
    for r in rows:
        assert all(r[k]==v for k,v in cases[r['id']-1].items())
    if not args.local:write(name,''.join(json.dumps(r,ensure_ascii=False)+'\n' for r in rows))
    return rows
cases=[json.loads(s) for s in (source/'cases.jsonl').read_text().splitlines()]
def report():
    routes=read('routing.jsonl')
    assert len(routes)==500
    answers=read('answers.jsonl')
    errors=[r for r in answers if 'error' in r]
    lines=[f'# AskQuill phase {args.phase} | Qwen2.5-0.5B Instruct', '',
        f'App responses recorded: {len(answers)}/500. Errors: {len(errors)}.','',
        '## Dictionary selection before generation','',
        '| Context set | Intended sense | Other sense | Asked for context | Missing word |',
        '|---|---:|---:|---:|---:|']
    for group in ['original','wordnet']:
        rows=[r for r in routes if r['group']==group]
        hit=sum(r['route']==r['gold'] for r in rows)
        skip=sum(r['route']=='abstain' for r in rows)
        miss=sum(r['route']=='absent' for r in rows)
        lines.append(f'| {group} | {hit} | {len(rows)-hit-skip-miss} | {skip} | {miss} |')
    lines+=['','WordNet examples are available to the selector. Treat these as regression checks. The 50 original sentences cover 25 nouns with two senses each. Exact definition matches measure selection only.','']
    for group,expected in [('ambiguous','abstain'),('absent','absent')]:
        hits=sum(r['group']==group and r['route']==expected for r in routes)
        lines.append(f'- {group}: {hits}/50 expected routes.')
    lines+=['','## End-to-end responses','','Android emulator, debug build. Times include lookup and generation where applicable. No automatic semantic grading.','']
    for group in ['original','wordnet','compare','ambiguous','absent']:
        rows=[r for r in answers if r['group']==group and 'error' not in r]
        timed=[r['ms'] for r in rows if r['sources']]
        lines.append(f'- {group}: {len(rows)} completed, {len(timed)} with dictionary sources.' + (f' Median with sources {statistics.median(timed)/1000:.2f} s.' if timed else ''))
        if group=='compare':
            both=sum(r['answer'].count(' example · ')==2 for r in rows)
            lines.append(f'  - {both} responses include both example labels.')
        if args.phase=='2' and group in ('original','wordnet'):
            copies=sum(bool(r['sources']) and r['answer'].endswith(' — '+r['sources'][0].rstrip('.')+'.') for r in rows)
            lines.append(f'  - {copies} sourced responses use the dictionary wording unchanged.')
    lines+=['','## Original sentences with a different selected sense','']
    for r in routes:
        if r['group']=='original' and r['route'] not in [r['gold'],'absent','abstain']:
            lines+=['- '+r['input'],'  - Expected: '+r['gold'],'  - Selected: '+r['route']]
    lines+=['','## Manual review','', 'For each sourced answer check the intended sense, factual consistency, relevance to the sentence, and plain language. For comparisons check both examples and the distinction. Score each item separately and record uncertain cases. The counts above do not measure generated answer accuracy.']
    write('report.md','\n'.join(lines)+'\n')
    print(lines[2],flush=True)
    return len(answers)==500
while True:
    if report() or not args.watch or args.local:break
    time.sleep(30)
