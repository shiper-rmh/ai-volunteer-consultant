package com.itheima.consultant.controller;

import com.itheima.consultant.aiservice.ConsultantService;
import com.itheima.consultant.dto.ChatRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;

@RestController
public class ChatController {
    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ConsultantService consultantService;
    private final int maxMessageLength;

    public ChatController(ConsultantService consultantService,
                          @Value("${app.chat.max-message-length:4000}") int maxMessageLength) {
        this.consultantService = consultantService;
        this.maxMessageLength = maxMessageLength;
    }

    @PostMapping(value = "/chat", consumes = MediaType.APPLICATION_JSON_VALUE, produces = "text/plain;charset=UTF-8")
    public Flux<String> chat(@RequestBody ChatRequest request) {
        if (request == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请求体不能为空");
        }
        return streamChat(request.getMemoryId(), request.getMessage());
    }

    @GetMapping(value = "/chat", produces = "text/plain;charset=UTF-8")
    public Flux<String> chatByQuery(@RequestParam String memoryId, @RequestParam String message) {
        return streamChat(memoryId, message);
    }

    private Flux<String> streamChat(String memoryId, String message) {
        String normalizedMemoryId = requireText(memoryId, "memoryId");
        String normalizedMessage = requireText(message, "message");
        if (normalizedMessage.length() > maxMessageLength) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "message长度不能超过" + maxMessageLength);
        }

        return consultantService.chat(normalizedMemoryId, normalizedMessage)
                .onErrorResume(error -> {
                    log.warn("Chat request failed", error);
                    return Flux.just("抱歉，AI服务暂时不可用，请稍后再试。");
                });
    }

    private String requireText(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, fieldName + "不能为空");
        }
        return value.trim();
    }
}
