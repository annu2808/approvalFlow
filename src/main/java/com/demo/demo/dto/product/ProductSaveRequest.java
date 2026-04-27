package com.demo.demo.dto.product;

import com.demo.demo.dto.Request;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.io.Serial;

@Getter
@Setter
public class ProductSaveRequest extends Request {
    @Serial
    private static final long serialVersionUID = 1L;
    //controls input
    private String id;

    @NotBlank(message = "Product name is required")
    private String name;

    @NotNull(message = "Price is required")
    private Double price;

    // OPTIONAL → no annotation
    private String category;
}