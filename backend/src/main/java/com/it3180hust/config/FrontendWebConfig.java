package com.it3180hust.config;

import java.nio.file.Files;
import java.nio.file.Path;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Serves the static frontend (folder configured by app.frontend-dir, default ../frontend)
 * from the backend itself, so the whole shop runs on http://localhost:5432 with no
 * extra web server and no CORS problems. If the folder does not exist, nothing is served.
 */
@Configuration
public class FrontendWebConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(FrontendWebConfig.class);

    private final Path frontendDir;

    public FrontendWebConfig(@Value("${app.frontend-dir:../frontend}") String frontendDir) {
        this.frontendDir = Path.of(frontendDir).toAbsolutePath().normalize();
    }

    private boolean hasFrontend() {
        return Files.isRegularFile(frontendDir.resolve("site.html"));
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        if (hasFrontend()) {
            log.info("Serving frontend from {} at http://localhost:<port>/site.html", frontendDir);
            registry.addResourceHandler("/**")
                    .addResourceLocations(frontendDir.toUri().toString())
                    .setCachePeriod(0);
        } else {
            log.info("No frontend found at {} (set app.frontend-dir to serve it)", frontendDir);
        }
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        if (hasFrontend()) {
            registry.addRedirectViewController("/", "/site.html");
        }
    }
}
