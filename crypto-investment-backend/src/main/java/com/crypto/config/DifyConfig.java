package com.crypto.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

@Configuration
@Getter  // 添加这个，让其他类能获取配置值
public class DifyConfig {

    @Value("${dify.api-url}")
    private String difyApiUrl;

    @Value("${dify.api-key}")  // 添加 API Key
    private String apiKey;

    @Value("${dify.timeout:120}")  // 添加超时配置
    private int timeout;

    @Bean
    public WebClient difyWebClient(WebClient.Builder builder) {
        return builder
                .baseUrl(difyApiUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)  // 添加认证头
                .defaultHeader("Content-Type", "application/json")
                .build();
    }
}
