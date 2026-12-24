package com.it3180hust.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.it3180hust.model.WalletTransaction;

public interface WalletTransactionRepository extends JpaRepository<WalletTransaction, Long> {
    List<WalletTransaction> findByUserIdOrderByCreatedAtDesc(Long userId);
    boolean existsByUserId(Long userId);
}
