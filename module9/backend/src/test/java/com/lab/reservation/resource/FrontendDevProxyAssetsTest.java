package com.lab.reservation.resource;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertTrue;

@DisplayName("Frontend dev proxy asset regression tests")
class FrontendDevProxyAssetsTest {

    @Test
    @DisplayName("development frontend uses relative api base url and vite proxy")
    void developmentFrontendUsesRelativeApiBaseUrlAndViteProxy() throws Exception {
        String developmentEnv = Files.readString(
                Path.of("..", "frontend", ".env.development"),
                StandardCharsets.UTF_8
        );
        String viteConfig = Files.readString(
                Path.of("..", "frontend", "vite.config.ts"),
                StandardCharsets.UTF_8
        );

        assertAll(
                () -> assertTrue(
                        developmentEnv.contains("VITE_API_BASE_URL=/api"),
                        "frontend/.env.development must use relative /api so dynamic dev ports stay on the Vite proxy"
                ),
                () -> assertTrue(
                        viteConfig.contains("'/api'"),
                        "frontend/vite.config.ts must proxy /api requests in development"
                ),
                () -> assertTrue(
                        viteConfig.contains("target: `http://localhost:${backendPort}`"),
                        "frontend/vite.config.ts must forward /api requests to the selected backend port"
                ),
                () -> assertTrue(
                        viteConfig.contains("ws: true"),
                        "frontend/vite.config.ts must proxy websocket upgrades for notification streams"
                )
        );
    }
}
