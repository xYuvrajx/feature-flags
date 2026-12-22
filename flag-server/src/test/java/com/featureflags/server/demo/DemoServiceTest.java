package com.featureflags.server.demo;

import com.featureflags.server.apikey.ApiKeyService;
import com.featureflags.server.auth.AuthDto.AuthRequest;
import com.featureflags.server.auth.AuthService;
import com.featureflags.server.flag.Flag;
import com.featureflags.server.flag.FlagService;
import com.featureflags.server.project.Environment;
import com.featureflags.server.project.Project;
import com.featureflags.server.project.ProjectService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional // rolls back, so the local database keeps no demo accounts
class DemoServiceTest {

    @Autowired DemoService demos;
    @Autowired AuthService auth;
    @Autowired ProjectService projects;
    @Autowired FlagService flags;
    @Autowired ApiKeyService apiKeys;
    @Autowired JwtDecoder jwtDecoder;

    @Test
    void startsWithAProjectToTry() {
        Long ownerId = Long.valueOf(start().getSubject());

        List<Project> owned = projects.list(ownerId);
        assertThat(owned).extracting(Project::getName).containsExactly("Acme Shop");
        Long projectId = owned.getFirst().getId();

        List<Flag> list = flags.list(ownerId, projectId);
        assertThat(list).extracting(Flag::getKey).containsExactly("dark-mode", "new-checkout", "sale-banner", "search-v2", "upi-autopay");
        Flag newCheckout = list.get(1);
        assertThat(newCheckout.getConfigs().get(Environment.PROD).isEnabled()).isTrue();
        assertThat(newCheckout.getConfigs().get(Environment.PROD).getRules()).hasSize(2);
        assertThat(apiKeys.list(ownerId, projectId)).hasSize(2);
    }

    @Test
    void visitorsGetSeparateAccounts() {
        assertThat(start().getSubject()).isNotEqualTo(start().getSubject());
    }

    @Test
    void cannotBeLoggedInToAgain() {
        String email = start().getClaimAsString("email");

        assertThatThrownBy(() -> auth.login(new AuthRequest(email, "no login")))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        ex -> assertThat(ex.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    private Jwt start() {
        return jwtDecoder.decode(demos.createAccount());
    }
}
