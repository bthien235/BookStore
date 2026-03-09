package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.daos.Cart;
import fit.hutech.giuaky_buithanhthien_3028.entities.Address;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.entities.Voucher;
import fit.hutech.giuaky_buithanhthien_3028.entities.VoucherUsage;
import fit.hutech.giuaky_buithanhthien_3028.enums.VoucherType;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IVoucherRepository;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IVoucherUsageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = {Exception.class, Throwable.class})
public class PricingService {
    private final IVoucherRepository voucherRepository;
    private final IVoucherUsageRepository voucherUsageRepository;
    private final GhnLocationService ghnLocationService;

    @Value("${checkout.shipping.free-threshold:500000}")
    private BigDecimal freeShippingThreshold;

    @Value("${checkout.shipping.default-fee:30000}")
    private BigDecimal defaultShippingFee;

    @Value("${checkout.shipping.main-city-fee:20000}")
    private BigDecimal mainCityShippingFee;

    @Value("${checkout.shipping.main-cities:ho chi minh,ha noi}")
    private String mainCitiesConfig;

    @Value("${checkout.shipping.same-district-fee:15000}")
    private BigDecimal sameDistrictShippingFee;

    @Value("${checkout.shipping.same-province-fee:25000}")
    private BigDecimal sameProvinceShippingFee;

    @Value("${checkout.shipping.other-province-fee:35000}")
    private BigDecimal otherProvinceShippingFee;

    @Value("${ghn.shop.province-id:0}")
    private Integer shopProvinceId;

    @Value("${ghn.shop.district-id:0}")
    private Integer shopDistrictId;

    @Value("${ghn.shipping.fallback-on-error:true}")
    private boolean ghnFallbackOnError;

    @Value("${ghn.shipping.weight-per-item:300}")
    private Integer ghnWeightPerItem;

    public record CheckoutPricing(
            BigDecimal subtotal,
            BigDecimal shippingFee,
            BigDecimal discountAmount,
            BigDecimal finalTotal,
            Voucher voucher
    ) {
        public double subtotalAsDouble() {
            return subtotal.doubleValue();
        }

        public double shippingFeeAsDouble() {
            return shippingFee.doubleValue();
        }

        public double discountAmountAsDouble() {
            return discountAmount.doubleValue();
        }

        public double finalTotalAsDouble() {
            return finalTotal.doubleValue();
        }

        public String appliedVoucherCode() {
            return voucher == null ? null : voucher.getCode();
        }
    }

    @Transactional(readOnly = true)
    public CheckoutPricing calculateCheckout(Cart cart, Address address, String voucherCode, Long userId) {
        if (cart == null || cart.getCartItems().isEmpty()) {
            throw new IllegalArgumentException("Giỏ hàng đang trống.");
        }
        if (address == null) {
            throw new IllegalArgumentException("Vui lòng chọn địa chỉ giao hàng.");
        }

        BigDecimal subtotal = normalizeMoney(cart.getCartItems().stream()
                .map(item -> BigDecimal.valueOf(item.getPrice() == null ? 0 : item.getPrice())
                        .multiply(BigDecimal.valueOf(item.getQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add));

        BigDecimal shippingFee = calculateShippingFee(subtotal, address, cart);
        Voucher voucher = resolveVoucher(voucherCode, subtotal, userId);
        BigDecimal discountAmount = voucher == null ? BigDecimal.ZERO : calculateDiscount(voucher, subtotal);
        BigDecimal finalTotal = normalizeMoney(subtotal.add(shippingFee).subtract(discountAmount));
        if (finalTotal.compareTo(BigDecimal.ZERO) < 0) {
            finalTotal = BigDecimal.ZERO;
        }

        return new CheckoutPricing(subtotal, shippingFee, discountAmount, finalTotal, voucher);
    }

    public void consumeVoucher(Voucher voucher, User user, String invoiceId) {
        if (voucher == null || user == null || invoiceId == null || invoiceId.isBlank()) {
            return;
        }

        VoucherUsage usage = VoucherUsage.builder()
                .voucher(voucher)
                .user(user)
                .invoiceId(invoiceId)
                .usedAt(LocalDateTime.now())
                .build();
        voucherUsageRepository.save(usage);

        int usedCount = voucher.getUsedCount() == null ? 0 : voucher.getUsedCount();
        voucher.setUsedCount(usedCount + 1);
        voucherRepository.save(voucher);
    }

    public void releaseVoucherUsage(String invoiceId) {
        if (invoiceId == null || invoiceId.isBlank()) {
            return;
        }

        List<VoucherUsage> usages = voucherUsageRepository.findByInvoiceId(invoiceId);
        if (usages.isEmpty()) {
            return;
        }

        for (VoucherUsage usage : usages) {
            Voucher voucher = usage.getVoucher();
            if (voucher == null) {
                continue;
            }
            int usedCount = voucher.getUsedCount() == null ? 0 : voucher.getUsedCount();
            voucher.setUsedCount(Math.max(usedCount - 1, 0));
            voucherRepository.save(voucher);
        }
        voucherUsageRepository.deleteByInvoiceId(invoiceId);
    }

    private BigDecimal calculateShippingFee(BigDecimal subtotal, Address address, Cart cart) {
        if (subtotal.compareTo(safeMoney(freeShippingThreshold)) >= 0) {
            return BigDecimal.ZERO;
        }

        BigDecimal ghnFee = tryCalculateByGhn(subtotal, address, cart);
        if (ghnFee != null) {
            return ghnFee;
        }

        if (canUseGhnZonePricing(address)) {
            if (address.getDistrictId().equals(shopDistrictId)) {
                return safeMoney(sameDistrictShippingFee);
            }
            if (address.getProvinceId().equals(shopProvinceId)) {
                return safeMoney(sameProvinceShippingFee);
            }
            return safeMoney(otherProvinceShippingFee);
        }

        Set<String> mainCities = Arrays.stream(mainCitiesConfig.split(","))
                .map(value -> value == null ? "" : value.trim().toLowerCase(Locale.ROOT))
                .filter(value -> !value.isBlank())
                .collect(Collectors.toSet());

        String normalizedCity = address == null || address.getCity() == null
                ? ""
                : address.getCity().trim().toLowerCase(Locale.ROOT);
        boolean isMainCity = mainCities.stream().anyMatch(normalizedCity::contains);
        return isMainCity ? safeMoney(mainCityShippingFee) : safeMoney(defaultShippingFee);
    }

    private boolean canUseGhnZonePricing(Address address) {
        return address != null
                && address.getProvinceId() != null
                && address.getDistrictId() != null
                && shopProvinceId != null
                && shopDistrictId != null
                && shopProvinceId > 0
                && shopDistrictId > 0;
    }

    private BigDecimal tryCalculateByGhn(BigDecimal subtotal, Address address, Cart cart) {
        if (!canCallGhnFee(address)) {
            return null;
        }

        try {
            int estimatedWeight = estimateWeight(cart);
            return normalizeMoney(ghnLocationService.calculateShippingFee(
                    shopDistrictId,
                    address.getWardCode(),
                    address.getDistrictId(),
                    safeMoney(subtotal),
                    estimatedWeight
            ));
        } catch (IllegalArgumentException e) {
            if (ghnFallbackOnError) {
                return null;
            }
            throw e;
        }
    }

    private boolean canCallGhnFee(Address address) {
        return address != null
                && address.getDistrictId() != null
                && address.getDistrictId() > 0
                && address.getWardCode() != null
                && !address.getWardCode().isBlank()
                && shopDistrictId != null
                && shopDistrictId > 0;
    }

    private int estimateWeight(Cart cart) {
        int unitWeight = ghnWeightPerItem == null || ghnWeightPerItem <= 0 ? 300 : ghnWeightPerItem;
        int quantity = cart == null ? 1 : Math.max(1, cart.getCartItems().stream()
                .mapToInt(item -> Math.max(item.getQuantity(), 0))
                .sum());
        return Math.max(unitWeight * quantity, 100);
    }

    private Voucher resolveVoucher(String voucherCode, BigDecimal subtotal, Long userId) {
        if (voucherCode == null || voucherCode.trim().isEmpty()) {
            return null;
        }
        String normalizedCode = voucherCode.trim();
        Voucher voucher = voucherRepository.findByCodeIgnoreCaseAndActiveTrue(normalizedCode)
                .orElseThrow(() -> new IllegalArgumentException("Mã giảm giá không tồn tại hoặc đã ngừng áp dụng."));

        LocalDateTime now = LocalDateTime.now();
        if (voucher.getStartAt() != null && now.isBefore(voucher.getStartAt())) {
            throw new IllegalArgumentException("Mã giảm giá chưa đến thời gian sử dụng.");
        }
        if (voucher.getEndAt() != null && now.isAfter(voucher.getEndAt())) {
            throw new IllegalArgumentException("Mã giảm giá đã hết hạn.");
        }
        if (voucher.getMinOrder() != null && subtotal.compareTo(BigDecimal.valueOf(voucher.getMinOrder())) < 0) {
            throw new IllegalArgumentException("Đơn hàng chưa đạt giá trị tối thiểu để dùng mã giảm giá.");
        }

        int usedCount = voucher.getUsedCount() == null ? 0 : voucher.getUsedCount();
        if (voucher.getUsageLimit() != null && usedCount >= voucher.getUsageLimit()) {
            throw new IllegalArgumentException("Mã giảm giá đã hết lượt sử dụng.");
        }

        if (userId != null && voucher.getPerUserLimit() != null) {
            long perUserUsedCount = voucherUsageRepository.countByVoucherIdAndUserId(voucher.getId(), userId);
            if (perUserUsedCount >= voucher.getPerUserLimit()) {
                throw new IllegalArgumentException("Bạn đã dùng hết lượt cho mã giảm giá này.");
            }
        }
        return voucher;
    }

    private BigDecimal calculateDiscount(Voucher voucher, BigDecimal subtotal) {
        if (voucher.getValue() == null || voucher.getValue() <= 0) {
            return BigDecimal.ZERO;
        }
        BigDecimal discount;
        if (voucher.getType() == VoucherType.PERCENT) {
            discount = subtotal.multiply(BigDecimal.valueOf(voucher.getValue()))
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
        } else {
            discount = BigDecimal.valueOf(voucher.getValue());
        }

        if (voucher.getMaxDiscount() != null && voucher.getMaxDiscount() > 0) {
            discount = discount.min(BigDecimal.valueOf(voucher.getMaxDiscount()));
        }
        if (discount.compareTo(subtotal) > 0) {
            discount = subtotal;
        }
        return normalizeMoney(discount);
    }

    private BigDecimal normalizeMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.setScale(0, RoundingMode.HALF_UP);
    }

    private BigDecimal safeMoney(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value.max(BigDecimal.ZERO);
    }
}
