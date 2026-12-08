package app.edelssport.shared.ui

import app.edelssport.shared.Sport
import app.edelssport.shared.clubKey
import app.edelssport.shared.Crest
import app.edelssport.shared.crestFor
import app.edelssport.shared.resources.Res
import app.edelssport.shared.resources.club_frankfurt
import app.edelssport.shared.resources.club_villarreal
import app.edelssport.shared.resources.club_sociedad
import app.edelssport.shared.resources.club_nottingham
import app.edelssport.shared.resources.club_brighton
import app.edelssport.shared.resources.club_rapid
import app.edelssport.shared.resources.club_lask
import app.edelssport.shared.resources.club_hannover
import app.edelssport.shared.resources.club_hertha
import app.edelssport.shared.resources.club_barcelona
import app.edelssport.shared.resources.club_celta
import app.edelssport.shared.resources.club_brentford
import app.edelssport.shared.resources.club_mancity
import app.edelssport.shared.resources.club_genua
import app.edelssport.shared.resources.club_turin
import app.edelssport.shared.resources.club_pauli
import app.edelssport.shared.resources.club_braunschweig
import app.edelssport.shared.resources.club_regensburg
import app.edelssport.shared.resources.club_muenster
import app.edelssport.shared.resources.club_newcastle
import app.edelssport.shared.resources.club_sunderland
import app.edelssport.shared.resources.club_hoffenheim
import app.edelssport.shared.resources.club_saarbruecken
import app.edelssport.shared.resources.club_sturm
import app.edelssport.shared.resources.club_austria
import app.edelssport.shared.resources.club_elversberg
import app.edelssport.shared.resources.club_tottenham
import app.edelssport.shared.resources.club_arsenal
import app.edelssport.shared.resources.club_juventus
import app.edelssport.shared.resources.club_udinese
import app.edelssport.shared.resources.club_aachen
import app.edelssport.shared.resources.club_havelse
import app.edelssport.shared.resources.club_milan
import app.edelssport.shared.resources.club_parma
import app.edelssport.shared.resources.club_atletico
import app.edelssport.shared.resources.club_betis
import app.edelssport.shared.resources.club_bayern
import app.edelssport.shared.resources.club_leverkusen
import app.edelssport.shared.resources.club_leipzig
import app.edelssport.shared.resources.club_freiburg
import app.edelssport.shared.resources.club_augsburg
import app.edelssport.shared.resources.club_mainz
import app.edelssport.shared.resources.club_koeln
import app.edelssport.shared.resources.club_kiel
import app.edelssport.shared.resources.club_duesseldorf
import app.edelssport.shared.resources.club_karlsruhe
import app.edelssport.shared.resources.club_kaiserslautern
import app.edelssport.shared.resources.club_nuernberg
import app.edelssport.shared.resources.club_rostock
import app.edelssport.shared.resources.club_paderborn
import app.edelssport.shared.resources.club_bochum
import app.edelssport.shared.resources.club_bielefeld
import app.edelssport.shared.resources.club_fuerth
import app.edelssport.shared.resources.club_dresden
import app.edelssport.shared.resources.club_liverpool
import app.edelssport.shared.resources.club_manutd
import app.edelssport.shared.resources.club_chelsea
import app.edelssport.shared.resources.club_astonvilla
import app.edelssport.shared.resources.club_everton
import app.edelssport.shared.resources.club_fulham
import app.edelssport.shared.resources.club_crystalpalace
import app.edelssport.shared.resources.club_westham
import app.edelssport.shared.resources.club_wolves
import app.edelssport.shared.resources.club_bournemouth
import app.edelssport.shared.resources.club_leeds
import app.edelssport.shared.resources.club_burnley
import app.edelssport.shared.resources.club_realmadrid
import app.edelssport.shared.resources.club_sevilla
import app.edelssport.shared.resources.club_valencia
import app.edelssport.shared.resources.club_bilbao
import app.edelssport.shared.resources.club_girona
import app.edelssport.shared.resources.club_osasuna
import app.edelssport.shared.resources.club_getafe
import app.edelssport.shared.resources.club_rayo
import app.edelssport.shared.resources.club_mallorca
import app.edelssport.shared.resources.club_alaves
import app.edelssport.shared.resources.club_espanyol
import app.edelssport.shared.resources.club_elche
import app.edelssport.shared.resources.club_levante
import app.edelssport.shared.resources.club_oviedo
import app.edelssport.shared.resources.club_inter
import app.edelssport.shared.resources.club_napoli
import app.edelssport.shared.resources.club_roma
import app.edelssport.shared.resources.club_lazio
import app.edelssport.shared.resources.club_atalanta
import app.edelssport.shared.resources.club_fiorentina
import app.edelssport.shared.resources.club_bologna
import app.edelssport.shared.resources.club_como
import app.edelssport.shared.resources.club_cagliari
import app.edelssport.shared.resources.club_lecce
import app.edelssport.shared.resources.club_sassuolo
import app.edelssport.shared.resources.club_verona
import app.edelssport.shared.resources.club_pisa
import app.edelssport.shared.resources.club_cremonese
import app.edelssport.shared.resources.club_osnabrueck
import app.edelssport.shared.resources.club_ingolstadt
import app.edelssport.shared.resources.club_verl
import app.edelssport.shared.resources.club_waldhof
import app.edelssport.shared.resources.club_wehen
import app.edelssport.shared.resources.club_viktoriakoeln
import app.edelssport.shared.resources.club_essen
import app.edelssport.shared.resources.club_aue
import app.edelssport.shared.resources.club_sandhausen
import app.edelssport.shared.resources.club_ulm
import app.edelssport.shared.resources.club_unterhaching
import app.edelssport.shared.resources.club_schweinfurt
import app.edelssport.shared.resources.club_duisburg
import app.edelssport.shared.resources.club_cottbus
import app.edelssport.shared.resources.club_halle
import app.edelssport.shared.resources.club_muenchen1860
import app.edelssport.shared.resources.club_luebeck
import app.edelssport.shared.resources.club_meppen
import app.edelssport.shared.resources.club_zwickau
import app.edelssport.shared.resources.club_bayreuth
import app.edelssport.shared.resources.club_jena
import app.edelssport.shared.resources.club_venezia
import app.edelssport.shared.resources.club_slavia
import app.edelssport.shared.resources.club_sparta
import app.edelssport.shared.resources.club_plzen
import app.edelssport.shared.resources.club_sabah
import app.edelssport.shared.resources.club_lille
import app.edelssport.shared.resources.club_psg
import app.edelssport.shared.resources.club_marseille
import app.edelssport.shared.resources.club_lyon
import app.edelssport.shared.resources.club_monaco
import app.edelssport.shared.resources.club_nizza
import app.edelssport.shared.resources.club_lens
import app.edelssport.shared.resources.club_rennes
import app.edelssport.shared.resources.club_strasbourg
import app.edelssport.shared.resources.club_anderlecht
import app.edelssport.shared.resources.club_brugge
import app.edelssport.shared.resources.club_genk
import app.edelssport.shared.resources.club_gent
import app.edelssport.shared.resources.club_unionsg
import app.edelssport.shared.resources.club_panathinaikos
import app.edelssport.shared.resources.club_olympiakos
import app.edelssport.shared.resources.club_paok
import app.edelssport.shared.resources.club_aek
import app.edelssport.shared.resources.club_besiktas
import app.edelssport.shared.resources.club_galatasaray
import app.edelssport.shared.resources.club_fenerbahce
import app.edelssport.shared.resources.club_benfica
import app.edelssport.shared.resources.club_porto
import app.edelssport.shared.resources.club_sporting
import app.edelssport.shared.resources.club_braga
import app.edelssport.shared.resources.club_guimaraes
import app.edelssport.shared.resources.club_ajax
import app.edelssport.shared.resources.club_psv
import app.edelssport.shared.resources.club_feyenoord
import app.edelssport.shared.resources.club_az
import app.edelssport.shared.resources.club_twente
import app.edelssport.shared.resources.club_salzburg
import app.edelssport.shared.resources.club_basel
import app.edelssport.shared.resources.club_youngboys
import app.edelssport.shared.resources.club_celtic
import app.edelssport.shared.resources.club_rangers
import app.edelssport.shared.resources.club_aberdeen
import app.edelssport.shared.resources.club_hearts
import app.edelssport.shared.resources.club_zagreb
import app.edelssport.shared.resources.club_zvezda
import app.edelssport.shared.resources.club_partizan
import app.edelssport.shared.resources.club_kopenhagen
import app.edelssport.shared.resources.club_midtjylland
import app.edelssport.shared.resources.club_bodoglimt
import app.edelssport.shared.resources.club_molde
import app.edelssport.shared.resources.club_brann
import app.edelssport.shared.resources.club_rosenborg
import app.edelssport.shared.resources.club_malmoe
import app.edelssport.shared.resources.club_shakhtar
import app.edelssport.shared.resources.club_dynamokyiv
import app.edelssport.shared.resources.club_legia
import app.edelssport.shared.resources.club_lechpoznan
import app.edelssport.shared.resources.club_rakow
import app.edelssport.shared.resources.club_jagiellonia
import app.edelssport.shared.resources.club_pafos
import app.edelssport.shared.resources.club_omonia
import app.edelssport.shared.resources.club_apoel
import app.edelssport.shared.resources.club_kairat
import app.edelssport.shared.resources.club_maccabihaifa
import app.edelssport.shared.resources.club_maccabitelaviv
import app.edelssport.shared.resources.club_beerscheva
import app.edelssport.shared.resources.club_hajduk
import app.edelssport.shared.resources.club_ferencvaros
import app.edelssport.shared.resources.club_slovanba
import app.edelssport.shared.resources.club_cfrcluj
import app.edelssport.shared.resources.club_fcsb
import app.edelssport.shared.resources.club_ludogorets
import app.edelssport.shared.resources.club_malaga
import app.edelssport.shared.resources.club_santander
import app.edelssport.shared.resources.club_frosinone
import app.edelssport.shared.resources.nation_germany
import app.edelssport.shared.resources.nation_serbia

private val clubShortNames = HashMap<String, String>()

private val clubArtworkKeys = buildMap {
    // Each list starts with the club's usual short form; it doubles as the fallback name on narrow cards.
    fun club(key: String, vararg names: String) = names.forEach {
        put(clubKey(it), key)
        clubShortNames[clubKey(it)] = names.first()
    }
    club("club_frankfurt", "Frankfurt", "Eintracht Frankfurt")
    club("club_villarreal", "Villarreal", "Villarreal CF")
    club("club_sociedad", "Sociedad", "Real Sociedad")
    club("club_nottingham", "Nottingham", "Nottingham Forest")
    club("club_brighton", "Brighton", "B&H Albion", "Brighton & Hove Albion")
    club("club_rapid", "Rapid Wien", "SK Rapid Wien")
    club("club_lask", "Linzer ASK", "LASK")
    club("club_hannover", "Hannover", "Hannover 96")
    club("club_hertha", "Hertha", "Hertha BSC")
    club("club_barcelona", "Barça", "Barcelona", "FC Barcelona")
    club("club_celta", "Celta", "Celta Vigo", "RC Celta de Vigo")
    club("club_brentford", "Brentford", "Brentford FC")
    club("club_mancity", "Man City", "Manchester City")
    club("club_genua", "Genua", "Genoa", "Genoa CFC")
    club("club_turin", "Turin", "Torino", "FC Turin", "Torino FC")
    club("club_pauli", "Pauli", "FC St. Pauli")
    club("club_braunschweig", "Braunschweig", "Eintracht Braunschweig")
    club("club_regensburg", "Regensburg", "Jahn Regensburg", "SSV Jahn Regensburg")
    club("club_muenster", "Münster", "Muenster", "SC Preußen Münster", "Preußen Münster")
    club("club_newcastle", "Newcastle", "Newcastle United")
    club("club_sunderland", "Sunderland", "AFC Sunderland", "Sunderland AFC")
    club("club_hoffenheim", "Hoffenheim", "Hoffenheim II", "TSG 1899 Hoffenheim II", "TSG Hoffenheim II")
    club("club_saarbruecken", "Saarbrücken", "1. FC Saarbrücken")
    club("club_sturm", "Sturm Graz", "SK Sturm Graz")
    club("club_austria", "Austria Wien", "FK Austria Wien")
    club("club_elversberg", "Elversberg", "SV Elversberg")
    club("club_tottenham", "Tottenham", "Tottenham Hotspur", "Spurs")
    club("club_arsenal", "Arsenal", "Arsenal FC", "FC Arsenal")
    club("club_juventus", "Juve", "Juventus", "Juventus Turin")
    club("club_udinese", "Udinese", "Udinese Calcio")
    club("club_aachen", "Aachen", "Alemannia Aachen")
    club("club_havelse", "Havelse", "TSV Havelse")
    club("club_milan", "AC Mailand", "AC Milan", "Milan")
    club("club_parma", "Parma", "Parma Calcio")
    club("club_atletico", "A.Madrid", "Atlético Madrid", "Atlético de Madrid")
    club("club_betis", "Real Betis", "Betis", "Real Betis Sevilla")
    club("club_bayern", "Bayern", "Bayern München", "FC Bayern München", "FC Bayern")
    club("club_leverkusen", "Leverkusen", "Bayer Leverkusen", "Bayer 04 Leverkusen")
    club("club_leipzig", "Leipzig", "RB Leipzig")
    club("club_freiburg", "Freiburg", "SC Freiburg")
    club("club_augsburg", "Augsburg", "FC Augsburg")
    club("club_mainz", "Mainz", "Mainz 05", "1. FSV Mainz 05")
    club("club_koeln", "Köln", "Koeln", "1. FC Köln")
    club("club_kiel", "Kiel", "Holstein Kiel")
    club("club_duesseldorf", "Düsseldorf", "Duesseldorf", "Fortuna Düsseldorf")
    club("club_karlsruhe", "Karlsruhe", "KSC", "Karlsruher SC")
    club("club_kaiserslautern", "Kaiserslautern", "Lautern", "1. FC Kaiserslautern")
    club("club_nuernberg", "Nürnberg", "Nuernberg", "1. FC Nürnberg")
    club("club_rostock", "Rostock", "Hansa Rostock")
    club("club_paderborn", "Paderborn", "SC Paderborn 07")
    club("club_bochum", "Bochum", "VfL Bochum")
    club("club_bielefeld", "Bielefeld", "Arminia Bielefeld")
    club("club_fuerth", "Fürth", "Fuerth", "Greuther Fürth")
    club("club_dresden", "Dresden", "Dynamo", "Dynamo Dresden")
    club("club_liverpool", "Liverpool", "FC Liverpool")
    club("club_manutd", "Man United", "ManU", "Man Utd", "Manchester United")
    club("club_chelsea", "Chelsea", "FC Chelsea")
    club("club_astonvilla", "Aston Villa", "Villa")
    club("club_everton", "Everton", "FC Everton")
    club("club_fulham", "Fulham", "FC Fulham")
    club("club_crystalpalace", "Crystal Palace", "Palace")
    club("club_westham", "West Ham", "West Ham United")
    club("club_wolves", "Wolves", "Wolverhampton", "Wolverhampton Wanderers")
    club("club_bournemouth", "Bournemouth", "AFC Bournemouth")
    club("club_leeds", "Leeds", "Leeds United")
    club("club_burnley", "Burnley", "FC Burnley")
    club("club_realmadrid", "Real Madrid")
    club("club_sevilla", "Sevilla", "FC Sevilla")
    club("club_valencia", "Valencia", "FC Valencia")
    club("club_bilbao", "Bilbao", "Athletic Bilbao", "Athletic Club")
    club("club_girona", "Girona", "FC Girona")
    club("club_osasuna", "Osasuna", "CA Osasuna")
    club("club_getafe", "Getafe", "FC Getafe")
    club("club_rayo", "Rayo", "Vallecano", "Rayo Vallecano")
    club("club_mallorca", "Mallorca", "RCD Mallorca")
    club("club_alaves", "Alavés", "Alaves", "Deportivo Alavés")
    club("club_espanyol", "Espanyol", "RCD Espanyol")
    club("club_elche", "Elche", "Elche CF")
    club("club_levante", "Levante", "Levante UD")
    club("club_oviedo", "Oviedo", "Real Oviedo")
    club("club_inter", "Inter", "Inter Mailand", "Inter Milan")
    club("club_napoli", "Neapel", "Napoli", "SSC Neapel", "SSC Napoli")
    club("club_roma", "Roma", "AS Rom", "AS Roma")
    club("club_lazio", "Lazio", "Lazio Rom", "SS Lazio")
    club("club_atalanta", "Atalanta", "Atalanta Bergamo")
    club("club_fiorentina", "Fiorentina", "Florenz", "AC Florenz", "ACF Fiorentina")
    club("club_bologna", "Bologna", "FC Bologna")
    club("club_como", "Como", "Como 1907")
    club("club_cagliari", "Cagliari", "Cagliari Calcio")
    club("club_lecce", "Lecce", "US Lecce")
    club("club_sassuolo", "Sassuolo", "US Sassuolo")
    club("club_verona", "Verona", "Hellas Verona")
    club("club_pisa", "Pisa", "AC Pisa")
    club("club_cremonese", "Cremonese", "US Cremonese")
    club("club_osnabrueck", "Osnabrück", "Osnabrueck", "VfL Osnabrück")
    club("club_ingolstadt", "Ingolstadt", "FC Ingolstadt", "FC Ingolstadt 04")
    club("club_verl", "Verl", "SC Verl")
    club("club_waldhof", "Waldhof Mannheim", "Mannheim", "SV Waldhof Mannheim")
    club("club_wehen", "Wehen Wiesbaden", "Wiesbaden", "SV Wehen Wiesbaden")
    club("club_viktoriakoeln", "V.Köln", "Viktoria Köln", "Viktoria Koeln", "FC Viktoria Köln")
    club("club_essen", "Essen", "Rot-Weiss Essen", "RW Essen", "Rot-Weiß Essen")
    club("club_aue", "Aue", "Erzgebirge Aue", "FC Erzgebirge Aue")
    club("club_sandhausen", "Sandhausen", "SV Sandhausen")
    club("club_ulm", "Ulm", "SSV Ulm", "SSV Ulm 1846")
    club("club_unterhaching", "Unterhaching", "SpVgg Unterhaching")
    club("club_schweinfurt", "Schweinfurt", "1. FC Schweinfurt 05")
    club("club_duisburg", "Duisburg", "MSV Duisburg")
    club("club_cottbus", "Cottbus", "Energie Cottbus", "FC Energie Cottbus")
    club("club_halle", "Halle", "Hallescher FC")
    club("club_muenchen1860", "1860 München", "1860 Muenchen", "TSV 1860 München")
    club("club_luebeck", "Lübeck", "Luebeck", "VfB Lübeck")
    club("club_meppen", "Meppen", "SV Meppen")
    club("club_zwickau", "Zwickau", "FSV Zwickau")
    club("club_bayreuth", "Bayreuth", "SpVgg Bayreuth")
    club("club_jena", "Jena", "FC Carl Zeiss Jena", "Carl Zeiss Jena")
    club("club_venezia", "Venedig", "Venezia", "Venezia FC")
    club("club_slavia", "Slavia Prag", "Slavia", "SK Slavia Prag")
    club("club_sparta", "Sparta Prag", "Sparta")
    club("club_plzen", "Pilsen", "Viktoria Pilsen", "Plzen", "Viktoria Plzen")
    club("club_sabah", "Sabah", "Sabah FK")
    club("club_lille", "Lille", "OSC Lille")
    club("club_psg", "PSG", "Paris", "Paris SG", "Paris Saint-Germain")
    club("club_marseille", "Marseille", "Olympique Marseille")
    club("club_lyon", "Lyon", "Olympique Lyon")
    club("club_monaco", "Monaco", "AS Monaco")
    club("club_nizza", "Nizza", "Nice", "OGC Nizza")
    club("club_lens", "Lens", "RC Lens")
    club("club_rennes", "Rennes", "Stade Rennes")
    club("club_strasbourg", "Strasbourg", "RC Strasbourg")
    club("club_anderlecht", "Anderlecht", "RSC Anderlecht")
    club("club_brugge", "Brügge", "Club Brügge", "Brugge")
    club("club_genk", "Genk", "KRC Genk")
    club("club_gent", "Gent", "KAA Gent")
    club("club_unionsg", "Union SG", "Saint-Gilloise", "Union Saint-Gilloise")
    club("club_panathinaikos", "Panathinaikos")
    club("club_olympiakos", "Olympiakos", "Olympiacos", "Piräus")
    club("club_paok", "PAOK", "PAOK Saloniki")
    club("club_aek", "AEK Athen", "AEK")
    club("club_besiktas", "Besiktas", "Beşiktaş")
    club("club_galatasaray", "Galatasaray")
    club("club_fenerbahce", "Fenerbahce", "Fenerbahçe")
    club("club_benfica", "Benfica", "Benfica Lissabon")
    club("club_porto", "Porto", "FC Porto")
    club("club_sporting", "Sporting", "Sporting Lissabon", "Sporting CP")
    club("club_braga", "Braga", "SC Braga")
    club("club_guimaraes", "Guimaraes", "Vitória Guimarães", "Vitoria Guimaraes")
    club("club_ajax", "Ajax", "Ajax Amsterdam")
    club("club_psv", "PSV", "PSV Eindhoven")
    club("club_feyenoord", "Feyenoord", "Feyenoord Rotterdam")
    club("club_az", "AZ", "AZ Alkmaar")
    club("club_twente", "Twente", "FC Twente")
    club("club_salzburg", "Salzburg", "RB Salzburg", "Red Bull Salzburg")
    club("club_basel", "Basel", "FC Basel")
    club("club_youngboys", "Young Boys", "Young Boys Bern", "BSC Young Boys")
    club("club_celtic", "Celtic", "Celtic Glasgow")
    club("club_rangers", "Rangers", "Glasgow Rangers")
    club("club_aberdeen", "Aberdeen", "FC Aberdeen")
    club("club_hearts", "Hearts", "Heart of Midlothian")
    club("club_zagreb", "Dinamo Zagreb", "Zagreb")
    club("club_zvezda", "Roter Stern", "Roter Stern Belgrad", "Crvena Zvezda")
    club("club_partizan", "Partizan", "Partizan Belgrad")
    club("club_kopenhagen", "Kopenhagen", "FC Kopenhagen", "Copenhagen")
    club("club_midtjylland", "Midtjylland", "FC Midtjylland")
    club("club_bodoglimt", "Bodø/Glimt", "Bodo/Glimt", "Bodö/Glimt", "Bodö Glimt", "Bodø Glimt")
    club("club_molde", "Molde", "Molde FK")
    club("club_brann", "Brann", "SK Brann")
    club("club_rosenborg", "Rosenborg", "Rosenborg BK")
    club("club_malmoe", "Malmö", "Malmoe", "Malmö FF")
    club("club_shakhtar", "Schachtar Donezk", "Shakhtar", "Shakhtar Donetsk", "Donezk")
    club("club_dynamokyiv", "Dynamo Kiew", "Dynamo Kyiv", "Kiew")
    club("club_legia", "Legia", "Legia Warschau", "Legia Warszawa")
    club("club_lechpoznan", "Lech Posen", "Lech Poznan", "Lech Poznań")
    club("club_rakow", "Raków", "Rakow", "Raków Czestochowa")
    club("club_jagiellonia", "Jagiellonia", "Jagiellonia Bialystok")
    club("club_pafos", "Pafos", "Paphos")
    club("club_omonia", "Omonia", "Omonia Nikosia", "Omonoia Nicosia")
    club("club_apoel", "APOEL", "APOEL Nikosia")
    club("club_kairat", "Kairat", "Kairat Almaty")
    club("club_maccabihaifa", "Maccabi Haifa")
    club("club_maccabitelaviv", "Maccabi Tel Aviv", "Maccabi Tel-Aviv")
    club("club_beerscheva", "Beer Sheva", "Be'er Sheva", "Hapoel Be'er Sheva", "Hapoel Beer Sheva")
    club("club_hajduk", "Hajduk Split", "Hajduk")
    club("club_ferencvaros", "Ferencváros", "Ferencvaros")
    club("club_slovanba", "Slovan Bratislava")
    club("club_cfrcluj", "CFR Cluj")
    club("club_fcsb", "FCSB", "Steaua Bukarest")
    club("club_ludogorets", "Ludogorets", "Ludogorez Rasgrad")
    club("club_malaga", "Malaga", "Málaga", "FC Málaga", "CD Málaga")
    club("club_santander", "Santander", "Racing Santander", "Racing de Santander")
    club("club_frosinone", "Frosinone", "Frosinone Calcio")
}

private val crestShortNames = mapOf(
    Crest.SCHALKE to "Schalke", Crest.DORTMUND to "Dortmund", Crest.HSV to "HSV", Crest.WERDER to "Werder",
    Crest.GLADBACH to "Gladbach", Crest.UNION to "Union", Crest.STUTTGART to "Stuttgart", Crest.DARMSTADT to "Darmstadt",
    Crest.WOLFSBURG to "Wolfsburg", Crest.HEIDENHEIM to "Heidenheim", Crest.MAGDEBURG to "Magdeburg",
)

/** The club's usual short form ("Dortmund", "Man City"), or null when the catalogue knows none shorter. */
fun teamShortName(sport: Sport, name: String): String? {
    if (sport != Sport.FOOTBALL) return null
    val short = clubShortNames[clubKey(name)] ?: crestFor(name)?.let(crestShortNames::get)
    return short?.takeIf { it.length < name.length }
}

fun catalogueArtworkKey(sport: Sport, name: String): String? = when (sport) {
    Sport.FOOTBALL -> clubArtworkKeys[clubKey(name)]
    Sport.HANDBALL -> when (clubKey(name)) {
        "deutschland", "germany" -> "nation_germany"
        "serbien", "serbia" -> "nation_serbia"
        else -> null
    }
    else -> null
}

internal fun catalogueArtwork(key: String) = when (key) {
    "club_frankfurt" -> Res.drawable.club_frankfurt
    "club_villarreal" -> Res.drawable.club_villarreal
    "club_sociedad" -> Res.drawable.club_sociedad
    "club_nottingham" -> Res.drawable.club_nottingham
    "club_brighton" -> Res.drawable.club_brighton
    "club_rapid" -> Res.drawable.club_rapid
    "club_lask" -> Res.drawable.club_lask
    "club_hannover" -> Res.drawable.club_hannover
    "club_hertha" -> Res.drawable.club_hertha
    "club_barcelona" -> Res.drawable.club_barcelona
    "club_celta" -> Res.drawable.club_celta
    "club_brentford" -> Res.drawable.club_brentford
    "club_mancity" -> Res.drawable.club_mancity
    "club_genua" -> Res.drawable.club_genua
    "club_turin" -> Res.drawable.club_turin
    "club_pauli" -> Res.drawable.club_pauli
    "club_braunschweig" -> Res.drawable.club_braunschweig
    "club_regensburg" -> Res.drawable.club_regensburg
    "club_muenster" -> Res.drawable.club_muenster
    "club_newcastle" -> Res.drawable.club_newcastle
    "club_sunderland" -> Res.drawable.club_sunderland
    "club_hoffenheim" -> Res.drawable.club_hoffenheim
    "club_saarbruecken" -> Res.drawable.club_saarbruecken
    "club_sturm" -> Res.drawable.club_sturm
    "club_austria" -> Res.drawable.club_austria
    "club_elversberg" -> Res.drawable.club_elversberg
    "club_tottenham" -> Res.drawable.club_tottenham
    "club_arsenal" -> Res.drawable.club_arsenal
    "club_juventus" -> Res.drawable.club_juventus
    "club_udinese" -> Res.drawable.club_udinese
    "club_aachen" -> Res.drawable.club_aachen
    "club_havelse" -> Res.drawable.club_havelse
    "club_milan" -> Res.drawable.club_milan
    "club_parma" -> Res.drawable.club_parma
    "club_atletico" -> Res.drawable.club_atletico
    "club_betis" -> Res.drawable.club_betis
    "club_bayern" -> Res.drawable.club_bayern
    "club_leverkusen" -> Res.drawable.club_leverkusen
    "club_leipzig" -> Res.drawable.club_leipzig
    "club_freiburg" -> Res.drawable.club_freiburg
    "club_augsburg" -> Res.drawable.club_augsburg
    "club_mainz" -> Res.drawable.club_mainz
    "club_koeln" -> Res.drawable.club_koeln
    "club_kiel" -> Res.drawable.club_kiel
    "club_duesseldorf" -> Res.drawable.club_duesseldorf
    "club_karlsruhe" -> Res.drawable.club_karlsruhe
    "club_kaiserslautern" -> Res.drawable.club_kaiserslautern
    "club_nuernberg" -> Res.drawable.club_nuernberg
    "club_rostock" -> Res.drawable.club_rostock
    "club_paderborn" -> Res.drawable.club_paderborn
    "club_bochum" -> Res.drawable.club_bochum
    "club_bielefeld" -> Res.drawable.club_bielefeld
    "club_fuerth" -> Res.drawable.club_fuerth
    "club_dresden" -> Res.drawable.club_dresden
    "club_liverpool" -> Res.drawable.club_liverpool
    "club_manutd" -> Res.drawable.club_manutd
    "club_chelsea" -> Res.drawable.club_chelsea
    "club_astonvilla" -> Res.drawable.club_astonvilla
    "club_everton" -> Res.drawable.club_everton
    "club_fulham" -> Res.drawable.club_fulham
    "club_crystalpalace" -> Res.drawable.club_crystalpalace
    "club_westham" -> Res.drawable.club_westham
    "club_wolves" -> Res.drawable.club_wolves
    "club_bournemouth" -> Res.drawable.club_bournemouth
    "club_leeds" -> Res.drawable.club_leeds
    "club_burnley" -> Res.drawable.club_burnley
    "club_realmadrid" -> Res.drawable.club_realmadrid
    "club_sevilla" -> Res.drawable.club_sevilla
    "club_valencia" -> Res.drawable.club_valencia
    "club_bilbao" -> Res.drawable.club_bilbao
    "club_girona" -> Res.drawable.club_girona
    "club_osasuna" -> Res.drawable.club_osasuna
    "club_getafe" -> Res.drawable.club_getafe
    "club_rayo" -> Res.drawable.club_rayo
    "club_mallorca" -> Res.drawable.club_mallorca
    "club_alaves" -> Res.drawable.club_alaves
    "club_espanyol" -> Res.drawable.club_espanyol
    "club_elche" -> Res.drawable.club_elche
    "club_levante" -> Res.drawable.club_levante
    "club_oviedo" -> Res.drawable.club_oviedo
    "club_inter" -> Res.drawable.club_inter
    "club_napoli" -> Res.drawable.club_napoli
    "club_roma" -> Res.drawable.club_roma
    "club_lazio" -> Res.drawable.club_lazio
    "club_atalanta" -> Res.drawable.club_atalanta
    "club_fiorentina" -> Res.drawable.club_fiorentina
    "club_bologna" -> Res.drawable.club_bologna
    "club_como" -> Res.drawable.club_como
    "club_cagliari" -> Res.drawable.club_cagliari
    "club_lecce" -> Res.drawable.club_lecce
    "club_sassuolo" -> Res.drawable.club_sassuolo
    "club_verona" -> Res.drawable.club_verona
    "club_pisa" -> Res.drawable.club_pisa
    "club_cremonese" -> Res.drawable.club_cremonese
    "club_osnabrueck" -> Res.drawable.club_osnabrueck
    "club_ingolstadt" -> Res.drawable.club_ingolstadt
    "club_verl" -> Res.drawable.club_verl
    "club_waldhof" -> Res.drawable.club_waldhof
    "club_wehen" -> Res.drawable.club_wehen
    "club_viktoriakoeln" -> Res.drawable.club_viktoriakoeln
    "club_essen" -> Res.drawable.club_essen
    "club_aue" -> Res.drawable.club_aue
    "club_sandhausen" -> Res.drawable.club_sandhausen
    "club_ulm" -> Res.drawable.club_ulm
    "club_unterhaching" -> Res.drawable.club_unterhaching
    "club_schweinfurt" -> Res.drawable.club_schweinfurt
    "club_duisburg" -> Res.drawable.club_duisburg
    "club_cottbus" -> Res.drawable.club_cottbus
    "club_halle" -> Res.drawable.club_halle
    "club_muenchen1860" -> Res.drawable.club_muenchen1860
    "club_luebeck" -> Res.drawable.club_luebeck
    "club_meppen" -> Res.drawable.club_meppen
    "club_zwickau" -> Res.drawable.club_zwickau
    "club_bayreuth" -> Res.drawable.club_bayreuth
    "club_jena" -> Res.drawable.club_jena
    "club_venezia" -> Res.drawable.club_venezia
    "club_slavia" -> Res.drawable.club_slavia
    "club_sparta" -> Res.drawable.club_sparta
    "club_plzen" -> Res.drawable.club_plzen
    "club_sabah" -> Res.drawable.club_sabah
    "club_lille" -> Res.drawable.club_lille
    "club_psg" -> Res.drawable.club_psg
    "club_marseille" -> Res.drawable.club_marseille
    "club_lyon" -> Res.drawable.club_lyon
    "club_monaco" -> Res.drawable.club_monaco
    "club_nizza" -> Res.drawable.club_nizza
    "club_lens" -> Res.drawable.club_lens
    "club_rennes" -> Res.drawable.club_rennes
    "club_strasbourg" -> Res.drawable.club_strasbourg
    "club_anderlecht" -> Res.drawable.club_anderlecht
    "club_brugge" -> Res.drawable.club_brugge
    "club_genk" -> Res.drawable.club_genk
    "club_gent" -> Res.drawable.club_gent
    "club_unionsg" -> Res.drawable.club_unionsg
    "club_panathinaikos" -> Res.drawable.club_panathinaikos
    "club_olympiakos" -> Res.drawable.club_olympiakos
    "club_paok" -> Res.drawable.club_paok
    "club_aek" -> Res.drawable.club_aek
    "club_besiktas" -> Res.drawable.club_besiktas
    "club_galatasaray" -> Res.drawable.club_galatasaray
    "club_fenerbahce" -> Res.drawable.club_fenerbahce
    "club_benfica" -> Res.drawable.club_benfica
    "club_porto" -> Res.drawable.club_porto
    "club_sporting" -> Res.drawable.club_sporting
    "club_braga" -> Res.drawable.club_braga
    "club_guimaraes" -> Res.drawable.club_guimaraes
    "club_ajax" -> Res.drawable.club_ajax
    "club_psv" -> Res.drawable.club_psv
    "club_feyenoord" -> Res.drawable.club_feyenoord
    "club_az" -> Res.drawable.club_az
    "club_twente" -> Res.drawable.club_twente
    "club_salzburg" -> Res.drawable.club_salzburg
    "club_basel" -> Res.drawable.club_basel
    "club_youngboys" -> Res.drawable.club_youngboys
    "club_celtic" -> Res.drawable.club_celtic
    "club_rangers" -> Res.drawable.club_rangers
    "club_aberdeen" -> Res.drawable.club_aberdeen
    "club_hearts" -> Res.drawable.club_hearts
    "club_zagreb" -> Res.drawable.club_zagreb
    "club_zvezda" -> Res.drawable.club_zvezda
    "club_partizan" -> Res.drawable.club_partizan
    "club_kopenhagen" -> Res.drawable.club_kopenhagen
    "club_midtjylland" -> Res.drawable.club_midtjylland
    "club_bodoglimt" -> Res.drawable.club_bodoglimt
    "club_molde" -> Res.drawable.club_molde
    "club_brann" -> Res.drawable.club_brann
    "club_rosenborg" -> Res.drawable.club_rosenborg
    "club_malmoe" -> Res.drawable.club_malmoe
    "club_shakhtar" -> Res.drawable.club_shakhtar
    "club_dynamokyiv" -> Res.drawable.club_dynamokyiv
    "club_legia" -> Res.drawable.club_legia
    "club_lechpoznan" -> Res.drawable.club_lechpoznan
    "club_rakow" -> Res.drawable.club_rakow
    "club_jagiellonia" -> Res.drawable.club_jagiellonia
    "club_pafos" -> Res.drawable.club_pafos
    "club_omonia" -> Res.drawable.club_omonia
    "club_apoel" -> Res.drawable.club_apoel
    "club_kairat" -> Res.drawable.club_kairat
    "club_maccabihaifa" -> Res.drawable.club_maccabihaifa
    "club_maccabitelaviv" -> Res.drawable.club_maccabitelaviv
    "club_beerscheva" -> Res.drawable.club_beerscheva
    "club_hajduk" -> Res.drawable.club_hajduk
    "club_ferencvaros" -> Res.drawable.club_ferencvaros
    "club_slovanba" -> Res.drawable.club_slovanba
    "club_cfrcluj" -> Res.drawable.club_cfrcluj
    "club_fcsb" -> Res.drawable.club_fcsb
    "club_ludogorets" -> Res.drawable.club_ludogorets
    "club_malaga" -> Res.drawable.club_malaga
    "club_santander" -> Res.drawable.club_santander
    "club_frosinone" -> Res.drawable.club_frosinone
    "nation_germany" -> Res.drawable.nation_germany
    "nation_serbia" -> Res.drawable.nation_serbia
    else -> null
}
