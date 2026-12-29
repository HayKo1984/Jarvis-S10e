package de.jarvis.lernmodus;
public class LocalModelsTest {
 public static void main(String[] args)throws Exception{
    if(!LocalModels.shortTask("Übersetze hello ins Deutsche")||!LocalModels.shortTask("Sortiere c b a"))throw new AssertionError();
    for(String q:new String[]{"Was ist die Hauptstadt von Frankreich?","Lösche alle Daten","Wie wird das Wetter?","Wo ist mein Handy?","Erkläre die Welt"})if(LocalModels.shortTask(q))throw new AssertionError();
    byte[] data=new byte[32000];data[1]=64;
    CloudSpeech.Clip clip=new CloudSpeech.Clip(LiquidVoice.wav(data,16000));
    if(clip.rate!=16000||clip.samples.length!=16000||clip.samples[0]!=.5f)throw new AssertionError();
    for(String[] row:Curriculum.ROWS)for(int j=3;j<8;j++){
        String[] x=row[j].split("[|]");
        for(boolean flip:new boolean[]{false,true}){
            String g=LocalModels.examGrammar(Coaching.task(row[j],flip,"Test"));
            if(!g.equals("root ::= \""+x[flip?2:1]+"\" | \""+x[flip?1:2]+"\""))throw new AssertionError(g);
        }
    }
    if(!LocalModels.examGrammar("Normaler Chat").isEmpty())throw new AssertionError();
    System.out.println("OK local routing and audio encoding");
 }
}
