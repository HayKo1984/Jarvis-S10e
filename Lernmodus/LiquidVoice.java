package de.jarvis.lernmodus;
import android.content.Context;
import android.net.LocalSocket;
import android.util.Base64;
import org.json.*;
import java.nio.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.security.SecureRandom;

final class LiquidVoice {
    static final SecureRandom rng=new SecureRandom();
    static byte[] wav(byte[] pcm,int rate){
        ByteBuffer b=ByteBuffer.allocate(44+pcm.length).order(ByteOrder.LITTLE_ENDIAN);
        return b.putInt(0x46464952).putInt(36+pcm.length).putInt(0x45564157).putInt(0x20746d66).putInt(16)
            .putShort((short)1).putShort((short)1).putInt(rate).putInt(rate*2).putShort((short)2).putShort((short)16)
            .putInt(0x61746164).putInt(pcm.length).put(pcm).array();
    }
    static String line(InputStream in)throws Exception{
        StringBuilder b=new StringBuilder();int ch;
        while((ch=in.read())!=-1&&b.length()<8192){if(ch==10)return b.toString().trim();b.append((char)ch);}
        throw new EOFException();
    }
    static void send(OutputStream out,int type,byte[] body)throws Exception{
        if(body.length>65535)throw new IOException();
        out.write(128|type);
        if(body.length<126)out.write(128|body.length);
        else{out.write(254);out.write(body.length>>>8);out.write(body.length);}
        byte[] mask=new byte[4];rng.nextBytes(mask);out.write(mask);
        for(int i=0;i<body.length;i++)body[i]^=mask[i%4];
        out.write(body);out.flush();
    }
    static void json(OutputStream out,JSONObject j)throws Exception{send(out,1,j.toString().getBytes(StandardCharsets.UTF_8));}
    static JSONObject receive(DataInputStream in,OutputStream out)throws Exception{
        ByteArrayOutputStream data=new ByteArrayOutputStream();
        while(true){
            int h=in.readUnsignedByte(),op=h&15,len=in.readUnsignedByte();
            if(op==8||len>=128)throw new IOException("Audioverbindung beendet");
            long count=len==126?in.readUnsignedShort():len==127?in.readLong():len;
            if(count<0||count>2097152-data.size())throw new IOException();
            byte[] buf=new byte[(int)count];in.readFully(buf);
            if(op==9){send(out,10,buf);continue;}
            if(op==10)continue;
            data.write(buf);
            if((h&128)!=0)return new JSONObject(data.toString("UTF-8"));
        }
    }
    static CloudSpeech.Clip say(Context c,Object token,String text)throws Exception{
        return say(c,token,text,null);
    }
    interface Sink {void write(byte[] pcm)throws IOException;}
    static CloudSpeech.Clip say(Context c,Object token,String text,Sink sink)throws Exception{
        if(text.length()>125||text.trim().isEmpty())throw new IOException("Langer Text");
        synchronized(LocalModels.LOCK){
            LocalModels.start(c,token,LocalModels.AUDIO);
            for(int j=0;j<180;j++){
                if(!LocalModels.enabled(c)||LocalModels.owner!=token)throw new InterruptedIOException();
                try(LocalSocket socket=LocalModels.connect(token)){
                    OutputStream out=socket.getOutputStream();
                    DataInputStream in=new DataInputStream(new BufferedInputStream(socket.getInputStream()));
                    byte[] nonce=new byte[16];rng.nextBytes(nonce);
                    String request="GET /v1/realtime HTTP/1.1\r\nHost: localhost\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nAuthorization: Bearer "+LocalModels.key+
                        "\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: "+Base64.encodeToString(nonce,2)+"\r\n\r\n";
                    out.write(request.getBytes(StandardCharsets.US_ASCII));out.flush();
                    String status=line(in);
                    if(status.contains(" 503 ")){Thread.sleep(250);continue;}
                    if(!status.contains(" 101 "))throw new IOException("Audioverbindung nicht bereit");
                    while(!line(in).isEmpty()){}
                    if(!receive(in,out).optString("type").equals("session.created"))throw new IOException("Audiostart fehlgeschlagen");
                    json(out,new JSONObject().put("type","session.update").put("session",new JSONObject().put("type","realtime")
                        .put("instructions","Perform TTS in German using a male voice.").put("output_modalities",new JSONArray().put("audio")).put("max_output_tokens",256)));
                    json(out,new JSONObject().put("type","conversation.item.create").put("item",new JSONObject().put("type","message").put("role","user")
                        .put("content",new JSONArray().put(new JSONObject().put("type","input_text").put("text",text)))));
                    json(out,new JSONObject().put("type","response.create"));
                    ByteArrayOutputStream pcm=new ByteArrayOutputStream();
                    long deadline=android.os.SystemClock.elapsedRealtime()+80000;
                    while(pcm.size()<1600000&&android.os.SystemClock.elapsedRealtime()<deadline&&LocalModels.owner==token){
                        JSONObject event=receive(in,out);String type=event.optString("type");
                        if(type.equals("error"))throw new IOException("Audiomodell meldet Fehler");
                        if(type.equals("response.output_audio.delta")){
                            byte[] block=Base64.decode(event.getString("delta"),0);
                            pcm.write(block);
                            if(sink!=null&&block.length>0)sink.write(block);
                        }
                        if(type.equals("response.done")){
                            if(!LocalModels.enabled(c))throw new InterruptedIOException();
                            return new CloudSpeech.Clip(wav(pcm.toByteArray(),24000));
                        }
                    }
                    throw new IOException("Zeitlimit für Sprache");
                }
            }
            throw new IOException("Sprachstart überschritten");
        }
    }
}
