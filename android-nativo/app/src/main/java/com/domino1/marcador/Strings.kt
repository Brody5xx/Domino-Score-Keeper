package com.domino1.marcador

/** Textos de la app en el idioma elegido. Los textos vienen de Translations.kt (es, en, pt, fr, it). */
class Str(val lang: String) {
    private val m: Map<String, String> = TX.data[lang] ?: TX.data.getValue("es")

    /** Texto con {0}, {1}... reemplazados por los valores dados. */
    fun f(key: String, vararg a: Any): String {
        var s = m[key] ?: key
        a.forEachIndexed { i, v -> s = s.replace("{$i}", v.toString()) }
        return s
    }

    operator fun get(key: String): String = m[key] ?: EXTRA[lang]?.get(key) ?: EXTRA["es"]?.get(key) ?: key

    val remaining: (Int) -> String get() = { f("remaining", it) }
    val victory get() = this["victory"]
    val won get() = this["won"]
    val restart get() = this["restart"]
    val restartAll get() = this["restartAll"]
    val previous get() = this["previous"]
    val pointsFor get() = this["pointsFor"]
    val editPoints get() = this["editPoints"]
    val add get() = this["add"]
    val cancel get() = this["cancel"]
    val save get() = this["save"]
    val customTargetTitle get() = this["customTargetTitle"]
    val restartTitle get() = this["restartTitle"]
    val restartMsg get() = this["restartMsg"]
    val restartMesaTitle: (Int) -> String get() = { f("restartMesaTitle", it) }
    val restartMesaMsg get() = this["restartMesaMsg"]
    val restartConfirm get() = this["restartConfirm"]
    val previousGamesTitle get() = this["previousGamesTitle"]
    val previousGamesEmpty get() = this["previousGamesEmpty"]
    val deleteGame get() = this["deleteGame"]
    val confirmDeleteGame get() = this["confirmDeleteGame"]
    val deleteConfirm get() = this["deleteConfirm"]
    val clearHistory get() = this["clearHistory"]
    val clearHistoryTitle get() = this["clearHistoryTitle"]
    val clearHistoryMsg get() = this["clearHistoryMsg"]
    val clearHistoryConfirm get() = this["clearHistoryConfirm"]
    val gameTarget get() = this["gameTarget"]
    val close get() = this["close"]
    val renameTitle get() = this["renameTitle"]
    val pickColor get() = this["pickColor"]
    val colorWheelLabel get() = this["colorWheelLabel"]
    val colorWheelHint get() = this["colorWheelHint"]
    val saveFavoriteColor get() = this["saveFavoriteColor"]
    val favoriteColors get() = this["favoriteColors"]
    val noFavoriteColors get() = this["noFavoriteColors"]
    val removeFavoriteColor get() = this["removeFavoriteColor"]
    val extraLabel get() = this["extraLabel"]
    val tieLabel get() = this["tieLabel"]
    val edited get() = this["edited"]
    val recovered get() = this["recovered"]
    val forBoth get() = this["forBoth"]
    val extraToggle get() = this["extraToggle"]
    val tie get() = this["tie"]
    val mesaTitle get() = this["mesaTitle"]
    val mesaLabel: (Int) -> String get() = { f("mesaLabel", it) }
    val searchPlaceholder get() = this["searchPlaceholder"]
    val searchNotFound get() = this["searchNotFound"]
    val shareApp get() = this["shareApp"]
    val rateApp get() = this["rateApp"]
    val shareMsg get() = this["shareMsg"]

    private val names = DEFAULT_NAMES[lang] ?: DEFAULT_NAMES.getValue("es")
    val defaultHome get() = names.first
    val defaultAway get() = names.second
    val defaultPlayer: (Int) -> String get() = { names.third.replace("{0}", it.toString()) }
}

private val DEFAULT_NAMES = mapOf(
    "es" to Triple("Casa", "Visitante", "Jugador {0}"),
    "en" to Triple("House", "Visitors", "Player {0}"),
    "pt" to Triple("Casa", "Visitantes", "Jogador {0}"),
    "fr" to Triple("Maison", "Visiteurs", "Joueur {0}"),
    "it" to Triple("Casa", "Visitatori", "Giocatore {0}"),
)

fun strings(lang: String): Str = Str(lang)

private val HOME_NAMES = setOf("Casa", "House", "Maison")
private val AWAY_NAMES = setOf("Visitante", "Visitors", "Visitantes", "Visiteurs", "Visitatori")
private val PLAYER_RE = Regex("^(?:Jugador|Player|Jogador|Joueur|Giocatore)\\s+(\\d+)$")

// Traduce los nombres automaticos (Casa, Visitante, Jugador N) sin tocar los que escribio el usuario
fun translatePlayerName(name: String, s: Str): String {
    val t = name.trim()
    if (t in HOME_NAMES) return s.defaultHome
    if (t in AWAY_NAMES) return s.defaultAway
    val m = PLAYER_RE.matchEntire(t)
    if (m != null) return s.defaultPlayer(m.groupValues[1].toInt())
    return t
}

private val EXTRA: Map<String, Map<String, String>> = mapOf(
    "es" to mapOf("bgFitFill" to "Llenar pantalla", "bgFitFit" to "Ver completo", "bgFitRotate" to "Girar (horizontal)", "membersTitle" to "Jugadores del equipo (opcional)", "whoDominated" to "¿Quién dominó?", "sndAskTitle" to "¿Agregar a la lista?", "sndAskMsg" to "¿Quieres guardar este sonido en la lista de sonidos de DOMINO #1?", "sndYes" to "Sí, agregar", "sndNo" to "No, solo usarlo", "sndNameTitle" to "Ponle un nombre", "sndNameHint" to "Nombre del sonido", "sndDeleteHint" to "Mantén presionado un sonido tuyo para borrarlo", "sndDeleteTitle" to "¿Borrar este sonido?", "teamSoundsTitle" to "Sonidos por equipo", "evAdd" to "Al anotar", "evWin" to "Al ganar", "evShutout" to "Gana y el otro no anotó", "sndOff" to "Sin sonido", "sndDefault" to "Predeterminado", "sndPick" to "Elegir de mi celular", "sndMine" to "Mi sonido", "soundTitle" to "Sonidos", "soundOn" to "Sonidos activados", "soundOff" to "Sonidos apagados"),
    "en" to mapOf("bgFitFill" to "Fill screen", "bgFitFit" to "Show full", "bgFitRotate" to "Rotate (landscape)", "membersTitle" to "Team players (optional)", "whoDominated" to "Who went out?", "sndAskTitle" to "Add to the list?", "sndAskMsg" to "Do you want to save this sound in the DOMINO #1 sound list?", "sndYes" to "Yes, add", "sndNo" to "No, just use it", "sndNameTitle" to "Give it a name", "sndNameHint" to "Sound name", "sndDeleteHint" to "Press and hold one of your sounds to delete it", "sndDeleteTitle" to "Delete this sound?", "teamSoundsTitle" to "Team sounds", "evAdd" to "When scoring", "evWin" to "When winning", "evShutout" to "Wins, other team scored 0", "sndOff" to "No sound", "sndDefault" to "Default", "sndPick" to "Pick from my phone", "sndMine" to "My sound", "soundTitle" to "Sounds", "soundOn" to "Sounds on", "soundOff" to "Sounds off"),
    "pt" to mapOf("bgFitFill" to "Preencher tela", "bgFitFit" to "Ver completo", "bgFitRotate" to "Girar (horizontal)", "membersTitle" to "Jogadores da equipe (opcional)", "whoDominated" to "Quem bateu?", "sndAskTitle" to "Adicionar à lista?", "sndAskMsg" to "Quer guardar este som na lista de sons do DOMINO #1?", "sndYes" to "Sim, adicionar", "sndNo" to "Não, só usar", "sndNameTitle" to "Dê um nome", "sndNameHint" to "Nome do som", "sndDeleteHint" to "Mantenha pressionado um som seu para apagá-lo", "sndDeleteTitle" to "Apagar este som?", "teamSoundsTitle" to "Sons por equipe", "evAdd" to "Ao pontuar", "evWin" to "Ao vencer", "evShutout" to "Vence e o outro não pontuou", "sndOff" to "Sem som", "sndDefault" to "Padrão", "sndPick" to "Escolher do meu celular", "sndMine" to "Meu som", "soundTitle" to "Sons", "soundOn" to "Sons ligados", "soundOff" to "Sons desligados"),
    "fr" to mapOf("bgFitFill" to "Remplir l'écran", "bgFitFit" to "Voir en entier", "bgFitRotate" to "Pivoter (paysage)", "membersTitle" to "Joueurs de l'équipe (facultatif)", "whoDominated" to "Qui a dominé ?", "sndAskTitle" to "Ajouter à la liste ?", "sndAskMsg" to "Voulez-vous enregistrer ce son dans la liste des sons de DOMINO #1 ?", "sndYes" to "Oui, ajouter", "sndNo" to "Non, juste l'utiliser", "sndNameTitle" to "Donnez-lui un nom", "sndNameHint" to "Nom du son", "sndDeleteHint" to "Appuyez longuement sur un de vos sons pour le supprimer", "sndDeleteTitle" to "Supprimer ce son ?", "teamSoundsTitle" to "Sons par équipe", "evAdd" to "En marquant", "evWin" to "En gagnant", "evShutout" to "Gagne, adversaire à 0", "sndOff" to "Aucun son", "sndDefault" to "Par défaut", "sndPick" to "Choisir sur mon téléphone", "sndMine" to "Mon son", "soundTitle" to "Sons", "soundOn" to "Sons activés", "soundOff" to "Sons désactivés"),
    "it" to mapOf("bgFitFill" to "Riempi schermo", "bgFitFit" to "Vedi intero", "bgFitRotate" to "Ruota (orizzontale)", "membersTitle" to "Giocatori della squadra (facoltativo)", "whoDominated" to "Chi ha chiuso?", "sndAskTitle" to "Aggiungere alla lista?", "sndAskMsg" to "Vuoi salvare questo suono nella lista dei suoni di DOMINO #1?", "sndYes" to "Sì, aggiungi", "sndNo" to "No, usalo solo", "sndNameTitle" to "Dagli un nome", "sndNameHint" to "Nome del suono", "sndDeleteHint" to "Tieni premuto un tuo suono per eliminarlo", "sndDeleteTitle" to "Eliminare questo suono?", "teamSoundsTitle" to "Suoni per squadra", "evAdd" to "Quando segna", "evWin" to "Quando vince", "evShutout" to "Vince, avversario a 0", "sndOff" to "Nessun suono", "sndDefault" to "Predefinito", "sndPick" to "Scegli dal telefono", "sndMine" to "Il mio suono", "soundTitle" to "Suoni", "soundOn" to "Suoni attivi", "soundOff" to "Suoni disattivati"),
)
