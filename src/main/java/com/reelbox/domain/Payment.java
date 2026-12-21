package com.reelbox.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "payments", indexes = @Index(columnList = "created_at"))
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "rental_id")
    private Rental rental;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentKind kind;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    @Column(nullable = false, unique = true, length = 40)
    private String reference;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    protected Payment() {}

    public Payment(User user, Rental rental, BigDecimal amount, PaymentKind kind, PaymentMethod method,
                   String reference, LocalDateTime createdAt) {
        this.user = user;
        this.rental = rental;
        this.amount = amount;
        this.kind = kind;
        this.method = method;
        this.reference = reference;
        this.createdAt = createdAt;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public Rental getRental() { return rental; }
    public BigDecimal getAmount() { return amount; }
    public PaymentKind getKind() { return kind; }
    public PaymentMethod getMethod() { return method; }
    public String getReference() { return reference; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
