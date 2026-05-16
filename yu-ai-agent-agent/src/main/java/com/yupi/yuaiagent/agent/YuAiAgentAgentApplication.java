package com.yupi.yuaiagent.agent;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Agent 模块启动类
 */
@SpringBootApplication(scanBasePackages = "com.yupi.yuaiagent")
public class YuAiAgentAgentApplication {

    public static void main(String[] args) {
        SpringApplication.run(YuAiAgentAgentApplication.class, args);
    }
}
