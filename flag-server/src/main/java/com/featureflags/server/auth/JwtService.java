package com.featureflags.server.auth;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

@Service
public class JwtService {

    private final JwtEncoder encoder;

    public JwtService(JwtEncoder encoder) {this.encoder = encoder;}

    // A signed token saying "this is user <id>", valid for 1 hour
    public String createToken(User user) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(Duration.ofHours(1));

        JwtClaimsSet.Builder builder = JwtClaimsSet.builder();
        builder.subject(user.getId().toString());
        builder.claim("email", user.getEmail());
        builder.issuedAt(issuedAt);
        builder.expiresAt(expiresAt);
        JwtClaimsSet claims = builder.build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build(); // signed with the shared secret
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
