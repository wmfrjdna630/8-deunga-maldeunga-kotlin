package com.team8.backend.domain.oauth.entity;

import com.team8.backend.global.exception.CustomException;
import com.team8.backend.global.exception.ErrorCode;

import java.util.Arrays;

public enum OAuthProvider {
    GOOGLE,
    NAVER;

    public static OAuthProvider from(String value) {
        return Arrays.stream(values())
                .filter(provider -> provider.name().equalsIgnoreCase(value))
                .findFirst()
                .orElseThrow(() -> new CustomException(ErrorCode.UNSUPPORTED_OAUTH_PROVIDER));
    }

    public String pathName() {
        return name().toLowerCase();
    }
}
