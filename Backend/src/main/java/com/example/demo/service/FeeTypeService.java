package com.example.demo.service;

import com.example.demo.entity.FeeType;
import com.example.demo.repository.FeeTypeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FeeTypeService {
    private static final String FEE_CODE_PATTERN = "[A-Z0-9_-]{1,32}";

    private final FeeTypeRepository feeTypeRepository;

    public FeeTypeService(FeeTypeRepository feeTypeRepository) {
        this.feeTypeRepository = feeTypeRepository;
    }

    public List<FeeType> listFeeTypes(Boolean mandatory, Boolean activeOnly) {
        List<FeeType> all = Boolean.TRUE.equals(activeOnly)
                ? feeTypeRepository.findByActiveTrue()
                : feeTypeRepository.findAll();
        if (mandatory == null) {
            return all;
        }
        return all.stream().filter(t -> t.isMandatory() == mandatory).toList();
    }

    public FeeType getById(Long id) {
        return feeTypeRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy loại khoản thu"));
    }

    @Transactional
    public FeeType createFeeType(String feeCode, String name, String unit, Long defaultAmount,
                                 boolean mandatory, String description) {
        String normalizedCode = normalizeFeeCode(feeCode);
        if (feeTypeRepository.existsByFeeCodeIgnoreCase(normalizedCode)) {
            throw new IllegalStateException("Mã loại khoản thu đã tồn tại: " + normalizedCode);
        }
        validateFeeTypeInput(name, unit, defaultAmount);

        FeeType entity = new FeeType();
        entity.setFeeCode(normalizedCode);
        entity.setName(name.trim());
        entity.setUnit(unit.trim());
        entity.setDefaultAmount(defaultAmount);
        entity.setMandatory(mandatory);
        entity.setActive(true);
        entity.setDescription(description == null ? null : description.trim());
        return feeTypeRepository.save(entity);
    }

    @Transactional
    public FeeType updateFeeType(Long id, String name, String unit, Long defaultAmount,
                                 boolean mandatory, Boolean active, String description) {
        FeeType existing = getById(id);
        validateFeeTypeInput(name, unit, defaultAmount);

        existing.setName(name.trim());
        existing.setUnit(unit.trim());
        existing.setDefaultAmount(defaultAmount);
        existing.setMandatory(mandatory);
        if (active != null) {
            existing.setActive(active);
        }
        existing.setDescription(description == null ? null : description.trim());
        return feeTypeRepository.save(existing);
    }

    private String normalizeFeeCode(String feeCode) {
        String normalized = feeCode == null ? "" : feeCode.trim().toUpperCase();
        if (!normalized.matches(FEE_CODE_PATTERN)) {
            throw new IllegalArgumentException("Mã loại khoản thu chỉ gồm chữ in hoa, số, '_' hoặc '-' (tối đa 32 ký tự)");
        }
        return normalized;
    }

    private void validateFeeTypeInput(String name, String unit, Long defaultAmount) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Tên loại khoản thu không được để trống");
        }
        if (unit == null || unit.isBlank()) {
            throw new IllegalArgumentException("Đơn vị tính không được để trống");
        }
        if (defaultAmount != null && defaultAmount <= 0L) {
            throw new IllegalArgumentException("Đơn giá mặc định phải là số nguyên dương (VNĐ)");
        }
    }
}
