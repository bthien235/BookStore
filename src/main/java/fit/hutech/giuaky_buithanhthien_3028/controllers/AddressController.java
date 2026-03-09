package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.entities.User;
import fit.hutech.giuaky_buithanhthien_3028.services.AddressService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.AddressFormVm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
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
        return (User) authentication.getPrincipal();
    }
}
