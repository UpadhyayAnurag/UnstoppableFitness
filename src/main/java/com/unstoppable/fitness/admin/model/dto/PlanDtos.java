package com.unstoppable.fitness.admin.model.dto;

import com.unstoppable.fitness.admin.model.Plan;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public final class PlanDtos {

    private PlanDtos() {
    }

    public record PlanRequest(
            @NotBlank @Size(max = 100) String name,
            @Size(max = 500) String description,
            @NotNull @DecimalMin("0.01") BigDecimal price,
            @NotNull @Min(1) Integer durationMonths) {
    }

    /**
     * Dates are optional: leave both empty for an open-ended discount.
     * Provide either {@code effectivePrice} (server reverse-calculates {@code discountPercent})
     * or {@code percent} (0 switches the discount off).
     */
    public record DiscountRequest(
            @DecimalMin("0.00") @DecimalMax("100.00") BigDecimal percent,
            @DecimalMin("0.00") BigDecimal effectivePrice,
            LocalDate startDate,
            LocalDate endDate) {
    }

    public record PlanResponse(
            UUID id, String name, String description, BigDecimal price, Integer durationMonths,
            BigDecimal discountPercent, LocalDate discountStart, LocalDate discountEnd,
            BigDecimal effectivePrice, boolean active) {

        public static PlanResponse from(Plan p, LocalDate today) {
            return new PlanResponse(p.getId(), p.getName(), p.getDescription(), p.getPrice(),
                    p.getDurationMonths(), p.getDiscountPercent(), p.getDiscountStart(),
                    p.getDiscountEnd(), p.priceOn(today), p.isActive());
        }
    }
}
