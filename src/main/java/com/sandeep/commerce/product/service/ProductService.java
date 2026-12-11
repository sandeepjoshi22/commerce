package com.sandeep.commerce.product.service;

import com.sandeep.commerce.inventory.InventoryService;
import com.sandeep.commerce.product.domain.Product;
import com.sandeep.commerce.product.domain.ProductRepository;
import com.sandeep.commerce.product.dto.CreateProductRequest;
import com.sandeep.commerce.product.dto.ProductResponse;
import com.sandeep.commerce.product.dto.UpdateProductRequest;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/** Product CRUD for M2-02. Stock changes for orders stay in {@link InventoryService}. */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository productRepository;

    @Transactional(readOnly = true)
    public Page<ProductResponse> list(Pageable pageable) {
        return productRepository.findAll(pageable).map(ProductResponse::from);
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        return ProductResponse.from(find(id));
    }

    @Transactional
    public ProductResponse create(CreateProductRequest request) {
        var product = productRepository.save(new Product(request.name(), request.price(), request.stock()));
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse update(long id, UpdateProductRequest request) {
        var product = find(id);
        product.rename(request.name(), request.price());
        return ProductResponse.from(product);
    }

    private Product find(long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product " + id + " not found"));
    }
}
