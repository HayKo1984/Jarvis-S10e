package de.jarvis.lernmodus;
import java.nio.file.*;
public class StationTest {
 public static void main(String[] args)throws Exception{
  for(int old=0;old<1024;old++)for(int next=0;next<1024;next++){
    boolean expected=Integer.bitCount(next)>Integer.bitCount(old);
    for(int bit=1;bit<1024;bit*=2)if((old&bit)!=0&&(next&bit)==0)expected=false;
    if(Station.better(old,next)!=expected)throw new AssertionError();
  }
  byte[] original=Files.readAllBytes(Paths.get("assets/routing-v1.gguf"));
  if(!Station.hash(original).equals(Station.V1))throw new AssertionError();
  Station.validate(original,original);
  for(int i:new int[]{0,319,323,168255}){
   byte[] data=original.clone();
   data[i]=(byte)(i<320?data[i]^1:127);
   try{Station.validate(data,original);throw new AssertionError("corruption "+i);}catch(java.io.IOException expected){}
  }
  System.out.println("1048576 decisions + GGUF header, size and invalid weight checks OK");
 }
}
