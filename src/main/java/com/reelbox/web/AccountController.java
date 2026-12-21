package com.reelbox.web;

import com.reelbox.domain.Payment;
import com.reelbox.domain.User;
import com.reelbox.repo.PaymentRepository;
import com.reelbox.repo.RentalRepository;
import com.reelbox.repo.ReviewRepository;
import com.reelbox.repo.WishlistRepository;
import com.reelbox.service.CurrentUser;
import com.reelbox.service.RentalService;
import com.reelbox.web.form.PasswordForm;
import com.reelbox.web.form.ProfileForm;
import jakarta.validation.Valid;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/account")
public class AccountController {

    private final CurrentUser currentUser;
    private final RentalRepository rentals;
    private final ReviewRepository reviews;
    private final PaymentRepository payments;
    private final WishlistRepository wishlist;
    private final RentalService rentalService;
    private final PasswordEncoder encoder;

    public AccountController(CurrentUser currentUser, RentalRepository rentals, ReviewRepository reviews,
                             PaymentRepository payments, WishlistRepository wishlist, RentalService rentalService,
                             PasswordEncoder encoder) {
        this.currentUser = currentUser;
        this.rentals = rentals;
        this.reviews = reviews;
        this.payments = payments;
        this.wishlist = wishlist;
        this.rentalService = rentalService;
        this.encoder = encoder;
    }

    @GetMapping("/profile")
    public String profile(Model model) {
        User me = currentUser.require();
        ProfileForm form = new ProfileForm();
        form.setFirstName(me.getFirstName());
        form.setLastName(me.getLastName());
        form.setPhone(me.getPhone());
        form.setAddress(me.getAddress());
        model.addAttribute("form", form);
        return profilePage(me, model);
    }

    @PostMapping("/profile")
    @Transactional
    public String saveProfile(@Valid @ModelAttribute("form") ProfileForm form, BindingResult errors, Model model,
                              RedirectAttributes ra) {
        User me = currentUser.require();
        if (errors.hasErrors()) return profilePage(me, model);
        me.setFirstName(form.getFirstName().strip());
        me.setLastName(form.getLastName().strip());
        me.setPhone(AuthController.blankToNull(form.getPhone()));
        me.setAddress(AuthController.blankToNull(form.getAddress()));
        Flash.add(ra, "success", "Profile updated.");
        return "redirect:/account/profile";
    }

    private String profilePage(User me, Model model) {
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("Rentals", rentals.countByUser(me));
        stats.put("Active", rentals.countByUserAndReturnedAtIsNull(me));
        stats.put("Reviews", reviews.countByUser(me));
        stats.put("Fees due", Fmt.money(rentalService.outstandingBalance(me)));
        model.addAttribute("stats", stats);
        return "account/profile";
    }

    @GetMapping("/password")
    public String passwordForm(Model model) {
        model.addAttribute("form", new PasswordForm());
        return "account/password";
    }

    @PostMapping("/password")
    @Transactional
    public String changePassword(@Valid @ModelAttribute("form") PasswordForm form, BindingResult errors,
                                 RedirectAttributes ra) {
        User me = currentUser.require();
        if (form.getNewPassword() != null && !form.getNewPassword().equals(form.getConfirm()))
            errors.rejectValue("confirm", "mismatch", "Passwords must match.");
        if (!errors.hasFieldErrors("currentPassword") && !encoder.matches(form.getCurrentPassword(), me.getPasswordHash()))
            errors.rejectValue("currentPassword", "wrong", "Current password is incorrect.");
        if (errors.hasErrors()) return "account/password";
        me.setPasswordHash(encoder.encode(form.getNewPassword()));
        Flash.add(ra, "success", "Password changed.");
        return "redirect:/account/profile";
    }

    @GetMapping("/wishlist")
    public String wishlist(Model model) {
        model.addAttribute("items", wishlist.findByUserOrderByCreatedAtDesc(currentUser.require()));
        return "account/wishlist";
    }

    @GetMapping("/payments")
    public String payments(Model model) {
        List<Payment> rows = payments.findByUserOrderByCreatedAtDesc(currentUser.require());
        model.addAttribute("payments", rows);
        model.addAttribute("total", rows.stream().map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add));
        return "account/payments";
    }
}
