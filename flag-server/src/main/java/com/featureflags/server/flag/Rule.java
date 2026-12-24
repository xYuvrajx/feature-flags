package com.featureflags.server.flag;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.deser.jdk.StringDeserializer;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record Rule(
        @JsonDeserialize(contentUsing = EntryDeserializer.class) @Size(min = 1, message = "needs at least one entry")
        List<@NotBlank(message = "must be text, not blank or a list") String> users,
        @Pattern(regexp = "\\S+", message = "must not be blank or contain spaces") String attribute,
        Operator operator,
        @JsonDeserialize(contentUsing = EntryDeserializer.class) @Size(min = 1, message = "needs at least one entry")
        List<@NotBlank(message = "must be text, not blank or a list") String> values,
        @Min(0) @Max(100) Integer percent
) {

    public enum Operator {
        IN,
        NOT_IN
    }

    // Jackson alone reads a list inside a list as two rules; null fails @NotBlank
    static class EntryDeserializer extends StringDeserializer {

        @Override
        public String deserialize(JsonParser parser, DeserializationContext context) {
            if (!parser.hasToken(JsonToken.START_ARRAY)) return super.deserialize(parser, context);

            parser.skipChildren();
            return null;
        }
    }
}
