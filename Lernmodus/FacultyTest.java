package de.jarvis.lernmodus;
import java.util.*;
public class FacultyTest{
 static void expect(boolean a){if(!a)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  int[] a=Faculty.ORDER.clone();Arrays.sort(a);expect(Arrays.equals(a,Campus.CHAT));
  expect(Faculty.fits(1800000000,1200000000,false,0,false));
  expect(!Faculty.fits(1400000000,1200000000,false,0,false));
  expect(!Faculty.fits(1800000000,1200000000,false,2,true));
  expect(!Faculty.fits(1800000000,1200000000,true,0,true));
  expect(!Faculty.fits(0,1200000000,false,0,true));
  double x=Faculty.merit(3,0,0,10000,false,0,0);
  expect(x>Faculty.merit(2,0,0,1000,false,0,0));
  expect(x>Faculty.merit(3,0,0,10000,false,0,1));
  expect(x<Faculty.merit(3,4,4,10000,false,0,0));
  Faculty.pupil.set(12);
  Thread t=new Thread(()->{if(Faculty.pupil.get()!=null)throw new Error();});
  boolean[] failed={false};t.setUncaughtExceptionHandler((thread,e)->failed[0]=true);
  t.start();t.join();expect(!failed[0]&&Faculty.pupil.get()==12);Faculty.pupil.remove();
  expect(!Forge.test(0,"A B * C +",10,64));expect(Forge.test(0,"A B UP C *",29,512));
  for(String e:new String[]{"A B + C *","A B + C * 0 MAX"}){
   String fixed=Forge.repair(0,e,3);
   expect(fixed!=null&&Forge.test(0,fixed,11,64)&&Forge.test(0,fixed,213,512));
  }
  expect(Forge.repair(0,"A A + C *",3)==null);
  expect(Forge.repair(0,"A B CMD C *",3)==null);
  expect(Forge.test(3,Forge.repair(3,"A B C + + 0 MAX",3),7,512));
  System.out.println("FacultyTest OK");
 }
}
