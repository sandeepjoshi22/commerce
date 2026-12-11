package com.sandeep.commerce.order.api;

import com.sandeep.commerce.order.dto.OrderResponse;
import com.sandeep.commerce.order.service.OrderService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** Places an order from the caller's cart. No request body: the cart is the input, the token's {@code sub} the owner. */
@RestController
@RequestMapping("/orders")
@RequiredArgsConstructor
class OrderController {

    private final OrderService orderService;

    @PostMapping
    ResponseEntity<OrderResponse> place(@AuthenticationPrincipal Jwt jwt) {
        var order = orderService.placeOrder(jwt.getSubject());
        return ResponseEntity.created(URI.create("/orders/" + order.id())).body(order);
    }
}
