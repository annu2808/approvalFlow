package com.demo.demo.controller;

import com.demo.demo.dto.product.ProductSaveRequest;
import com.demo.demo.dto.product.ProductSaveResponse;
import com.demo.demo.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST API for Product operations.
 * POST /api/products - Create product
 * GET /api/products/{id} - Get product by ID
 * GET /api/products - Get all products
 * PUT /api/products/{id} - Update product
 */
@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService service;

    /**
     * Create new product.
     */
    @PostMapping
    public ProductSaveResponse create(@Valid @RequestBody ProductSaveRequest dto) {
        return service.create(dto);
    }

    /**
     * Get product by ID.
     */
    @GetMapping("/{id}")
    public ProductSaveResponse getById(@PathVariable String id) {
        return service.getById(id);
    }

    /**
     * Get all products.
     */
    @GetMapping
    public List<ProductSaveResponse> getAll() {
        return service.getAll();
    }

    /**
     * Update product by ID.
     */
    @PutMapping("/{id}")
    public ProductSaveResponse update(@PathVariable String id,
                                      @Valid @RequestBody ProductSaveRequest request) {
        request.setId(id);
        return service.update(request);
    }

    @DeleteMapping("/{id}")
    public String delete(@PathVariable String id) {
        service.delete(id);
        return "Product deleted successfully";
    }
}