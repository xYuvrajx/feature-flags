package com.featureflags.server.demo;

import com.featureflags.server.apikey.ApiKeyService;
import com.featureflags.server.auth.JwtService;
import com.featureflags.server.auth.User;
import com.featureflags.server.auth.UserRepository;
import com.featureflags.server.flag.FlagService;
import com.featureflags.server.flag.Rule;
import com.featureflags.server.flag.Rule.Operator;
import com.featureflags.server.project.Environment;
import com.featureflags.server.project.ProjectService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

// A new account for each visitor, so nobody sees another visitor's changes
@Service
public class DemoService {

    // The dashboard tells a demo account by this address; .invalid can never be a real one
    private static final String EMAIL_DOMAIN = "@demo.invalid";

    // Not a BCrypt hash, so no password matches it: the account ends with its first login token
    private static final String NO_LOGIN = "no login";

    private static final List<Rule> EVERYONE = List.of();

    private final UserRepository users;
    private final ProjectService projects;
    private final FlagService flags;
    private final ApiKeyService apiKeys;
    private final JwtService jwtService;

    public DemoService(UserRepository users, ProjectService projects, FlagService flags, ApiKeyService apiKeys, JwtService jwtService) {
        this.users = users;
        this.projects = projects;
        this.flags = flags;
        this.apiKeys = apiKeys;
        this.jwtService = jwtService;
    }

    @Transactional
    public String createAccount() {
        User user = users.save(new User("demo-" + UUID.randomUUID() + EMAIL_DOMAIN, NO_LOGIN));
        Long ownerId = user.getId();
        Long projectId = projects.create(ownerId, "Acme Shop").getId();

        Long newCheckout = flags.create(ownerId, projectId, "new-checkout", "The redesigned checkout page").getId();
        turnOn(ownerId, projectId, newCheckout, Environment.DEV, EVERYONE);
        turnOn(ownerId, projectId, newCheckout, Environment.PROD, List.of(forUsers("42", "99"), forPercent(25)));

        Long upiAutopay = flags.create(ownerId, projectId, "upi-autopay", "Repeat payments over UPI").getId();
        turnOn(ownerId, projectId, upiAutopay, Environment.DEV, EVERYONE);
        turnOn(ownerId, projectId, upiAutopay, Environment.PROD, List.of(forCountry("IN")));

        Long searchV2 = flags.create(ownerId, projectId, "search-v2", "Faster search with typo fixes").getId();
        turnOn(ownerId, projectId, searchV2, Environment.DEV, List.of(forUsers("qa-1", "qa-2")));

        Long darkMode = flags.create(ownerId, projectId, "dark-mode", "A dark theme for the whole shop").getId();
        turnOn(ownerId, projectId, darkMode, Environment.DEV, EVERYONE);

        flags.create(ownerId, projectId, "sale-banner", "The sale banner on the home page");

        apiKeys.create(ownerId, projectId, "Local development", Environment.DEV);
        apiKeys.create(ownerId, projectId, "Checkout service", Environment.PROD);

        return jwtService.createToken(user);
    }

    private void turnOn(Long ownerId, Long projectId, Long flagId, Environment environment, List<Rule> rules) {
        flags.setEnabled(ownerId, projectId, flagId, environment, true);
        flags.setRules(ownerId, projectId, flagId, environment, rules);
    }

    private static Rule forUsers(String... userIds) {
        return new Rule(List.of(userIds), null, null, null, null);
    }

    private static Rule forCountry(String country) {
        return new Rule(null, "country", Operator.IN, List.of(country), null);
    }

    private static Rule forPercent(int percent) {
        return new Rule(null, null, null, null, percent);
    }
}
