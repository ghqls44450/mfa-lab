package com.mfalab.mfa;

import com.mfalab.mfa.MfaDtos.EnrollConfirmRequest;
import com.mfalab.mfa.MfaDtos.EnrollConfirmResponse;
import com.mfalab.mfa.MfaDtos.EnrollStartResponse;
import com.mfalab.security.AuthUser;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/mfa")
public class MfaController {

    private final MfaEnrollService enrollService;

    public MfaController(MfaEnrollService enrollService) {
        this.enrollService = enrollService;
    }

    @PostMapping("/enroll/start")
    public ResponseEntity<EnrollStartResponse> startEnroll(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(enrollService.start(authUser.id()));
    }

    @PostMapping("/enroll/confirm")
    public ResponseEntity<EnrollConfirmResponse> confirmEnroll(@AuthenticationPrincipal AuthUser authUser,
                                                               @Valid @RequestBody EnrollConfirmRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(new EnrollConfirmResponse(enrollService.confirm(authUser.id(), request.code())));
    }
}
