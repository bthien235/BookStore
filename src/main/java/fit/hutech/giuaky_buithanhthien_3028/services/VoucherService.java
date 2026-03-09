package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.Voucher;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IVoucherRepository;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.VoucherFormVm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = {Exception.class, Throwable.class})
public class VoucherService {
    private static final String CODE_PREFIX = "BOOK";
    private static final String CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_RANDOM_LENGTH = 8;
    private static final int MAX_GENERATE_RETRY = 20;

    private final IVoucherRepository voucherRepository;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional(readOnly = true)
    public List<Voucher> getAllVouchers() {
        return voucherRepository.findAllByOrderByIdDesc();
    }

    @Transactional(readOnly = true)
    public Voucher getVoucherById(Long id) {
        return voucherRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy voucher."));
    }

    public Voucher createVoucher(VoucherFormVm form) {
        validateForm(form);
        Voucher voucher = mapToVoucher(new Voucher(), form);
        voucher.setCode(generateUniqueCode());
        voucher.setUsedCount(0);
        return voucherRepository.save(voucher);
    }

    public Voucher updateVoucher(Long id, VoucherFormVm form) {
        Voucher voucher = getVoucherById(id);
        validateForm(form);
        mapToVoucher(voucher, form);
        return voucherRepository.save(voucher);
    }

    public void toggleActive(Long id) {
        Voucher voucher = getVoucherById(id);
        voucher.setActive(!Boolean.TRUE.equals(voucher.getActive()));
        voucherRepository.save(voucher);
    }

    private Voucher mapToVoucher(Voucher voucher, VoucherFormVm form) {
        voucher.setType(form.getType());
        voucher.setValue(form.getValue());
        voucher.setMinOrder(form.getMinOrder());
        voucher.setMaxDiscount(form.getMaxDiscount());
        voucher.setStartAt(form.getStartAt());
        voucher.setEndAt(form.getEndAt());
        voucher.setUsageLimit(form.getUsageLimit());
        voucher.setPerUserLimit(form.getPerUserLimit() == null ? 1 : form.getPerUserLimit());
        voucher.setActive(form.isActive());
        return voucher;
    }

    private void validateForm(VoucherFormVm form) {
        if (form == null || form.getType() == null) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ thông tin voucher.");
        }
        if (form.getEndAt() != null && form.getStartAt() != null && form.getEndAt().isBefore(form.getStartAt())) {
            throw new IllegalArgumentException("Thời gian kết thúc phải sau thời gian bắt đầu.");
        }
        if (form.getType().name().equals("PERCENT") && form.getValue() != null && form.getValue() > 100D) {
            throw new IllegalArgumentException("Voucher phần trăm không được vượt quá 100.");
        }
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_GENERATE_RETRY; attempt++) {
            StringBuilder randomPart = new StringBuilder(CODE_RANDOM_LENGTH);
            for (int i = 0; i < CODE_RANDOM_LENGTH; i++) {
                int randomIndex = secureRandom.nextInt(CODE_CHARS.length());
                randomPart.append(CODE_CHARS.charAt(randomIndex));
            }
            String code = (CODE_PREFIX + "-" + randomPart).toUpperCase(Locale.ROOT);
            if (!voucherRepository.existsByCodeIgnoreCase(code)) {
                return code;
            }
        }
        throw new IllegalStateException("Không thể sinh mã voucher mới. Vui lòng thử lại.");
    }
}
