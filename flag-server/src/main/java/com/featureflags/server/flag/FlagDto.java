package com.featureflags.server.flag;

import com.featureflags.server.project.Environment;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Map;

public final class FlagDto {

    private FlagDto() {}

    public record CreateFlagRequest(
            @NotBlank
            @Size(max = 100)
            @Pattern(regexp = "[a-z0-9]+(-[a-z0-9]+)*", message = "use lowercase letters, digits and single dashes, like new-checkout")
            String key,

            @Size(max = 255)
            String description
    ) { }

    public record UpdateFlagConfigRequest(@NotNull Boolean enabled) { }

    public record UpdateFlagRulesRequest(@NotNull List<@NotNull @Valid Rule> rules) { }

    public record FlagResponse(
            Long id,
            String key,
            String description,
            Map<Environment, Boolean> enabled,
            Map<Environment, List<Rule>> rules
    ) { }
}
