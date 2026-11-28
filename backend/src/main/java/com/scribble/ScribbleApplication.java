package com.scribble;

import com.scribble.game.Scoring;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@SpringBootApplication
public class ScribbleApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScribbleApplication.class, args);
    }

    @RestController
    static class MetaController {

        @GetMapping("/api/health")
        public Map<String, Object> health() {
            return Map.of("ok", true);
        }

        @GetMapping("/api/scoring")
        public Map<String, Object> scoring() {
            return Scoring.rules();
        }
    }
}
