package com.scribble.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.scribble.game.Player;
import com.scribble.game.Room;
import com.scribble.game.Scoring;
import com.scribble.game.Settings;
import com.scribble.game.WordBank;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/** Owns rooms, WebSocket sessions, the game loop and the scoring rules in practice. */
@Service
public class GameService {

    private static final Logger log = LoggerFactory.getLogger(GameService.class);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final String PLAYER_ID_KEY = "playerId";
    private static final int MAX_PLAYERS = 12;
    private static final long ROUND_END_MS = 6000L;

    private final ObjectMapper mapper = new ObjectMapper();
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, String> roomByPlayer = new ConcurrentHashMap<>();
    private final Map<String, Room> rooms = new ConcurrentHashMap<>();
    private final Map<String, List<JsonNode>> canvasStrokes = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread thread = new Thread(r, "scribble-game-loop");
        thread.setDaemon(true);
        return thread;
    });

    @PostConstruct
    public void startLoop() {
        scheduler.scheduleAtFixedRate(this::tickAll, 1, 1, TimeUnit.SECONDS);
    }

    @PreDestroy
    public void stopLoop() {
        scheduler.shutdownNow();
    }

    // ---------------------------------------------------------------- connection

    public void onConnect(WebSocketSession session) {
        sessions.put(session.getId(), session);
        send(session, message("hello", "version", "1.0"));
    }

    public void onDisconnect(WebSocketSession session) {
        sessions.remove(session.getId());
        String playerId = (String) session.getAttributes().get(PLAYER_ID_KEY);
        if (playerId == null) {
            return;
        }
        String code = roomByPlayer.get(playerId);
        Room room = code == null ? null : rooms.get(code);
        if (room == null) {
            return;
        }
        synchronized (room) {
            Player player = room.players.get(playerId);
            if (player == null || player.sessionId == null || !player.sessionId.equals(session.getId())) {
                return; // player reconnected on another socket
            }
            player.connected = false;
            player.sessionId = null;
            room.guessed.remove(playerId);

            if (player.host) {
                player.host = false;
                for (Player candidate : room.players.values()) {
                    if (candidate.connected && !candidate.id.equals(playerId)) {
                        candidate.host = true;
                        room.hostId = candidate.id;
                        break;
                    }
                }
            }
            if (room.phase == Room.Phase.DRAWING && playerId.equals(room.drawerId)) {
                finishRound(room, true);
            }
            broadcastState(room);
            broadcastChat(room, "system", null, "System", player.name + " left the room", null);
        }
    }

    // ------------------------------------------------------------------ messages

    public void onMessage(WebSocketSession session, String payload) {
        JsonNode root;
        try {
            root = mapper.readTree(payload);
        } catch (Exception e) {
            sendError(session, "Invalid message");
            return;
        }

        String type = root.path("type").asText("");
        JsonNode data = root.path("data");
        try {
            switch (type) {
                case "create" -> createRoom(session, data);
                case "join" -> joinRoom(session, data);
                case "settings" -> updateSettings(session, data);
                case "start" -> startGame(session);
                case "guess" -> handleGuess(session, data);
                case "draw" -> handleDraw(session, data);
                case "clear" -> handleClear(session);
                case "requestCanvas" -> sendCanvas(session);
                case "skip" -> handleSkip(session);
                case "next" -> handleNext(session);
                case "leave" -> handleLeave(session);
                default -> sendError(session, "Unknown message: " + type);
            }
        } catch (RuntimeException e) {
            log.warn("Message {} failed: {}", type, e.getMessage());
            sendError(session, e.getMessage() == null ? "Something went wrong" : e.getMessage());
        }
    }

    private void createRoom(WebSocketSession session, JsonNode data) {
        String name = cleanName(text(data, "name"));
        Room room = new Room(generateCode());
        applySettings(room.settings, data);
        Player player = room.addPlayer(name, session.getId());
        rooms.put(room.code, room);
        register(session, room, player);
        send(session, message("joined", "roomCode", room.code, "playerId", player.id, "hostId", room.hostId));
        broadcastState(room);
    }

    private void joinRoom(WebSocketSession session, JsonNode data) {
        String code = normalizeCode(text(data, "roomCode"));
        Room room = rooms.get(code);
        if (room == null) {
            sendError(session, "Room not found. Check the code.");
            return;
        }

        synchronized (room) {
            String requestedId = text(data, "playerId");
            Player player;
            if (!requestedId.isBlank() && room.players.containsKey(requestedId)) {
                player = room.players.get(requestedId);
                player.sessionId = session.getId();
                player.connected = true;
            } else {
                if (room.players.size() >= MAX_PLAYERS) {
                    sendError(session, "This room is full (" + MAX_PLAYERS + " players).");
                    return;
                }
                player = room.addPlayer(cleanName(text(data, "name")), session.getId());
            }
            register(session, room, player);
            send(session, message("joined", "roomCode", room.code, "playerId", player.id, "hostId", room.hostId));
            broadcastState(room);
        }
    }

    private void register(WebSocketSession session, Room room, Player player) {
        session.getAttributes().put(PLAYER_ID_KEY, player.id);
        roomByPlayer.put(player.id, room.code);
    }

    private void updateSettings(WebSocketSession session, JsonNode data) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            if (!ctx.player.host || ctx.room.phase != Room.Phase.LOBBY) {
                sendError(session, "Only the host can change settings, and only in the lobby.");
                return;
            }
            applySettings(ctx.room.settings, data);
            broadcastState(ctx.room);
        }
    }

    private void startGame(WebSocketSession session) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            Room room = ctx.room;
            if (!ctx.player.host) {
                sendError(session, "Only the host can start the game.");
                return;
            }
            if (room.phase != Room.Phase.LOBBY && room.phase != Room.Phase.GAME_END) {
                sendError(session, "The game is already running.");
                return;
            }
            if (room.connectedCount() < 2) {
                sendError(session, "You need at least 2 players to start.");
                return;
            }
            for (Player player : room.players.values()) {
                player.score = 0;
                player.streak = 0;
                player.roundDelta = 0;
                player.guessedThisRound = false;
            }
            room.round = 0;
            room.winnerId = null;
            startNextRound(room);
        }
    }

    private void handleGuess(WebSocketSession session, JsonNode data) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        Room room = ctx.room;
        Player player = ctx.player;
        String guess = text(data, "text");
        if (guess.isBlank()) {
            return;
        }
        synchronized (room) {
            if (room.phase != Room.Phase.DRAWING) {
                sendError(session, "Guessing is only allowed during a round.");
                return;
            }
            if (player.id.equals(room.drawerId)) {
                sendError(session, "The drawer cannot guess their own word.");
                return;
            }
            if (player.guessedThisRound) {
                sendError(session, "You already guessed this round.");
                return;
            }

            if (normalize(guess).equals(normalize(room.word))) {
                long elapsed = elapsed(room);
                long duration = room.settings.seconds * 1000L;
                int guesserPoints = Scoring.guesserPoints(elapsed, duration, player.streak);
                player.score += guesserPoints;
                player.roundDelta += guesserPoints;
                player.streak++;
                player.guessedThisRound = true;
                room.guessed.add(player.id);

                Player drawer = room.players.get(room.drawerId);
                int drawerPoints = 0;
                if (drawer != null) {
                    drawerPoints = Scoring.drawerPoints(elapsed, duration, room.guessed.size());
                    drawer.score += drawerPoints;
                    drawer.roundDelta += drawerPoints;
                }

                broadcastChat(room, "correct", player.id, player.name, "", guesserPoints);
                broadcast(room, message("correct",
                        "guesserId", player.id,
                        "guesserPoints", guesserPoints,
                        "streak", player.streak,
                        "drawerId", room.drawerId,
                        "drawerPoints", drawerPoints));
                broadcastState(room);
                if (room.allEligibleGuessed()) {
                    finishRound(room, true);
                }
            } else {
                player.score += Scoring.WRONG_GUESS_PENALTY;
                player.roundDelta += Scoring.WRONG_GUESS_PENALTY;
                player.streak = 0;
                broadcastChat(room, "guess", player.id, player.name, trimChat(guess), null);
                broadcast(room, message("penalty", "playerId", player.id, "points", Scoring.WRONG_GUESS_PENALTY));
                broadcastState(room);
            }
        }
    }

    private void handleDraw(WebSocketSession session, JsonNode data) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            if (ctx.room.phase != Room.Phase.DRAWING || !ctx.player.id.equals(ctx.room.drawerId)) {
                return;
            }
            JsonNode points = data.path("points");
            if (!points.isArray() || points.size() > 5000 || points.isEmpty()) {
                return;
            }
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("playerId", ctx.player.id);
            payload.put("points", points);
            payload.put("color", text(data, "color"));
            payload.put("size", data.path("size").asInt(4));
            payload.put("tool", text(data, "tool"));
            List<JsonNode> strokes = canvasStrokes.computeIfAbsent(ctx.room.code, key -> new ArrayList<>());
            strokes.add(mapper.valueToTree(payload));
            if (strokes.size() > 300) {
                strokes.remove(0);
            }
            broadcastExcept(ctx.room, ctx.player.id, message("draw", payload));
        }
    }

    private void handleClear(WebSocketSession session) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            if (ctx.room.phase != Room.Phase.DRAWING || !ctx.player.id.equals(ctx.room.drawerId)) {
                return;
            }
            canvasStrokes.remove(ctx.room.code);
            broadcastExcept(ctx.room, ctx.player.id, message("clear", "playerId", ctx.player.id));
        }
    }

    private void handleSkip(WebSocketSession session) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            Room room = ctx.room;
            if (room.phase != Room.Phase.DRAWING || !ctx.player.id.equals(room.drawerId)) {
                sendError(session, "Only the drawer can skip a word.");
                return;
            }
            if (room.skipsUsed >= room.settings.skips) {
                sendError(session, "No skips left this round.");
                return;
            }
            room.skipsUsed++;
            ctx.player.score += Scoring.SKIP_PENALTY;
            ctx.player.roundDelta += Scoring.SKIP_PENALTY;
            room.word = pickWord(room.word);
            room.prepareHints();
            broadcastChat(room, "system", null, "System", ctx.player.name + " skipped the word (-10)", null);
            broadcast(room, message("penalty", "playerId", ctx.player.id, "points", Scoring.SKIP_PENALTY));
            broadcastState(room);
        }
    }

    private void handleNext(WebSocketSession session) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            if (!ctx.player.host) {
                sendError(session, "Only the host can advance the round.");
                return;
            }
            if (ctx.room.phase == Room.Phase.ROUND_END) {
                startNextRound(ctx.room);
            } else if (ctx.room.phase == Room.Phase.GAME_END) {
                startGame(session);
            }
        }
    }

    private void handleLeave(WebSocketSession session) {
        String playerId = (String) session.getAttributes().get(PLAYER_ID_KEY);
        if (playerId == null) {
            return;
        }
        String code = roomByPlayer.get(playerId);
        Room room = code == null ? null : rooms.get(code);
        session.getAttributes().remove(PLAYER_ID_KEY);
        roomByPlayer.remove(playerId);
        if (room == null) {
            return;
        }
        synchronized (room) {
            Player player = room.players.get(playerId);
            boolean wasDrawer = room.phase == Room.Phase.DRAWING && playerId.equals(room.drawerId);
            room.removePlayer(playerId);
            if (wasDrawer && room.connectedCount() > 0) {
                room.drawerId = room.nextDrawerId();
                finishRound(room, true);
            }
            broadcastState(room);
            if (player != null) {
                broadcastChat(room, "system", null, "System", player.name + " left the room", null);
            }
        }
    }

    // ----------------------------------------------------------------- game loop

    private void tickAll() {
        long now = System.currentTimeMillis();
        for (Room room : rooms.values()) {
            synchronized (room) {
                try {
                    if (room.phase == Room.Phase.DRAWING) {
                        tickDrawing(room, now);
                    } else if (room.phase == Room.Phase.ROUND_END && now >= room.phaseEndsAt) {
                        startNextRound(room);
                    }
                } catch (RuntimeException e) {
                    log.warn("Room {} tick failed: {}", room.code, e.getMessage());
                }
            }
        }
        rooms.values().removeIf(room -> {
            if (room.connectedCount() != 0) {
                return false;
            }
            canvasStrokes.remove(room.code);
            return true;
        });
    }

    private void tickDrawing(Room room, long now) {
        long remaining = Math.max(0, room.phaseEndsAt - now);
        int seconds = (int) Math.ceil(remaining / 1000.0);
        if (seconds != room.lastBroadcastSecond) {
            room.lastBroadcastSecond = seconds;
            broadcastState(room);
        }
        double duration = room.settings.seconds * 1000L;
        double progress = 1.0 - remaining / duration;
        if (progress >= 0.5 && room.revealedCount < 1) {
            room.revealedCount = 1;
            broadcastState(room);
        }
        if (progress >= 0.75 && room.revealedCount < 2) {
            room.revealedCount = 2;
            broadcastState(room);
        }
        if (remaining <= 0) {
            finishRound(room, false);
        }
    }

    private void startNextRound(Room room) {
        if (room.round >= room.settings.rounds) {
            endGame(room);
            return;
        }
        room.round++;
        room.phase = Room.Phase.DRAWING;
        room.drawerId = room.nextDrawerId();
        room.word = pickWord(room.word);
        room.prepareHints();
        room.guessed.clear();
        room.skipsUsed = 0;
        room.roundResults = new ArrayList<>();
        room.lastBroadcastSecond = -1;
        canvasStrokes.remove(room.code);
        long now = System.currentTimeMillis();
        room.phaseStartsAt = now;
        room.phaseEndsAt = now + room.settings.seconds * 1000L;
        for (Player player : room.players.values()) {
            player.guessedThisRound = false;
            player.roundDelta = 0;
        }
        Player drawer = room.players.get(room.drawerId);
        broadcast(room, message("clear", "playerId", ""));
        broadcastState(room);
        broadcastChat(room, "system", null, "System",
                "Round " + room.round + " — " + (drawer == null ? "someone" : drawer.name) + " is drawing", null);
    }

    private void finishRound(Room room, boolean early) {
        Player drawer = room.players.get(room.drawerId);
        if (drawer != null && room.allEligibleGuessed()) {
            drawer.score += Scoring.CLEAN_SWEEP_BONUS;
            drawer.roundDelta += Scoring.CLEAN_SWEEP_BONUS;
        }
        List<Map<String, Object>> results = new ArrayList<>();
        for (Player player : room.players.values()) {
            results.add(playerSummary(player));
            if (!player.guessedThisRound) {
                player.streak = 0; // a round without a correct guess breaks the streak
            }
        }
        room.roundResults = results;
        room.phase = Room.Phase.ROUND_END;
        room.phaseEndsAt = System.currentTimeMillis() + ROUND_END_MS;
        room.lastBroadcastSecond = -1;
        broadcastState(room);
        broadcastChat(room, "system", null, "System",
                (early ? "Everyone guessed! " : "Time's up! ") + "The word was: " + room.word, null);
    }

    private void endGame(Room room) {
        room.phase = Room.Phase.GAME_END;
        room.phaseEndsAt = Long.MAX_VALUE;
        room.word = null;
        room.hintOrder.clear();
        room.revealedCount = 0;
        Player winner = null;
        for (Player player : room.players.values()) {
            if (winner == null || player.score > winner.score) {
                winner = player;
            }
        }
        room.winnerId = winner == null ? null : winner.id;
        broadcastState(room);
        broadcastChat(room, "system", null, "System", winner == null
                ? "Game over!"
                : "Game over! " + winner.name + " wins with " + winner.score + " points", null);
    }

    private Map<String, Object> playerSummary(Player player) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("playerId", player.id);
        summary.put("name", player.name);
        summary.put("guessed", player.guessedThisRound);
        summary.put("points", player.roundDelta);
        summary.put("streak", player.streak);
        return summary;
    }

    // -------------------------------------------------------------------- output

    private Map<String, Object> stateData(Room room, Player viewer) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("roomCode", room.code);
        data.put("phase", room.phase.name());
        data.put("round", room.round);
        data.put("totalRounds", room.settings.rounds);
        data.put("secondsLeft", secondsLeft(room));
        data.put("roundSeconds", room.settings.seconds);
        data.put("hostId", room.hostId);
        data.put("drawerId", room.drawerId);
        data.put("players", room.publicPlayers());
        data.put("settings", room.settings.toMap());
        data.put("masked", room.maskedWord());
        data.put("revealedCount", room.revealedCount);
        data.put("skipsLeft", Math.max(0, room.settings.skips - room.skipsUsed));

        if (room.phase == Room.Phase.DRAWING && viewer != null && viewer.id.equals(room.drawerId)) {
            data.put("word", room.word);
        }
        if (room.phase == Room.Phase.ROUND_END) {
            data.put("word", room.word);
            data.put("results", room.roundResults);
        }
        if (room.phase == Room.Phase.GAME_END) {
            data.put("winnerId", room.winnerId);
        }
        return data;
    }

    private int secondsLeft(Room room) {
        if (room.phase != Room.Phase.DRAWING && room.phase != Room.Phase.ROUND_END) {
            return 0;
        }
        return (int) Math.ceil(Math.max(0, room.phaseEndsAt - System.currentTimeMillis()) / 1000.0);
    }

    private void sendCanvas(WebSocketSession session) {
        Ctx ctx = context(session);
        if (ctx == null) {
            return;
        }
        synchronized (ctx.room) {
            List<JsonNode> strokes = new ArrayList<>(canvasStrokes.getOrDefault(ctx.room.code, new ArrayList<>()));
            send(session, message("canvas", "strokes", strokes));
        }
    }

    private void broadcastState(Room room) {
        for (Player player : room.players.values()) {
            if (player.connected && player.sessionId != null) {
                send(player.sessionId, message("state", stateData(room, player)));
            }
        }
    }

    private void broadcastChat(Room room, String kind, String playerId, String name, String text, Integer points) {
        broadcast(room, message("chat",
                "kind", kind,
                "playerId", playerId,
                "name", name,
                "text", text,
                "points", points));
    }

    private void broadcast(Room room, Map<String, Object> msg) {
        for (Player player : room.players.values()) {
            if (player.connected && player.sessionId != null) {
                send(player.sessionId, msg);
            }
        }
    }

    private void broadcastExcept(Room room, String excludedPlayerId, Map<String, Object> msg) {
        for (Player player : room.players.values()) {
            if (!player.id.equals(excludedPlayerId) && player.connected && player.sessionId != null) {
                send(player.sessionId, msg);
            }
        }
    }

    private void send(String sessionId, Map<String, Object> msg) {
        WebSocketSession session = sessions.get(sessionId);
        if (session != null) {
            send(session, msg);
        }
    }

    private void send(WebSocketSession session, Map<String, Object> msg) {
        if (!session.isOpen()) {
            return;
        }
        try {
            synchronized (session) {
                session.sendMessage(new TextMessage(mapper.writeValueAsString(msg)));
            }
        } catch (Exception e) {
            log.debug("Could not send to {}: {}", session.getId(), e.getMessage());
        }
    }

    private void sendError(WebSocketSession session, String text) {
        send(session, message("error", "message", text));
    }

    private static Map<String, Object> message(String type, Object... pairs) {
        Map<String, Object> data = new LinkedHashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            data.put((String) pairs[i], pairs[i + 1]);
        }
        return message(type, data);
    }

    private static Map<String, Object> message(String type, Map<String, Object> data) {
        Map<String, Object> msg = new LinkedHashMap<>();
        msg.put("type", type);
        msg.put("data", data);
        return msg;
    }

    // -------------------------------------------------------------------- helpers

    private static class Ctx {
        final Room room;
        final Player player;

        Ctx(Room room, Player player) {
            this.room = room;
            this.player = player;
        }
    }

    private Ctx context(WebSocketSession session) {
        String playerId = (String) session.getAttributes().get(PLAYER_ID_KEY);
        if (playerId == null) {
            sendError(session, "Join a room first.");
            return null;
        }
        String code = roomByPlayer.get(playerId);
        Room room = code == null ? null : rooms.get(code);
        Player player = room == null ? null : room.players.get(playerId);
        if (room == null || player == null) {
            sendError(session, "You are no longer in this room.");
            return null;
        }
        return new Ctx(room, player);
    }

    private static void applySettings(Settings settings, JsonNode data) {
        settings.rounds = clamp(data.path("rounds").asInt(settings.rounds), 3, 20);
        settings.seconds = clamp(data.path("seconds").asInt(settings.seconds), 30, 300);
        settings.skips = clamp(data.path("skips").asInt(settings.skips), 0, 5);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String text(JsonNode data, String key) {
        JsonNode node = data.path(key);
        return node.isTextual() ? node.asText() : "";
    }

    private static String cleanName(String raw) {
        String name = raw.trim().replaceAll("\\s+", " ");
        if (name.isEmpty()) {
            name = "Player";
        }
        return name.substring(0, Math.min(18, name.length()));
    }

    private static String normalizeCode(String raw) {
        return raw.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private static String normalize(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static String trimChat(String value) {
        return value.trim().substring(0, Math.min(120, value.trim().length()));
    }

    private static String generateCode() {
        StringBuilder code = new StringBuilder(5);
        for (int i = 0; i < 5; i++) {
            code.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    private static String pickWord(String previous) {
        String next = WordBank.random();
        for (int i = 0; i < 10 && normalize(next).equals(normalize(previous)); i++) {
            next = WordBank.random();
        }
        return next;
    }

    private static long elapsed(Room room) {
        return Math.max(0, System.currentTimeMillis() - room.phaseStartsAt);
    }
}
