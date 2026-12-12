package com.it3180hust.service;

import java.util.List;

import org.springframework.data.domain.Page;

import com.it3180hust.exception.ProductException;
import com.it3180hust.model.Product;
import com.it3180hust.request.CreateProductRequest;

public interface ProductService {
    public Product createProduct(CreateProductRequest req);

    public String deleteProduct(Long productId) throws ProductException;

    public Product updateProduct(Long productId, Product req) throws ProductException;

    public Product findProductById(Long id) throws ProductException;

    public List<Product> findProductByCategory(String category);

    public Page<Product> getAllProducts(String category, List<String> sizes, Integer minPrice, Integer maxPrice, Integer minDiscount,
        String sort, String stock, Integer pageNumber, Integer pageSize);

    public Page<Product> searchAndFilterProducts(String q, String category, String platform, String region,
        String brand, Integer minPrice, Integer maxPrice, Integer minDiscount, Boolean discountedOnly,
        String sort, String stock, Integer pageNumber, Integer pageSize);

    public List<Product> findAllProducts();

    public List<Product> findProductByKeyword(String keyword);
}
