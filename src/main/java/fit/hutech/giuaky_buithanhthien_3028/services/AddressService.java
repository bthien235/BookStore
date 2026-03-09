package fit.hutech.giuaky_buithanhthien_3028.services;

import fit.hutech.giuaky_buithanhthien_3028.entities.Address;
import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.repositories.IAddressRepository;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.AddressFormVm;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(rollbackFor = {Exception.class, Throwable.class})
public class AddressService {
    private final IAddressRepository addressRepository;

    @Transactional(readOnly = true)
    public List<Address> getAddressesByUser(Long userId) {
        return addressRepository.findByUserIdOrderByIsDefaultDescIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public Address getAddressOfUser(Long addressId, Long userId) {
        return addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy địa chỉ giao hàng."));
    }

    @Transactional(readOnly = true)
    public Address getDefaultAddressOrNull(Long userId) {
        return addressRepository.findFirstByUserIdAndIsDefaultTrue(userId).orElse(null);
    }

    public Address createAddress(User user, AddressFormVm form) {
        validateForm(form);
        Address address = Address.builder()
                .user(user)
                .receiverName(form.getReceiverName().trim())
                .phone(form.getPhone().trim())
                .line1(form.getLine1().trim())
                .ward(normalizeOptional(form.getWard()))
                .wardCode(form.getWardCode().trim())
                .districtId(form.getDistrictId())
                .district(form.getDistrict().trim())
                .provinceId(form.getProvinceId())
                .city(form.getCity().trim())
                .build();

        long currentAddressCount = addressRepository.countByUserId(user.getId());
        boolean shouldDefault = form.getIsDefault() || currentAddressCount == 0;
        if (shouldDefault) {
            addressRepository.clearDefaultByUserId(user.getId());
            address.setIsDefault(true);
        }
        return addressRepository.save(address);
    }

    public Address updateAddress(Long addressId, Long userId, AddressFormVm form) {
        validateForm(form);
        Address address = getAddressOfUser(addressId, userId);
        address.setReceiverName(form.getReceiverName().trim());
        address.setPhone(form.getPhone().trim());
        address.setLine1(form.getLine1().trim());
        address.setWard(normalizeOptional(form.getWard()));
        address.setWardCode(form.getWardCode().trim());
        address.setDistrictId(form.getDistrictId());
        address.setDistrict(form.getDistrict().trim());
        address.setProvinceId(form.getProvinceId());
        address.setCity(form.getCity().trim());

        if (form.getIsDefault()) {
            addressRepository.clearDefaultByUserId(userId);
            address.setIsDefault(true);
        }
        return addressRepository.save(address);
    }

    public void deleteAddress(Long addressId, Long userId) {
        Address address = getAddressOfUser(addressId, userId);
        boolean wasDefault = Boolean.TRUE.equals(address.getIsDefault());
        addressRepository.delete(address);

        if (wasDefault) {
            List<Address> remaining = getAddressesByUser(userId);
            if (!remaining.isEmpty()) {
                Address first = remaining.get(0);
                addressRepository.clearDefaultByUserId(userId);
                first.setIsDefault(true);
                addressRepository.save(first);
            }
        }
    }

    public void setDefaultAddress(Long addressId, Long userId) {
        Address address = getAddressOfUser(addressId, userId);
        addressRepository.clearDefaultByUserId(userId);
        address.setIsDefault(true);
        addressRepository.save(address);
    }

    private void validateForm(AddressFormVm form) {
        if (form == null) {
            throw new IllegalArgumentException("Dữ liệu địa chỉ không hợp lệ.");
        }
        if (isBlank(form.getReceiverName()) || isBlank(form.getPhone()) || isBlank(form.getLine1())
                || isBlank(form.getDistrict()) || isBlank(form.getCity())
                || isBlank(form.getWardCode()) || form.getDistrictId() == null || form.getProvinceId() == null) {
            throw new IllegalArgumentException("Vui lòng nhập đầy đủ thông tin địa chỉ giao hàng.");
        }
    }

    private String normalizeOptional(String input) {
        return isBlank(input) ? null : input.trim();
    }

    private boolean isBlank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
