package com.sandeep.commerce.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Lab 06 probe endpoints: {@code /me} for any authenticated user, {@code /admin/ping} for ROLE_ADMIN. */
@RestController
class ProbeController {

    @GetMapping("/me")
    Map<String, Object> me(Authentication authentication) {
        return Map.of(
                "name", authentication.getName(),
                "authorities", authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList());
    }

    @GetMapping("/admin/ping")
    Map<String, String> adminPing() {
        return Map.of("pong", "admin");
    }
}
