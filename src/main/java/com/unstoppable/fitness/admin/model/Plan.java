package com.unstoppable.fitness.admin.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "plans")
@Getter
@Setter
public class Plan {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(name = "duration_months", nullable = false)
    private Integer durationMonths;

    @Column(nullable = false)
    private boolean active = true;   // retire plans without deleting them so history stays intact

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @NotNull
    @DecimalMin("0.00")
    @DecimalMax("100.00")
    @Check(name = "chk_plan_discount", constraints = "discount_percent >= 0 AND discount_percent <= 100")
    @Column(name = "discount_percent", nullable = false, precision = 5, scale = 2)
    private BigDecimal discountPercent = BigDecimal.ZERO;   // 0 to 100

    @Column(name = "discount_start")
    private LocalDate discountStart;    // optional

    @Column(name = "discount_end")
    private LocalDate discountEnd;      // optional

    /** Price after any discount that is valid on the given date. */
    public BigDecimal priceOn(LocalDate date) {
        boolean discounted = discountPercent != null
                && discountPercent.signum() > 0
                && (discountStart == null || !date.isBefore(discountStart))
                && (discountEnd == null || !date.isAfter(discountEnd));
        if (!discounted) {
            return price;
        }
        BigDecimal factor = BigDecimal.ONE.subtract(
                discountPercent.divide(BigDecimal.valueOf(100), 4, RoundingMode.HALF_UP));
        return price.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }

    @Transient
    public BigDecimal getEffectivePrice() {
        return priceOn(LocalDate.now());
    }

    public BigDecimal getEffectivePrice(LocalDate on) {
        return priceOn(on);
    }
}
