package com.yiread.biz.user.web;

import com.yiread.biz.user.biz.UserManager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "user", description = "用户与登录接口")
public class WxCallbackController {
    @Resource
    private UserManager userManager;

    @GetMapping("/wxlogin_callback")
    @Operation(summary = "微信登录回调", description = "微信登录成功后的回调接口")
    public void wxLoginCallback(
            @Parameter(description = "微信回调code") @RequestParam String code,
            @Parameter(description = "微信回调state") @RequestParam String state,
            HttpServletResponse resp
    ) {
        this.userManager.handleWxLoginCallback(code, state);
    }
}
