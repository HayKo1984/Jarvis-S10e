package de.jarvis.lernmodus;
final class Routing {
    static boolean manual(String s){return s.startsWith("nvidia ")||s.startsWith("cloud ");}
    static boolean secret(String s){
        return s.matches("(?s).*(aq[.][a-z0-9_-]{20,}|aiza[a-z0-9_-]{20,}|[a-z0-9]{24,}[.][a-z0-9_-]{12,}|nvapi-|sk-[a-z0-9]|bearer |api[- ]?key|passwort|geheimschlüssel|zugangsdaten|private key).*");
    }
    static boolean eligible(String s){
        return !secret(s)&&!Research.sensitive(s)&&!Research.explicit(s)
            && !s.matches(".*\\b(heute|aktuell[a-z]*|jetzt|preis|wetter|nachrichten|live|öffne|starte|speicherplatz|handy|gerät|smartphone|ladestand)\\b.*")
            && !s.matches(".*\\b(akku|batterie|uhrzeit|datum|erinnere|vergiss|korrektur|lokal|offline|telefon|persönlich|vertraulich|privat)\\b.*");
    }
    static boolean uncertain(String answer){
        return answer.toLowerCase(java.util.Locale.GERMAN).matches("(?s).*(nicht sicher|weiß ich nicht|weiß es nicht|keine informationen|kann ich nicht beantworten|kann ich nicht lösen|nicht genug informationen|nicht zuverlässig beantworten).*");
    }
    static boolean complex(String s){
        s=s.replaceFirst("^(bitte |kannst du (bitte )?)","");
        return eligible(s) && (s.matches("^(analysiere|vergleiche|entwickle|erstelle|plane|programmiere|entwirf|berechne|begründe|optimiere|schreibe|erarbeite|erläutere) .*")
            || s.contains("schritt für schritt")
            || s.matches(".*\\b(python|javascript|kotlin|quellcode|algorithmus|fehlersuche|debuggen|vor- und nachteile|lösungsweg|projektplan)\\b.*")
            || (s.split(" ").length>=16 && s.contains(" und ")));
    }
}
