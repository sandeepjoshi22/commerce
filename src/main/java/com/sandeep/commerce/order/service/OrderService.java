package com.sandeep.commerce.order.service;

import com.sandeep.commerce.cart.domain.CartItem;
import com.sandeep.commerce.cart.domain.CartItemRepository;
import com.sandeep.commerce.cart.domain.CartRepository;
import com.sandeep.commerce.inventory.InventoryService;
import com.sandeep.commerce.inventory.OutOfStockException;
import com.sandeep.commerce.order.domain.Order;
import com.sandeep.commerce.order.domain.OrderRepository;
import com.sandeep.commerce.order.dto.OrderResponse;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final CartItemRepository cartItemRepository;
    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final InventoryService inventoryService;


    @Transactional
    public OrderResponse placeOrder(String ownerSub) {

        var cart = cartRepository.findByOwnerSubForUpdate(ownerSub).orElseThrow(
                () -> new ResponseStatusException(HttpStatus.CONFLICT, "cart doesn't exist for user")
        );

        var cartItems = cartItemRepository.findByCartOwnerSubOrderByIdAsc(ownerSub);
        if(cartItems.isEmpty()){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "cart is empty!!");
        }

        cartItems = cartItems.stream()
                .sorted(Comparator.comparingLong(a -> a.getProduct().getId())).toList();

        var order = new Order(ownerSub);

        for(CartItem cartItem : cartItems){
            order.addLine(
                    cartItem.getProduct().getId(),
                    cartItem.getProduct().getName(),
                    cartItem.getProduct().getPrice(),
                    cartItem.getQuantity()
            );
            try {
                inventoryService.placeOrderAtomic(cartItem.getProduct().getId(), cartItem.getQuantity());
            } catch (OutOfStockException e){
                throw new ResponseStatusException(HttpStatus.CONFLICT, "item : "+ e.getProductId() +"is Out of Stock");
            }
        }

        order = orderRepository.save(order);
        // Delete only the rows that were ordered: an item added from another tab during checkout survives.
        cartItemRepository.deleteAllByIdInBatch(cartItems.stream().map(CartItem::getId).toList());
        return OrderResponse.from(order);
    }
}
