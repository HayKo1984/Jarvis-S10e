"""Windows one-shot worker. Scheduled at user level. Fresh work capped at one daily batch."""
import os,sys,subprocess,re,hashlib,datetime as dt,json,base64,msvcrt,traceback
from pathlib import Path
ROOT=Path(__file__).resolve().parent
os.chdir(ROOT)
SERIAL=__import__('os').environ['ANDROID_SERIAL']
ADB=ROOT/'platform-tools'/'adb.exe'
URI='content://de.jarvis.lernmodus.station'
flags=subprocess.CREATE_NO_WINDOW
def adb(*args,data=None,timeout=330):
 return subprocess.run([ADB,'-s',SERIAL,*args],input=data,capture_output=True,check=True,timeout=timeout,creationflags=flags).stdout
def call(method,arg=None):
 s=adb('shell','content','call','--uri',URI,'--method',method,*(['--arg',arg] if arg else [])).decode(errors='replace')
 m=re.search(r'data=([A-Za-z0-9+/=]+)',s)
 if not m:raise RuntimeError('USB '+method+' '+s[:120])
 return json.loads(base64.b64decode(m[1]))
def save(file,content):
 tmp=file.with_suffix('.tmp')
 tmp.write_text(json.dumps(content,indent=2,ensure_ascii=False),'utf8');tmp.replace(file)
def log(s):
 msg=dt.datetime.now().isoformat(timespec='seconds')+' '+str(s)
 if sys.stdout:print(msg.encode(sys.stdout.encoding,errors="replace").decode(sys.stdout.encoding),flush=True)
 with open('Station.log','a',encoding='utf8') as f:f.write(msg+'\n')
def run(script,d):
 with open(d/'training.log','ab') as out:
  subprocess.run([sys.executable,'-u',script,d],check=True,stdout=out,stderr=out,creationflags=flags,timeout=1200)
def compare(d,id,file):
 data=file.read_bytes()
 if len(data)!=168256:raise ValueError('Adaptergröße')
 import secrets
 temp='/data/local/tmp/jarvis-'+secrets.token_hex(12)
 try:
  adb('push',str(file),temp)
  adb('shell','content write --uri '+URI+'/in < '+temp)
 finally:
  adb('shell','rm','-f',temp)
 return call('compare',id+'-'+hashlib.sha256(data).hexdigest())
def connected():
 try:
  return adb('get-state',timeout=12).strip()==b'device' and adb('shell','getprop','ro.product.model').strip()==b'SM-G970F'
 except (subprocess.SubprocessError,OSError):return False
def main():
 with open('station.lock','a+b') as lock:
  try:msvcrt.locking(lock.fileno(),msvcrt.LK_NBLCK,1)
  except OSError:return
  process_job()
def process_job():
 if Path('PAUSE').exists():return
 runs=Path('USB');runs.mkdir(exist_ok=True)
 today=dt.date.today().isoformat()
 pending=sorted(x for x in runs.iterdir() if x.is_dir() and not (x/'done.json').exists())
 d=pending[0] if pending else runs/today
 if (d/'done.json').exists() or not connected():return
 s=call('status')
 if not s.get('ready'):return
 d.mkdir(exist_ok=True)
 if not (d/'job.json').exists():
  log('Diagnose auf dem S10e')
  job=call('prepare')
  if not job.get('tasks'):return
  data=adb('exec-out','content','read','--uri',URI+'/out')
  if hashlib.sha256(data).hexdigest()!=job['active']:raise ValueError('Basis stimmt nicht überein')
  (d/'active.gguf').write_bytes(data)
  save(d/'job.json',job)
 else:job=json.loads((d/'job.json').read_text('utf8'))
 old=job['active']
 if old!=s['active']:
  save(d/'done.json',dict(decision='Aktive Version geändert',state=s));return
 if not (d/'result.json').exists():
  log('Training mit '+str(len(job['tasks']))+' Aufgaben vom Gerät · '+job['teacher'])
  run('fit.py',d)
 result=json.loads((d/'result.json').read_text('utf8'))
 if result['active']!=old:raise ValueError('Veraltete Version')
 if not connected() or Path('PAUSE').exists():return
 s=call('status')
 if not s.get('ready') or s['active']!=old:return
 if result['candidate'] and result['after']>result['before'] and not result['regressions']:
  run('export.py',d)
  log('Gerätevergleich')
  decision=compare(d,old,d/'router.gguf')
 else:
  decision=call('finish','-'.join(map(str,[old,result['before'],result['after'],result['n']])))
 if 'decision' in decision:
  save(d/'done.json',decision);log(decision['decision'])
if __name__=='__main__':
 try:main()
 except Exception as e:
  log(str(e)[:250])
  sys.exit(1)
