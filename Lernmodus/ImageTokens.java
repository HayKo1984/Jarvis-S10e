package de.jarvis.lernmodus;
import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
final class ImageTokens {
 final Map<String,Integer> ids=new HashMap<>();
 final int[] prefix,rank,result;
 final long[] keys;
 static final Pattern PIECES=Pattern.compile("'s|'t|'re|'ve|'m|'ll|'d|[\\p{L}]+|[\\p{N}]|[^\\s\\p{L}\\p{N}]+");
 ImageTokens(File src)throws IOException{
  try(DataInputStream s=new DataInputStream(new BufferedInputStream(new FileInputStream(src),65536))){
   prefix=new int[count(s,210)];for(int i=0;i<prefix.length;i++)prefix[i]=s.readInt();
   for(int n=count(s,260000);n>0;n--){byte[] b=new byte[count(s,20)];s.readFully(b);ids.put(new String(b,StandardCharsets.UTF_8),s.readInt());}
   int n=count(s,600000);keys=new long[n];rank=new int[n];result=new int[n];
   for(int i=0;i<n;i++){keys[i]=s.readLong();rank[i]=s.readInt();result[i]=s.readInt();}
  }
 }
 static int count(DataInputStream s,int max)throws IOException{int n=s.readInt();if(n<0||n>max)throw new IOException("Vokabular");return n;}
 static String byteCode(int x){
  int j=0;for(int n=0;n<=x;n++)if(!(n>=33&&n<=126||n>=161&&n<=172||n>=174)){if(n==x)return ""+(char)(256+j);j++;}
  return ""+(char)x;
 }
 void merge(List<Integer> out,String s,boolean gemma)throws IOException{
  ArrayList<Integer> a=new ArrayList<>();
  if(gemma)s.codePoints().forEach(x->a.add(ids.getOrDefault(new String(Character.toChars(x)),3)));
  else{
   byte[] data=s.getBytes(StandardCharsets.UTF_8);
   for(int i=0;i<data.length;i++){Integer id=ids.get(byteCode(data[i]&255)+(i==data.length-1?"</w>":""));if(id==null)throw new IOException("Zeichen");a.add(id);}
  }
  while(a.size()>1){
   int pos=-1,best=Integer.MAX_VALUE,id=-1;
   for(int j=0;j<a.size()-1;j++){
    int k=Arrays.binarySearch(keys,((long)a.get(j)<<32)|a.get(j+1));
    if(k>=0&&rank[k]<best){best=rank[k];pos=j;id=result[k];}
   }
   if(pos<0)break;a.set(pos,id);a.remove(pos+1);
  }
  out.addAll(a);
 }
 int[] encode(String text)throws IOException{
  boolean gemma=prefix.length>0;
  List<Integer> a=new ArrayList<>();
  String s=Normalizer.normalize(text,Normalizer.Form.NFC).trim().replaceAll("\\s+"," ");
  if(gemma){
   for(int i=0;i<prefix.length-1;i++)a.add(prefix[i]);
   merge(a,"▁"+s.replace(' ','▁'),true);
  }else{
   a.add(49406);Matcher m=PIECES.matcher(s.toLowerCase(Locale.ROOT));while(m.find())merge(a,m.group(),false);
   a.add(49407);
  }
  int[] out=new int[gemma?506:77];if(!gemma)Arrays.fill(out,49407);
  if(a.size()>out.length)throw new IOException("Beschreibung zu lang");
  for(int j=0;j<a.size();j++)out[j]=a.get(j);return out;
 }
}
