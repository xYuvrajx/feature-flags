package com.featureflags.sample;

import com.featureflags.sample.CheckoutDto.CheckoutResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class CheckoutController {

    private final CheckoutService checkoutService;

    public CheckoutController(CheckoutService checkoutService) {
        this.checkoutService = checkoutService;
    }

    @GetMapping("/api/checkout")
    ResponseEntity<CheckoutResponse> checkout(@RequestParam String userId, @RequestParam String country) {
        String checkout = checkoutService.checkoutFor(userId, country);
        CheckoutResponse response = new CheckoutResponse(userId, country, checkout);
        return ResponseEntity.status(HttpStatus.OK).body(response);
    }
}
