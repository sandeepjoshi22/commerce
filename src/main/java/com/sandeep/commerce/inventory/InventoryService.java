package com.sandeep.commerce.inventory;

import com.sandeep.commerce.product.domain.Product;
import com.sandeep.commerce.product.domain.ProductRepository;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.NoSuchElementException;

@Service
@RequiredArgsConstructor
public class InventoryService {

    private final ProductRepository productRepository;

    @Transactional
    public void placeOrder(Long productId, int qty){
        Product product = productRepository.findById(productId)
                .orElseThrow();

        if(product.getStock() < qty) {
            throw new OutOfStockException(productId, qty);
        }

        product.updateStock(product.getStock() - qty);
    }

    @Transactional
    public void placeOrderWithLock(Long productId, int qty){
        Product product = productRepository.findByIdForUpdate(productId)
                .orElseThrow();

        if(product.getStock() < qty) {
            throw new OutOfStockException(productId, qty);
        }

        product.updateStock(product.getStock() - qty);
    }

    @Transactional
    public void placeOrderAtomic(Long productId, int qty){
        if(qty <=0){
            throw new IllegalArgumentException("Quantity must be greater than 0");
        }
        // One statement on the happy path: check and decrement happen inside the UPDATE.
        int rowsUpdated = productRepository.placeOrderAtomic(productId, qty);
        if(rowsUpdated==0){
            // 0 rows means either no such product or not enough stock; only now do we find out which.
            if(!productRepository.existsById(productId)){
                throw new NoSuchElementException("Product not found: " + productId);
            }
            throw new OutOfStockException(productId, qty);
        }
    }

    private void readCheckAndDecrement(Long productId, int qty){
        Product product = productRepository.findById(productId)
                .orElseThrow();

        if(product.getStock() < qty) {
            throw new OutOfStockException(productId, qty);
        }

        product.updateStock(product.getStock() - qty);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void placeOrderReadCommitted(Long productId, int qty){
        readCheckAndDecrement(productId, qty);
    }

    @Transactional(isolation = Isolation.READ_UNCOMMITTED)
    public void placeOrderReadUncommitted(Long productId, int qty){
        readCheckAndDecrement(productId, qty);
    }

    @Transactional(isolation = Isolation.REPEATABLE_READ)
    public void placeOrderRepeatableRead(Long productId, int qty){
        readCheckAndDecrement(productId, qty);
    }

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public void placeOrderSerializable(Long productId, int qty){
        readCheckAndDecrement(productId, qty);
    }
}
