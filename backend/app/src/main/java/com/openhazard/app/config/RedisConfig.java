package com.openhazard.app.config;

import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.openhazard.app.dto.LocationOverviewListResponse;
import com.openhazard.app.dto.SafetyAdvisoryDTO;

import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.cache.RedisCacheManager;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.serializer.Jackson2JsonRedisSerializer;
import org.springframework.data.redis.serializer.RedisSerializationContext;
import org.springframework.data.redis.serializer.StringRedisSerializer;

import java.time.Duration;


@Configuration
@EnableCaching
public class RedisConfig {

    @Bean
    public RedisCacheManager cacheManager(
            RedisConnectionFactory connectionFactory) {

        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        objectMapper.disable(
                SerializationFeature.WRITE_DATES_AS_TIMESTAMPS
        );

        RedisCacheConfiguration defaultConfig =
                RedisCacheConfiguration.defaultCacheConfig()
                        .entryTtl(Duration.ofMinutes(15))
                        .disableCachingNullValues()
                        .serializeKeysWith(
                                RedisSerializationContext.SerializationPair
                                        .fromSerializer(new StringRedisSerializer())
                        );

        Jackson2JsonRedisSerializer<LocationOverviewListResponse>
                overviewSerializer =
                new Jackson2JsonRedisSerializer<>(
                        objectMapper,
                        LocationOverviewListResponse.class
                );

        Jackson2JsonRedisSerializer<SafetyAdvisoryDTO>
                advisorySerializer =
                new Jackson2JsonRedisSerializer<>(
                        objectMapper,
                        SafetyAdvisoryDTO.class
                );

        RedisCacheConfiguration overviewConfig =
                defaultConfig.serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(overviewSerializer)
                );

        RedisCacheConfiguration advisoryConfig =
                defaultConfig.serializeValuesWith(
                        RedisSerializationContext.SerializationPair
                                .fromSerializer(advisorySerializer)
                );

        return RedisCacheManager.builder(connectionFactory)
                .cacheDefaults(defaultConfig)
                .withCacheConfiguration(
                        "locations-overview",
                        overviewConfig
                )
                .withCacheConfiguration(
                        "safety-advisories",
                        advisoryConfig
                )
                .build();
    }
}