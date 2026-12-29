import requests,sys,concurrent.futures as cf,hashlib,subprocess as sp,os,pathlib,json
adb=[os.path.join(os.environ['TEMP'],'s10-check','platform-tools','adb.exe'),'-s',__import__('os').environ['ANDROID_SERIAL']]
dest='/sdcard/Android/data/de.jarvis.lernmodus/files/'
models=['ggml-org/embeddinggemma-2-GGUF','Qwen/Qwen3-Embedding-0.6B-GGUF','ggml-org/Qwen3-Reranker-0.6B-Q8_0-GGUF','LiquidAI/LFM2.5-1.2B-Thinking-GGUF','unsloth/Qwen3.5-2B-GGUF','Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF']
def fetch(i):
 k=models[i]
 j=requests.get('https://huggingface.co/api/models/'+k+'?blobs=true').json()
 f=next(x for x in j['siblings'] if x['rfilename'].lower().endswith('q8_0.gguf' if i<3 else 'q4_k_m.gguf') and 'mmproj' not in x['rfilename'] and '/' not in x['rfilename'])
 h=f['lfs']['sha256'];n=f['rfilename'];p=pathlib.Path('slot'+str(i)+'.gguf')
 pathlib.Path(str(i)+'.json').write_text(json.dumps([k,n,f['size'],h,j['sha']]))
 print(i,k,f['size'],flush=True)
 if not p.exists() or p.stat().st_size!=f['size']:
  sp.run(['curl.exe','-fsSL','--retry','3','-C','-','-o',str(p),'https://huggingface.co/'+k+'/resolve/'+j['sha']+'/'+n],check=True)
 assert hashlib.file_digest(open(p,'rb'),'sha256').hexdigest()==h
 sp.run(adb+['push',str(p),dest+p.name+'.part'],check=True)
 assert sp.check_output(adb+['shell','sha256sum '+dest+p.name+'.part']).decode().split()[0]==h
 sp.run(adb+['shell','mv '+dest+p.name+'.part '+dest+p.name],check=True)
 print('OK',i,flush=True)
if len(sys.argv)>1:models.extend(sys.argv[1:]);ids=range(6,len(models))
else:ids=range(6)
with cf.ThreadPoolExecutor(5) as pool:list(pool.map(fetch,ids))
