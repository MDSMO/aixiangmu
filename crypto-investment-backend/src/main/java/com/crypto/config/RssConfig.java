package com.crypto.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
@ConfigurationProperties(prefix = "rss")
@Data
public class RssConfig {

    private List<RssSource> sources;
    private int fetchCount = 10;

    @Data
    public static class RssSource {
        private String name;
        private String url;
    }
}
