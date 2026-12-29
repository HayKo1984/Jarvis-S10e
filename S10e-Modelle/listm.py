import json,re
d=json.load(open('candidates.json'))
seen=set()
for k,(n,a,dl,c,f) in sorted(d.items(),key=lambda x:-x[1][2]):
 name=k.split('/')[1].lower().replace('-gguf','')
 key=(round(n/1e6),re.sub('^.*?((?:qwen|llama|lfm|smollm|gemma|granite|falcon|tinyllama|deepseek|euro|nanbeige|stablelm)[-0-9.])',r'\1',name).replace('_','-'))
 if key in seen or not c or dl<1800 or a not in ['llama','qwen2','qwen3','gemma3','gemma2','lfm2','qwen35','granite','granitehybrid','stablelm','phi2','gemma','minicpm','olmo','deepseek2']:continue
 seen.add(key)
 print(round(n/1e6),k)
