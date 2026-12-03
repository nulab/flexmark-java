package com.vladsch.flexmark.core.test.util.formatter;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * A block quote whose last child does not end its own line (ATX heading, thematic break)
 * must keep the block quote prefix on that line.
 */
public class BlockQuoteLastChildPrefixFormatterTest {
    private static final DataHolder OPTIONS = new MutableDataSet().toImmutable();

    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();
    private static final Formatter FORMATTER = Formatter.builder(OPTIONS).build();

    private static void assertFormatted(String markdown, String expectedMarkdown, String expectedHtml) {
        assertEquals("source html", expectedHtml, RENDERER.render(PARSER.parse(markdown)));

        String formatted = FORMATTER.render(PARSER.parse(markdown));
        assertEquals("formatted markdown", expectedMarkdown, formatted);
        assertEquals("html of formatted markdown", expectedHtml, RENDERER.render(PARSER.parse(formatted)));
    }

    @Test
    public void atxHeading() {
        assertFormatted(
                "> # Foo\n",
                "> # Foo\n\n",
                "<blockquote>\n<h1>Foo</h1>\n</blockquote>\n");
    }

    @Test
    public void thematicBreak() {
        assertFormatted(
                "> ***\n",
                "> ***\n\n",
                "<blockquote>\n<hr />\n</blockquote>\n");
    }

    @Test
    public void atxHeadingInNestedBlockQuote() {
        assertFormatted(
                "> > # Foo\n",
                ">> # Foo\n\n",
                "<blockquote>\n<blockquote>\n<h1>Foo</h1>\n</blockquote>\n</blockquote>\n");
    }

    @Test
    public void atxHeadingAfterParagraph() {
        assertFormatted(
                "> foo\n>\n> # Bar\n",
                "> foo\n>\n> # Bar\n\n",
                "<blockquote>\n<p>foo</p>\n<h1>Bar</h1>\n</blockquote>\n");
    }

    @Test
    public void atxHeadingFollowedByParagraph() {
        assertFormatted(
                "> # Foo\n\nbar\n",
                "> # Foo\n\nbar\n",
                "<blockquote>\n<h1>Foo</h1>\n</blockquote>\n<p>bar</p>\n");
    }
}
