package com.unstoppable.fitness.admin.service;

import com.unstoppable.fitness.admin.exception.BusinessException;
import com.unstoppable.fitness.admin.exception.NotFoundException;
import com.unstoppable.fitness.admin.model.Plan;
import com.unstoppable.fitness.admin.model.dto.PlanDtos.DiscountRequest;
import com.unstoppable.fitness.admin.model.dto.PlanDtos.PlanRequest;
import com.unstoppable.fitness.admin.model.dto.PlanDtos.PlanResponse;
import com.unstoppable.fitness.admin.repo.PlanRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PlanService {

    private final PlanRepository plans;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<PlanResponse> listActive() {
        LocalDate today = LocalDate.now(clock);
        return plans.findByActiveTrueOrderByPriceAsc().stream()
                .map(p -> PlanResponse.from(p, today))
                .toList();
    }

    @Transactional
    public PlanResponse create(PlanRequest req) {
        Plan p = new Plan();
        p.setName(req.name().trim());
        p.setDescription(req.description());
        p.setPrice(req.price());
        p.setDurationMonths(req.durationMonths());
        return PlanResponse.from(plans.save(p), LocalDate.now(clock));
    }

    @Transactional
    public PlanResponse setDiscount(UUID id, DiscountRequest req) {
        Plan p = find(id);
        if (req.startDate() != null && req.endDate() != null && req.endDate().isBefore(req.startDate())) {
            throw new BusinessException("Discount end date is before its start date");
        }
        BigDecimal resolvedPercent = resolveDiscountPercent(p.getPrice(), req);
        p.setDiscountPercent(resolvedPercent);
        p.setDiscountStart(req.startDate());
        p.setDiscountEnd(req.endDate());
        return PlanResponse.from(p, LocalDate.now(clock));
    }

    @Transactional
    public PlanResponse retire(UUID id) {
        Plan p = find(id);
        p.setActive(false);
        return PlanResponse.from(p, LocalDate.now(clock));
    }

    /**
     * Resolves discount percentage either from {@code effectivePrice} (reverse calculation)
     * or directly from {@code percent}.
     */
    public static BigDecimal resolveDiscountPercent(BigDecimal actualPrice, DiscountRequest req) {
        if (req.effectivePrice() != null) {
            return calculateDiscountPercent(actualPrice, req.effectivePrice());
        }
        if (req.percent() != null) {
            return req.percent().setScale(2, RoundingMode.HALF_UP);
        }
        throw new BusinessException("Provide either effectivePrice or percent");
    }

    /**
     * Reverse percentage calculation: ((actualPrice - effectivePrice) / actualPrice) * 100.
     */
    public static BigDecimal calculateDiscountPercent(BigDecimal actualPrice, BigDecimal effectivePrice) {
        if (actualPrice == null || actualPrice.signum() <= 0) {
            throw new BusinessException("Plan actual price must be greater than zero");
        }
        if (effectivePrice.signum() < 0) {
            throw new BusinessException("Effective price cannot be negative");
        }
        if (effectivePrice.compareTo(actualPrice) > 0) {
            throw new BusinessException(
                    "Effective price (" + effectivePrice + ") cannot exceed actual plan price (" + actualPrice + ")");
        }
        BigDecimal difference = actualPrice.subtract(effectivePrice);
        return difference
                .multiply(BigDecimal.valueOf(100))
                .divide(actualPrice, 2, RoundingMode.HALF_UP);
    }

    private Plan find(UUID id) {
        return plans.findById(id).orElseThrow(() -> new NotFoundException("Plan " + id));
    }
}
