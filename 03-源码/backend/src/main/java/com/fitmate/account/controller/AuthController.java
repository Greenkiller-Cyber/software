package com.fitmate.account.controller;

import com.fitmate.account.application.AuthResult;
import com.fitmate.account.application.AuthService;
import com.fitmate.account.application.LoginCommand;
import com.fitmate.account.application.RegisterCommand;
import com.fitmate.account.controller.dto.LoginRequest;
import com.fitmate.account.controller.dto.MeVO;
import com.fitmate.account.controller.dto.RegisterRequest;
import com.fitmate.common.Result;
import com.fitmate.common.security.RequestContext;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证接口。login / register 在拦截器白名单内，me 需要令牌。
 */
@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public Result<AuthResult> login(@Valid @RequestBody LoginRequest request,
                                    HttpServletRequest servletRequest) {
        return Result.ok(authService.login(
                new LoginCommand(request.phone(), request.password()),
                com.fitmate.common.security.ClientIp.of(servletRequest)));
    }

    @PostMapping("/register")
    public Result<AuthResult> register(@Valid @RequestBody RegisterRequest request) {
        return Result.ok(authService.register(
                new RegisterCommand(request.phone(), request.password(), request.nickname())));
    }

    @GetMapping("/me")
    public Result<MeVO> me() {
        return Result.ok(MeVO.of(authService.requireUser(RequestContext.currentUserId())));
    }
}