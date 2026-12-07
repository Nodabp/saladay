package com.saladay.common.config;

import java.nio.file.Path;
import java.time.Clock;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration(proxyBeanMethods = false)
public class WebConfig implements WebMvcConfigurer {

    private final AppProperties properties;

    public WebConfig(AppProperties properties) {
        this.properties = properties;
    }

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

    /** Serves uploaded images from local disk, e.g. GET /files/menus/a.jpg. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        AppProperties.Storage storage = properties.storage();
        String location = Path.of(storage.root()).toAbsolutePath().normalize().toUri().toString();
        if (!location.endsWith("/")) {
            location += "/";
        }
        String prefix = storage.publicUrlPrefix().endsWith("/")
                ? storage.publicUrlPrefix() : storage.publicUrlPrefix() + "/";
        registry.addResourceHandler(prefix + "**").addResourceLocations(location);
    }
}
