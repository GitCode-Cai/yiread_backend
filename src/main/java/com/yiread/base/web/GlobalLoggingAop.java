package com.yiread.base.web;

import com.yiread.base.err.ErrCodes;
import com.yiread.base.err.ShowErrMsgToUser;
import com.yiread.base.err.YiReadException;
import com.yiread.base.result.Result;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Arrays;
import java.util.concurrent.ExecutionException;

@Aspect
@Component
@Slf4j(topic = "trace")
public class GlobalLoggingAop {

    @Around("@annotation(org.springframework.web.bind.annotation.PostMapping) ||" +
            "@annotation(org.springframework.web.bind.annotation.GetMapping) || " +
            "@annotation(org.springframework.web.bind.annotation.RequestMapping)")
    public Object logRequest(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTs = System.currentTimeMillis();
        String userId = RequestInfo.getUserIdOrNull();
        String path = RequestInfo.getPath();

        MDC.put("userId", userId);

        Object[] args = joinPoint.getArgs();
        Object result = null;
        Throwable e = null;
        try {
            result = joinPoint.proceed();
            return result;
        } catch (YiReadException ex) {
            e = ex;
            result = ex.getErrCode().showErrMsgToUser() == ShowErrMsgToUser.YES
                    ? Result.fail(ex.getErrCode(), ex.getMessage())
                    : Result.fail(ex.getErrCode(), "系统繁忙，请稍后再试");
            return result;
        } catch (Throwable ex) {
            e = ex;
            result = Result.fail(ErrCodes.UNKNOWN);
            return result;
        } finally {
            String argsStr = switch (args.length) {
                case 0 -> "{}";
                case 1 -> String.valueOf(args[0]);
                default -> Arrays.toString(args);
            };
            String statusStr = e != null ? "ERROR" : switch (result) {
                case null -> "NULL";
                case Result<?> r when r.isSuccess() -> "OK";
                case Result<?> r -> r.getErrCode();
                case SseEmitter ignored -> "SSE";
                default -> "UNKNOWN";
            };
            long rt = System.currentTimeMillis() - startTs;

            if (e == null) {
                log.info("{} ({}ms) {} {}", statusStr, rt, path, argsStr);
            } else {
                log.info("{} ({}ms) {} {}", statusStr, rt, path, argsStr, e);
            }

            MDC.clear();
        }
    }
}
