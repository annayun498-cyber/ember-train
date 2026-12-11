package com.embertrain.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;

@Component
public class GameConfigLoader {
    private final GameConfig config;

    public GameConfigLoader(ObjectMapper objectMapper) throws IOException {
        try (InputStream is = new ClassPathResource("game-config.json").getInputStream()) {
            this.config = objectMapper.readValue(is, GameConfig.class);
            this.config.initIndexes();
        }
    }

    public GameConfig getConfig() {
        return config;
    }
}
