package com.featureflags.client;

import com.featureflags.client.Rule.Operator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.ObjectReadContext;
import tools.jackson.core.exc.StreamReadException;
import tools.jackson.core.json.JsonFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

// jackson-core only: jackson-databind needs newer annotations than Spring Boot 3 brings
final class FlagParser {

    private static final JsonFactory JSON = new JsonFactory();

    private FlagParser() {}

    static List<Flag> parse(String json) {
        try (JsonParser parser = JSON.createParser(ObjectReadContext.empty(), json)) {
            parser.nextToken();
            return readList(parser, FlagParser::readFlag);
        }
    }

    private static Flag readFlag(JsonParser parser) {
        String key = null;
        boolean enabled = false;
        List<Rule> rules = null;

        expect(parser, JsonToken.START_OBJECT);
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String field = parser.currentName();
            parser.nextToken();
            switch (field) {
                case "key" -> key = readString(parser);
                case "enabled" -> enabled = parser.getBooleanValue();
                case "rules" -> rules = readList(parser, FlagParser::readRule);
                default -> parser.skipChildren();
            }
        }

        if (key == null || rules == null) throw new StreamReadException(parser, "A flag needs a key and rules");
        return new Flag(key, enabled, rules);
    }

    private static Rule readRule(JsonParser parser) {
        List<String> users = null;
        String attribute = null;
        Operator operator = null;
        List<String> values = null;
        Integer percent = null;

        expect(parser, JsonToken.START_OBJECT);
        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String field = parser.currentName();
            // the server sends the unused fields as null
            if (parser.nextToken() == JsonToken.VALUE_NULL) continue;
            switch (field) {
                case "users" -> users = readList(parser, FlagParser::readString);
                case "attribute" -> attribute = readString(parser);
                case "operator" -> operator = readOperator(parser);
                case "values" -> values = readList(parser, FlagParser::readString);
                case "percent" -> percent = parser.getIntValue();
                default -> parser.skipChildren();
            }
        }

        return new Rule(users, attribute, operator, values, percent);
    }

    private static Operator readOperator(JsonParser parser) {
        String name = readString(parser);
        return switch (name) {
            case "IN" -> Operator.IN;
            case "NOT_IN" -> Operator.NOT_IN;
            default -> throw new StreamReadException(parser, "Unknown operator " + name);
        };
    }

    private static String readString(JsonParser parser) {
        expect(parser, JsonToken.VALUE_STRING);
        return parser.getString();
    }

    private static <T> List<T> readList(JsonParser parser, Function<JsonParser, T> readItem) {
        expect(parser, JsonToken.START_ARRAY);
        List<T> items = new ArrayList<>();
        while (parser.nextToken() != JsonToken.END_ARRAY) {
            items.add(readItem.apply(parser));
        }
        return items;
    }

    private static void expect(JsonParser parser, JsonToken token) {
        if (parser.currentToken() != token) throw new StreamReadException(parser, "Expected " + token + " but got " + parser.currentToken());
    }
}
