package com.sandeep.commerce.order.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.SourceType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A placed order. Lines are saved with the order (cascade) and hold the price snapshot. */
@Entity
@Table(name = "orders")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** The Keycloak token's {@code sub} claim. */
    @Column(name = "owner_sub", nullable = false, updatable = false)
    private String ownerSub;

    @Column(nullable = false)
    private OrderStatus status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal total = BigDecimal.ZERO;

    /** Set by the database clock ({@code now()}) at insert, not the JVM clock. */
    @CreationTimestamp(source = SourceType.DB)
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("productId asc")
    private List<OrderLine> lines = new ArrayList<>();

    public Order(String ownerSub) {
        this.ownerSub = ownerSub;
        this.status = OrderStatus.PLACED;
    }

    /** Adds a line with the name and price copied from the product now, and keeps {@code total} in step. */
    public void addLine(Long productId, String productName, BigDecimal unitPrice, int quantity) {
        var line = new OrderLine(this, productId, productName, unitPrice, quantity);
        lines.add(line);
        total = total.add(line.lineTotal());
    }

    public List<OrderLine> getLines() {
        return Collections.unmodifiableList(lines);
    }
}
