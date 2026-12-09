package com.example.demo.dto;

import com.example.demo.enums.ApartmentStatus;
import com.example.demo.enums.ApartmentType;
import com.example.demo.validation.UniqueApartmentNumber;
import jakarta.validation.constraints.*;
import lombok.*;


@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
@UniqueApartmentNumber(message = "Số căn hộ đã tồn tại")
public class ApartmentDTO {
    private Long id;

    @NotBlank(message = "Số căn hộ là cần thiết")
    private String apartmentNumber;

    @NotBlank(message = "Số phòng là cần thiết")
    private String roomNumber;

    @NotNull(message = "Số tầng là cần thiết")
    @Min(value = 1, message = "vui lòng nhập vào số tầng hợp lệ")
    private Integer floor;

    @NotNull(message = "Diện tích là cần thiết")
    @DecimalMin(value = "10.0", message = "vui lòng nhập vào diện tích hợp lệ")
    private Double area;

    private ApartmentStatus status;

    @NotNull(message = "Loại căn hộ là cần thiết")
    private ApartmentType type;
}
