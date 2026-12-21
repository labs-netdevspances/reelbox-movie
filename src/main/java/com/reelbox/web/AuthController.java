package com.reelbox.web;

import com.reelbox.config.AppUserDetails;
import com.reelbox.domain.Movie;
import com.reelbox.domain.Role;
import com.reelbox.domain.User;
import com.reelbox.repo.MovieRepository;
import com.reelbox.repo.UserRepository;
import com.reelbox.service.CurrentUser;
import com.reelbox.web.form.RegisterForm;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/auth")
public class AuthController {

    private final UserRepository users;
    private final MovieRepository movies;
    private final PasswordEncoder encoder;
    private final CurrentUser currentUser;
    private final SecurityContextRepository contextRepository = new HttpSessionSecurityContextRepository();

    public AuthController(UserRepository users, MovieRepository movies, PasswordEncoder encoder, CurrentUser currentUser) {
        this.users = users;
        this.movies = movies;
        this.encoder = encoder;
        this.currentUser = currentUser;
    }

    /** Poster URLs for the decorative collage beside the forms. */
    @ModelAttribute("posters")
    List<String> posters() {
        return movies.findTop12ByActiveTrueAndPosterUrlNotNullOrderByImdbRatingDesc().stream()
                .map(Movie::getPosterUrl).toList();
    }

    @GetMapping("/login")
    public String login(@RequestParam(required = false) String next, Model model) {
        if (currentUser.get().isPresent()) return "redirect:/";
        model.addAttribute("next", Flash.safeNext(next));
        return "auth/login";
    }

    @GetMapping("/register")
    public String registerForm(Model model) {
        if (currentUser.get().isPresent()) return "redirect:/";
        model.addAttribute("form", new RegisterForm());
        return "auth/register";
    }

    @PostMapping("/register")
    @Transactional
    public String register(@Valid @ModelAttribute("form") RegisterForm form, BindingResult errors,
                           HttpServletRequest req, HttpServletResponse res, RedirectAttributes ra) {
        String email = form.getEmail() == null ? "" : form.getEmail().strip().toLowerCase();
        if (!errors.hasFieldErrors("email") && users.existsByEmailIgnoreCase(email))
            errors.rejectValue("email", "taken", "An account with this email already exists.");
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirm()))
            errors.rejectValue("confirm", "mismatch", "Passwords must match.");
        if (errors.hasErrors()) return "auth/register";

        User user = new User(email, form.getFirstName().strip(), form.getLastName().strip(), Role.CUSTOMER);
        user.setPhone(blankToNull(form.getPhone()));
        user.setPasswordHash(encoder.encode(form.getPassword()));
        users.save(user);

        // log the new customer straight in
        var principal = AppUserDetails.of(user);
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
        SecurityContextHolder.setContext(context);
        contextRepository.saveContext(context, req, res);

        Flash.add(ra, "success", "Your account has been created. Happy watching!");
        return "redirect:/movies";
    }

    static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
