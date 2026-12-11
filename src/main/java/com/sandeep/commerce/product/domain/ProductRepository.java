package com.sandeep.commerce.product.domain;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    // SELECT ... FOR UPDATE: Locks the row until commit. Other lockers and writers wait; plain reads are not blocked.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(Long id);

    @Modifying
    @Query("update Product set stock=stock-:qty, version=version+1 where id=:id AND stock>=:qty")
    int placeOrderAtomic(Long id, int qty);
}
