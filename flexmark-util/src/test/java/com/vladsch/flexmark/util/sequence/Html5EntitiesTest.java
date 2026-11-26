package com.vladsch.flexmark.util.sequence;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class Html5EntitiesTest {
    private static final String[] ENTITIES = {
            "&#65;", "&#5;", "&#x41;", "&#X41;", "&#128512;", "&#x1F600;", "&#0;", "&#x110000;", "&amp;", "&nbsp;", "&foo;",
    };

    private static String decodeSequence(String entity) {
        return Html5Entities.entityToSequence(BasedSequence.of(entity)).toString();
    }

    @Test
    public void numericEntity_decimal() {
        assertEquals("A", decodeSequence("&#65;"));
        assertEquals("\u0005", decodeSequence("&#5;"));
    }

    @Test
    public void numericEntity_hex() {
        assertEquals("A", decodeSequence("&#x41;"));
        assertEquals("A", decodeSequence("&#X41;"));
    }

    @Test
    public void numericEntity_supplementaryCodePoint() {
        assertEquals("😀", decodeSequence("&#128512;"));
        assertEquals("😀", decodeSequence("&#x1F600;"));
    }

    @Test
    public void numericEntity_nulAndOutOfRangeAreReplaced() {
        assertEquals("�", decodeSequence("&#0;"));
        assertEquals("�", decodeSequence("&#x110000;"));
    }

    @Test
    public void namedEntity() {
        assertEquals("&", decodeSequence("&amp;"));
        assertEquals(" ", decodeSequence("&nbsp;"));
        assertEquals("&foo;", decodeSequence("&foo;"));
    }

    @Test
    public void sequenceDecodingMatchesStringDecoding() {
        for (String entity : ENTITIES) {
            assertEquals(entity, Html5Entities.entityToString(entity), decodeSequence(entity));
        }
    }

    @Test
    public void sequenceUnescapingMatchesStringUnescaping() {
        // the BasedSequence variants of Escaping decode entities through entityToSequence, the String variants through entityToString
        for (String entity : ENTITIES) {
            String text = "a" + entity + "b";
            BasedSequence sequence = BasedSequence.of(text);
            assertEquals(text, Escaping.unescapeString(text), Escaping.unescape(sequence, new ReplacedTextMapper(sequence)).toString());
            assertEquals(text, Escaping.unescapeHtml(text), Escaping.unescapeHtml(sequence, new ReplacedTextMapper(sequence)).toString());
        }
    }
}
