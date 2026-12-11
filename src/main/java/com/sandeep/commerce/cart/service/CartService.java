package com.sandeep.commerce.cart.service;

import com.sandeep.commerce.cart.domain.CartItem;
import com.sandeep.commerce.cart.domain.CartItemRepository;
import com.sandeep.commerce.cart.dto.CartResponse;
import com.sandeep.commerce.product.domain.ProductRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Every method takes the caller's user id; the controller reads it from the token, never from the request. */
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartItemRepository cartItems;
    private final ProductRepository products;

    @Transactional(readOnly = true)
    public CartResponse getCart(String userId) {
        return CartResponse.of(cartItems.findByUserIdOrderByIdAsc(userId));
    }

    /** Sets (not adds) the quantity of one product, creating the line if needed. */
    @Transactional
    public CartResponse setQuantity(String userId, long productId, int quantity) {
        products.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product " + productId + " not found"));

        cartItems.upsertQuantity(userId, productId, quantity);
        return CartResponse.of(cartItems.findByUserIdOrderByIdAsc(userId));

    }

    @Transactional
    public CartResponse removeItem(String userId, long productId) {
        cartItems.deleteByUserIdAndProductId(userId, productId);
        return CartResponse.of(cartItems.findByUserIdOrderByIdAsc(userId));
    }

    @Transactional
    public void clear(String userId) {
        cartItems.deleteByUserId(userId);
    }
}
