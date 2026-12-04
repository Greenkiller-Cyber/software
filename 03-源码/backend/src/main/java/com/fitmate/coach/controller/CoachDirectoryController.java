package com.fitmate.coach.controller;

import com.fitmate.coach.application.AuthorizationService;
import com.fitmate.coach.application.dto.CoachOptionVO;
import com.fitmate.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 教练名录（所有已登录用户可读）。
 *
 * <p>只有"选谁来当我的教练"需要看这份列表，所以单独一个控制器挂在 `/api/v1/coaches`，
 * 而不是塞进 `/api/v1/coach/**`（后者是教练本人的业务接口）。
 */
@RestController
@RequestMapping("/api/v1/coaches")
public class CoachDirectoryController {

    private final AuthorizationService authorizationService;

    public CoachDirectoryController(AuthorizationService authorizationService) {
        this.authorizationService = authorizationService;
    }

    /**
     * 已通过资质审核的教练列表。
     */
    @GetMapping
    public Result<List<CoachOptionVO>> list() {
        return Result.ok(authorizationService.availableCoaches().stream()
                .map(CoachOptionVO::from)
                .toList());
    }
}