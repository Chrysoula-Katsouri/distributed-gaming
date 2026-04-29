package common.protocol;

public enum MessageType {
    ADD_GAME,
    REMOVE_GAME,
    MODIFY_GAME,
    SEARCH_REQUEST,
    SEARCH_RESPONSE,
    PLAY_REQUEST,
    PLAY_RESPONSE,
    RATE_GAME,
    ADD_BALANCE,
    PROFIT_BY_PROVIDER,
    PROFIT_BY_PLAYER,
    MAP_REQUEST,
    MAP_RESPONSE,
    REDUCE_REQUEST,
    REDUCE_RESPONSE,
    SRG_ADD_GAME,   // Master -> SRG: καταχώρηση παιχνιδιού (gameName + secret)
    SRG_REQUEST,    // Worker -> SRG: αίτηση τυχαίου αριθμού (gameName)
    SRG_RESPONSE    // SRG -> Worker: randomNumber + sha256(αριθμός+secret)
}
