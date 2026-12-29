package de.jarvis.lernmodus;
import java.io.*;
public class NvidiaTest {
    static BufferedReader data(String s){return new BufferedReader(new StringReader(s));}
    public static void main(String[] args)throws Exception{
        String token="data: {\"choices\":[{\"delta\":{\"content\":\"Hallo\"}}]}\n";
        String start="data: {\"choices\":[]}\n\ndata: {\"choices\":[{\"delta\":{\"reasoning_content\":\"unused\"}}]}\n";
        String answer=Nvidia.decode(data(start+token+token+"data: [DONE]\n"),null);
        if(!"HalloHallo".equals(answer))throw new AssertionError();
        for(String bad:new String[]{token,start+"data: [DONE]\n",token+"data: {\"choices\":[{\"finish_reason\":\"length\"}]}\n"}){
            try{Nvidia.decode(data(bad),null);throw new AssertionError();}catch(Nvidia.Problem ok){}
        }
        System.out.println("4 Stream-Tests OK");
    }
}
