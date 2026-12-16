package com.featureflags.demo;

public final class ShopDto {

    private ShopDto() {}

    public record CheckoutResponse(String userId, String country, String checkout) { }
}
