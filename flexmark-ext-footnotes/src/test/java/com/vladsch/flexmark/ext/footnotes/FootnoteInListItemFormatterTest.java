package com.vladsch.flexmark.ext.footnotes;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;

/**
 * A footnote definition that is the first block of a list item stays in the item.
 */
public class FootnoteInListItemFormatterTest {
    private static final DataHolder OPTIONS = new MutableDataSet()
            .set(Parser.EXTENSIONS, Collections.singletonList(FootnoteExtension.create()))
            .toImmutable();
    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();
    private static final Formatter FORMATTER = Formatter.builder(OPTIONS).build();

    private static void assertFormatted(String markdown, String expectedMarkdown) {
        String expectedHtml = RENDERER.render(PARSER.parse(markdown));

        String formatted = FORMATTER.render(PARSER.parse(markdown));
        assertEquals("formatted markdown", expectedMarkdown, formatted);
        assertEquals("html of formatted markdown", expectedHtml, RENDERER.render(PARSER.parse(formatted)));
        assertEquals("formatted again", formatted, FORMATTER.render(PARSER.parse(formatted)));
    }

    @Test
    public void footnoteIsFirstBlockOfListItem() {
        assertFormatted("- [^a]: b", "- [^a]: b\n\n");
        assertFormatted("1. [^a]: b\n\n   c", "1. [^a]: b\n\n   c\n\n");
    }
}
