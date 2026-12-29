from pathlib import Path
import ast,struct,tokenizers,json
import os
for idx,fn in enumerate(['models/1/tokenizer/tokenizer.json','models/3/gemma/tokenizer.json']):
 model=json.load(open(fn,encoding='utf8'))['model']
 tokenizer=tokenizers.Tokenizer.from_file(fn).compile()
 out=Path('models')/('3' if idx else '0')/'tokens.bin'
 v=model['vocab']
 with out.open('wb') as f:
  def num(n):f.write(struct.pack('>i',n))
  if idx:
   for x in ast.walk(ast.parse(open('sana.py',encoding='utf8').read())):
    if isinstance(x,ast.List) and x.elts and isinstance(x.elts[0],ast.Constant) and str(x.elts[0].value).startswith("Given a user prompt,"):
     prefix='\n'.join(ast.literal_eval(x))
   ids=tokenizer.encode(prefix).ids
  else:ids=[]
  print('prefix',len(ids))
  num(len(ids))
  for id in ids:num(id)
  small={k:i for k,i in v.items() if len(k)==1 or not idx and len(k)==5 and k.endswith('</w>')}
  num(len(small))
  for k,i in small.items():
   raw=k.encode();num(len(raw));f.write(raw);num(i)
  a=[]
  for rank,(l,r) in enumerate(model['merges']):
   if l+r in v and l in v and r in v:a.append(((v[l]<<32)|v[r],rank,v[l+r]))
  print(len(v),len(a),len(model['merges']))
  num(len(a))
  for row in sorted(a):f.write(struct.pack('>Qii',*row))
  for q in ['a red fox on snow','a red ceramic teapot on a wooden table near a window']:
   print(q,tokenizer.encode((prefix if idx else '')+q).ids[-15:])
