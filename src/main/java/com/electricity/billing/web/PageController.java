package com.electricity.billing.web;

import com.electricity.billing.service.BillingService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Server-rendered pages (Thymeleaf). Deliberately free of business logic -
 * all bill calculation lives in {@link BillingService}.
 */
@Controller
public class PageController {

    private final BillingService billingService;

    public PageController(BillingService billingService) {
        this.billingService = billingService;
    }

    /** Dashboard: billing form, tariff card and (client-side) bill history. */
    @GetMapping("/")
    public String dashboard(Model model) {
        model.addAttribute("appName", "Electricity Bill Generator");
        model.addAttribute("companyName", "Metro Power Supply Co. Ltd.");
        model.addAttribute("tariffSlabs", BillingService.tariffSlabs());
        model.addAttribute("fixedCharge", BillingService.FIXED_CHARGE);
        model.addAttribute("maxUnits", BillingService.MAX_UNITS);
        model.addAttribute("currentYear", java.time.Year.now().getValue());
        return "index";
    }
}
