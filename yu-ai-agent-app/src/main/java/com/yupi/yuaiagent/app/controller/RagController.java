package com.yupi.yuaiagent.app.controller;

import com.yupi.yuaiagent.common.model.BaseResponse;
import com.yupi.yuaiagent.common.model.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.stream.Collectors;

/**
 * RAG 知识库管理控制器
 */
@RestController
@RequestMapping("/api/rag")
@Slf4j
@Tag(name = "RAG 知识库管理")
@RequiredArgsConstructor
@ConditionalOnBean(VectorStore.class)
public class RagController {

    private final VectorStore vectorStore;

    @Operation(summary = "添加知识文档")
    @PostMapping("/add")
    public BaseResponse<String> addDocument(@RequestParam String content) {
        Document doc = new Document(content);
        TokenTextSplitter splitter = new TokenTextSplitter();
        List<Document> splitDocs = splitter.apply(List.of(doc));
        vectorStore.add(splitDocs);
        return ResultUtils.success("成功添加 " + splitDocs.size() + " 个文档片段");
    }

    @Operation(summary = "搜索相关知识")
    @GetMapping("/search")
    public BaseResponse<List<String>> searchKnowledge(@RequestParam String query) {
        List<Document> results = vectorStore.similaritySearch(
            SearchRequest.builder()
                .query(query)
                .topK(5)
                .similarityThreshold(0.5)
                .build()
        );
        List<String> contents = results.stream()
            .map(Document::getText)
            .collect(Collectors.toList());
        return ResultUtils.success(contents);
    }
}
