package com.team8.backend.domain.oauth.service;

import com.team8.backend.domain.oauth.dto.OAuthUserInfo;
import com.team8.backend.domain.oauth.entity.OAuthAccount;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository;
import com.team8.backend.domain.user.dto.response.TokenPair;
import com.team8.backend.domain.user.entity.User;
import com.team8.backend.domain.user.repository.UserRepository;
import com.team8.backend.domain.user.service.RefreshTokenMetadata;
import com.team8.backend.domain.user.service.UserService;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OAuthService {

    private final OAuthAccountRepository oauthAccountRepository;
    private final UserRepository userRepository;
    private final UserService userService;
    private final PasswordEncoder passwordEncoder;

    @Transactional
    public TokenPair loginOrCreate(OAuthUserInfo userInfo, RefreshTokenMetadata metadata) {
        return oauthAccountRepository.findByProviderAndOauthId(userInfo.provider(), userInfo.oauthId())
                .map(account -> userService.issueTokens(account.getUser(), metadata))
                .orElseGet(() -> createUserAndLogin(userInfo, metadata));
    }

    @Transactional
    public void link(OAuthUserInfo userInfo, Long userId) {
        OAuthProvider provider = userInfo.provider();
        oauthAccountRepository.findByProviderAndOauthId(provider, userInfo.oauthId())
                .ifPresent(_ -> {
                    throw new CustomException(ErrorCode.OAUTH_ACCOUNT_ALREADY_LINKED);
                });

        if (oauthAccountRepository.existsByUser_UserIdAndProvider(userId, provider)) {
            throw new CustomException(ErrorCode.OAUTH_ACCOUNT_ALREADY_LINKED);
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new CustomException(ErrorCode.USER_NOT_FOUND));
        oauthAccountRepository.save(OAuthAccount.link(
                provider,
                userInfo.oauthId(),
                userInfo.email(),
                user
        ));
    }

    private TokenPair createUserAndLogin(OAuthUserInfo userInfo, RefreshTokenMetadata metadata) {
        if (userInfo.email() != null && userRepository.existsByEmail(userInfo.email())) {
            throw new CustomException(ErrorCode.OAUTH_EMAIL_CONFLICT);
        }

        String email = userInfo.email() != null
                ? userInfo.email()
                : placeholderEmail(userInfo.provider(), userInfo.oauthId());
        User user = User.createOAuth(
                email,
                passwordEncoder.encode(UUID.randomUUID().toString()),
                autoNickname()
        );
        User savedUser = userRepository.save(user);
        oauthAccountRepository.save(OAuthAccount.link(
                userInfo.provider(),
                userInfo.oauthId(),
                userInfo.email(),
                savedUser
        ));

        return userService.issueTokens(savedUser, metadata);
    }

    private String autoNickname() {
        return "사용자_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private String placeholderEmail(OAuthProvider provider, String oauthId) {
        String sanitizedOauthId = oauthId.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        return provider.pathName() + "_" + sanitizedOauthId + "@oauth.local";
    }
}
