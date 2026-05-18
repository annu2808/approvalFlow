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

/**
 * Product service with CRUD operations. Create, update operations are tracked for approval.
 * Stores products in MongoDB.
 */
@Service
public class ProductServiceImpl implements ProductService {

    @Autowired
    private ProductRepository repository;
    @Autowired
    private ProductMapper mapper;

    /**
     * Create new product. Tracked for approval via @RequiresApproval.
     */
    @Override
    @RequiresApproval
    @Transactional
    public ProductSaveResponse create(final ProductSaveRequest request) {
        final Product product = mapper.toEntity(request);
        Product savedProduct = repository.save(product);
        return mapper.toDTO(savedProduct);
    }

    /**
     * Retrieve product by ID.
     */
    @Override
    @Transactional(readOnly = true)
    public ProductSaveResponse getById(String id) {
        Product product = repository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found"));
        return mapper.toDTO(product);
    }

    /**
     * Retrieve all products.
     */
    @Override
    @Transactional(readOnly = true)
    public List<ProductSaveResponse> getAll() {
        return repository.findAll()
                .stream()
                .map(mapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Update product. Validates ID and ensures name uniqueness.
     * Tracked for approval via @RequiresApproval.
     */
    @Override
    @RequiresApproval
    @Transactional
    public ProductSaveResponse update(final ProductSaveRequest request) {
        final ProductSaveResponse response = new ProductSaveResponse();

        if (request.getId() == null || request.getId().isBlank()) {
            response.addError("Unable to update Product. Product id is required.");
            return response;
        }

        final Product product = repository.findById(request.getId())
                .orElseThrow(() -> new RuntimeException("Product not found"));

        // Ensure product name is unique
        if (repository.countByNameIgnoreCaseAndIdNot(request.getName(), request.getId()) > 0) {
            response.addError("Unable to update Product. Another product with same name already exists.");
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
