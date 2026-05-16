package com.yupi.yuaiagent.agent.config;

import com.yupi.yuaiagent.common.model.BaseResponse;
import com.yupi.yuaiagent.common.model.ResultUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器
 */
@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(RuntimeException.class)
    public BaseResponse<?> handleRuntimeException(RuntimeException e) {
        log.error("Runtime exception: ", e);
        return ResultUtils.error(500, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public BaseResponse<?> handleException(Exception e) {
        log.error("System exception: ", e);
        return ResultUtils.error(500, "系统内部错误");
    }
}
