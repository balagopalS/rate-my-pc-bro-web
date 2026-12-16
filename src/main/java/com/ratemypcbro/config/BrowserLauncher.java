package com.ratemypcbro.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.awt.Desktop;
import java.net.URI;

/**
 * Opens the local dashboard in the user's default browser on startup.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "ratemypcbro.auto-open-browser", havingValue = "true", matchIfMissing = true)
public class BrowserLauncher implements ApplicationRunner {

    @Value("${server.port:8081}")
    private int serverPort;

    @Value("${server.servlet.context-path:/api}")
    private String contextPath;

    @Override
    public void run(ApplicationArguments args) {
        String url = "http://localhost:" + serverPort + contextPath + "/";
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(URI.create(url));
                log.info("Opened dashboard in browser: {}", url);
            } else {
                openWithOsFallback(url);
            }
        } catch (Exception e) {
            log.debug("Could not auto-open browser for {}: {}", url, e.getMessage());
        }
    }

    private void openWithOsFallback(String url) throws Exception {
        String os = System.getProperty("os.name", "").toLowerCase();
        if (os.contains("win")) {
            new ProcessBuilder("rundll32", "url.dll,FileProtocolHandler", url).start();
        } else if (os.contains("mac")) {
            new ProcessBuilder("open", url).start();
        } else if (os.contains("nix") || os.contains("nux")) {
            new ProcessBuilder("xdg-open", url).start();
        }
    }
}
