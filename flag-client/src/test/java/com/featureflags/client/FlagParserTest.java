package com.featureflags.client;

import com.featureflags.client.Rule.Operator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.core.JacksonException;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FlagParserTest {

    @Test
    void readsTheServersList() {
        List<Flag> flags = FlagParser.parse("""
                [{"key":"new-checkout","enabled":true,"rules":[
                    {"users":["42","99"],"attribute":null,"operator":null,"values":null,"percent":null},
                    {"users":null,"attribute":"country","operator":"NOT_IN","values":["IN"],"percent":20}]},
                 {"key":"dark-mode","enabled":false,"rules":[]}]""");

        assertThat(flags).containsExactly(
                new Flag("new-checkout", true, List.of(
                        new Rule(List.of("42", "99"), null, null, null, null),
                        new Rule(null, "country", Operator.NOT_IN, List.of("IN"), 20))),
                new Flag("dark-mode", false, List.of()));
    }

    @Test
    void skipsFieldsItDoesNotKnow() {
        List<Flag> flags = FlagParser.parse("""
                [{"id":7,"tags":["a",{"b":[1]}],"key":"beta","enabled":true,"rules":[{"percent":5,"note":{"by":"x"}}]}]""");

        assertThat(flags).containsExactly(new Flag("beta", true, List.of(new Rule(null, null, null, null, 5))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "", "null", "{}", "[null]", "[{\"key\":\"a\"", "[{\"enabled\":true,\"rules\":[]}]", "[{\"key\":\"a\",\"enabled\":true}]",
            "[{\"key\":\"a\",\"enabled\":\"yes\",\"rules\":[]}]", "[{\"key\":\"a\",\"enabled\":true,\"rules\":[{\"operator\":\"LIKE\"}]}]"
    })
    void refusesABrokenList(String json) {
        assertThatThrownBy(() -> FlagParser.parse(json)).isInstanceOf(JacksonException.class);
    }
}
