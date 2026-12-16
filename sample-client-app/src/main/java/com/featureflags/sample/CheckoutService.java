package com.featureflags.sample;

import com.featureflags.client.FlagClient;
import com.featureflags.client.FlagContext;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class CheckoutService {

    private final FlagClient flagClient;

    public CheckoutService(FlagClient flagClient) {
        this.flagClient = flagClient;
    }

    public String checkoutFor(String userId, String country) {
        FlagContext context = new FlagContext(userId, Map.of("country", country));
        boolean newCheckout = flagClient.isEnabled("new-checkout", context);

        return newCheckout ? "new" : "old";
    }
}
