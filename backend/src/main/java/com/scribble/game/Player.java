package com.scribble.game;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

public class Player {

    public final String id = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    public final String name;
    public String sessionId;
    public boolean connected;
    public boolean host;
    public int score;
    public int streak;
    public int roundDelta;
    public boolean guessedThisRound;

    public Player(String name, String sessionId) {
        this.name = name;
        this.sessionId = sessionId;
        this.connected = true;
    }

    public Map<String, Object> info(String drawerId) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("id", id);
        info.put("name", name);
        info.put("score", score);
        info.put("streak", streak);
        info.put("roundDelta", roundDelta);
        info.put("connected", connected);
        info.put("host", host);
        info.put("drawer", id.equals(drawerId));
        info.put("guessed", guessedThisRound);
        return info;
    }
}
