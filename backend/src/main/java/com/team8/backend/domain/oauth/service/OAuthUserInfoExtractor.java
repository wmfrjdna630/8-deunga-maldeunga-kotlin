package com.team8.backend.domain.oauth.service;

import com.team8.backend.domain.oauth.dto.OAuthUserInfo;
import com.team8.backend.domain.oauth.entity.OAuthProvider;
import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class OAuthUserInfoExtractor {

    public OAuthUserInfo extract(String registrationId, OAuth2User principal) {
        OAuthProvider provider = OAuthProvider.from(registrationId);
        Map<String, Object> attributes = principal.getAttributes();

        return switch (provider) {
            case GOOGLE -> google(attributes);
            case NAVER -> naver(attributes);
        };
    }

    private OAuthUserInfo google(Map<String, Object> attributes) {
        String oauthId = string(attributes.get("sub"));
        if (oauthId == null) {
            throw new CustomException(ErrorCode.OAUTH_PROFILE_FETCH_FAILED);
        }
        return new OAuthUserInfo(
                OAuthProvider.GOOGLE,
                oauthId,
                string(attributes.get("email"))
        );
    }

    @SuppressWarnings("unchecked")
    private OAuthUserInfo naver(Map<String, Object> attributes) {
        Object responseObject = attributes.get("response");
        if (!(responseObject instanceof Map<?, ?> response)) {
            throw new CustomException(ErrorCode.OAUTH_PROFILE_FETCH_FAILED);
        }
        String oauthId = string(((Map<String, Object>) response).get("id"));
        if (oauthId == null) {
            throw new CustomException(ErrorCode.OAUTH_PROFILE_FETCH_FAILED);
        }
        return new OAuthUserInfo(
                OAuthProvider.NAVER,
                oauthId,
                string(((Map<String, Object>) response).get("email"))
        );
    }

    private String string(Object value) {
        if (value == null) {
            return null;
        }
        String stringValue = String.valueOf(value);
        return stringValue.isBlank() ? null : stringValue;
    }
}
