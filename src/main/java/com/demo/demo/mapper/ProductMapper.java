package com.demo.demo.mapper;

import com.demo.demo.dto.product.ProductSaveRequest;
import com.demo.demo.dto.product.ProductSaveResponse;
import com.demo.demo.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class ProductMapper {
    //Take request data and convert it into DB object
    public Product toEntity(ProductSaveRequest dto) {
        Product product = new Product();
        product.setName(dto.getName());
        product.setPrice(dto.getPrice());
        product.setCategory(dto.getCategory());
        return product;
    }

    //Take DB object and convert it into response format
    public ProductSaveResponse toDTO(Product product) {
        final ProductSaveResponse dto = new ProductSaveResponse();
        toDTO(product, dto);

        return dto;
    }

    public void toDTO(Product product, final ProductSaveResponse response) {
        response.setId(product.getId());
        response.setName(product.getName());
        response.setPrice(product.getPrice());
        response.setCategory(product.getCategory());
    }
}