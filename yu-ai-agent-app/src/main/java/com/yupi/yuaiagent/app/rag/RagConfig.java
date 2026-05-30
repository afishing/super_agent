package com.yupi.yuaiagent.app.rag;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.TextReader;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;

import java.util.List;

/**
 * RAG 知识库配置类
 * 负责知识文档的加载、切割和向量化存储
 */
@Configuration
@Slf4j
public class RagConfig {

    @Value("${yuai.rag.knowledge-path:classpath:knowledge/}")
    private String knowledgePath;

    /**
     * 知识库初始化 - 文档加载和向量化存储
     * 应用启动时执行一次
     * 通过 yuai.rag.enabled=true 开启
     */
    @Bean
    @ConditionalOnProperty(name = "yuai.rag.enabled", havingValue = "true")
    public CommandLineRunner ragInitializer(VectorStore vectorStore) {
        return args -> {
            log.info("开始初始化 RAG 知识库...");

            try {
                // 1. 读取知识文档
                Resource resource = new ClassPathResource("knowledge/love_knowledge.md");
                TextReader textReader = new TextReader(resource);
                List<Document> documents = textReader.get();

                // 2. 文档切割
                TokenTextSplitter splitter = new TokenTextSplitter(
                    300,   // defaultChunkSize
                    50,    // minChunkSizeChars
                    200,   // minChunkLengthToEmbed
                    10,    // maxNumChunks
                    true   // keepSeparator
                );
                List<Document> splitDocuments = splitter.apply(documents);

                // 3. 向量化存储到 PGVector
                vectorStore.add(splitDocuments);

                log.info("RAG 知识库初始化完成，共加载 {} 个文档片段", splitDocuments.size());
            } catch (Exception e) {
                log.error("RAG 知识库初始化失败", e);
            }
        };
    }
}
