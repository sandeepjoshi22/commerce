package com.sandeep.commerce.product.api;

import com.sandeep.commerce.product.dto.ProductResponse;
import com.sandeep.commerce.product.service.ProductService;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Catalogue reads for any logged-in user. Writes are in {@link AdminProductController}.
 * Page size is capped at 50 by {@code spring.data.web.pageable.max-page-size}.
 */
@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
class ProductController {

    private final ProductService productService;

    @GetMapping
    PagedModel<ProductResponse> list(@PageableDefault(size = 20, sort = "id") Pageable pageable) {
        return new PagedModel<>(productService.list(pageable));
    }

    @GetMapping("/{id}")
    ProductResponse get(@PathVariable long id) {
        return productService.get(id);
    }
}
