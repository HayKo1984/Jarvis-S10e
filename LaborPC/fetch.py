import requests,pathlib,hashlib
base=pathlib.Path('base')
base.mkdir(exist_ok=True)
for f in ['LICENSE','config.json','tokenizer.json','tokenizer_config.json','model.safetensors']:
 p=base/f
 if p.exists():continue
 with requests.get('https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct/resolve/989aa7980e4cf806f80c7fef2b1adb7bc71aa306/'+f,stream=True,timeout=100) as r:
  print(f,r.status_code,flush=True)
  if r.status_code!=200:raise RuntimeError('download')
  h=hashlib.sha256()
  with open(str(p)+'.tmp','wb') as out:
   for b in r.iter_content(1048576):
    out.write(b);h.update(b)
  if f.startswith('model') and h.hexdigest()!='dd924a11b4c220f385b51ffa522daea7c9f3d850e31b162bb5661df483c6d3ee':raise ValueError('hash')
  pathlib.Path(str(p)+'.tmp').rename(p)
