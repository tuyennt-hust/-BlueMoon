package com.example.demo.validation;

import com.example.demo.dto.ApartmentDTO;
import com.example.demo.entity.Apartment;
import com.example.demo.repository.ApartmentRepository;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.stereotype.Component;

@Component
public class UniqueApartmentNumberValidator
        implements ConstraintValidator<UniqueApartmentNumber, ApartmentDTO> {
    private final ApartmentRepository apartmentRepository;

    public UniqueApartmentNumberValidator(ApartmentRepository apartmentRepository) {
        this.apartmentRepository = apartmentRepository;
    }

    @Override
    public boolean isValid(ApartmentDTO apartmentDTO, ConstraintValidatorContext context) {
        if (apartmentDTO == null) {
            return true;
        }
        String apartmentNumber = apartmentDTO.getApartmentNumber();
        if (apartmentNumber == null || apartmentNumber.isBlank()) {
            return true;
        }
        Apartment existingApartment = apartmentRepository.findByApartmentNumber(apartmentNumber);
        return existingApartment == null || existingApartment.getId().equals(apartmentDTO.getId());
    }
}
