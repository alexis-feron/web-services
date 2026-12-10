package com.miamzy.service;

import com.miamzy.enumeration.DiscountType;
import com.miamzy.exception.ConflictException;
import com.miamzy.exception.InvalidFieldException;
import com.miamzy.exception.ResourceNotFoundException;
import com.miamzy.mapper.DtoMapper;
import com.miamzy.model.dto.DiscountDTO;
import com.miamzy.model.dto.request.DiscountCreateRequest;
import com.miamzy.model.entity.Discount;
import com.miamzy.repository.DiscountRepository;
import com.miamzy.repository.OrderRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class DiscountService {

    private static final BigDecimal MAX_PERCENTAGE = BigDecimal.valueOf(100);

    private final DiscountRepository discounts;
    private final OrderRepository orders;

    public DiscountService(DiscountRepository discounts, OrderRepository orders) {
        this.discounts = discounts;
        this.orders = orders;
    }

    @Transactional(readOnly = true)
    public Page<DiscountDTO> list(Pageable pageable) {
        return discounts.findAll(pageable).map(DtoMapper::toDto);
    }

    @Transactional(readOnly = true)
    public DiscountDTO get(UUID id) {
        return DtoMapper.toDto(find(id));
    }

    @Transactional
    public DiscountDTO create(DiscountCreateRequest request) {
        if (request.discountType() == DiscountType.PERCENTAGE && request.discount().compareTo(MAX_PERCENTAGE) > 0) {
            throw new InvalidFieldException("discount", "un pourcentage de remise ne peut pas dépasser 100");
        }
        String code = request.code() == null ? null : request.code().toUpperCase();
        if (code != null && discounts.existsByCode(code)) {
            throw new ConflictException("Le code promo " + code + " existe déjà");
        }
        Discount discount = new Discount();
        discount.setDiscount(request.discount());
        discount.setDiscountType(request.discountType());
        discount.setCode(code);
        return DtoMapper.toDto(discounts.save(discount));
    }

    @Transactional
    public void delete(UUID id) {
        Discount discount = find(id);
        if (orders.existsByDiscount_Id(id)) {
            throw new ConflictException("Cette remise est utilisée par des commandes : elle ne peut pas être supprimée");
        }
        discounts.delete(discount);
    }

    private Discount find(UUID id) {
        return discounts.findById(id).orElseThrow(() -> new ResourceNotFoundException("Remise", id));
    }
}
