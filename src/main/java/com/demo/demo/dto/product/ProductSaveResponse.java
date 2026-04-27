package com.demo.demo.dto.product;

import com.demo.demo.dto.Response;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

@Getter
@Setter
public class ProductSaveResponse extends Response {
    @Serial
    private static final long serialVersionUID = 1L;
    //controls output
    private String id;
    private String name;
    private Double price;
    private String category;
}