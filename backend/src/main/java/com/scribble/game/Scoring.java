package com.scribble.game;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * All scoring lives here so the rules are easy to find and tweak.
 *
 * <p>Guesser points = round((40 + 60 * speed) * streakMultiplier)
 * where speed is the fraction of the round still left when the guess lands.</p>
 *
 * <p>Drawer points = round((20 + 60 * speed) * (1 + 0.05 * (correctGuessers - 1)))
 * per correct guess. Fast guesses pay the drawer more: a good drawing is rewarded
 * even though the drawer cannot guess their own word.</p>
 */
public final class Scoring {

    public static final int WRONG_GUESS_PENALTY = -15;
    public static final int SKIP_PENALTY = -10;
    public static final int CLEAN_SWEEP_BONUS = 100;

    public static final double STREAK_STEP = 0.2;
    public static final int STREAK_CAP = 5;

    private static final int GUESSER_BASE = 40;
    private static final int GUESSER_SPEED_BONUS = 60;
    private static final int DRAWER_BASE = 20;
    private static final int DRAWER_SPEED_BONUS = 60;
    private static final double DRAWER_CROWD_BONUS = 0.05;

    private Scoring() {
    }

    public static double streakMultiplier(int streakBeforeGuess) {
        int counted = Math.max(0, Math.min(streakBeforeGuess, STREAK_CAP));
        return 1.0 + STREAK_STEP * counted;
    }

    public static int guesserPoints(long elapsedMs, long roundMs, int streakBeforeGuess) {
        double speed = speed(elapsedMs, roundMs);
        double base = GUESSER_BASE + GUESSER_SPEED_BONUS * speed;
        return (int) Math.round(base * streakMultiplier(streakBeforeGuess));
    }

    public static int drawerPoints(long elapsedMs, long roundMs, int correctGuessCount) {
        double speed = speed(elapsedMs, roundMs);
        double base = DRAWER_BASE + DRAWER_SPEED_BONUS * speed;
        double crowd = 1.0 + DRAWER_CROWD_BONUS * Math.max(0, correctGuessCount - 1);
        return (int) Math.round(base * crowd);
    }

    private static double speed(long elapsedMs, long roundMs) {
        if (roundMs <= 0) {
            return 0;
        }
        double value = 1.0 - elapsedMs / (double) roundMs;
        return Math.max(0.0, Math.min(1.0, value));
    }

    /** Public copy of the rules, used by the "How scoring works" panel in the UI. */
    public static Map<String, Object> rules() {
        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("wrongGuess", WRONG_GUESS_PENALTY);
        rules.put("skip", SKIP_PENALTY);
        rules.put("cleanSweep", CLEAN_SWEEP_BONUS);
        rules.put("streakStep", STREAK_STEP);
        rules.put("streakCap", STREAK_CAP);
        rules.put("guesserBase", GUESSER_BASE);
        rules.put("guesserSpeedBonus", GUESSER_SPEED_BONUS);
        rules.put("drawerBase", DRAWER_BASE);
        rules.put("drawerSpeedBonus", DRAWER_SPEED_BONUS);
        rules.put("drawerCrowdBonus", DRAWER_CROWD_BONUS);
        rules.put("notes", List.of(
                "Guess fast: the base guesser reward starts at 100 and falls to 40 as time runs out.",
                "Streak: every correct guess in a row adds +20% up to +100%. A wrong guess resets it.",
                "The drawer earns 20-80 points per correct guess, more when guesses come quickly.",
                "Each additional correct guesser gives the drawer +5% on that guess.",
                "Draw everyone's guess in one round and the drawer gets a +100 clean sweep bonus.",
                "A wrong guess costs 15 points; skipping a word costs the drawer 10 points."
        ));
        return rules;
    }
}
