package com.crypto.service;

import com.crypto.config.RssConfig;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import lombok.extern.slf4j.Slf4j;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import java.io.ByteArrayInputStream;
import java.net.InetSocketAddress;
import java.net.Proxy;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
@Slf4j
public class RssService {

    private final RssConfig rssConfig;

    @Value("${proxy.enabled:false}")
    private boolean proxyEnabled;

    @Value("${proxy.host:127.0.0.1}")
    private String proxyHost;

    @Value("${proxy.port:7890}")
    private int proxyPort;

    private OkHttpClient httpClient;

    public RssService(RssConfig rssConfig) {
        this.rssConfig = rssConfig;
    }

    @PostConstruct
    public void init() {
        OkHttpClient.Builder builder = new OkHttpClient.Builder()
                .connectTimeout(60, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true);

        if (proxyEnabled) {
            log.info("启用HTTP代理: {}:{}", proxyHost, proxyPort);
            Proxy proxy = new Proxy(Proxy.Type.HTTP, new InetSocketAddress(proxyHost, proxyPort));
            builder.proxy(proxy);
        }

        httpClient = builder.build();
    }

    /**
     * 从所有RSS源获取新闻条目
     */
    public List<RssNewsItem> fetchAllNews() {
        List<RssNewsItem> allNews = new ArrayList<>();

        if (rssConfig.getSources() == null || rssConfig.getSources().isEmpty()) {
            log.warn("没有配置RSS源");
            return allNews;
        }

        for (RssConfig.RssSource source : rssConfig.getSources()) {
            try {
                log.info("开始从 {} 获取RSS: {}", source.getName(), source.getUrl());
                List<RssNewsItem> items = fetchFromSource(source);
                allNews.addAll(items);
                log.info("从 {} 获取了 {} 条新闻", source.getName(), items.size());
            } catch (Exception e) {
                log.error("从 {} 获取RSS失败: {}", source.getName(), e.getMessage(), e);
            }
        }

        return allNews;
    }

    /**
     * 从单个RSS源获取新闻
     */
    private List<RssNewsItem> fetchFromSource(RssConfig.RssSource source) throws Exception {
        List<RssNewsItem> items = new ArrayList<>();

        Request request = new Request.Builder()
                .url(source.getUrl())
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                .header("Accept", "application/rss+xml, application/xml, text/xml, */*")
                .header("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8")
                .build();

        try (Response response = httpClient.newCall(request).execute()) {
            if (!response.isSuccessful()) {
                throw new RuntimeException("HTTP请求失败: " + response.code() + " " + response.message());
            }

            String body = response.body().string();
            log.debug("RSS响应内容长度: {}", body.length());

            try (ByteArrayInputStream inputStream = new ByteArrayInputStream(body.getBytes());
                 XmlReader reader = new XmlReader(inputStream)) {

                SyndFeedInput input = new SyndFeedInput();
                SyndFeed feed = input.build(reader);

                int count = 0;
                for (SyndEntry entry : feed.getEntries()) {
                    if (count >= rssConfig.getFetchCount()) break;

                    RssNewsItem item = new RssNewsItem();
                    item.setTitle(entry.getTitle());
                    item.setUrl(entry.getLink());
                    item.setSource(source.getName());
                    item.setPublishTime(convertToLocalDateTime(entry.getPublishedDate()));

                    items.add(item);
                    count++;
                }
            }
        }

        return items;
    }

    private LocalDateTime convertToLocalDateTime(Date date) {
        if (date == null) return LocalDateTime.now();
        return date.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    /**
     * RSS新闻条目
     */
    @lombok.Data
    public static class RssNewsItem {
        private String title;
        private String url;
        private String source;
        private LocalDateTime publishTime;
    }
}
