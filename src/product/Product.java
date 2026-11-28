package product;

import java.math.BigDecimal;
import java.util.List;

public record Product(
        int id, String name, BigDecimal price, String expirationDate,
        int categoryId, String category, long quantity, int lowStockThreshold,
        String restockDate, Integer daysUntilExpiry, ExpiryStatus expiryStatus,
        boolean active, long totalQuantity, List<Batch> batches
) {
    public record Batch(
            int id, int quantity, Integer receivedQuantity, String expirationDate,
            String restockDate, Integer daysUntilExpiry, ExpiryStatus expiryStatus
    ) {}

    public enum ExpiryStatus {
        NO_EXPIRY, EXPIRED, EXPIRES_TODAY, EXPIRING_SOON, WITHIN_DATE;

        public static ExpiryStatus fromDays(Integer days) {
            if (days == null) return NO_EXPIRY;
            if (days < 0) return EXPIRED;
            if (days == 0) return EXPIRES_TODAY;
            if (days <= 7) return EXPIRING_SOON;
            return WITHIN_DATE;
        }
    }
}
