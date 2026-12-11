package com.sandeep.commerce.product.service;

import com.sandeep.commerce.inventory.InventoryService;
import com.sandeep.commerce.product.domain.Product;
import com.sandeep.commerce.product.domain.ProductRepository;
import com.sandeep.commerce.product.dto.ProductRequest;
import com.sandeep.commerce.product.dto.ProductResponse;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Product CRUD for M2-02. Stock changes for orders stay in {@link InventoryService}. */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final ProductRepository products;

    @Transactional(readOnly = true)
    public List<ProductResponse> list() {
        return products.findAll(Sort.by("id")).stream().map(ProductResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse get(long id) {
        return ProductResponse.from(find(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        var product = products.save(new Product(request.name(), request.price(), request.stock()));
        return ProductResponse.from(product);
    }

    @Transactional
    public ProductResponse update(long id, ProductRequest request) {
        var product = find(id);
        product.update(request.name(), request.price(), request.stock());
        return ProductResponse.from(product);
    }

    @Transactional
    public void delete(long id) {
        products.delete(find(id));
    }

    private Product find(long id) {
        return products.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "product " + id + " not found"));
    }
}
