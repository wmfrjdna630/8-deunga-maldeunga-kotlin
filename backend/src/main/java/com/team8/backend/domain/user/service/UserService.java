package com.team8.backend.domain.user.service;

import com.team8.backend.domain.user.dto.request.UserMeUpdateRequest;
import com.team8.backend.domain.user.dto.response.TokenPair;
import com.team8.backend.domain.user.dto.response.UserMeResponse;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import com.team8.backend.global.security.CustomUserDetails;
import com.team8.backend.global.security.JwtProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtProvider jwtProvider;
    private final RefreshTokenStore refreshTokenStore;
    private final RefreshTokenHasher refreshTokenHasher;

    @Transactional
    public User join(String email, String password, String nickname, String address) {
        userRepository.findByEmail(email)
                .ifPresent(_ -> {
                    throw new CustomException(ErrorCode.DUPLICATE_EMAIL);
                });
        User user = User.create(email, passwordEncoder.encode(password), nickname, address);
        return userRepository.save(user);
    }

    @Transactional
    public TokenPair login(String email, String password, RefreshTokenMetadata metadata) {
        UsernamePasswordAuthenticationToken authToken =
                new UsernamePasswordAuthenticationToken(email, password);
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(authToken);
        } catch (AuthenticationException e) {
            throw new CustomException(ErrorCode.INVALID_CREDENTIAL);
        }
        String accessToken = jwtProvider.generateToken(authentication);
        String refreshToken = jwtProvider.generateRefreshToken(authentication);
        saveRefreshToken(authentication, refreshToken, metadata);
        return new TokenPair(accessToken, refreshToken);
    }

    @Transactional
    public TokenPair issueTokens(User user, RefreshTokenMetadata metadata) {
        CustomUserDetails userDetails = new CustomUserDetails(user);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                userDetails,
                null,
                userDetails.getAuthorities()
        );
        String accessToken = jwtProvider.generateToken(authentication);
        String refreshToken = jwtProvider.generateRefreshToken(authentication);
        saveRefreshToken(authentication, refreshToken, metadata);
        return new TokenPair(accessToken, refreshToken);
    }

    @Transactional
    public TokenPair refresh(String refreshToken, RefreshTokenMetadata metadata) {
        if (!jwtProvider.validateToken(refreshToken)) {
            throw new CustomException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        String currentJti = jwtProvider.getTokenId(refreshToken);
        String currentTokenHash = refreshTokenHasher.hash(refreshToken);
        Instant now = Instant.now();
        RefreshTokenRecord currentSession = refreshTokenStore.findByJti(currentJti)
                .orElseThrow(() -> new CustomException(ErrorCode.INVALID_REFRESH_TOKEN));

        if (!currentSession.isActive(currentTokenHash, now)) {
            if (currentSession.isReusedOrRevoked()) {
                refreshTokenStore.revokeTokenFamily(currentJti, now);
                throw new CustomException(ErrorCode.REUSED_REFRESH_TOKEN);
            }
            throw new CustomException(ErrorCode.INVALID_REFRESH_TOKEN);
        }

        Authentication authentication = jwtProvider.getAuthentication(refreshToken);
        String newAccessToken = jwtProvider.generateToken(authentication);
        String newRefreshToken = jwtProvider.generateRefreshToken(authentication);
        String newJti = saveRefreshToken(authentication, newRefreshToken, metadata);

        refreshTokenStore.replace(currentJti, newJti, now);
        refreshTokenStore.markUsed(currentJti, now);

        return new TokenPair(newAccessToken, newRefreshToken);
    }

    @Transactional
    public void logout(String refreshToken) {
        if (refreshToken == null || !jwtProvider.validateToken(refreshToken)) {
            return;
        }
        refreshTokenStore.revoke(jwtProvider.getTokenId(refreshToken), Instant.now());
    }

    @Transactional(readOnly = true)
    public User getMe(CustomUserDetails userDetails) {
        return userRepository.findById(userDetails.getUserId())
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));
    }

    @Transactional
    public UserMeResponse updateMyInfo(CustomUserDetails userDetails, UserMeUpdateRequest request) {
        User user = userRepository.findById(userDetails.getUserId())
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));

        user.updateProfile(request.nickname(), request.address());

        return UserMeResponse.from(user);
    }
    // 주문 과정에서 기본 배송지로 저장 시 업데이트 
    @Transactional
    public void updateDefaultAddress(Long userId, String newAddress) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));
        user.updateProfile(user.getNickname(), newAddress);
    }

    private String saveRefreshToken(Authentication authentication, String refreshToken, RefreshTokenMetadata metadata) {
        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        String jti = jwtProvider.getTokenId(refreshToken);
        refreshTokenStore.save(
                principal.getUserId(),
                jti,
                refreshTokenHasher.hash(refreshToken),
                jwtProvider.getExpiration(refreshToken),
                metadata
        );
        return jti;
    }
}
