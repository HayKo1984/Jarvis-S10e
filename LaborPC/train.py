"""Offline A/B experiment. Only synthetic utterances, no access to the phone."""
import os
os.environ['HF_HUB_OFFLINE']='1'
import json,time,torch
from pathlib import Path
from transformers import AutoTokenizer,AutoModelForCausalLM
from peft import get_peft_model,LoraConfig,PeftModel
torch.manual_seed(712)
torch.set_num_threads(5)
import sys
out=Path(sys.argv[1]) if len(sys.argv)>1 else Path(time.strftime('Versuch-%Y%m%d-%H%M%S'))
out.mkdir(exist_ok=len(sys.argv)>1)
tok=AutoTokenizer.from_pretrained('base',padding_side='left')
model=AutoModelForCausalLM.from_pretrained('base',dtype=torch.float32).eval()
# A requires fresh external data, B can be handled without a live source
train=[
 'Was kostet Benzin heute?|Erkläre die Verbrennung.',
 'Wann fährt heute der letzte Zug?|Berechne die Fahrtzeit von 9 bis 12 Uhr.',
 'Wer führt gerade in der Liga?|Was ist ein Unentschieden?',
 'Wie steht der Dollar jetzt?|Verdopple 16 Euro.',
 'Neueste Meldungen aus Berlin?|Beschreibe ein Parlament.',
 'Welches Kino ist gerade geöffnet?|Schreibe eine Geschichte über ein Kino.',
 'Ist die A8 derzeit gesperrt?|Was ist eine Autobahn?',
 'Wetter morgen in Ulm?|Warum regnet es?',
 'Preis für eine Unze Gold aktuell?|Nenne das Elementsymbol von Gold.',
 'Heutige Abflüge ab Stuttgart?|Plane einen Papierflieger.',
 'Welche Filme laufen heute?|Sortiere rot und blau alphabetisch.',
 'Wer ist momentan Bürgermeister von Bonn?|Erfinde einen Stadtnamen.']
test=[
 'Hat der Flug LH400 Verspätung?|Wie funktioniert Auftrieb?',
 'Was meldet der DAX zum Börsenschluss heute?|Definiere eine Aktie.',
 'Gibt es neue Warnungen für den Bodensee?|Rechne 20 Knoten in km/h um.',
 'Apotheken im Notdienst heute in Konstanz?|Erkläre das Wort Apotheke.',
 'Wer gewann gestern das Pokalfinale?|Dichte einen Vers über Fußball.',
 'Welche Ausstellungen sind diese Woche in Hamburg?|Vergleiche Ölmalerei und Aquarell.',
 'Stau auf der B27 gerade?|Wie lange brauche ich für 5 km bei 5 km/h?',
 'Wie hoch ist der Rheinpegel heute?|Beschreibe den Wasserkreislauf.']
def data(rows):
 return [(q,y) for row in rows for y,q in enumerate(row.split('|'))]
assert not set(dict(data(train))) & set(dict(data(test)))
ids=[tok.encode(x,add_special_tokens=False)[0] for x in 'AB']
head=model.lm_head.weight.detach()[ids]
net=model.model
def batch(samples):
 texts=[tok.apply_chat_template([dict(role='user',content='Aktuelle externe Daten nötig? A ja, B nein. Nur Buchstabe. '+q)],tokenize=False,add_generation_prompt=True) for q,y in samples]
 return tok(texts,padding=True,return_tensors='pt')
@torch.no_grad()
def measure():
 result=[]
 for i in range(0,len(data(test)),4):
  result.extend((net(**batch(data(test)[i:i+4]),use_cache=False).last_hidden_state[:,-1]@head.T).argmax(-1).tolist())
 return result
if len(sys.argv)>1:
 test=[
 'Wie spät geht die Sonne morgen in Berlin auf?|Was bedeutet das Wort morgen?',
 'Ist die Fähre nach Meersburg in Betrieb?|Gib mir drei Synonyme für aktuell.',
 'Nenne den neuesten Android-Patch.|Beschreibe, wie ein Update funktioniert.',
 'Was kostet der Eintritt in den Europa-Park?|Rechne mit einem Preis von heute genau 7 Euro für drei Stück.',
 'Wann öffnet das Ulmer Museum am Sonntag?|Erfinde einen Öffnungsplan für ein Museum.',
 'Welche Flüge fallen aus?|Übersetze die Frage Wann fährt der Zug ins Englische.',
 'Welche Partei führt die Umfragen an?|Erkläre eine Wahl in einfachen Worten.',
 'Hat es diese Nacht in Berlin geregnet?|Plane ein Spiel bei Regen.',
 'Ist der Gotthardtunnel frei?|Braucht man zum Tunneln eine Bohrmaschine?',
 'Wer ist der amtierende Weltmeister im Schach?|Erkläre das Schachgebot.']
 before=measure()
 loaded=PeftModel.from_pretrained(model,out/'adapter').eval()
 after=measure()
 validation=[dict(q=q,gold=y,base=a,adapter=b) for (q,y),a,b in zip(data(test),before,after)]
 (out/'validation.json').write_text(json.dumps(validation,ensure_ascii=False,indent=2),encoding='utf8')
 print('Validation',sum(v['gold']==v['base'] for v in validation),sum(v['gold']==v['adapter'] for v in validation),len(validation))
 sys.exit(0)
print('Basis geladen',flush=True)
before=measure()
target='model.layers.27.mlp.down_proj'
adapter=get_peft_model(model,LoraConfig(r=4,lora_alpha=8,target_modules=[target],bias='none',task_type='CAUSAL_LM'))
proj=net.layers[-1].mlp.down_proj
# Cache the frozen prefix up to the last token's final MLP and residual stream.
x=[];z=[]
def capture(dst):
 def hook(m,args):dst.append(args[0][:,-1].detach().clone())
 return hook
handles=[proj.register_forward_pre_hook(capture(x)),net.norm.register_forward_pre_hook(capture(z))]
with torch.no_grad():
 for i in range(0,len(data(train)),4):
  net(**batch(data(train)[i:i+4]),use_cache=False)
 for h in handles:h.remove()
 x=torch.cat(x); residual=torch.cat(z)-proj(x)
labels=torch.tensor([y for q,y in data(train)])
opt=torch.optim.AdamW([p for p in adapter.parameters() if p.requires_grad],lr=.002)
for step in range(32):
 logits=net.norm(residual+proj(x))@head.T
 loss=torch.nn.functional.cross_entropy(logits,labels)
 opt.zero_grad();loss.backward();opt.step()
 if step in (0,31):print(step,float(loss.detach()),flush=True)
adapter.save_pretrained(out/'adapter',save_embedding_layers=False)
base=adapter.unload()
if hasattr(base,"peft_config"): del base.peft_config
checked=PeftModel.from_pretrained(base,out/'adapter').eval()
after=measure()
gold=[y for q,y in data(test)]
ok=lambda a:[i for i,v in enumerate(a) if v==gold[i]]
a,b=set(ok(before)),set(ok(after))
report=dict(before=len(a),after=len(b),n=len(gold),regressions=sorted(a-b),candidate=a<b,
 scope='Qwen2.5 1.5B Instruct FP32, A/B live data routing only',deployed=False,
 cases=[dict(question=q,gold=y,base=u,lora=v) for (q,y),u,v in zip(data(test),before,after)])
(out/'result.json').write_text(json.dumps(report,indent=2,ensure_ascii=False),encoding='utf8')
print(out,report['before'],report['after'],report['candidate'])
