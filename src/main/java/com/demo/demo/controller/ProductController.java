package com.demo.demo.controller;

import com.demo.demo.dto.product.ProductSaveRequest;
import com.demo.demo.dto.product.ProductSaveResponse;
import com.demo.demo.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductService service;

    @PostMapping
    public ProductSaveResponse create(@Valid @RequestBody ProductSaveRequest dto) {
        return service.create(dto);
    }

    @GetMapping("/{id}")
//    Data type = ProductResponseDTO response-> JSON
    public ProductSaveResponse getById(@PathVariable String id) {
        return service.getById(id);
    }

    @GetMapping
    public List<ProductSaveResponse> getAll() {
        return service.getAll();
    }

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