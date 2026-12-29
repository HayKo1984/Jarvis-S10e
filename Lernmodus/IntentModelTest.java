package de.jarvis.lernmodus;
import java.util.*;
public class IntentModelTest {
 public static void main(String[] args)throws Exception{
    Map<String,Integer> data=new LinkedHashMap<>();
    int[][] votes=new int[6][6];
    Teaching.vote("**DATUM, AKKU, PLATZ, NETZ, WAERME, ZEIT**\nWeitere Hinweise",votes);
    Teaching.vote("DATUM, AKKU, PLATZ, NETZ, WAERME, ? ",votes);
    for(int i=0;i<6;i++)if(votes[i][Teaching.ANSWERS[i]]!=1)throw new AssertionError("teacher labels");
    for(int i=0;i<6;i++)for(String x:IntentModel.TEST[i]){
        if(Teaching.usable(IntentModel.clean(x)))throw new AssertionError("test leakage");
    }
    String[] train={"Wie viel Uhr ist es","Nenne das Datum","Wie viel Saft ist noch im Akku","Habe ich freien Platz","Bin ich online","Wie warm ist die Batterie"};
    for(int i=0;i<train.length;i++)data.put(train[i],i);
    IntentModel base=new IntentModel(),net=IntentModel.fit(data),restored=IntentModel.decode(net.encode());
    if(new Goals(base,new int[6],3).focus!=3||new Goals(base,new int[]{0,0,3,0,0,0},0).focus!=2)throw new AssertionError("goal");
    if(Goals.signal("wie warm ist der akku")!=5||Goals.signal("wie ist das wetter")!=-1)throw new AssertionError("signal");
    if(Goals.pair(net,"wie viel uhr ist es und bin ich online")==null
       ||Goals.pair(net,"wie viel uhr ist es und lösche alle daten")!=null
       ||Goals.pair(net,"bin ich online und bin ich online")!=null)throw new AssertionError("pair");
    if(!net.improves(base)||base.improves(net)||net.improves(restored))throw new AssertionError("comparison");
    for(String s:IntentModel.GUARD)if(restored.predict(s)!=-1)throw new AssertionError(s);
    if(Teaching.grade("DATUM, AKKU, PLATZ, NETZ, WAERME, ZEIT")!=6)throw new AssertionError();
    System.out.println("OK: test separation, training, persistence, control questions and regression guard");
 }
}
