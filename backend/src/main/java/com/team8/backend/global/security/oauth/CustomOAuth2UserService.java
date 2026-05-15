package com.team8.backend.global.security.oauth;

import com.team8.backend.domain.oauth.dto.OAuthUserInfo;
import com.team8.backend.domain.oauth.repository.OAuthAccountRepository;
import com.team8.backend.domain.oauth.service.OAuthUserInfoExtractor;
import com.team8.backend.domain.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CustomOAuth2UserService implements OAuth2UserService<OAuth2UserRequest, OAuth2User> {

    private final OAuthUserInfoExtractor oauthUserInfoExtractor;
    private final OAuthAccountRepository oauthAccountRepository;
    private final UserRepository userRepository;
    private final DefaultOAuth2UserService delegate = new DefaultOAuth2UserService();
    private final OidcUserService oidcDelegate = new OidcUserService();

    @Override
    @Transactional(readOnly = true)
    public OAuth2User loadUser(OAuth2UserRequest userRequest) throws OAuth2AuthenticationException {
        OAuth2User user = delegate.loadUser(userRequest);
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        return resolve(registrationId, user);
    }

    @Transactional(readOnly = true)
    public OidcUser loadOidcUser(OidcUserRequest userRequest) throws OAuth2AuthenticationException {
        OidcUser user = oidcDelegate.loadUser(userRequest);
        String registrationId = userRequest.getClientRegistration().getRegistrationId();
        OAuthUserInfo userInfo = userInfo(registrationId, user);
        return new CustomOidcUser(user, userInfo, status(userInfo));
    }

    @Transactional(readOnly = true)
    public CustomOAuth2User resolve(String registrationId, OAuth2User user) {
        OAuthUserInfo userInfo = userInfo(registrationId, user);
        return new CustomOAuth2User(user, userInfo, status(userInfo));
    }

    private OAuthUserInfo userInfo(String registrationId, OAuth2User user) {
        return oauthUserInfoExtractor.extract(registrationId, user);
    }

    private OAuthLoginStatus status(OAuthUserInfo userInfo) {
        if (oauthAccountRepository.findByProviderAndOauthId(userInfo.provider(), userInfo.oauthId()).isPresent()) {
            return OAuthLoginStatus.READY;
        }
        if (userInfo.email() != null && userRepository.existsByEmail(userInfo.email())) {
            return OAuthLoginStatus.EMAIL_CONFLICT;
        }
        return OAuthLoginStatus.READY;
    }
}
