package com.example.demo.validation;

import com.example.demo.repository.ApartmentRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.stereotype.Component;

@Component
public class UniqueApartmentNumberValidator
        implements ConstraintValidator<UniqueApartmentNumber, String> {
    private final ApartmentRepository apartmentRepository;

    public UniqueApartmentNumberValidator(ApartmentRepository apartmentRepository) {
        this.apartmentRepository = apartmentRepository;
    }

    @Override
    public boolean isValid(String apartmentNumber, ConstraintValidatorContext context) {
        if (apartmentNumber == null || apartmentNumber.isBlank()) {
            return true;
        }
        return !apartmentRepository.existsByApartmentNumber(apartmentNumber);
    }
}
