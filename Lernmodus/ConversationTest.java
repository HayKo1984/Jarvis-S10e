package de.jarvis.lernmodus;
public class ConversationTest {
    public static void main(String[] args){
        for(String q:new String[]{"hier kannst du mir antworten","Kannst du mir antworten?","hey jarvis kannst du mir auch antworten","Kannst du sprechen?","Hörst du mich?","Bist du da?","Kannst du mit mir reden?","kannst du mir bitte eine Antwort geben","kannst du mir jetzt bitte antworten","hallo"})
            if(Conversation.reply(q,true)==null)throw new AssertionError(q);
        for(String q:new String[]{"Kannst du mir erklären, wie das geht?","Kannst du mir antworten, warum der Himmel blau ist?","Wer ist Jarvis?","Kannst du mir vorlesen was ich gespeichert habe?"})
            if(Conversation.reply(q,true)!=null)throw new AssertionError(q);
        if(Conversation.reply("kannst du mir antworten",false).contains("höre"))throw new AssertionError();
        System.out.println("15 Sprachtests OK");
    }
}
