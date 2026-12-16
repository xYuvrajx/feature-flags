package com.featureflags.sample;

public final class CheckoutDto {

    private CheckoutDto() {}

    public record CheckoutResponse(String userId, String country, String checkout) { }
}
