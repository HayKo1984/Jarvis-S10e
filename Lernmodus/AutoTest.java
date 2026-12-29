package de.jarvis.lernmodus;
public class AutoTest {
 public static void main(String[] args){
  if(!Routing.uncertain("Das weiß ich nicht sicher.")||Routing.uncertain("Die Antwort ist 12."))throw new AssertionError();
  for(String q:new String[]{"bitte vergleiche zwei konzepte","berechne 31 mal 14","hilf bei der fehlersuche in python"})
    if(!Routing.complex(q))throw new AssertionError(q);
  for(String q:new String[]{"websuche python","vergleiche mein konto","analysiere akku","plane heute einen ausflug","erstelle ein passwort","öffne die uhr","bitte schreibe privat"})
    if(Routing.eligible(q)||Routing.complex(q))throw new AssertionError(q);
  System.out.println("Automatik OK");
 }
}
