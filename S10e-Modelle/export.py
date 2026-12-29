import json,re,html
from pathlib import Path
src=json.load(open('verified.json'))
rows=src[:45]+[src[-1]]+src[46:50]
assert len(set(x[0] for x in rows))==50
raw=[]
for i,(k,tag,task,a,f,size) in enumerate(rows,1):
 assert f.lower().endswith('q4_k_m.gguf')
 name=k.split('/')[1][:-5].replace('agentica-org_','').replace('1_6b','1.6B')
 url='https://huggingface.co/'+k+'/blob/main/'+f
 raw.append([i,name,round(size/1e6),tag,task,a,url,k])
title='50 lokale Modelle für das Samsung Galaxy S10e'
intro='Priorität für Jarvis nach Einsatzgebiet, voraussichtlicher Reaktionszeit und Nutzen im deutschen Dialog. Nur Platz 1 wurde auf dem S10e getestet. Die restlichen Plätze sind Kandidaten. Der Rang ist keine gemessene Bestenliste.'
method='Alle 50 Einträge haben eine eigene GGUF-Datei in Q4_K_M und eine Chatvorlage in den Hugging-Face-Metadaten. Größen in dezimalen MB, gerundet. Die Abfragenamen der Architekturen kommen in der lokalen Laufzeit vor. Ob eine bestimmte Datei mit der App startet, muss einzeln geprüft werden. Der Modellpfad und die Dateigröße sind in Jarvis fest hinterlegt.'
phone='Samsung SM-G970F · rund 3,0 GiB RAM verfügbar bei der Abfrage. Annahme für den Vergleich ist ein Modell zur Zeit, 1.536 Kontextplätze, vier CPU-Threads und kurze Textantworten. Dateigröße und RAM-Verbrauch unterscheiden sich. Der Bedarf für Sprache, Kontext und Android kommt hinzu. Gerade bei Spezialmodellen kann die Qualität auf Deutsch stark schwanken.'
md=['# '+title,intro,phone,method,'| Rang | Modell auf Hugging Face | MB | Einsatz | Vorschlag |','|---:|---|---:|---|---|']
lines=[]
for i,name,mb,tag,task,a,url,k in raw:
 md.append(f'|{i}|[{name}]({url})|{mb}|{tag}|{task}|')
 lines.append(f'<tr data-tag="{tag}" data-mb="{mb}"><td>{i:02}</td><td><a href="{url}" target="_blank" rel="noopener">{name}</a><small>{k.split("/")[0]} · {a}</small></td><td>{mb}</td><td>{tag}</td><td>{task}</td><td>{"Getestet" if i==1 else "Prognose"}</td></tr>')
Path('Top50.md').write_text('\n\n'.join(md[:4])+'\n\n'+'\n'.join(md[4:]),encoding='utf8')
doc='''<!doctype html><html lang="de"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Jarvis · 50 Modelle</title>
<style>body{background:#091423;color:#eef6ff;font:16px/1.5 system-ui;margin:auto;max-width:1180px;padding:4vw}h1{font-size:clamp(28px,4vw,48px);line-height:1.15;margin:12px 0}p{color:#c3d2e5;max-width:850px}b,a{color:#70e1d6}a{text-decoration:none}a:hover{text-decoration:underline}nav{display:flex;flex-wrap:wrap;gap:10px;align-items:center;margin:26px 0 15px}input,select{background:#152941;color:white;border:1px solid #375571;border-radius:8px;padding:11px;font:inherit;max-width:100%}section{overflow:auto}table{width:100%;border-collapse:collapse;font-size:15px}td,th{padding:12px 10px;text-align:left;border-bottom:1px solid #243b55}th{background:#162b43}td:nth-child(3){text-align:right;font-variant-numeric:tabular-nums}small{color:#a1b5cd;display:block}tr:hover{background:#13263c}summary{cursor:pointer;color:#a6cfff}@media(max-width:680px){thead{display:none}tr:not([hidden]){display:grid;grid-template-columns:32px 1fr auto;padding:10px;border-bottom:1px solid #345}td{padding:4px 1px;border:0;overflow-wrap:anywhere;min-width:0}td:nth-child(3):after{content:" MB"}td:nth-child(4),td:nth-child(5),td:nth-child(6){grid-column:2/4}td:nth-child(6){color:#a0b7d3;font-size:13px}}</style>
<b>JARVIS &nbsp; / &nbsp; GGUF Q4_K_M &nbsp; / &nbsp; 27.12.2026</b><h1>'''+title+'</h1><p>'+intro+'</p><details><summary>Testbedingungen und Grenzen</summary><p>'+phone+'</p><p>'+method+'''</p></details>
<nav><input id="q" type="search" placeholder="Modell oder Aufgabe" aria-label="Suche"><select id="tag" aria-label="Einsatzgebiet"><option value="">Alle Einsatzgebiete</option>'''+''.join('<option>'+t+'</option>' for t in sorted(set(r[3] for r in raw)))+'''</select><select id="cap" aria-label="Dateigröße"><option value="2000">Alle Größen</option><option value="500">Bis 500 MB</option><option value="800">Bis 800 MB</option><option value="1000">Bis 1.000 MB</option></select><select id="sort" aria-label="Sortierung"><option value="rank">Nach Rang</option><option value="size">Kleinste zuerst</option></select><b id="count" aria-live="polite">50 / 50</b></nav>
<section><table><thead><tr><th>Rang</th><th>Modell auf Hugging Face ↗</th><th>MB</th><th>Einsatz</th><th>Vorschlag</th><th>Gerätetest</th></tr></thead><tbody>'''+''.join(lines)+'''</tbody></table></section>
<script>const el=id=>document.getElementById(id),body=document.querySelector('tbody'),rows=[...body.rows];function update(){let n=0;for(let r of [...rows].sort((a,b)=>el('sort').value==='size'?a.dataset.mb-b.dataset.mb:rows.indexOf(a)-rows.indexOf(b))){r.hidden=!!((el('tag').value&&r.dataset.tag!==el('tag').value)||+r.dataset.mb>+el('cap').value||!r.textContent.toLowerCase().includes(el('q').value.toLowerCase()));if(!r.hidden)n++;body.append(r)}el('count').textContent=n+' / 50'}document.querySelector('nav').oninput=update;</script></html>'''
Path('Top50.html').write_text(doc,encoding='utf8')
assert doc.count('href="https://huggingface.co/')==50
print(len(raw),min(r[2] for r in raw),max(r[2] for r in raw))
