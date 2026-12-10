package com.example.demo.dto;

import java.util.List;

public record InitialFeeResult(List<Item> items) {
    public InitialFeeResult {
        items = List.copyOf(items);
    }

    public enum NotApplicableReason {
        /** Fee genuinely does not apply to this household (e.g. another household is the period payer, or schedule was cancelled). */
        GENUINELY_NOT_APPLICABLE,
        /** Effective date or household residence data is invalid / out of range; must never count toward COMPLETED. */
        INVALID_DATA_OR_EFFECTIVE_DATE
    }

    public record Item(String feeCode, Status status, Long billId, String reason,
                       NotApplicableReason notApplicableReason) {
        public Item(String feeCode, Status status, Long billId, String reason) {
            this(feeCode, status, billId, reason,
                    status == Status.NOT_APPLICABLE ? NotApplicableReason.GENUINELY_NOT_APPLICABLE : null);
        }

        public static Item genuinelyNotApplicable(String feeCode, String reason) {
            return new Item(feeCode, Status.NOT_APPLICABLE, null, reason,
                    NotApplicableReason.GENUINELY_NOT_APPLICABLE);
        }

        public static Item invalidNotApplicable(String feeCode, String reason) {
            return new Item(feeCode, Status.NOT_APPLICABLE, null, reason,
                    NotApplicableReason.INVALID_DATA_OR_EFFECTIVE_DATE);
        }

        public boolean isInvalidDataOrEffectiveDate() {
            return status == Status.NOT_APPLICABLE
                    && notApplicableReason == NotApplicableReason.INVALID_DATA_OR_EFFECTIVE_DATE;
        }

        public boolean isGenuinelyNotApplicable() {
            return status == Status.NOT_APPLICABLE
                    && notApplicableReason == NotApplicableReason.GENUINELY_NOT_APPLICABLE;
        }
    }

    public enum Status {
        CREATED, ALREADY_EXISTS, WAITING_FOR_PERIOD, NEEDS_REVIEW, NOT_APPLICABLE
    }
}
