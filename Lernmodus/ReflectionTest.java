package de.jarvis.lernmodus;
final class ReflectionTest {
 static void check(boolean b){if(!b)throw new AssertionError();}
 public static void main(String[] args){
    for(int turn=0;turn<4;turn++){
        check(Reflection.choose(4,-1,turn,3,6)==new int[]{401,4,401,6}[turn]);
        check(Reflection.choose(4,4,turn,3,6)==4);
        check(Reflection.choose(4,-1,turn,-1,-1)==4);
    }
    check(Reflection.CHECK.length==Academy.rows.length);
    for(String[] pair:Reflection.CHECK){
        check(pair.length==2);
        for(String t:pair){
            String[] parts=t.split("[|]");
            check(parts.length==3&&!parts[1].equals(parts[2]));
            for(boolean flip:new boolean[]{true,false})check(!LocalModels.examGrammar(Coaching.task(t,flip,"")).isEmpty());
        }
    }
    check(Reflection.priority(0,-1,0,0)==0);
    check(Reflection.priority(2,1,0,-1)>Reflection.priority(1,3,1,-1));
    check(Reflection.accept(3,4095));
    check(!Reflection.accept(3,4094));
    check(!Reflection.accept(3,1023));
    check(!Reflection.accept(4095,4095));
    check(!Reflection.accept(3,3843));
    for(int a=0;a<4096;a++)for(int b=0;b<4096;b++)if(Reflection.accept(a,b)){
        check((a|b)==b&&(b&3840)==3840);
        check(Integer.bitCount(Reflection.paired(b)&15)>=3);
        check(Integer.bitCount(Reflection.paired(b))>Integer.bitCount(Reflection.paired(a)));
    }
    System.out.println("ReflectionTest 16,777,216 response pairs OK");
 }
}
