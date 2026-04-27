package com.demo.demo.serviceImpl;

import com.demo.demo.annotation.RequiresApproval;
import com.demo.demo.dto.product.ProductSaveRequest;
import com.demo.demo.dto.product.ProductSaveResponse;
import com.demo.demo.entity.Product;
import com.demo.demo.mapper.ProductMapper;
import com.demo.demo.repository.ProductRepository;
import com.demo.demo.service.ProductService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class ProductServiceImpl implements ProductService {

    @Autowired
    private ProductRepository repository;
    @Autowired
    private ProductMapper mapper;

    @Override
    @RequiresApproval
    @Transactional
    public ProductSaveResponse create(final ProductSaveRequest request) {
        final Product product = mapper.toEntity(request);
        Product savedProduct = repository.save(product);
        return mapper.toDTO(savedProduct);
    }

    @Override
    @Transactional(readOnly = true)
    public ProductSaveResponse getById(String id) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return mapper.toDTO(product);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductSaveResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(mapper::toDTO)
                .collect(Collectors.toList());
    }

    @Override
    @RequiresApproval
    @Transactional
    public ProductSaveResponse update(final ProductSaveRequest request) {

        final ProductSaveResponse response = new ProductSaveResponse();
        // TODO: Add checks for validations, for example
        // 1. If a product with same name already exists.
        // 2. etc...

        if (request.getId() == null || request.getId().isBlank()) {
            response.addError("Unable to update Product. Product id is required.");
            return response;
        }

        final Product product = repository.findById(request.getId())
                .orElseThrow(() -> new RuntimeException("Product not found"));

        if (repository.countByNameIgnoreCaseAndIdNot(request.getName(), request.getId()) > 0) {
            // add contextual error in response.
            response.addError("Unable to update Product. Another product with same name already exists.");
            // Log errros.
            return response;
        }

        product.setName(request.getName());
        product.setPrice(request.getPrice());
        product.setCategory(request.getCategory());

        repository.save(product);
        mapper.toDTO(product, response);

        return response;
    }

    @Override
    public void delete(String id) {
        // TODO: Add checks for validations, for example
        // 1. If a product has pending orders.
        // 2. If a product already has inventory.
        // 3. etc

        repository.deleteById(id);
    }
}
