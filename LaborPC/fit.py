"""Train only the final Qwen MLP LoRA. Never read or send chat history."""
import os,sys,json,hashlib,ast,re
os.environ['HF_HUB_OFFLINE']='1'
from pathlib import Path
import torch,gguf
from transformers import AutoTokenizer,AutoModelForCausalLM
from safetensors.torch import save_file
from shutil import copyfile
torch.set_num_threads(4)
torch.manual_seed(257)
p=Path(sys.argv[1])
job=json.loads((p/'job.json').read_text('utf8'))
active=(p/'active.gguf').read_bytes()
assert hashlib.sha256(active).hexdigest()==job['active']
original=Path('Versuch-20261228-193513/router.gguf').read_bytes()
assert len(active)==len(original) and active[:320]==original[:320]
pairs=next(ast.literal_eval(n.value) for n in ast.parse(Path('train.py').read_text('utf8')).body if isinstance(n,ast.Assign) and getattr(n.targets[0],'id',None)=='train')
train=[(q,y) for row in pairs for y,q in enumerate(row.split('|'))]
extra=[(s[1:],int(s[0]=='B')) for s in job['tasks'] if re.fullmatch(r'[AB][^|\n]{4,150}',s)]
assert 4<=len(extra)<=20
# Only this independent file contains the PC selection test.
test=[(s[1:],int(s[0]=='B')) for s in Path('holdout.txt').read_text('utf8').splitlines() if s]
assert len(test)>=24 and not set(dict(test)) & set(dict(train+extra))
tok=AutoTokenizer.from_pretrained('base',padding_side='left')
model=AutoModelForCausalLM.from_pretrained('base',dtype=torch.float32).eval().requires_grad_(False)
net=model.model
head=model.lm_head.weight[[tok.encode(x,add_special_tokens=False)[0] for x in 'AB']]
cache=Path('features');cache.mkdir(exist_ok=True)
def features(rows):
 keys=[cache/(hashlib.sha256(('r1'+q).encode()).hexdigest()+'.pt') for q,_ in rows]
 missing=[i for i,k in enumerate(keys) if not k.exists()]
 for pos in range(0,len(missing),4):
  indices=missing[pos:pos+4]
  prompts=[tok.apply_chat_template([dict(role='user',content='Aktuelle externe Daten nötig? A ja, B nein. Nur Buchstabe. '+rows[i][0])],tokenize=False,add_generation_prompt=True) for i in indices]
  feats=[]
  def hook(m,args):feats.append(args[0][:,-1].clone())
  proj=net.layers[-1].mlp.down_proj
  hooks=[mod.register_forward_pre_hook(hook) for mod in (proj,net.norm)]
  net(**tok(prompts,padding=True,return_tensors='pt'),use_cache=False)
  for h in hooks:h.remove()
  x,z=feats;res=z-proj(x)
  for j,i in enumerate(indices):
   tmp=keys[i].with_suffix('.tmp')
   torch.save((x[j].clone(),res[j].clone()),tmp);tmp.replace(keys[i])
  print('Merkmale',pos+len(indices),'/',len(missing),flush=True)
 x,z=zip(*(torch.load(k,weights_only=True) for k in keys))
 return torch.stack(x),torch.stack(z),torch.tensor([y for _,y in rows])
A=torch.frombuffer(bytearray(active[320:143680]),dtype=torch.float32).reshape(4,8960)
B=torch.frombuffer(bytearray(active[143680:]),dtype=torch.float32).reshape(1536,4)
def scores(batch,a,b):
 x,z,_=batch
 return net.norm(z+2*((x@a.T)@b.T))@head.T
# The phone sends missed synthetic exercises first.
missed=extra[:max(0,12-job.get('correct',12))]
samples=features(train+extra*2+missed*3)
a=A.clone().requires_grad_();b=B.clone().requires_grad_()
opt=torch.optim.AdamW([a,b],lr=.0006)
for step in range(24):
 loss=torch.nn.functional.cross_entropy(scores(samples,a,b),samples[2])
 opt.zero_grad();loss.backward();opt.step()
assert torch.isfinite(loss)
d=p/'adapter';d.mkdir(exist_ok=True)
copyfile('Versuch-20261228-193513/adapter/adapter_config.json',d/'adapter_config.json')
save_file({'base_model.model.model.layers.27.mlp.down_proj.lora_'+k+'.weight':v.detach().contiguous() for k,v in [('A',a),('B',b)]},d/'adapter_model.safetensors')
exam=features(test)
def hits(u,v):return [i for i,j in enumerate(scores(exam,u,v).argmax(1)==exam[2]) if j]
old,new=map(set,[hits(A,B),hits(a,b)])
report=dict(before=len(old),after=len(new),n=len(test),regressions=sorted(old-new),candidate=old<new,active=job['active'],training=len(train)+len(extra))
print(report)
(p/'result.json').write_text(json.dumps(report,indent=2),'utf8')
