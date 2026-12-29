package de.jarvis.lernmodus;
import java.util.*;
import java.nio.file.*;
public class CampusTest {
 static int cases;
 static void check(boolean ok){cases++;if(!ok)throw new AssertionError("case "+cases);}
 public static void main(String[] args)throws Exception{
  check(Studio.simulate("simuliere 60 minuten; zug 45 12 20; auto 50 20 5").startsWith("Günstigste robuste Option · auto"));
  check(Studio.simulate("simuliere 5 minuten; zug 45 12 20; auto 50 20 5").startsWith("Keine robuste"));
  String code=Studio.synth(new String[]{"Birne;Apfel;Birne=>Apfel; Birne","Rot;Blau;Rot=>Blau; Rot"});
  check(Studio.execute(code,"Z;C;B;C;A").equals("A; B; C; Z"));
  check(Studio.synth(new String[]{"A=>B","A=>C"})==null);
  try{Studio.execute("X","test");throw new AssertionError();}catch(IllegalArgumentException ok){}
  byte[] base=Files.readAllBytes(Paths.get("assets/routing-v1.gguf"));
  byte[] next=MobileFit.modify(base,new float[]{.8f,1.2f,1,1});
  check(Arrays.equals(Arrays.copyOfRange(base,0,143680),Arrays.copyOfRange(next,0,143680)));
  check(!Arrays.equals(base,next));check(Arrays.equals(base,MobileFit.modify(base,new float[]{1,1,1,1})));
  try{MobileFit.modify(base,new float[]{Float.NaN,1,1,1});throw new AssertionError();}catch(java.io.IOException ok){}
  Practice head=new Practice(12);
  for(int n=0;n<100;n++)for(int k=0;k<4;k++){float[] v=new float[12];v[k]=1;head.step(v,k,.1f);}
  Practice loaded=Practice.load(head.save());
  for(int k=0;k<4;k++){float[] v=new float[12];v[k]=1;check(loaded.predict(v)==k);}
  check(Recall.dot(new float[]{1,0},new float[]{0,1})==0);
  check(Campus.domain("Erkläre Python")==1);
  check(Campus.domain("Welches Werkzeug passt?")==2);
  check(Campus.domain("Was folgt logisch?")==0);
  check(LocalModels.NAME.length==LocalModels.SIZE.length&&LocalModels.PROJECTOR.length==LocalModels.FILE.length);
  System.out.println(cases+" Campus checks OK");
 }
}
