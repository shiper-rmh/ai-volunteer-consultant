package com.itheima.consultant.repository;

import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.ChatMessageDeserializer;
import dev.langchain4j.data.message.ChatMessageSerializer;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;

@Repository
public class RedisChatMemoryStore implements ChatMemoryStore {
    private final StringRedisTemplate redisTemplate;
    private final Duration ttl;

    public RedisChatMemoryStore(StringRedisTemplate redisTemplate,
                                @Value("${app.chat-memory.ttl-hours:24}") long ttlHours) {
        this.redisTemplate = redisTemplate;
        this.ttl = Duration.ofHours(Math.max(1, ttlHours));
    }

    @Override
    public List<ChatMessage> getMessages(Object memoryId) {
        String key = resolveKey(memoryId);
        if (!StringUtils.hasText(key)) {
            return List.of();
        }

        String json = redisTemplate.opsForValue().get(key);
        if (!StringUtils.hasText(json)) {
            return List.of();
        }

        return ChatMessageDeserializer.messagesFromJson(json);
    }

    @Override
    public void updateMessages(Object memoryId, List<ChatMessage> messages) {
        String key = resolveKey(memoryId);
        if (!StringUtils.hasText(key)) {
            return;
        }
        if (messages == null || messages.isEmpty()) {
            redisTemplate.delete(key);
            return;
        }

        String json = ChatMessageSerializer.messagesToJson(messages);
        redisTemplate.opsForValue().set(key, json, ttl);
    }

    @Override
    public void deleteMessages(Object memoryId) {
        String key = resolveKey(memoryId);
        if (StringUtils.hasText(key)) {
            redisTemplate.delete(key);
        }
    }

    private String resolveKey(Object memoryId) {
        return memoryId == null ? null : memoryId.toString();
    }
}
