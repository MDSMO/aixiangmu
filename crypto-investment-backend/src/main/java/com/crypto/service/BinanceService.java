package com.crypto.service;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONArray;
import com.alibaba.fastjson2.JSONObject;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.netty.transport.ProxyProvider;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;

/**
 * 加密货币价格服务 - 使用 CoinGecko API 获取价格，Binance API 获取K线
 */
@Service
@Slf4j
public class BinanceService {

    private WebClient coinGeckoClient;
    private WebClient binanceClient;

    @Value("${proxy.enabled:false}")
    private boolean proxyEnabled;

    @Value("${proxy.host:127.0.0.1}")
    private String proxyHost;

    @Value("${proxy.port:7897}")
    private int proxyPort;

    // 币种符号到 CoinGecko ID 的映射
    private static final Map<String, String> COIN_ID_MAP = new HashMap<>();
    static {
        COIN_ID_MAP.put("BTC", "bitcoin");
        COIN_ID_MAP.put("ETH", "ethereum");
        COIN_ID_MAP.put("SOL", "solana");
        COIN_ID_MAP.put("USDT", "tether");
        COIN_ID_MAP.put("BNB", "binancecoin");
        COIN_ID_MAP.put("XRP", "ripple");
        COIN_ID_MAP.put("ADA", "cardano");
        COIN_ID_MAP.put("DOGE", "dogecoin");
        COIN_ID_MAP.put("DOT", "polkadot");
        COIN_ID_MAP.put("MATIC", "matic-network");
        COIN_ID_MAP.put("LINK", "chainlink");
        COIN_ID_MAP.put("UNI", "uniswap");
        COIN_ID_MAP.put("AVAX", "avalanche-2");
        COIN_ID_MAP.put("ATOM", "cosmos");
        COIN_ID_MAP.put("LTC", "litecoin");
    }
    
    // 价格缓存 - 避免频繁调用 API
    private Map<String, BigDecimal> priceCache = new HashMap<>();
    private Map<String, Ticker24h> tickerCache = new HashMap<>();
    private Map<String, List<KlineData>> klineCache = new HashMap<>();
    private Map<String, Long> klineCacheTime = new HashMap<>();
    private long lastPriceFetch = 0;
    private long lastTickerFetch = 0;
    private static final long CACHE_DURATION = 60000; // 缓存60秒
    private static final long KLINE_CACHE_DURATION = 300000; // K线缓存5分钟

    @PostConstruct
    public void init() {
        HttpClient httpClient;
        
        if (proxyEnabled) {
            log.info("API 使用代理: {}:{}", proxyHost, proxyPort);
            httpClient = HttpClient.create()
                    .proxy(proxy -> proxy
                            .type(ProxyProvider.Proxy.HTTP)
                            .host(proxyHost)
                            .port(proxyPort))
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10000)
                    .responseTimeout(Duration.ofSeconds(30))
                    .doOnConnected(conn -> conn
                            .addHandlerLast(new ReadTimeoutHandler(30, TimeUnit.SECONDS))
                            .addHandlerLast(new WriteTimeoutHandler(30, TimeUnit.SECONDS)));
        } else {
            log.info("API 直连模式");
            httpClient = HttpClient.create()
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 10000)
                    .responseTimeout(Duration.ofSeconds(30))
                    .doOnConnected(conn -> conn
                            .addHandlerLast(new ReadTimeoutHandler(30, TimeUnit.SECONDS))
                            .addHandlerLast(new WriteTimeoutHandler(30, TimeUnit.SECONDS)));
        }

        // CoinGecko 客户端 - 用于获取价格
        this.coinGeckoClient = WebClient.builder()
                .baseUrl("https://api.coingecko.com/api/v3")
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
        
        // Binance 客户端 - 用于获取K线数据（需要代理）
        this.binanceClient = WebClient.builder()
                .baseUrl("https://api.binance.com/api/v3")
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                .build();
    }

    /**
     * 获取单个交易对的当前价格
     */
    public BigDecimal getPrice(String symbol) {
        String coinId = COIN_ID_MAP.get(symbol.toUpperCase());
        if (coinId == null) {
            log.warn("未知币种: {}", symbol);
            return null;
        }
        
        try {
            String response = coinGeckoClient.get()
                    .uri("/simple/price?ids=" + coinId + "&vs_currencies=usd")
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (response != null) {
                JSONObject json = JSON.parseObject(response);
                JSONObject coinData = json.getJSONObject(coinId);
                if (coinData != null) {
                    return coinData.getBigDecimal("usd");
                }
            }
        } catch (Exception e) {
            log.error("获取 {} 价格失败: {}", symbol, e.getMessage());
        }
        return null;
    }

    /**
     * 批量获取多个币种的价格（带缓存）
     */
    public Map<String, BigDecimal> getPrices(List<String> symbols) {
        // 检查缓存是否有效
        long now = System.currentTimeMillis();
        if (now - lastPriceFetch < CACHE_DURATION && !priceCache.isEmpty()) {
            log.info("使用价格缓存");
            Map<String, BigDecimal> result = new HashMap<>();
            for (String symbol : symbols) {
                String upper = symbol.toUpperCase();
                if (priceCache.containsKey(upper)) {
                    result.put(upper, priceCache.get(upper));
                }
            }
            // USDT 价格固定为 1
            if (symbols.stream().anyMatch(s -> s.equalsIgnoreCase("USDT"))) {
                result.put("USDT", BigDecimal.ONE);
            }
            return result;
        }
        
        Map<String, BigDecimal> prices = new HashMap<>();
        
        // 构建 CoinGecko ID 列表
        List<String> coinIds = new ArrayList<>();
        Map<String, String> idToSymbol = new HashMap<>();
        
        for (String symbol : symbols) {
            String upperSymbol = symbol.toUpperCase();
            String coinId = COIN_ID_MAP.get(upperSymbol);
            if (coinId != null) {
                coinIds.add(coinId);
                idToSymbol.put(coinId, upperSymbol);
            }
        }
        
        if (coinIds.isEmpty()) {
            return prices;
        }
        
        try {
            String ids = String.join(",", coinIds);
            String response = coinGeckoClient.get()
                    .uri("/simple/price?ids=" + ids + "&vs_currencies=usd&include_24hr_change=true")
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            log.info("CoinGecko 响应: {}", response);
            
            if (response != null) {
                JSONObject json = JSON.parseObject(response);
                for (String coinId : coinIds) {
                    JSONObject coinData = json.getJSONObject(coinId);
                    if (coinData != null) {
                        String symbol = idToSymbol.get(coinId);
                        BigDecimal price = coinData.getBigDecimal("usd");
                        if (price != null) {
                            prices.put(symbol, price);
                        }
                    }
                }
            }
            
            // 更新缓存
            priceCache = new HashMap<>(prices);
            lastPriceFetch = now;
        } catch (Exception e) {
            log.error("批量获取价格失败: {}", e.getMessage());
            // 如果请求失败，返回缓存数据
            if (!priceCache.isEmpty()) {
                log.info("API失败，使用缓存数据");
                prices = new HashMap<>(priceCache);
            }
        }

        // USDT 价格固定为 1
        if (symbols.stream().anyMatch(s -> s.equalsIgnoreCase("USDT"))) {
            prices.put("USDT", BigDecimal.ONE);
        }

        log.info("获取到价格: {}", prices);
        return prices;
    }

    /**
     * 获取K线数据（用于图表）- 使用 Binance API
     */
    public List<KlineData> getKlines(String symbol, String interval, int limit) {
        String upperSymbol = symbol.toUpperCase();
        String cacheKey = upperSymbol + "_" + interval + "_" + limit;
        
        // 检查缓存
        long now = System.currentTimeMillis();
        if (klineCache.containsKey(cacheKey) && klineCacheTime.containsKey(cacheKey)) {
            if (now - klineCacheTime.get(cacheKey) < KLINE_CACHE_DURATION) {
                log.info("使用K线缓存: {}", cacheKey);
                return klineCache.get(cacheKey);
            }
        }
        
        List<KlineData> klines = new ArrayList<>();
        
        // Binance 交易对格式: BTCUSDT, ETHUSDT 等
        String binanceSymbol = upperSymbol + "USDT";
        
        try {
            // Binance K线 API
            String response = binanceClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/klines")
                            .queryParam("symbol", binanceSymbol)
                            .queryParam("interval", interval)
                            .queryParam("limit", limit)
                            .build())
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (response != null) {
                JSONArray dataArray = JSON.parseArray(response);
                
                if (dataArray != null) {
                    for (int i = 0; i < dataArray.size(); i++) {
                        JSONArray item = dataArray.getJSONArray(i);
                        KlineData kline = new KlineData();
                        // Binance K线数据格式:
                        // [0] Open time, [1] Open, [2] High, [3] Low, [4] Close, 
                        // [5] Volume, [6] Close time, ...
                        kline.setOpenTime(item.getLong(0));
                        kline.setOpen(new BigDecimal(item.getString(1)));
                        kline.setHigh(new BigDecimal(item.getString(2)));
                        kline.setLow(new BigDecimal(item.getString(3)));
                        kline.setClose(new BigDecimal(item.getString(4)));
                        kline.setVolume(new BigDecimal(item.getString(5)));
                        kline.setCloseTime(item.getLong(6));
                        klines.add(kline);
                    }
                }
                
                // 更新缓存
                klineCache.put(cacheKey, klines);
                klineCacheTime.put(cacheKey, now);
                log.info("从 Binance 获取 {} K线数据成功，共 {} 条", symbol, klines.size());
            }
        } catch (Exception e) {
            log.error("获取 {} K线数据失败: {}", symbol, e.getMessage());
            // 如果请求失败，尝试返回缓存数据
            if (klineCache.containsKey(cacheKey)) {
                log.info("API失败，使用缓存的K线数据");
                return klineCache.get(cacheKey);
            }
        }

        return klines;
    }

    /**
     * 获取24小时价格变动 - 使用 Binance API
     */
    public Ticker24h get24hTicker(String symbol) {
        String upperSymbol = symbol.toUpperCase();
        String binanceSymbol = upperSymbol + "USDT";
        
        try {
            String response = binanceClient.get()
                    .uri("/ticker/24hr?symbol=" + binanceSymbol)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (response != null) {
                JSONObject json = JSON.parseObject(response);
                Ticker24h ticker = new Ticker24h();
                ticker.setSymbol(upperSymbol);
                ticker.setLastPrice(json.getBigDecimal("lastPrice"));
                ticker.setPriceChange(json.getBigDecimal("priceChange"));
                ticker.setPriceChangePercent(json.getBigDecimal("priceChangePercent"));
                ticker.setHighPrice(json.getBigDecimal("highPrice"));
                ticker.setLowPrice(json.getBigDecimal("lowPrice"));
                ticker.setVolume(json.getBigDecimal("volume"));
                ticker.setQuoteVolume(json.getBigDecimal("quoteVolume"));
                return ticker;
            }
        } catch (Exception e) {
            log.error("获取 {} 24h行情失败: {}", symbol, e.getMessage());
        }
        return null;
    }

    /**
     * 批量获取24小时行情（带缓存）- 使用 Binance API
     */
    public Map<String, Ticker24h> get24hTickers(List<String> symbols) {
        // 检查缓存是否有效
        long now = System.currentTimeMillis();
        if (now - lastTickerFetch < CACHE_DURATION && !tickerCache.isEmpty()) {
            log.info("使用24h行情缓存");
            Map<String, Ticker24h> result = new HashMap<>();
            for (String symbol : symbols) {
                String upper = symbol.toUpperCase();
                if (tickerCache.containsKey(upper)) {
                    result.put(upper, tickerCache.get(upper));
                }
            }
            return result;
        }
        
        Map<String, Ticker24h> tickers = new HashMap<>();
        
        // 构建 Binance 交易对列表
        List<String> binanceSymbols = new ArrayList<>();
        Map<String, String> binanceToSymbol = new HashMap<>();
        
        for (String symbol : symbols) {
            String upperSymbol = symbol.toUpperCase();
            if (!upperSymbol.equals("USDT")) { // USDT 不需要查询
                String binanceSymbol = upperSymbol + "USDT";
                binanceSymbols.add("\"" + binanceSymbol + "\"");
                binanceToSymbol.put(binanceSymbol, upperSymbol);
            }
        }
        
        if (binanceSymbols.isEmpty()) {
            return tickers;
        }
        
        try {
            // Binance 批量获取 ticker
            String symbolsParam = "[" + String.join(",", binanceSymbols) + "]";
            String response = binanceClient.get()
                    .uri("/ticker/24hr?symbols=" + symbolsParam)
                    .retrieve()
                    .bodyToMono(String.class)
                    .block();

            if (response != null) {
                JSONArray dataArray = JSON.parseArray(response);
                for (int i = 0; i < dataArray.size(); i++) {
                    JSONObject json = dataArray.getJSONObject(i);
                    String binanceSymbol = json.getString("symbol");
                    String symbol = binanceToSymbol.get(binanceSymbol);
                    if (symbol != null) {
                        Ticker24h ticker = new Ticker24h();
                        ticker.setSymbol(symbol);
                        ticker.setLastPrice(json.getBigDecimal("lastPrice"));
                        ticker.setPriceChange(json.getBigDecimal("priceChange"));
                        ticker.setPriceChangePercent(json.getBigDecimal("priceChangePercent"));
                        ticker.setHighPrice(json.getBigDecimal("highPrice"));
                        ticker.setLowPrice(json.getBigDecimal("lowPrice"));
                        ticker.setVolume(json.getBigDecimal("volume"));
                        ticker.setQuoteVolume(json.getBigDecimal("quoteVolume"));
                        tickers.put(symbol, ticker);
                    }
                }
            }
            
            // 更新缓存
            tickerCache = new HashMap<>(tickers);
            lastTickerFetch = now;
            log.info("从 Binance 获取24h行情成功: {}", tickers.keySet());
        } catch (Exception e) {
            log.error("批量获取24h行情失败: {}", e.getMessage());
            // 如果请求失败，返回缓存数据
            if (!tickerCache.isEmpty()) {
                log.info("API失败，使用缓存数据");
                tickers = new HashMap<>(tickerCache);
            }
        }

        return tickers;
    }

    @Data
    public static class KlineData {
        private Long openTime;
        private BigDecimal open;
        private BigDecimal high;
        private BigDecimal low;
        private BigDecimal close;
        private BigDecimal volume;
        private Long closeTime;
    }

    @Data
    public static class Ticker24h {
        private String symbol;
        private BigDecimal lastPrice;
        private BigDecimal priceChange;
        private BigDecimal priceChangePercent;
        private BigDecimal highPrice;
        private BigDecimal lowPrice;
        private BigDecimal volume;
        private BigDecimal quoteVolume;
    }
}
