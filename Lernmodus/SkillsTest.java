package de.jarvis.lernmodus;
import java.util.*;
public class SkillsTest {
 public static void main(String[] args){
  if(Metrics.NAMES.length!=36)throw new AssertionError();
  for(int i=0;i<36;i++)if(Metrics.index(Metrics.NAMES[i])!=i)throw new AssertionError();
  for(String p:Skills.PLANS)if(Skills.ids(p).size()<2||Skills.result(p,i->Metrics.NAMES[i]).isEmpty())throw new AssertionError(p);
  for(String s:new String[]{"CHECK|Datum|Datum","CHECK|Löschen|Akku","CHECK|Datum","CHECK|Datum|Internet|Tokio|London|New York","CHECK|Akku|Uhrzeit|","CHECK|Datum|Systemsprache;delete"})if(!Skills.parse(s).isEmpty())throw new AssertionError(s);
  if(!Skills.parse("CHECK|Akkuladung|Ladequelle|Internet").equals("2,6,4"))throw new AssertionError();
  if(!Skills.result("1,2",i->i==1?"ok":"nicht verfügbar").isEmpty()||!Skills.result("36,1",i->"ok").isEmpty())throw new AssertionError();
  System.out.println("OK 36 metrics, 9 templates, allowlist, failures");
 }
}
