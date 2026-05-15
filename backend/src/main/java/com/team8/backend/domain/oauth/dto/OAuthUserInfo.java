package com.team8.backend.domain.oauth.dto;

import com.team8.backend.domain.oauth.entity.OAuthProvider;

public record OAuthUserInfo(
        OAuthProvider provider,
        String oauthId,
        String email
) {}
