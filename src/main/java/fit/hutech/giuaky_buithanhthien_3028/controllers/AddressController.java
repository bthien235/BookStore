package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.services.AddressService;
import fit.hutech.giuaky_buithanhthien_3028.services.GhnLocationService;
import fit.hutech.giuaky_buithanhthien_3028.services.UserService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.AddressFormVm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/addresses")
@RequiredArgsConstructor
public class AddressController {
    private final AddressService addressService;
    private final GhnLocationService ghnLocationService;
    private final UserService userService;

    @GetMapping
    public String listAddresses(@RequestParam(value = "editId", required = false) Long editId,
                                @RequestParam(value = "fromCheckout", required = false, defaultValue = "false") boolean fromCheckout,
                                Model model) {
        User currentUser = getCurrentUser();
        model.addAttribute("addresses", addressService.getAddressesByUser(currentUser.getId()));
        model.addAttribute("addressForm", new AddressFormVm());
        model.addAttribute("fromCheckout", fromCheckout);
        if (editId != null) {
            model.addAttribute("editAddress", AddressFormVm.from(addressService.getAddressOfUser(editId, currentUser.getId())));
        }
        return "address/list";
    }

    @PostMapping
    public String createAddress(@Valid @ModelAttribute("addressForm") AddressFormVm addressForm,
                                BindingResult result,
                                @RequestParam(value = "fromCheckout", required = false, defaultValue = "false") boolean fromCheckout,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User currentUser = getCurrentUser();
        if (result.hasErrors()) {
            model.addAttribute("addresses", addressService.getAddressesByUser(currentUser.getId()));
            model.addAttribute("fromCheckout", fromCheckout);
            return "address/list";
        }
        try {
            addressService.createAddress(currentUser, addressForm);
            redirectAttributes.addFlashAttribute("addressMessage", "Đã thêm địa chỉ giao hàng.");
            return fromCheckout ? "redirect:/cart/checkout" : "redirect:/addresses";
        } catch (IllegalArgumentException e) {
            model.addAttribute("addresses", addressService.getAddressesByUser(currentUser.getId()));
            model.addAttribute("fromCheckout", fromCheckout);
            model.addAttribute("addressError", e.getMessage());
            return "address/list";
        }
    }

    @PostMapping("/{id}/update")
    public String updateAddress(@PathVariable Long id,
                                @Valid @ModelAttribute("editAddress") AddressFormVm editForm,
                                BindingResult result,
                                @RequestParam(value = "fromCheckout", required = false, defaultValue = "false") boolean fromCheckout,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        User currentUser = getCurrentUser();
        if (result.hasErrors()) {
            model.addAttribute("addresses", addressService.getAddressesByUser(currentUser.getId()));
            model.addAttribute("addressForm", new AddressFormVm());
            model.addAttribute("fromCheckout", fromCheckout);
            return "address/list";
        }
        try {
            addressService.updateAddress(id, currentUser.getId(), editForm);
            redirectAttributes.addFlashAttribute("addressMessage", "Đã cập nhật địa chỉ.");
            return fromCheckout ? "redirect:/cart/checkout?addressId=" + id : "redirect:/addresses";
        } catch (IllegalArgumentException e) {
            model.addAttribute("addresses", addressService.getAddressesByUser(currentUser.getId()));
            model.addAttribute("addressForm", new AddressFormVm());
            model.addAttribute("fromCheckout", fromCheckout);
            model.addAttribute("addressError", e.getMessage());
            return "address/list";
        }
    }

    @PostMapping("/{id}/default")
    public String setDefaultAddress(@PathVariable Long id,
                                    @RequestParam(value = "fromCheckout", required = false, defaultValue = "false") boolean fromCheckout,
                                    RedirectAttributes redirectAttributes) {
        User currentUser = getCurrentUser();
        try {
            addressService.setDefaultAddress(id, currentUser.getId());
            redirectAttributes.addFlashAttribute("addressMessage", "Đã chọn địa chỉ mặc định.");
            return fromCheckout ? "redirect:/cart/checkout?addressId=" + id : "redirect:/addresses";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("addressError", e.getMessage());
            return fromCheckout ? "redirect:/addresses?fromCheckout=true" : "redirect:/addresses";
        }
    }

    @PostMapping("/{id}/delete")
    public String deleteAddress(@PathVariable Long id,
                                @RequestParam(value = "fromCheckout", required = false, defaultValue = "false") boolean fromCheckout,
                                RedirectAttributes redirectAttributes) {
        User currentUser = getCurrentUser();
        try {
            addressService.deleteAddress(id, currentUser.getId());
            redirectAttributes.addFlashAttribute("addressMessage", "Đã xóa địa chỉ.");
            return fromCheckout ? "redirect:/cart/checkout" : "redirect:/addresses";
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("addressError", e.getMessage());
            return fromCheckout ? "redirect:/addresses?fromCheckout=true" : "redirect:/addresses";
        }
    }

    private User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Object principal = authentication.getPrincipal();

        if (principal instanceof User user) {
            return user;
        }

        if (principal instanceof UserDetails userDetails) {
            return userService.findByUsername(userDetails.getUsername())
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        if (principal instanceof OAuth2User oAuth2User) {
            String email = oAuth2User.getAttribute("email");
            String username = (email != null && !email.isBlank()) ? email : oAuth2User.getName();
            return userService.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        if (principal instanceof String username && !"anonymousUser".equals(username)) {
            return userService.findByUsername(username)
                    .orElseThrow(() -> new IllegalArgumentException("Khong tim thay tai khoan hien tai."));
        }

        throw new IllegalArgumentException("Khong xac dinh duoc nguoi dung hien tai.");
    }

    @GetMapping("/ghn/provinces")
    @ResponseBody
    public ResponseEntity<?> getGhnProvinces() {
        try {
            return ResponseEntity.ok(ghnLocationService.getProvinces().stream()
                    .map(item -> new LocationOption(item.getProvinceId(), item.getProvinceName()))
                    .toList());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorVm(e.getMessage()));
        }
    }

    @GetMapping("/ghn/districts")
    @ResponseBody
    public ResponseEntity<?> getGhnDistricts(@RequestParam Integer provinceId) {
        try {
            return ResponseEntity.ok(ghnLocationService.getDistricts(provinceId).stream()
                    .map(item -> new LocationOption(item.getDistrictId(), item.getDistrictName()))
                    .toList());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorVm(e.getMessage()));
        }
    }

    @GetMapping("/ghn/wards")
    @ResponseBody
    public ResponseEntity<?> getGhnWards(@RequestParam Integer districtId) {
        try {
            return ResponseEntity.ok(ghnLocationService.getWards(districtId).stream()
                    .map(item -> new LocationOption(item.getWardCode(), item.getWardName()))
                    .toList());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(new ErrorVm(e.getMessage()));
        }
    }

    public static class LocationOption {
        private final Object id;
        private final String name;

        public LocationOption(Object id, String name) {
            this.id = id;
            this.name = name;
        }

        public Object getId() {
            return id;
        }

        public String getName() {
            return name;
        }
    }

    public static class ErrorVm {
        private final String message;

        public ErrorVm(String message) {
            this.message = message;
        }

        public String getMessage() {
            return message;
        }
    }
}
