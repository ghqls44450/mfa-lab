package com.mfalab.auth;

import com.mfalab.auth.AuthDtos.MeResponse;
import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import com.mfalab.security.AuthUser;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    private final UserRepository userRepository;

    public MeController(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @GetMapping
    public MeResponse me(@AuthenticationPrincipal AuthUser authUser) {
        User user = userRepository.findById(authUser.id())
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_REQUIRED));
        return new MeResponse(user.getId(), user.getEmail(), user.isMfaEnabled());
    }
}
