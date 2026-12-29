import requests,concurrent.futures as cf,json,re,pathlib,time
d=json.load(open('candidates.json'))
b=open('../Lernmodus/lib/arm64-v8a/libllama_server.so','rb').read()
def verify(line):
 key,category,task=line.strip().split('|')
 k=next((k for k in d if k.lower() in [key.lower()+'-gguf',key.lower()]),None)
 if not k:print('absent',key);return
 n,a,dl,c,f=d[k]
 for _ in range(3):
  try:
   r=requests.get('https://huggingface.co/api/models/'+k+'/tree/main',timeout=12)
   size=next(row['size'] for row in r.json() if row['path']==f)
   if size>1400000000 or not a.encode()+bytes([0]) in b or not c:print(k,a,c,size)
   return [k,category,task,a,f,size]
  except:time.sleep(1)
 print('error',k,f)
with cf.ThreadPoolExecutor(5) as pool:
 out=list(filter(None,pool.map(verify,open('choices.txt',encoding='utf8'))))
json.dump(out,open('verified.json','w'));print(len(out))
