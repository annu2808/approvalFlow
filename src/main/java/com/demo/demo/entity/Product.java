package com.demo.demo.entity;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Document(collection = "products")
@Data
public class Product {

    @Id
    private String id;

    private String name;
    private Double price;

    // category is OPTIONAL → so no validation
    private String category;
}


