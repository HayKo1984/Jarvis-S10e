import tempfile,unittest,os,json,hashlib
from unittest.mock import patch
from pathlib import Path
import station as s

class Workflow(unittest.TestCase):
 def setUp(self):
  d=tempfile.TemporaryDirectory()
  self.addCleanup(d.cleanup)
  self.addCleanup(os.chdir,os.getcwd())
  os.chdir(d.name)
  self.id=hashlib.sha256(b'synthetic').hexdigest()
  self.day=Path('USB')/s.dt.date.today().isoformat()
  self.calls=[]
  def call(name,arg=None):
   self.calls.append(name)
   return {'ready':True,'active':self.id,'tasks':['A','B'],'teacher':'Test','decision':'OK'}
  def run(name,d):
   self.calls.append(name)
   if name=='fit.py':s.save(d/'result.json',dict(active=self.id,before=3,after=4,n=6,candidate=True,regressions=self.regressions))
  self.regressions=[]
  for key,val in dict(call=call,connected=lambda:True,run=run,adb=lambda *args:b'synthetic',compare=lambda *args:call('compare'),log=lambda x:None).items():
   m=patch.object(s,key,val);m.start();self.addCleanup(m.stop)
 def test_resume(self):
  with patch.object(s,'connected',side_effect=[True,False]):s.main()
  self.assertFalse((self.day/'done.json').exists())
  s.main();s.main()
  self.assertEqual(self.calls.count('prepare'),1)
  self.assertEqual(self.calls.count('fit.py'),1)
  self.assertEqual(self.calls.count('compare'),1)
  self.assertTrue((self.day/'done.json').exists())
 def test_regression(self):
  self.regressions=[2];s.main()
  self.assertIn('finish',self.calls)
  self.assertNotIn('compare',self.calls)
  self.assertNotIn('export.py',self.calls)
 def test_pause(self):
  Path('PAUSE').touch();s.main();self.assertEqual(self.calls,[])
 def test_wrong_adapter(self):
  with patch.object(s,'adb',return_value=b'wrong'),self.assertRaises(ValueError):s.main()
  self.assertNotIn('fit.py',self.calls)
if __name__=='__main__':unittest.main()
