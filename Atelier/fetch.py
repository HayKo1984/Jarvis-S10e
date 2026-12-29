from pathlib import Path
import requests,subprocess as sp,concurrent.futures as cf,hashlib,json,sys,os
repos=['wasi-master/sdxs-512-dreamshaper-mnn','Q-P1NG/qdream-models','xay2001/dreamlite-android','simota1987/Sana_Sprint']
def fetch(i):
 repo=repos[i]
 j=requests.get('https://huggingface.co/api/models/'+repo+'?blobs=true',timeout=30).json()
 base=['','dreamshaper8-lcm-int8/','shared/',''][i]
 for x in sorted(j['siblings'],key=lambda x:x['size']):
  n=x['rfilename']
  if not n.startswith(base) or n.startswith('.') or n=='vae_encoder.mnn':continue
  p=Path('models')/str(i)/n[len(base):]
  p.parent.mkdir(parents=True,exist_ok=True)
  def good():
   return p.exists() and p.stat().st_size==x['size'] and ('lfs' not in x or hashlib.file_digest(open(p,'rb'),'sha256').hexdigest()==x['lfs']['sha256'])
  if good():continue
  print(i,n,x['size'])
  if not x['size']:p.touch();continue
  url=f'https://huggingface.co/{repo}/resolve/{j["sha"]}/{n}?download=true'
  for a in range(3):
   r=sp.run(['curl.exe','--retry','3','--connect-timeout','20','-fLsS','-C','-','-o',str(p),url])
   if good():break
  if not good():print('FAILED',p)
 print('done',i)
with cf.ThreadPoolExecutor(4) as t:list(t.map(fetch,range(4)))
