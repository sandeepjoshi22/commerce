package com.sandeep.commerce.cart.api;

import com.sandeep.commerce.cart.dto.CartResponse;
import com.sandeep.commerce.cart.dto.SetQuantityRequest;
import com.sandeep.commerce.cart.service.CartService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The caller's own cart. The owner is the token's {@code sub}; no endpoint takes a user id. */
@RestController
@RequestMapping("/cart")
@RequiredArgsConstructor
class CartController {

    private final CartService cartService;

    @GetMapping
    CartResponse get(@AuthenticationPrincipal Jwt jwt) {
        return cartService.getCart(jwt.getSubject());
    }

    @PutMapping("/items/{productId}")
    CartResponse setQuantity(@AuthenticationPrincipal Jwt jwt, @PathVariable long productId,
                             @RequestBody SetQuantityRequest request) {
        return cartService.setQuantity(jwt.getSubject(), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    ResponseEntity<Void> removeItem(@AuthenticationPrincipal Jwt jwt, @PathVariable long productId) {
        cartService.removeItem(jwt.getSubject(), productId);
        return ResponseEntity.noContent().build();
    }
}
