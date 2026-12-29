package de.jarvis.lernmodus;
// Aggregate subject totals only. No prompts, keys or question IDs.
final class Expertise {
 static final int[][] SCORES={{14,13,14,14,8,13,11,8,15,16},{5,15,7,8,0,3,8,8,7,14},null,{9,7,7,10,13,17,13,5,6,17},{7,14,8,10,6,11,8,10,6,11},null,null,null,{1,0,8,0,2,0,1,1,5,0},{12,11,10,15,8,4,11,13,9,17},{7,3,8,3,3,6,4,5,4,10},{8,7,6,10,9,10,17,17,14,15},{2,4,3,11,6,2,1,3,3,4},{4,5,5,11,3,7,4,5,4,9}};
 static final String[] LABELS={"Muster","Logik","Mathematik","Sprache","Raum","Arbeitsgedächtnis","Wahrscheinlichkeit","Programmierung","Planung","Kritisches Denken"};
 static int subject(String text){
  String q=Rules.clean(text);
  if(q.matches(".*\\b(python|programmier\\w*|code|quellcode|javascript|kotlin|algorithm\\w*|java|sql|compiler|debugg\\w*)\\b.*"))return 7;
  if(q.matches(".*\\b(wahrscheinlich\\w*|chance\\w*|zufall\\w*|würfeln|lotterie|kombinatorik|stochastik|statistik)\\b.*"))return 6;
  if(q.matches(".*\\b(dreh\\w*|spiegel\\w*|würfelnetz|räumlich\\w*|himmelsrichtung\\w*|norden|süden|westen|osten|linksabbiegen)\\b.*"))return 4;
  if(q.matches(".*\\b(zahlenfolg\\w*|zahlenreih\\w*|muster|fortsetzung|folgenregel|sequenz)\\b.*")||q.matches(".*\\d+([, ;]+\\d+){3,}.*"))return 0;
  if(q.matches(".*\\b(merke|rückwärts|arbeitsgedächtnis|vertausche|tausche|wortliste|buchstabenfolge|warteschlange|stapel)\\b.*"))return 5;
  if(q.matches(".*\\b(quellenkritik|kritisch\\w*|beleg\\w*|schlussfolgerung\\w*|behaupt\\w*|argument\\w*|kausal\\w*|korrelation|fehlschluss)\\b.*"))return 9;
  if(q.matches(".*\\b(logisch\\w*|logik|zwingend|widerspruch|daraus|implikation|genau dann|entweder|wenn .+ dann)\\b.*"))return 1;
  if(q.matches(".*\\b(plan\\w*|projekt\\w*|zeitplan|ablauf|reihenfolge|termin\\w*|organisiere|frist\\w*|priorisiere)\\b.*"))return 8;
  if(q.matches(".*\\b(übersetz\\w*|formulier\\w*|grammatik|synonym\\w*|antonym\\w*|sprache|wort\\w*|rechtschreibung|satz|text|korrigier\\w*)\\b.*"))return 3;
  if(q.matches(".*\\b(mathematik|mathe|berechne|rechne|gleichung\\w*|prozent|summe|produkt|fläche|bruch|durchschnitt|geteilt|quotient)\\b.*")||q.matches(".*\\d\\s*[-+*/×÷]\\s*\\d.*"))return 2;
  return -1;
 }
 static double weight(int id,int topic){
  if(topic<0||SCORES[id]==null)return 0;
  return (SCORES[id][topic]-10)*.042;
 }
 static String overview(){
  StringBuilder b=new StringBuilder("Muse · Fachstärken im Textteam (je 10 Fragen)\n");
  for(int j=0;j<LABELS.length;j++){
   int top=0;String names="";
   for(int id:Campus.CHAT){
    int v=SCORES[id][j];
    if(v>top){top=v;names=LocalModels.NAME[id];}
    else if(v==top)names+=" / "+LocalModels.NAME[id];
   }
   b.append("\n").append(LABELS[j]).append(" · ").append(names).append(" · ").append(top).append("/20");
  }
  return b.toString();
 }
}
