package de.jarvis.lernmodus;
public class RoutingTest {
    public static void main(String[] args){
        if(!Routing.complex("vergleiche zwei verfahren"))throw new AssertionError();
        for(String s:new String[]{"wie spät ist es","vergleiche mein konto","plane heute einen ausflug","erstelle ein passwort","websuche berlin","öffne die uhr","vergleiche gerät und handy","schreibe an a@b.de"})
            if(Routing.complex(s))throw new AssertionError(s);
        if(!Routing.manual("nvidia test")||!Routing.secret("cloud nvapi-test"))throw new AssertionError();
        System.out.println("11 Routing-Tests OK");
    }
}
