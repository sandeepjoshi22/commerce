package com.sandeep.commerce.cart.service;

import com.sandeep.commerce.cart.domain.CartItemRepository;
import com.sandeep.commerce.cart.domain.CartRepository;
import com.sandeep.commerce.cart.dto.CartResponse;
import com.sandeep.commerce.product.domain.ProductRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Every method takes the owner's {@code sub}; the controller reads it from the token, never from the request. */
@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;

    /** Empty cart, not 404, when the user has never written to it. */
    @Transactional(readOnly = true)
    public CartResponse getCart(String ownerSub) {
        return load(ownerSub);
    }

    /**
     * Sets the quantity of one product, creating the cart and the line if needed.
     * The stock check is advisory: stock can drop after this returns; nothing is reserved.
     */
    @Transactional
    public CartResponse setQuantity(String ownerSub, long productId, int quantity) {
        if (quantity < 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "quantity must be at least 1");
        }
        var product = productRepository.findById(productId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product " + productId + " not found"));
        if (quantity > product.getStock()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "only " + product.getStock() + " of product " + productId + " in stock");
        }
        cartRepository.insertIfAbsent(ownerSub);
        var cartId = cartRepository.findIdByOwnerSub(ownerSub).orElseThrow();
        cartItemRepository.upsertQuantity(cartRepository.getReferenceById(cartId), product, quantity);
        return load(ownerSub);
    }

    /** Idempotent: removing a line that is not there (or from a cart that does not exist) is fine. */
    @Transactional
    public void removeItem(String ownerSub, long productId) {
        cartItemRepository.deleteItem(ownerSub, productId);
    }

    private CartResponse load(String ownerSub) {
        var items = cartItemRepository.findByCartOwnerSubOrderByIdAsc(ownerSub).stream()
                .map(item -> new CartResponse.Item(
                        item.getProduct().getId(), item.getProduct().getName(), item.getQuantity()))
                .toList();
        return new CartResponse(items);
    }
}
