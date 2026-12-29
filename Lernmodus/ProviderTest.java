package de.jarvis.lernmodus;
public class ProviderTest {
    public static void main(String[] args) {
        for(String s:new String[]{"gemini erkläre das","z.ai erkläre das","zai erkläre das","glm erkläre das","z ai erkläre das"}){
            if(Providers.provider(s)!=(s.startsWith("gemini")?1:2)||!Providers.strip(s).equals("erkläre das"))throw new AssertionError(s);
        }
        for(String s:new String[]{"lokal erklaere","guten morgen","nvidia test","qwen frage","wie geht es dir"})if(Providers.provider(s)>0)throw new AssertionError(s);
        for(String s:new String[]{"aq."+"a".repeat(34),"a".repeat(32)+"."+"b".repeat(16),"nvapi-test"})if(!Routing.secret(s))throw new AssertionError();
        System.out.println("13 Anbieterprüfungen OK");
    }
}
