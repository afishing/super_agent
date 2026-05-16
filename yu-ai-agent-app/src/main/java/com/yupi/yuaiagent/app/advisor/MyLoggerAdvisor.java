package com.yupi.yuaiagent.app.advisor;

import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClientRequest;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.client.advisor.api.BaseAdvisor;
import org.springframework.ai.chat.client.advisor.api.CallAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.StreamAdvisorChain;
import org.springframework.ai.chat.client.advisor.api.AdvisorChain;
import reactor.core.publisher.Flux;

/**
 * 自定义日志 Advisor
 * 在请求前后打印日志，记录用户输入、AI 输出和请求耗时
 */
@Slf4j
public class MyLoggerAdvisor implements BaseAdvisor {

    private static final ThreadLocal<Long> START_TIME = new ThreadLocal<>();

    @Override
    public String getName() {
        return "MyLoggerAdvisor";
    }

    @Override
    public int getOrder() {
        return 0;
    }

    @Override
    public ChatClientRequest before(ChatClientRequest request, AdvisorChain chain) {
        log.info("AI 请求: {}", request.prompt().getUserMessage().getText());
        START_TIME.set(System.currentTimeMillis());
        return request;
    }

    @Override
    public ChatClientResponse after(ChatClientResponse response, AdvisorChain chain) {
        Long startTime = START_TIME.get();
        if (startTime != null) {
            long endTime = System.currentTimeMillis();
            log.info("AI 响应: {}", response.chatResponse().getResult().getOutput().getText());
            log.info("请求耗时: {}ms", endTime - startTime);
            START_TIME.remove();
        }
        return response;
    }

    @Override
    public ChatClientResponse adviseCall(ChatClientRequest request, CallAdvisorChain chain) {
        log.info("AI 请求: {}", request.prompt().getUserMessage().getText());
        long startTime = System.currentTimeMillis();
        ChatClientResponse response = chain.nextCall(request);
        long endTime = System.currentTimeMillis();
        log.info("AI 响应: {}", response.chatResponse().getResult().getOutput().getText());
        log.info("请求耗时: {}ms", endTime - startTime);
        return response;
    }

    @Override
    public Flux<ChatClientResponse> adviseStream(ChatClientRequest request, StreamAdvisorChain chain) {
        log.info("AI 流式请求: {}", request.prompt().getUserMessage().getText());
        long startTime = System.currentTimeMillis();
        Flux<ChatClientResponse> responseFlux = chain.nextStream(request);
        return responseFlux.doOnNext(response -> {
            long endTime = System.currentTimeMillis();
            log.info("AI 流式响应耗时: {}ms", endTime - startTime);
        });
    }
}
