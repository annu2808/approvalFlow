package com.demo.demo.service;

import com.demo.demo.dto.product.ProductSaveRequest;
import com.demo.demo.dto.product.ProductSaveResponse;

import java.util.List;

public interface ProductService {

    ProductSaveResponse create(ProductSaveRequest dto);

    ProductSaveResponse getById(String id);

    List<ProductSaveResponse> getAll();

    ProductSaveResponse update(ProductSaveRequest dto);

    void delete(String id);
}