package com.it3180hust.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Index;
import jakarta.persistence.OneToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "product", indexes = {
    @Index(name = "idx_product_category_id", columnList = "category_id"),
    @Index(name = "idx_product_discounted_price", columnList = "discounted_price")
})
public class Product {
    @Id 
    @GeneratedValue (strategy = GenerationType.AUTO)
    private Long id;

    @Version
    private Long version;

    @Column(name="title")
    private String title;

    @Column(name = "description", length = 2000)
    private String description;
    
    @Column(name="price")
    private int price;

    @Column(name="discounted_price")
    private int discountedPrice;

    @Column(name="discount_percent")
    private double discountedPercent;

    @Column(name="quantity")
    private int quantity;

    @Column(name="physical_quantity")
    private Integer physicalQuantity = 0;

    @Column(name="reserved_quantity")
    private Integer reservedQuantity = 0;

    @Column(name="brand")
    private String brand;

    @Column(name="platform", length = 60)
    private String platform;

    @Column(name="region", length = 40)
    private String region;

    @Embedded 
    @ElementCollection 
    @Column(name="sizes")
    private Set<Size> sizes = new HashSet<>();

    @Column(name="image_url")
    private String imageUrl;

    @OneToMany(mappedBy="product",cascade=CascadeType.ALL,orphanRemoval = true)
    private List<Rating> ratings = new ArrayList<>();

    @OneToMany(mappedBy="product",cascade=CascadeType.ALL,orphanRemoval = true)
    private List<Review> reviews = new ArrayList<>();

    @OneToMany(mappedBy = "product", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Sku> skus = new ArrayList<>();

    @Column(name = "num_ratings")
    private int numRatings;

    @ManyToOne()
    @JoinColumn(name="category_id")
    private Category category;

    private LocalDateTime createdAt;

    public Product(){

    }

    public Product(Long id, String title, String description, int price, int discountedPrice,
            int quantity, String brand, Set<Size> sizes, String imageUrl, List<Rating> ratings,
            List<Review> reviews, int numRatings, Category category, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.price = price;
        this.discountedPrice = discountedPrice;
        calculateDiscountPercent();
        this.quantity = quantity;
        this.brand = brand;
        this.sizes = sizes;
        this.imageUrl = imageUrl;
        this.ratings = ratings;
        this.reviews = reviews;
        this.numRatings = numRatings;
        this.category = category;
        this.createdAt = createdAt;
    }

    @PrePersist
    @PreUpdate
    public void calculateDiscountPercent() {
        if (this.price > 0 && this.discountedPrice > 0 && this.price > this.discountedPrice) {
            this.discountedPercent = Math.round(((double) (this.price - this.discountedPrice) / this.price) * 100.0);
        } else {
            this.discountedPercent = 0.0;
        }
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public int getPrice() {
        return price;
    }

    public void setPrice(int price) {
        this.price = price;
        calculateDiscountPercent();
    }

    public int getDiscountedPrice() {
        return discountedPrice;
    }

    public void setDiscountedPrice(int discountedPrice) {
        this.discountedPrice = discountedPrice;
        calculateDiscountPercent();
    }

    public double getDiscountedPercent() {
        return discountedPercent;
    }

    public void setDiscountedPercent(double DiscountedPercent) {
        if (this.price > 0 && this.discountedPrice > 0) {
            calculateDiscountPercent();
        } else {
            this.discountedPercent = DiscountedPercent;
        }
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        this.quantity = quantity;
    }

    public int getPhysicalQuantity() {
        return physicalQuantity != null ? physicalQuantity : (quantity > 0 ? quantity : 0);
    }

    public void setPhysicalQuantity(Integer physicalQuantity) {
        this.physicalQuantity = physicalQuantity != null ? physicalQuantity : 0;
    }

    public int getReservedQuantity() {
        return reservedQuantity != null ? reservedQuantity : 0;
    }

    public void setReservedQuantity(Integer reservedQuantity) {
        this.reservedQuantity = reservedQuantity != null ? reservedQuantity : 0;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getPlatform() {
        return platform;
    }

    public void setPlatform(String platform) {
        this.platform = platform;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public Set<Size> getSizes() {
        return sizes;
    }

    public void setSizes(Set<Size> sizes) {
        this.sizes = sizes;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public List<Rating> getRatings() {
        return ratings;
    }

    public void setRatings(List<Rating> ratings) {
        this.ratings = ratings;
    }

    public List<Review> getReviews() {
        return reviews;
    }

    public void setReviews(List<Review> reviews) {
        this.reviews = reviews;
    }

    public int getNumRatings() {
        return numRatings;
    }

    public void setNumRatings(int numRatings) {
        this.numRatings = numRatings;
    }

    public Category getCategory() {
        return category;
    }

    public void setCategory(Category category) {
        this.category = category;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public List<Sku> getSkus() {
        return skus;
    }

    public void setSkus(List<Sku> skus) {
        this.skus = skus;
    }
}