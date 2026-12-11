package com.sandeep.commerce.product.api;

import com.sandeep.commerce.product.dto.CreateProductRequest;
import com.sandeep.commerce.product.dto.ProductResponse;
import com.sandeep.commerce.product.dto.UpdateProductRequest;
import com.sandeep.commerce.product.service.ProductService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** Product writes. ROLE_ADMIN comes from the existing {@code /admin/**} rule in SecurityConfig. */
@RestController
@RequestMapping("/admin/products")
@RequiredArgsConstructor
class AdminProductController {

    private final ProductService productService;

    @PostMapping
    ResponseEntity<ProductResponse> create(@RequestBody CreateProductRequest request) {
        var created = productService.create(request);
        return ResponseEntity.created(URI.create("/products/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    ProductResponse update(@PathVariable long id, @RequestBody UpdateProductRequest request) {
        return productService.update(id, request);
    }
}
