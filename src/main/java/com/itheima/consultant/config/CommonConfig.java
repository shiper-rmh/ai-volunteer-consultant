package com.itheima.consultant.config;

import dev.langchain4j.community.store.embedding.redis.RedisEmbeddingStore;
import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.DocumentSplitter;
import dev.langchain4j.data.document.loader.ClassPathDocumentLoader;
import dev.langchain4j.data.document.parser.apache.pdfbox.ApachePdfBoxDocumentParser;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.memory.ChatMemory;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.rag.content.retriever.ContentRetriever;
import dev.langchain4j.rag.content.retriever.EmbeddingStoreContentRetriever;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.memory.chat.ChatMemoryStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class CommonConfig {
    private final ChatMemoryStore redisChatMemoryStore;
    private final EmbeddingModel embeddingModel;
    private final RedisEmbeddingStore redisEmbeddingStore;
    private final int maxMessages;
    private final boolean ingestOnStartup;
    private final double ragMinScore;
    private final int ragMaxResults;

    public CommonConfig(ChatMemoryStore redisChatMemoryStore,
                        EmbeddingModel embeddingModel,
                        RedisEmbeddingStore redisEmbeddingStore,
                        @Value("${app.chat-memory.max-messages:20}") int maxMessages,
                        @Value("${app.rag.ingest-on-startup:false}") boolean ingestOnStartup,
                        @Value("${app.rag.min-score:0.5}") double ragMinScore,
                        @Value("${app.rag.max-results:3}") int ragMaxResults) {
        this.redisChatMemoryStore = redisChatMemoryStore;
        this.embeddingModel = embeddingModel;
        this.redisEmbeddingStore = redisEmbeddingStore;
        this.maxMessages = maxMessages;
        this.ingestOnStartup = ingestOnStartup;
        this.ragMinScore = ragMinScore;
        this.ragMaxResults = ragMaxResults;
    }

    @Bean
    public ChatMemoryProvider chatMemoryProvider() {
        return new ChatMemoryProvider() {
            @Override
            public ChatMemory get(Object memoryId) {
                return MessageWindowChatMemory.builder()
                        .id(memoryId)
                        .maxMessages(maxMessages)
                        .chatMemoryStore(redisChatMemoryStore)
                        .build();
            }
        };
    }

    @Bean
    public EmbeddingStore<TextSegment> store() {
        if (!ingestOnStartup) {
            return redisEmbeddingStore;
        }

        List<Document> documents = ClassPathDocumentLoader.loadDocuments("content", new ApachePdfBoxDocumentParser());
        DocumentSplitter splitter = DocumentSplitters.recursive(500, 100);
        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .embeddingStore(redisEmbeddingStore)
                .documentSplitter(splitter)
                .embeddingModel(embeddingModel)
                .build();

        ingestor.ingest(documents);
        return redisEmbeddingStore;
    }

    @Bean
    public ContentRetriever contentRetriever(EmbeddingStore<TextSegment> store) {
        return EmbeddingStoreContentRetriever.builder()
                .embeddingStore(store)
                .minScore(ragMinScore)
                .maxResults(ragMaxResults)
                .embeddingModel(embeddingModel)
                .build();
    }
}
