package com.scribble.game;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Room {

    public enum Phase {
        LOBBY, DRAWING, ROUND_END, GAME_END
    }

    public final String code;
    public final Settings settings = new Settings();
    public final Map<String, Player> players = new LinkedHashMap<>();
    public final Set<String> guessed = new LinkedHashSet<>();

    public Phase phase = Phase.LOBBY;
    public int round;
    public long phaseStartsAt;
    public long phaseEndsAt;
    public int lastBroadcastSecond = -1;

    public String hostId;
    public String drawerId;
    public String word;
    public String winnerId;
    public int skipsUsed;
    public int revealedCount;
    public List<Integer> hintOrder = new ArrayList<>();
    public List<Map<String, Object>> roundResults = new ArrayList<>();

    public Room(String code) {
        this.code = code;
    }

    public Player addPlayer(String name, String sessionId) {
        Player player = new Player(name, sessionId);
        players.put(player.id, player);
        if (hostId == null) {
            hostId = player.id;
            player.host = true;
        }
        return player;
    }

    public void removePlayer(String playerId) {
        Player removed = players.remove(playerId);
        guessed.remove(playerId);
        if (removed != null && removed.host && !players.isEmpty()) {
            Player newHost = players.values().iterator().next();
            newHost.host = true;
            hostId = newHost.id;
        }
    }

    public int connectedCount() {
        int count = 0;
        for (Player player : players.values()) {
            if (player.connected) {
                count++;
            }
        }
        return count;
    }

    public List<String> connectedIds() {
        List<String> ids = new ArrayList<>();
        for (Player player : players.values()) {
            if (player.connected) {
                ids.add(player.id);
            }
        }
        return ids;
    }

    public String nextDrawerId() {
        List<String> ids = connectedIds();
        if (ids.isEmpty()) {
            return null;
        }
        int current = ids.indexOf(drawerId);
        return ids.get((current + 1) % ids.size());
    }

    public List<Map<String, Object>> publicPlayers() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Player player : players.values()) {
            list.add(player.info(drawerId));
        }
        return list;
    }

    /** Letters are revealed in this order as the timer runs down. */
    public void prepareHints() {
        hintOrder = new ArrayList<>();
        if (word == null) {
            return;
        }
        for (int i = 0; i < word.length(); i++) {
            if (Character.isLetterOrDigit(word.charAt(i))) {
                hintOrder.add(i);
            }
        }
        Collections.shuffle(hintOrder);
        revealedCount = 0;
    }

    public String maskedWord() {
        if (word == null) {
            return null;
        }
        char[] chars = new char[word.length()];
        for (int i = 0; i < word.length(); i++) {
            char c = word.charAt(i);
            chars[i] = Character.isLetterOrDigit(c) ? '_' : c;
        }
        int count = Math.min(revealedCount, hintOrder.size());
        for (int i = 0; i < count; i++) {
            int index = hintOrder.get(i);
            chars[index] = word.charAt(index);
        }
        return new String(chars);
    }

    public boolean allEligibleGuessed() {
        boolean hasEligible = false;
        for (String id : connectedIds()) {
            if (id.equals(drawerId)) {
                continue;
            }
            hasEligible = true;
            if (!guessed.contains(id)) {
                return false;
            }
        }
        return hasEligible;
    }
}
