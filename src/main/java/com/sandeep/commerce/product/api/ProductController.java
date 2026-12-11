package com.sandeep.commerce.product.api;

import com.sandeep.commerce.product.dto.ProductRequest;
import com.sandeep.commerce.product.dto.ProductResponse;
import com.sandeep.commerce.product.service.ProductService;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/** Reads for any logged-in user; writes need ROLE_ADMIN (see SecurityConfig). */
@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
class ProductController {

    private final ProductService productService;

    @GetMapping
    List<ProductResponse> list() {
        return productService.list();
    }

    @GetMapping("/{id}")
    ProductResponse get(@PathVariable long id) {
        return productService.get(id);
    }

    @PostMapping
    ResponseEntity<ProductResponse> create(@RequestBody ProductRequest request) {
        var created = productService.create(request);
        return ResponseEntity.created(URI.create("/products/" + created.id())).body(created);
    }

    @PutMapping("/{id}")
    ProductResponse update(@PathVariable long id, @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> delete(@PathVariable long id) {
        productService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
