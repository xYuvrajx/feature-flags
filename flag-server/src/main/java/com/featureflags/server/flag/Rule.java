package com.featureflags.server.flag;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Rule(
        @Size(min = 1, message = "needs at least one entry") List<@NotBlank String> users,
        @Pattern(regexp = "\\S+", message = "must not be blank or contain spaces") String attribute,
        Operator operator,
        @Size(min = 1, message = "needs at least one entry") List<@NotBlank String> values,
        @Min(0) @Max(100) Integer percent
) {

    public enum Operator {
        IN,
        NOT_IN
    }
}
