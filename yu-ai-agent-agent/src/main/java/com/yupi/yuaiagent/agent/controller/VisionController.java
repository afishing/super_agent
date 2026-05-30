package com.yupi.yuaiagent.agent.controller;

import com.yupi.yuaiagent.common.model.BaseResponse;
import com.yupi.yuaiagent.common.model.ResultUtils;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.content.Media;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import reactor.core.publisher.Flux;

import java.io.IOException;
import java.util.Map;

/**
 * 图像识别智能体 API 控制器
 * <p>
 * 使用智谱 glm-4v-flash 模型识别图片内容。
 */
@RestController
@RequestMapping("/api/vision")
@Tag(name = "AI 图像识别智能体")
@Slf4j
public class VisionController {

    private final ChatClient visionChatClient;

    private static final String VISION_SYSTEM_PROMPT = """
            你是一个专业的图像识别 AI 助手。请仔细观察用户上传的图片，尽可能详细地描述图片内容。

            回复要求：
            1. 先概括图片的整体场景和主题
            2. 描述图片中的关键元素（人物、物体、文字、颜色、布局等）
            3. 如果图片中有文字，请完整转录
            4. 如有需要，给出你对图片含义或背景的理解
            5. 用中文回复，条理清晰
            """;

    public VisionController(ChatModel chatModel) {
        this.visionChatClient = ChatClient.builder(chatModel)
                .defaultSystem(VISION_SYSTEM_PROMPT)
                .build();
    }

    /**
     * 上传图片并识别内容（同步）
     */
    @PostMapping(value = "/analyze", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "上传图片识别内容")
    public BaseResponse<Map<String, String>> analyzeImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "question", defaultValue = "请描述这张图片的内容") String question) throws IOException {

        log.info("Analyzing image: {}, size: {}KB, question: {}",
                file.getOriginalFilename(), file.getSize() / 1024, question);

        var mimeType = MimeTypeUtils.parseMimeType(
                file.getContentType() != null ? file.getContentType() : "image/jpeg");
        Media imageMedia = new Media(mimeType, file.getResource());

        String response = visionChatClient.prompt()
                .user(userSpec -> userSpec
                        .text(question)
                        .media(imageMedia))
                .call()
                .content();

        return ResultUtils.success(Map.of(
                "result", response != null ? response : "无法识别图片内容",
                "filename", file.getOriginalFilename() != null ? file.getOriginalFilename() : "unknown"
        ));
    }

    /**
     * 上传图片并流式识别内容（SSE）
     */
    @PostMapping(value = "/analyze/stream", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.TEXT_EVENT_STREAM_VALUE + ";charset=UTF-8")
    @Operation(summary = "流式识别图片内容")
    public Flux<ServerSentEvent<String>> analyzeImageStream(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "question", defaultValue = "请描述这张图片的内容") String question) throws IOException {

        log.info("Streaming analyze image: {}, size: {}KB, question: {}",
                file.getOriginalFilename(), file.getSize() / 1024, question);

        var mimeType = MimeTypeUtils.parseMimeType(
                file.getContentType() != null ? file.getContentType() : "image/jpeg");
        Media imageMedia = new Media(mimeType, file.getResource());

        Flux<String> contentFlux = visionChatClient.prompt()
                .user(userSpec -> userSpec
                        .text(question)
                        .media(imageMedia))
                .stream()
                .content();

        return contentFlux
                .filter(content -> content != null && !content.isEmpty())
                .map(content -> ServerSentEvent.<String>builder().data(content).build());
    }
}
