package de.jarvis.lernmodus;
final class StudyTest {
    public static void main(String[] args){
        for(int i=0;i<32;i++){
            boolean next=Study.continueNow(1,(i&1), (i&2)!=0,(i&4)!=0,(i&8)!=0,(i&16)!=0);
            if(next!=(i==31))throw new AssertionError(i);
        }
        if(Study.DELAY!=1800000L||Study.ready(Study.DELAY,1799999,false,true)||!Study.ready(Study.DELAY,1800000,false,true))throw new AssertionError();
        System.out.println("StudyTest OK");
    }
}
