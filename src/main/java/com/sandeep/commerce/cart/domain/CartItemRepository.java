package com.sandeep.commerce.cart.domain;

import com.sandeep.commerce.product.domain.Product;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {

    /** The caller's lines. Products load lazily, one query each (N+1 on purpose until M2-06). */
    List<CartItem> findByCartOwnerSubOrderByIdAsc(String ownerSub);

    /**
     * Sets (not adds) the quantity, so repeating the same PUT leaves the same row.
     * HQL (Hibernate's superset of JPQL): plain JPQL has no INSERT. Hibernate renders it for the dialect.
     */
    @Modifying
    @Query("""
            insert into CartItem (cart, product, quantity) values (:cart, :product, :quantity)
            on conflict (cart, product) do update set quantity = excluded.quantity
            """)
    int upsertQuantity(Cart cart, Product product, int quantity);

    /** Scoped by owner in the same statement, so a caller can only delete from their own cart. */
    @Modifying
    @Query("""
            delete from CartItem ci
            where ci.product.id = :productId
              and ci.cart.id in (select c.id from Cart c where c.ownerSub = :ownerSub)
            """)
    int deleteItem(String ownerSub, Long productId);
}
