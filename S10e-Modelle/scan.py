import requests,concurrent.futures as cf,json,re,pathlib,time
P=pathlib.Path
def get(q):
 for i in range(3):
  try:
   r=requests.get('https://huggingface.co/api/models',params={'search':q,'filter':'gguf','limit':80,'sort':'downloads','expand':['gguf','siblings','downloads','gated']},timeout=14)
   if r.ok:return r.json()
  except:pass
  time.sleep(2)
 return []
qs='0.5B 1.5B 1.7B 0.6B 0.8B 1B-instruct 1B-it 1B-chat 1.2B 1.3B 1.1B 1.6B 1.4B 1.8B 360M 135M 270M 350M 500M 600M 300M 700M 800M 900M 950M 400M 125M 150M 160M 220M 250M 450M 650M 2B-it Qwen3.5-2B smollm german-1b german-0 llama-3.2-1b bonsai tinyllama functiongemma granite-4.0-micro granite-4.0-h nanbeige-4 lfm2- qwen3-1.7 euroLLM falcon3-1b Danube-1 bitnet smallthinker stablelm miniCPM-1 mobilellm olmo-1 phi-1.5 fineweb'.split()
out={}
with cf.ThreadPoolExecutor(6) as pool:
 for row in pool.map(get,qs):
  for m in row:
   g=m.get('gguf') or {}; n=g.get('total') or 0
   if not 90000000<n<=2100000000 or m.get('gated'):continue
   files=[x['rfilename'] for x in m.get('siblings',[]) if re.search('q4[_-](k[_-]m|0|k[_-]s|1)[.]gguf$',x['rfilename'],re.I) and 'mmproj' not in x['rfilename']]
   if not files:continue
   out[m['id']]=[n,g.get('architecture'),m.get('downloads'),bool(g.get('chat_template')),min(files,key=lambda x:('q4_k_m' not in x.lower(),'q4_0' not in x.lower(),len(x)))]
P('candidates.json').write_text(json.dumps(out))
print(len(out))
