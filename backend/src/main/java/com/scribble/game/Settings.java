package com.scribble.game;

import java.util.LinkedHashMap;
import java.util.Map;

public class Settings {

    public int rounds = 8;
    public int seconds = 75;
    public int skips = 2;

    public Map<String, Object> toMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("rounds", rounds);
        map.put("seconds", seconds);
        map.put("skips", skips);
        return map;
    }
}
