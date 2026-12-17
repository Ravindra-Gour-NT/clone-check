package com.nucleusteq.isms.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
@EnableCaching
public class CacheConfig {

    public static final String CACHE_CONTROLS = "controls";
    public static final String CACHE_CONTROL = "control";
    public static final String CACHE_POLICIES = "policies";
    public static final String CACHE_POLICY = "policy";
    public static final String CACHE_CRITERIA = "criteria";
    public static final String CACHE_CRITERION = "criterion";
    public static final String CACHE_LOCATION_CATALOG = "locationCatalog";
    public static final String CACHE_LOCATION_CITIES = "locationCities";

    private static final int TTL_MINUTES = 5;

    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(
                CACHE_CONTROLS, CACHE_CONTROL,
                CACHE_POLICIES, CACHE_POLICY,
                CACHE_CRITERIA, CACHE_CRITERION,
                CACHE_LOCATION_CATALOG, CACHE_LOCATION_CITIES
        );
        manager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(TTL_MINUTES, TimeUnit.MINUTES)
                .maximumSize(500));
        return manager;
    }
}
