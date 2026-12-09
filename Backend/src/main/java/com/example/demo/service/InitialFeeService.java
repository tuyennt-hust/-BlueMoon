package com.example.demo.service;

import com.example.demo.dto.InitialFeeResult;
import java.time.LocalDate;

public interface InitialFeeService {
    /** effectiveFrom is the original residence date, including for late entry and retry. */
    InitialFeeResult ensureInitialFees(Long householdId, LocalDate effectiveFrom);
}
