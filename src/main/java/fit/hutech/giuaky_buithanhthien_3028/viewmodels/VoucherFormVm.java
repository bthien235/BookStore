package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import fit.hutech.giuaky_buithanhthien_3028.entities.Voucher;
import fit.hutech.giuaky_buithanhthien_3028.enums.VoucherType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.*;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VoucherFormVm {
    private Long id;
    private String code;

    @NotNull(message = "Vui lòng chọn loại voucher.")
    private VoucherType type;

    @NotNull(message = "Vui lòng nhập giá trị giảm.")
    @DecimalMin(value = "0.0", inclusive = false, message = "Giá trị giảm phải lớn hơn 0.")
    private Double value;

    @DecimalMin(value = "0.0", inclusive = true, message = "Đơn tối thiểu không hợp lệ.")
    private Double minOrder;

    @DecimalMin(value = "0.0", inclusive = true, message = "Giảm tối đa không hợp lệ.")
    private Double maxDiscount;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime startAt;

    @DateTimeFormat(pattern = "yyyy-MM-dd'T'HH:mm")
    private LocalDateTime endAt;

    @DecimalMin(value = "1", inclusive = true, message = "Giới hạn lượt dùng phải từ 1.")
    private Integer usageLimit;

    @DecimalMin(value = "1", inclusive = true, message = "Giới hạn theo user phải từ 1.")
    private Integer perUserLimit;

    @Builder.Default
    private boolean active = true;

    public static VoucherFormVm from(Voucher voucher) {
        return VoucherFormVm.builder()
                .id(voucher.getId())
                .code(voucher.getCode())
                .type(voucher.getType())
                .value(voucher.getValue())
                .minOrder(voucher.getMinOrder())
                .maxDiscount(voucher.getMaxDiscount())
                .startAt(voucher.getStartAt())
                .endAt(voucher.getEndAt())
                .usageLimit(voucher.getUsageLimit())
                .perUserLimit(voucher.getPerUserLimit())
                .active(Boolean.TRUE.equals(voucher.getActive()))
                .build();
    }
}
