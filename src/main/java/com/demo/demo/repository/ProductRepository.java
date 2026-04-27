package com.demo.demo.repository;

import com.demo.demo.entity.Product;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ProductRepository extends MongoRepository<Product, String> {
    long countByNameIgnoreCaseAndIdNot(String name, String id);
}