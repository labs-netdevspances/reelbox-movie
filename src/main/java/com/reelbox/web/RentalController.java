package com.reelbox.web;

import com.reelbox.config.RentalProperties;
import com.reelbox.domain.*;
import com.reelbox.repo.MovieRepository;
import com.reelbox.repo.RentalRepository;
import com.reelbox.service.CurrentUser;
import com.reelbox.service.LateFees;
import com.reelbox.service.RentalException;
import com.reelbox.service.RentalService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/rentals")
public class RentalController {

    private final MovieRepository movies;
    private final RentalRepository rentals;
    private final RentalService service;
    private final LateFees fees;
    private final CurrentUser currentUser;
    private final RentalProperties props;

    public RentalController(MovieRepository movies, RentalRepository rentals, RentalService service, LateFees fees,
                            CurrentUser currentUser, RentalProperties props) {
        this.movies = movies;
        this.rentals = rentals;
        this.service = service;
        this.fees = fees;
        this.currentUser = currentUser;
        this.props = props;
    }

    @ModelAttribute("methods")
    PaymentMethod[] methods() {
        return PaymentMethod.values();
    }

    @GetMapping("/checkout/{movieId}")
    public String checkout(@PathVariable Long movieId, @RequestParam(required = false) Integer days, Model model) {
        Movie movie = movies.findById(movieId).filter(Movie::isActive).orElseThrow(NotFound::of);
        int d = Math.max(1, Math.min(days == null ? props.defaultDays() : days, props.maxDays()));
        model.addAttribute("movie", movie);
        model.addAttribute("days", d);
        model.addAttribute("total", service.quote(movie, d));
        model.addAttribute("blocker", service.blocker(currentUser.require()).orElse(null));
        return "rentals/checkout";
    }

    @PostMapping("/checkout/{movieId}")
    public String rent(@PathVariable Long movieId, @RequestParam int days,
                       @RequestParam(required = false) PaymentMethod method, RedirectAttributes ra) {
        try {
            Rental r = service.rent(currentUser.require(), movieId, days, method);
            Flash.add(ra, "success", "Enjoy “" + r.getMovie().getTitle() + "”! It's due back on " + Fmt.date(r.getDueAt()) + ".");
            return "redirect:/rentals";
        } catch (RentalException e) {
            Flash.add(ra, "danger", e.getMessage());
            return "redirect:/rentals/checkout/" + movieId + "?days=" + days;
        }
    }

    @GetMapping
    public String myRentals(Model model) {
        User me = currentUser.require();
        model.addAttribute("active", rentals.findByUserAndReturnedAtIsNullOrderByDueAtAsc(me));
        model.addAttribute("history", rentals.findTop100ByUserAndReturnedAtIsNotNullOrderByReturnedAtDesc(me));
        model.addAttribute("balance", service.outstandingBalance(me));
        return "rentals/list";
    }

    @PostMapping("/{id}/return")
    public String returnMovie(@PathVariable Long id, RedirectAttributes ra) {
        Rental rental = own(id);
        try {
            service.returnRental(rental);
        } catch (RentalException e) {
            Flash.add(ra, "warning", e.getMessage());
            return "redirect:/rentals";
        }
        String title = rental.getMovie().getTitle();
        if (rental.getLateFee().signum() > 0) {
            Flash.add(ra, "warning", "“" + title + "” returned " + Fmt.plural(fees.daysLate(rental), "day")
                    + " late. A late fee of " + Fmt.money(rental.getLateFee()) + " is due.");
            return "redirect:/rentals/" + id + "/pay";
        }
        Flash.add(ra, "success", "Thanks for returning “" + title + "” on time!");
        return "redirect:/rentals";
    }

    @GetMapping("/{id}/pay")
    public String payForm(@PathVariable Long id, Model model, RedirectAttributes ra) {
        Rental rental = own(id);
        if (!rental.isFeeOutstanding()) {
            Flash.add(ra, "info", "Nothing to pay for this rental.");
            return "redirect:/rentals";
        }
        model.addAttribute("rental", rental);
        return "rentals/pay";
    }

    @PostMapping("/{id}/pay")
    public String pay(@PathVariable Long id, @RequestParam(required = false) PaymentMethod method, RedirectAttributes ra) {
        try {
            Payment p = service.payLateFee(own(id), method);
            Flash.add(ra, "success", "Payment received (ref " + p.getReference() + "). Thank you!");
            return "redirect:/rentals";
        } catch (RentalException e) {
            Flash.add(ra, "danger", e.getMessage());
            return "redirect:/rentals/" + id + "/pay";
        }
    }

    /** A rental of the logged-in user; someone else's looks like it doesn't exist. */
    private Rental own(Long id) {
        User me = currentUser.require();
        return rentals.findById(id).filter(r -> r.getUser().getId().equals(me.getId())).orElseThrow(NotFound::of);
    }
}
