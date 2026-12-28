package io.github.hadewin666.tiefenlicht;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
import android.content.res.Resources;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** What the launcher says. The words in the code are German, with the green star they become Esperanto. */
final class Say {
    private static volatile boolean esperanto;
    private static final Map<String, String> WORDS = new HashMap<>(), APPS = new HashMap<>();
    private static final String[] DAYS = {"dimanĉo", "lundo", "mardo", "merkredo", "ĵaŭdo", "vendredo", "sabato"};
    private static final String[] MONTHS = {"januaro", "februaro", "marto", "aprilo", "majo", "junio", "julio", "aŭgusto",
            "septembro", "oktobro", "novembro", "decembro"};

    static {
        String[] w = {
                "App suchen", "Serĉi aplikaĵon …", "Keine App heißt so", "Neniu aplikaĵo nomiĝas tiel",
                "Apps werden geladen", "Aplikaĵoj ŝargiĝas", "%s lässt sich nicht öffnen", "%s ne malfermeblas",
                "Alle Apps", "Ĉiuj aplikaĵoj", "%s gefunden", "Trovitaj: %s", "Apps", "Aplikaĵoj",
                "Aus „%s“ nehmen", "Elpreni el „%s“", "In „%s“ legen", "Meti en „%s“",
                "Vom Ring nehmen", "Forpreni de la ringo", "Auf den Ring setzen", "Meti sur la ringon",
                "Ring ist voll (%s Plätze)", "La ringo estas plena (%s lokoj)", "Neuer Ordner …", "Nova dosierujo …",
                "App-Info", "Pri la aplikaĵo", "Deinstallieren", "Malinstali", "Apps auswählen", "Elekti aplikaĵojn",
                "Umbenennen", "Renomi", "Ordner auflösen", "Malfari la dosierujon", "Ordner vom Ring nehmen", "Forpreni la dosierujon",
                "Apps für den Ordner", "Aplikaĵoj por la dosierujo", "Mehr als %s Apps passen nicht hinein", "Pli ol %s aplikaĵoj ne eniras",
                "Fertig", "Preta", "Taste %s belegen", "Agordi butonon %s", "Ordner umbenennen", "Renomi la dosierujon", "Speichern", "Konservi",
                "Halte eine App gedrückt, um sie auf den Ring zu setzen", "Tenu aplikaĵon premata por meti ĝin sur la ringon",
                "Anpassen", "Agordoj", "Als Startbildschirm festlegen", "Uzi kiel hejmekranon", "Stil", "Stilo", "Symbole", "Simboloj",
                "Original", "Originalaj", "Einfarbig", "Verdaj", "Animationen", "Animacioj", "Volle Bewegung", "Plenaj", "Sparsam", "Ŝparaj",
                "Tiefe beim Neigen", "Profundo ĉe klino", "An", "Jes", "Aus", "Ne", "Termin und Wecker", "Evento kaj vekilo",
                "Wetter", "Vetero", "Vibration", "Vibrado", "Android-Einstellungen", "Agordoj de Android",
                "Dafür ist keine App installiert", "Neniu taŭga aplikaĵo estas instalita", "Wetter zeigen", "Montri veteron",
                "Dafür braucht es Breezy Weather ab Version 6.1", "Tio bezonas Breezy Weather 6.1 aŭ pli novan",
                "Breezy Weather öffnen", "Malfermi Breezy Weather", "Keine Uhr-App gefunden", "Neniu horloĝa aplikaĵo trovita",
                "Unter Anpassen lässt sich das Wetter wieder einschalten", "En „Agordoj“ vi povas reŝalti la veteron",
                "Kalender lässt sich in der App-Info von Tiefenlicht erlauben", "Vi povas permesi la kalendaron en la informoj pri Tiefenlicht",
                "Jetzt", "Nun", "Mond", "Luno", "Nächste Stunden", "Venontaj horoj", "Nächste Tage", "Venontaj tagoj",
                "Heute", "Hodiaŭ", "Morgen", "Morgaŭ", "Wecker", "Vekilo", "Wecker morgen", "Vekilo morgaŭ", "Kein Wecker", "Neniu",
                "Termin", "Evento", "Tippen zum Anzeigen", "Tuŝu por montri", "Nichts geplant", "Nenio planita", "Ohne Titel", "Sen titolo",
                "Voll in", "Plena post", "Akku", "Baterio", "Voll", "Plena", "Lädt", "Ŝargiĝas",
                "Suchen", "Serĉi", "Türme", "Turoj", "Licht", "Lumo", "WLAN", "Vifio", "Bluetooth", "Bludento", "Mitteilungen", "Sciigoj",
                "Belegen", "Agordi", "Medien", "Sono", "Klingeln", "Sonorilo", "Helligkeit", "Heleco", "Erlauben", "Permesi",
                "Klar", "Sereno", "Klarer Himmel", "Sereno", "Überwiegend klar", "Plejparte serene", "Teils bewölkt", "Parte nube",
                "Bewölkt", "Nube", "Bedeckt", "Kovrita ĉielo", "Stark bewölkt", "Tre nube", "Überwiegend bewölkt", "Plejparte nube",
                "Regen", "Pluvo", "Leichter Regen", "Pluveto", "Starker Regen", "Pluvego", "Regenschauer", "Pluvoŝaŭroj", "Nieselregen", "Pluveto",
                "Schnee", "Neĝo", "Leichter Schneefall", "Neĝeto", "Starker Schneefall", "Neĝego", "Schneefall", "Neĝado",
                "Wind", "Vento", "Nebel", "Nebulo", "Dunst", "Nebuleto", "Schneeregen", "Pluvneĝo", "Hagel", "Hajlo", "Gewitter", "Fulmotondro",
                "Neumond", "Novluno", "Halbmond, zunehmend", "Unua kvarono", "Vollmond", "Plenluno", "Halbmond, abnehmend", "Lasta kvarono",
                "Zunehmende Sichel", "Kreskanta lunarko", "Zunehmender Mond", "Kreskanta luno",
                "Abnehmender Mond", "Malkreskanta luno", "Abnehmende Sichel", "Malkreskanta lunarko",
                "Ordner", "Dosierujo", "Folder", "Dosierujo", "Spiele", "Ludoj", "Musik & Audio", "Muziko kaj sono", "Filme & Videos", "Filmoj kaj videoj",
                "Fotos & Bilder", "Fotoj kaj bildoj", "Soziale Netzwerke & Kommunikation", "Komunikado", "Nachrichten & Zeitschriften", "Novaĵoj",
                "Karten & Navigation", "Mapoj kaj navigado", "Effizienz", "Laboro", "Produktivität", "Laboro", "Bedienungshilfen", "Helpiloj"};
        for (int i = 0; i < w.length; i += 2) WORDS.put(w[i], w[i + 1]);
        // Several names on the left mean the same on the right.
        String[] a = {
                "telefon|phone|dialer|telephone", "Telefono", "nachrichten|messages|messaging|sms", "Mesaĝoj", "kamera|camera", "Kamerao",
                "browser|internet|webbrowser", "Retumilo", "galerie|gallery", "Galerio", "kalender|calendar", "Kalendaro", "musik|music", "Muziko",
                "karten|maps", "Mapoj", "uhr|clock", "Horloĝo", "rechner|taschenrechner|calculator", "Kalkulilo", "dateien|files", "Dosieroj",
                "dateimanager|file manager", "Dosieradministrilo", "e-mail|email|mail", "Retpoŝto", "einstellungen|settings", "Agordoj",
                "notizen|notes", "Notoj", "wetter|weather", "Vetero", "kontakte|contacts", "Kontaktoj", "fotos|photos", "Fotoj",
                "radio|fm-radio|ukw-radio", "Radio", "rekorder|recorder", "Registrilo", "audiorekorder|sprachrekorder|diktiergerat|voice recorder|sound recorder", "Voĉregistrilo",
                "bildschirmrekorder|screen recorder", "Ekranregistrilo", "kompass|compass", "Kompaso", "taschenlampe|flashlight|torch", "Poŝlampo",
                "lampe|lamp", "Lampo", "videos|video", "Videoj", "downloads", "Elŝutoj", "ubersetzer|translator|translate", "Tradukilo",
                "aufgaben|tasks", "Taskoj", "bucher|books", "Libroj", "spiele|games", "Ludoj", "banking", "Bankado", "passworter|passwords", "Pasvortoj",
                "scanner", "Skanilo", "shop|store", "Butiko", "tickets", "Biletoj", "zeichnen|draw", "Desegnado", "archiv|archive", "Arkivo", "chat", "Babilejo",
                "fahrplan|timetable", "Horaro", "podcasts", "Podkastoj", "suche|search", "Serĉo", "sicherheit|security", "Sekureco", "gesundheit|health", "Sano",
                "fitness", "Trejnado", "haushalt", "Mastrumado", "garten", "Ĝardeno", "feuerwehr", "Fajrobrigado", "internetradio", "Interreta radio",
                "jobs", "Laborpostenoj", "lernen", "Lernado", "quiz", "Kvizo", "yoga", "Jogo", "worterbuch|dictionary", "Vortaro", "karteikarten|flashcards", "Lernokartoj",
                "erinnerungen|reminders", "Memorigiloj", "backup|sicherung", "Sekurkopio", "aktualisierung|updater", "Ĝisdatigilo", "terminal", "Terminalo",
                "tastatur|keyboard", "Klavaro", "wecker|alarm", "Vekilo", "stoppuhr|stopwatch", "Kronometro", "qr-scanner|qr & barcode scanner", "QR-skanilo"};
        for (int i = 0; i < a.length; i += 2) for (String name : a[i].split("\\|")) APPS.put(name, a[i + 1]);
    }

    private Say() {}

    static void choose(boolean eo) {
        esperanto = eo;
    }

    static boolean esperanto() {
        return esperanto;
    }

    static String of(String german) {
        String s = esperanto ? WORDS.get(german) : null;
        return s != null ? s : german;
    }

    /** For a sentence with a gap. */
    static String of(String german, Object gap) {
        return of(german).replace("%s", String.valueOf(gap));
    }

    static boolean knows(String german) {
        return WORDS.containsKey(german);
    }

    /** Lower-case key that sorts ĉ after c, the way an Esperanto dictionary does. */
    static String order(String label) {
        StringBuilder b = new StringBuilder();
        for (char c : label.toLowerCase(Locale.ROOT).toCharArray()) {
            int at = "ĉĝĥĵŝŭ".indexOf(c);
            if (at >= 0) b.append("cghjsu".charAt(at)).append('~');
            else b.append(c);
        }
        return Apps.plain(b.toString());
    }

    /** Ĉ, Ĝ, Ĥ, Ĵ, Ŝ and Ŭ are letters of their own. 0 if the label starts with another one. */
    static char ownLetter(String label) {
        char c = !esperanto || label.isEmpty() ? 0 : Character.toUpperCase(label.charAt(0));
        return "ĈĜĤĴŜŬ".indexOf(c) >= 0 ? c : 0;
    }

    // ---- Dates --------------------------------------------------------------------------

    private static Calendar calendar(Date d) {
        Calendar c = Calendar.getInstance();
        c.setTime(d);
        return c;
    }

    /** "lundo, la 28-a de decembro" */
    static String longDate(Date d) {
        Calendar c = calendar(d);
        return DAYS[c.get(Calendar.DAY_OF_WEEK) - 1] + ", la " + c.get(Calendar.DAY_OF_MONTH) + "-a de " + MONTHS[c.get(Calendar.MONTH)];
    }

    /** Formats like the given pattern, which is EE, EEEE or d. MMM. The time zone is that of the format. */
    static String date(SimpleDateFormat f, Date d) {
        if (!esperanto) return f.format(d);
        Calendar c = calendar(d);
        c.setTimeZone(f.getTimeZone());
        String day = DAYS[c.get(Calendar.DAY_OF_WEEK) - 1];
        switch (f.toPattern()) {
            case "EE": return day.substring(0, 2);
            case "EEEE": return day;
            default: return c.get(Calendar.DAY_OF_MONTH) + "-a de " + MONTHS[c.get(Calendar.MONTH)].substring(0, 3) + ".";
        }
    }

    // ---- App names ----------------------------------------------------------------------

    /** The name an app gives itself in Esperanto, a translation of a common name, or the name as it is. */
    static String app(Context context, ComponentName app, String label) {
        if (!esperanto) return label;
        String own = context == null ? null : ownName(context, app);
        if (own != null) return own;
        return app(label);
    }

    static String app(String label) {
        String s = esperanto ? APPS.get(Apps.plain(label)) : null;
        return s != null ? s : label;
    }

    private static String ownName(Context context, ComponentName app) {
        try {
            PackageManager pm = context.getPackageManager();
            ActivityInfo info = pm.getActivityInfo(app, 0);
            int id = info.labelRes != 0 ? info.labelRes : info.nonLocalizedLabel == null ? info.applicationInfo.labelRes : 0;
            if (id == 0) return null;
            Context there = context.createPackageContext(app.getPackageName(), 0);
            boolean speaks = false;
            for (String l : there.getAssets().getLocales()) speaks |= l.equals("eo") || l.startsWith("eo-");
            if (!speaks) return null;
            String eo = in(there, "eo", id);
            // Without a translation of the name Android answers with the default, which every other language gets, too.
            return eo.isEmpty() || eo.equals(in(there, "vo", id)) ? null : eo;
        } catch (PackageManager.NameNotFoundException | Resources.NotFoundException | SecurityException e) {
            return null; // Belongs to another profile, or is just being updated.
        }
    }

    private static String in(Context c, String language, int id) {
        Configuration f = new Configuration(c.getResources().getConfiguration());
        f.setLocale(new Locale(language));
        return c.createConfigurationContext(f).getText(id).toString().trim();
    }
}
