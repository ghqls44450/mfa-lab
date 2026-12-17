package com.mfalab.auth;

import com.mfalab.common.BusinessException;
import com.mfalab.common.ErrorCode;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.Locale;
import java.util.Optional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtProvider jwtProvider;
    private final RefreshTokenService refreshTokenService;
    private final Clock clock;
    private final String dummyHash;

    public AuthService(UserRepository userRepository,
                       PasswordEncoder passwordEncoder,
                       JwtProvider jwtProvider,
                       RefreshTokenService refreshTokenService,
                       Clock clock) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtProvider = jwtProvider;
        this.refreshTokenService = refreshTokenService;
        this.clock = clock;
        this.dummyHash = passwordEncoder.encode("dummy-password-for-timing");
    }

    public record Session(String accessToken, String refreshToken) {
    }

    @Transactional
    public void signup(String email, String password) {
        String normalized = normalize(email);
        if (userRepository.existsByEmail(normalized)) {
            throw new BusinessException(ErrorCode.AUTH_EMAIL_TAKEN);
        }
        userRepository.save(new User(normalized, passwordEncoder.encode(password), clock.instant()));
    }

    @Transactional
    public Session login(String email, String password) {
        Optional<User> user = userRepository.findByEmail(normalize(email));
        // 없는 이메일도 BCrypt 비교를 한 번 해서 응답 시간으로 가입 여부가 드러나지 않게 한다
        String hash = user.map(User::getPasswordHash).orElse(dummyHash);
        boolean matches = passwordEncoder.matches(password, hash);
        if (user.isEmpty() || !matches) {
            throw new BusinessException(ErrorCode.AUTH_INVALID_CREDENTIALS);
        }
        return startSession(user.get().getId());
    }

    @Transactional(noRollbackFor = BusinessException.class)
    public Session refresh(String rawRefreshToken) {
        RefreshTokenService.Issued next = refreshTokenService.rotate(rawRefreshToken);
        return new Session(jwtProvider.issueAccessToken(next.userId()), next.rawToken());
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken != null) {
            refreshTokenService.revokeFamilyOf(rawRefreshToken);
        }
    }

    private Session startSession(Long userId) {
        RefreshTokenService.Issued refresh = refreshTokenService.issue(userId);
        return new Session(jwtProvider.issueAccessToken(userId), refresh.rawToken());
    }

    private String normalize(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
