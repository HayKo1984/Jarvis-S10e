from pathlib import Path
import subprocess as sp,time,sys,os,re,ctypes,json
adb=[os.environ['TEMP']+r'\s10-check\platform-tools\adb.exe','-s',__import__('os').environ['ANDROID_SERIAL']]
def run(*a):
 return sp.check_output(adb+list(a),encoding='utf8',errors='replace',stderr=sp.STDOUT).strip()
def temp():return int(run('shell','cat /sys/class/power_supply/battery/temp'))
ctypes.windll.kernel32.SetThreadExecutionState(0x80000001)
if Path('../localmind-iq100/fachwahl.log').exists() and not Path('../localmind-iq100/Samsung/Jarvis-Fachwahl_summary.json').exists():
 raise SystemExit('Wait for system test')
assert 'Success' in run('install','-r','test/bench/test.apk')
try:
 for task in sys.argv[1:]:
  opts=task.split('_');i=opts[0];scene=opts[1] if len(opts)>1 else '0';name='bild'+task
  while temp()>378:time.sleep(20)
  print('START',task,time.ctime(),temp(),flush=True)
  start=run('shell','date "+%m-%d %H:%M:%S"')
  args=['-e','id',i,'-e','scene',scene,'-e','name',name]
  if len(opts)>4:args+=['-e','seed',opts[4]]
  if len(opts)>2:args+=['-e','size',opts[2]]
  if len(opts)>3:args+=['-e','steps',opts[3]]
  out=run('shell','am','instrument','-w','-r',*args,'de.jarvis.jtest/de.jarvis.lernmodus.MuseTest')
  print(out,flush=True)
  trace=run('logcat','-d','-T',start+'.000','-s','JarvisPaint:I')
  Path('images',name+'.log').write_text(out+'\n'+trace,encoding='utf8')
  print(trace[-420:],temp(),flush=True)
  if 'result=done' in out:
   run('pull','/sdcard/Android/data/de.jarvis.lernmodus/files/atelier/'+name+'.png','images/'+name+'.png')
finally:
 print(run('uninstall','de.jarvis.jtest'))
 print(run('shell','am','start','-n','de.jarvis.lernmodus/.Main'))

