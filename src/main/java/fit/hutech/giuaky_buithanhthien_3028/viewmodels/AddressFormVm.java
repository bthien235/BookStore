package fit.hutech.giuaky_buithanhthien_3028.viewmodels;

import fit.hutech.giuaky_buithanhthien_3028.entities.Address;
import fit.hutech.giuaky_buithanhthien_3028.validators.annotations.ValidPhone;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@ToString
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AddressFormVm {
    private Long id;

    @NotBlank(message = "Vui lòng nhập tên người nhận.")
    @Size(max = 120, message = "Tên người nhận tối đa 120 ký tự.")
    private String receiverName;

    @NotBlank(message = "Vui lòng nhập số điện thoại.")
    @ValidPhone
    private String phone;

    @NotBlank(message = "Vui lòng nhập địa chỉ chi tiết.")
    @Size(max = 255, message = "Địa chỉ chi tiết tối đa 255 ký tự.")
    private String line1;

    @Size(max = 120, message = "Phường/Xã tối đa 120 ký tự.")
    private String ward;

    @NotBlank(message = "Vui lòng chọn phường/xã theo GHN.")
    @Size(max = 32, message = "Mã phường/xã không hợp lệ.")
    private String wardCode;

    @NotNull(message = "Vui lòng chọn Quận/Huyện theo GHN.")
    private Integer districtId;

    @NotBlank(message = "Vui lòng nhập Quận/Huyện.")
    @Size(max = 120, message = "Quận/Huyện tối đa 120 ký tự.")
    private String district;

    @NotNull(message = "Vui lòng chọn Tỉnh/Thành phố theo GHN.")
    private Integer provinceId;

    @NotBlank(message = "Vui lòng nhập Tỉnh/Thành phố.")
    @Size(max = 120, message = "Tỉnh/Thành phố tối đa 120 ký tự.")
    private String city;

    @Builder.Default
    private boolean isDefault = false;

    public boolean getIsDefault() {
        return isDefault;
    }

    public void setIsDefault(boolean aDefault) {
        isDefault = aDefault;
    }

    public static AddressFormVm from(Address address) {
        return AddressFormVm.builder()
                .id(address.getId())
                .receiverName(address.getReceiverName())
                .phone(address.getPhone())
                .line1(address.getLine1())
                .ward(address.getWard())
                .wardCode(address.getWardCode())
                .districtId(address.getDistrictId())
                .district(address.getDistrict())
                .provinceId(address.getProvinceId())
                .city(address.getCity())
                .isDefault(Boolean.TRUE.equals(address.getIsDefault()))
                .build();
    }
}
