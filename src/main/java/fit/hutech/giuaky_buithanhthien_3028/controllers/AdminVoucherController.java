package fit.hutech.giuaky_buithanhthien_3028.controllers;

import fit.hutech.giuaky_buithanhthien_3028.enums.VoucherType;
import fit.hutech.giuaky_buithanhthien_3028.services.VoucherService;
import fit.hutech.giuaky_buithanhthien_3028.viewmodels.VoucherFormVm;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/admin/vouchers")
@RequiredArgsConstructor
@PreAuthorize("hasAuthority('ADMIN')")
public class AdminVoucherController {
    private final VoucherService voucherService;

    @GetMapping
    public String listVouchers(@RequestParam(value = "editId", required = false) Long editId, Model model) {
        model.addAttribute("vouchers", voucherService.getAllVouchers());
        model.addAttribute("voucherTypes", VoucherType.values());
        model.addAttribute("voucherForm", new VoucherFormVm());
        if (editId != null) {
            model.addAttribute("editVoucher", VoucherFormVm.from(voucherService.getVoucherById(editId)));
        }
        return "voucher/list";
    }

    @PostMapping
    public String createVoucher(@Valid @ModelAttribute("voucherForm") VoucherFormVm voucherForm,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("vouchers", voucherService.getAllVouchers());
            model.addAttribute("voucherTypes", VoucherType.values());
            return "voucher/list";
        }
        try {
            var createdVoucher = voucherService.createVoucher(voucherForm);
            redirectAttributes.addFlashAttribute("voucherMessage", "Đã tạo voucher mới: " + createdVoucher.getCode());
            return "redirect:/admin/vouchers";
        } catch (IllegalArgumentException e) {
            model.addAttribute("vouchers", voucherService.getAllVouchers());
            model.addAttribute("voucherTypes", VoucherType.values());
            model.addAttribute("voucherError", e.getMessage());
            return "voucher/list";
        }
    }

    @PostMapping("/{id}/update")
    public String updateVoucher(@PathVariable Long id,
                                @Valid @ModelAttribute("editVoucher") VoucherFormVm editVoucher,
                                BindingResult bindingResult,
                                Model model,
                                RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            model.addAttribute("vouchers", voucherService.getAllVouchers());
            model.addAttribute("voucherTypes", VoucherType.values());
            model.addAttribute("voucherForm", new VoucherFormVm());
            return "voucher/list";
        }
        try {
            voucherService.updateVoucher(id, editVoucher);
            redirectAttributes.addFlashAttribute("voucherMessage", "Đã cập nhật voucher.");
            return "redirect:/admin/vouchers";
        } catch (IllegalArgumentException e) {
            model.addAttribute("vouchers", voucherService.getAllVouchers());
            model.addAttribute("voucherTypes", VoucherType.values());
            model.addAttribute("voucherForm", new VoucherFormVm());
            model.addAttribute("voucherError", e.getMessage());
            return "voucher/list";
        }
    }

    @PostMapping("/{id}/toggle-active")
    public String toggleActive(@PathVariable Long id, RedirectAttributes redirectAttributes) {
        try {
            voucherService.toggleActive(id);
            redirectAttributes.addFlashAttribute("voucherMessage", "Đã cập nhật trạng thái voucher.");
        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("voucherError", e.getMessage());
        }
        return "redirect:/admin/vouchers";
    }
}
