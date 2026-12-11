package com.it3180hust.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.it3180hust.model.Product;

public interface ProductRepository extends JpaRepository<Product, Long> {
      @Query("""
        SELECT p FROM Product p
        WHERE (:category IS NULL OR :category = '' OR p.category.name = :category)
          AND ((:minPrice IS NULL OR p.discountedPrice >= :minPrice) AND (:maxPrice IS NULL OR p.discountedPrice <= :maxPrice))
          AND (:minDiscount IS NULL OR p.discountedPercent >= :minDiscount)
        ORDER BY
          CASE WHEN :sort = 'price_low' THEN p.discountedPrice END ASC,
          CASE WHEN :sort = 'price_high' THEN p.discountedPrice END DESC
        """)
  public List<Product> filterProducts(@Param("category") String category,
      @Param("minPrice") Integer minPrice,
      @Param("maxPrice") Integer maxPrice,
      @Param("minDiscount") Integer minDiscount,
      @Param("sort") String sort);

    @Query("SELECT p FROM Product p WHERE p.category.name=:category")
  public List<Product> findProductByCategory(@Param("category") String category);

  @Query ("""
          SELECT p FROM Product p WHERE 
          (LOWER(p.title) LIKE LOWER(CONCAT('%', :keyword, '%')) 
          OR LOWER(p.brand) LIKE LOWER(CONCAT('%', :keyword, '%')) 
          OR LOWER(p.category.name) LIKE LOWER(CONCAT('%', :keyword, '%')))
        """)
  public List<Product> findProductByKeyword(@Param("keyword") String keyword);

  public boolean existsByTitleIgnoreCase(String title);
}
