package de.jarvis.lernmodus;
public class GrowthTest {
 static void verify(boolean x){if(!x)throw new AssertionError();}
 public static void main(String[] args){
  for(int k=0;k<Forge.N.length;k++){
   for(int i=0;i<20;i++){
    String e=Forge.find(k,i,new int[1]);
    if(i==0)System.out.println(Forge.N[k]+" "+e);
    verify(e!=null&&Forge.test(k,e,89982+i,512));
    verify(!Forge.test(k,"A B +",i,12));
   }
  }
  verify(Growth.concept("Was bedeutet Wi-Fi?").equals("wlan"));
  verify(Growth.concept("Erkläre mir künstliche Intelligenz").equals("ki"));
  verify(!Growth.concept("Warum funktioniert WLAN nicht?").equals("wlan"));
  verify(Team.plan("Plane Ausflug, maximal 60 Euro, ohne Auto.").equals("maximal 60 Euro · ohne Auto"));
  verify(!Team.accept("@TIME")&&!Team.accept("Das weiß ich nicht"));
  verify(Team.FAC.length==Academy.rows.length);
  verify(Portfolio.solve(Portfolio.EXAMPLE).answer.startsWith("Lesen, Basteln · 11"));
  verify(Portfolio.solve("Optimiere Projekte: 1 Min 0 Euro; A 2 0 1").answer.startsWith("Kein"));
  verify(Portfolio.solve("Optimiere Projekte: 1 Min 1 Euro; A 1 1 1; B 1 0 1").answer.startsWith("B ·"));
  verify(LabAdapter.schedule("Ein Workshop dauert höchstens 40 Minuten. Plane zwei Arbeitsphasen und eine Pause von 5 Minuten. Nenne die Dauer jeder Phase und die Summe in einem Satz.").answer.equals("18 min Arbeit + 5 min Pause + 17 min Arbeit = 40 Minuten."));
  verify(LabAdapter.schedule("Plane 3 Lernphasen in 80 Minuten und 2 Pausen je 10 Minuten.").answer.contains("20 min Arbeit"));
  verify(LabAdapter.schedule("Plane 2 Phasen in 20 Minuten und eine Pause von mindestens 5 Minuten.")==null);
  for(int n=2;n<17;n++)for(int b=1;b<n;b++)verify(LabAdapter.schedule("Plane "+n+" Phasen in 125 Minuten mit "+b+" Pausen je 4 Minuten.").answer.endsWith("125 Minuten."));
  System.out.println("Growth OK");
 }
}
