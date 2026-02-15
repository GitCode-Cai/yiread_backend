package com.yiread.base.web;

import com.yiread.base.err.ErrCode;
import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.ShowErrMsgToUser;
import com.yiread.base.err.YiReadException;
import com.yiread.base.result.Result;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.util.stream.Collectors;

@RestControllerAdvice
@Slf4j(topic = "trace")
public class GlobalExceptionHandler {

    @ExceptionHandler({
            HttpMediaTypeNotSupportedException.class,
            HttpRequestMethodNotSupportedException.class,
            HttpMessageNotReadableException.class})
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public void handle400(HttpServletRequest req, Exception ex) {
        log.info("400 (0ms) {} {}", req.getRequestURI(), ex.getClass().getSimpleName());
    }

    @ExceptionHandler(NoResourceFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public void handle404(HttpServletRequest req) {
        log.info("404 (0ms) {}", req.getRequestURI());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleException(MethodArgumentNotValidException ex) {
        String errMsg = ex.getFieldErrors().stream()
                .map(e -> e.getField() + ":" + e.getCode())
                .collect(Collectors.joining("; "));
        return this.buildErrorResult(ErrCodes.ILLEGAL_ARGUMENT, errMsg);
    }

    private Result<Void> buildErrorResult(ErrCode errCode, String errMsg) {
        if (errCode.showErrMsgToUser() == ShowErrMsgToUser.YES) {
            return Result.fail(errCode.name(), errMsg);
        } else {
            return Result.fail(errCode.name(), "系统繁忙，请稍后再试");
        }
    }

    @ExceptionHandler
    public Result<Void> handleException(HttpServletRequest req, Throwable ex) {
        log.info("500 (0ms) {} {}", req.getRequestURI(), ex.getClass().getSimpleName());
        return Result.fail(ErrCodes.UNKNOWN);
    }
}
