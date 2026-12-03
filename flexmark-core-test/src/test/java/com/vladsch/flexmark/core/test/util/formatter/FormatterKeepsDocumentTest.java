package com.vladsch.flexmark.core.test.util.formatter;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Formatting must not change the document: the formatted markdown renders to the same HTML as the original,
 * and formatting it again gives the same markdown.
 */
public class FormatterKeepsDocumentTest {
    private static final DataHolder OPTIONS = new MutableDataSet().toImmutable();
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
    public void imageWithAngleBracketDestination() {
        assertFormatted("![](<>)", "![](<>)\n");
        assertFormatted("![](<> '')", "![](<> '')\n");
        assertFormatted("![](<a>)", "![](<a>)\n");
        assertFormatted("a ![x](<a> \"t\") b", "a ![x](<a> \"t\") b\n");
    }

    @Test
    public void blockQuotesAfterReferenceStayApart() {
        assertFormatted(">- [r]: a\n\n>- b", "> - [r]: a\n\n> - b\n\n");
        assertFormatted("> [r]: a\n\n> b", "> [r]: a\n\n> b\n\n");
        assertFormatted("> > [r]: a\n\n> b", ">> [r]: a\n\n> b\n\n");
    }

    @Test
    public void referenceInsideBlockQuoteKeepsPrefixedBlankLine() {
        assertFormatted("> [r]: a\n> b", "> [r]: a\n>\n> b\n\n");
    }
}
