package de.jarvis.lernmodus;
class ProblemTest {
 public static void main(String[] args) {
    if(!Plan.qualify(2,"A B / CEIL")||Plan.qualify(2,"B A / CEIL"))throw new AssertionError();
    for(int a=0;a<400;a++)for(int b=1;b<30;b++){
        Plan p=Problem.batch(a,b);
        if(!p.passes("A B / CEIL")||p.expected.intValue()!=(a+b-1)/b)throw new AssertionError();
    }
    for(String q:new String[]{"23 Pakete. Pro Fahrt passen maximal 4 Pakete. Wie viele Fahrten mindestens?","Wir haben dreiundzwanzig Gäste. In ein Auto passen vier Personen. Wie viele Autos brauchen wir?".replace("Personen","Gäste"),"23 Kinder warten. Ein Bus hat 4 Plätze. Wie viele Busse sind nötig?".replace("hat","bietet Platz für"),"Ich muss 23 Flaschen verpacken. Eine Kiste fasst 4 Flaschen. Wie viele Kisten brauche ich?","Für Projekt R sind 23 Pakete zu transportieren. Pro Fahrt passen maximal 4 Pakete ins Fahrzeug. Wie viele Fahrten mindestens? Nur die Zahl."}){
        Plan p=Plan.parse(q);
        if(p==null||p.expected.intValue()!=6)throw new AssertionError(q);
    }
    for(String q:new String[]{"23 Pakete. Pro Fahrt passen maximal 0 Pakete. Wie viele Fahrten mindestens?","23 Pakete. Pro Fahrt passen maximal 4 Pakete. Wie viele Busse mindestens?","23 Pakete. Pro Fahrt passen maximal 4 Autos. Wie viele Fahrten mindestens?","Ich muss 23 Flaschen verpacken. Eine Kiste fasst 4 Flaschen. Wie viele volle Kisten habe ich?","23 Pakete. Pro Fahrt passen maximal 4 Pakete. Eine Fahrt ist schon erledigt. Wie viele Fahrten mindestens?"})
        if(Plan.parse(q)!=null)throw new AssertionError(q);
    if(Problem.story("Erfinde eine kurze Geschichte über einen Wal. Genau 12 Sätze, mit überraschendem Ende.")!=12||Problem.story("Schreibe ein Märchen in vier Sätzen.")!=4||Problem.story("Wer schrieb die Geschichte?")!=0)throw new AssertionError();
    System.out.println("ProblemTest OK");
 }
}
