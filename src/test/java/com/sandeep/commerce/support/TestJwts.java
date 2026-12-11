package com.sandeep.commerce.support;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

/** Fake Keycloak access tokens for MockMvc: no Keycloak needed in tests. */
public final class TestJwts {

    private TestJwts() {
    }

    public static JwtRequestPostProcessor user(String sub) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_USER"));
    }

    public static JwtRequestPostProcessor admin() {
        return jwt().jwt(j -> j.subject("admin-id")).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
