package com.example.agent.intent;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IntentJsonParserTest {

    @Test
    void parse_faqIntent() {
        assertEquals(ChatIntentType.FAQ, IntentJsonParser.parse("{\"intent\":\"FAQ\"}"));
    }

    @Test
    void parse_toolIntent() {
        assertEquals(ChatIntentType.TOOL, IntentJsonParser.parse("{\"intent\":\"TOOL\"}"));
    }

    @Test
    void parse_markdownBlock() {
        String raw = """
                ```json
                {"intent":"TOOL"}
                ```
                """;
        assertEquals(ChatIntentType.TOOL, IntentJsonParser.parse(raw));
    }

    @Test
    void parse_needsToolsField() {
        assertEquals(ChatIntentType.TOOL, IntentJsonParser.parse("{\"needsTools\":true}"));
    }

    @Test
    void parse_invalidReturnsNull() {
        assertNull(IntentJsonParser.parse("not json"));
    }
}
