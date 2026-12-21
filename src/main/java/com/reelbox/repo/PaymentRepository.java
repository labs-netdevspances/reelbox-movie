package com.reelbox.repo;

import com.reelbox.domain.Payment;
import com.reelbox.domain.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByUserOrderByCreatedAtDesc(User user);

    List<Payment> findByCreatedAtGreaterThanEqual(LocalDateTime since);

    @Query("select coalesce(sum(p.amount), 0) from Payment p")
    BigDecimal sumAll();

    @Query("select coalesce(sum(p.amount), 0) from Payment p where p.createdAt >= :since")
    BigDecimal sumSince(@Param("since") LocalDateTime since);
}
