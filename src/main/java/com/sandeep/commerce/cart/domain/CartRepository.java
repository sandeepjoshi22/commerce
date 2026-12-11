package com.sandeep.commerce.cart.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    /**
     * Creates the caller's cart if it does not exist yet. Two concurrent first writes both succeed.
     * HQL (Hibernate's superset of JPQL): plain JPQL has no INSERT. Hibernate renders it for the dialect.
     */
    @Modifying
    @Query("""
            insert into Cart (ownerSub) values (:ownerSub)
            on conflict (ownerSub) do nothing
            """)
    int insertIfAbsent(String ownerSub);

    @Query("select c.id from Cart c where c.ownerSub = :ownerSub")
    Optional<Long> findIdByOwnerSub(String ownerSub);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c where c.ownerSub = :ownerSub")
    Optional<Cart> findByOwnerSubForUpdate(String ownerSub);
}
