package com.sandeep.commerce.cart.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    List<CartItem> findByUserIdOrderByIdAsc(String userId);

    Optional<CartItem> findByUserIdAndProductId(String userId, Long productId);

    long deleteByUserIdAndProductId(String userId, Long productId);

    long deleteByUserId(String userId);

    @Modifying
    @Query( value = """
        INSERT INTO cart_item(user_id, product_id, quantity)
        VALUES (:userId, :productId, :qty)
        ON CONFLICT (user_id, product_id) DO UPDATE SET quantity=EXCLUDED.quantity
""", nativeQuery = true
    )
    int upsertQuantity(String userId,Long productId, int qty);
}
