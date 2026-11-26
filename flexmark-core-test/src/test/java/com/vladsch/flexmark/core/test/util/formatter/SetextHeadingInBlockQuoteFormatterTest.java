package com.vladsch.flexmark.core.test.util.formatter;

import com.vladsch.flexmark.ast.BlockQuote;
import com.vladsch.flexmark.ast.Heading;
import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.sequence.BasedSequence;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class SetextHeadingInBlockQuoteFormatterTest {
    private static final DataHolder OPTIONS = new MutableDataSet().toImmutable();
    private static final DataHolder NO_EQUALIZE_OPTIONS = new MutableDataSet()
            .set(Formatter.SETEXT_HEADING_EQUALIZE_MARKER, false)
            .toImmutable();

    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();

    private static void assertFormatted(DataHolder options, String markdown, String expectedMarkdown, String expectedHtml) {
        assertEquals("source html", expectedHtml, RENDERER.render(PARSER.parse(markdown)));

        String formatted = Formatter.builder(options).build().render(PARSER.parse(markdown));
        assertEquals("formatted markdown", expectedMarkdown, formatted);
        assertEquals("html of formatted markdown", expectedHtml, RENDERER.render(PARSER.parse(formatted)));
    }

    private static Heading firstHeading(Node node) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof Heading) return (Heading) child;
            Heading heading = firstHeading(child);
            if (heading != null) return heading;
        }
        return null;
    }

    @Test
    public void closingMarker_excludesBlockQuotePrefix() {
        String markdown = "> Foo\n> ---\n";
        Document document = PARSER.parse(markdown);

        assertTrue(document.getFirstChild() instanceof BlockQuote);
        Heading heading = firstHeading(document);
        assertTrue(heading.isSetextHeading());
        assertEquals(2, heading.getLevel());

        BasedSequence closingMarker = heading.getClosingMarker();
        assertEquals("---", closingMarker.toString());
        assertEquals(8, closingMarker.getStartOffset());
        assertEquals(11, closingMarker.getEndOffset());

        // the heading still spans from its text to the end of the underline
        assertEquals(2, heading.getStartOffset());
        assertEquals(11, heading.getEndOffset());
        assertEquals("Foo", heading.getText().toString());
    }

    @Test
    public void closingMarker_excludesNestedBlockQuotePrefixAndTrailingSpaces() {
        String markdown = "> > Foo\n> > ===  \n";
        Heading heading = firstHeading(PARSER.parse(markdown));

        assertEquals(1, heading.getLevel());
        assertEquals("===", heading.getClosingMarker().toString());
        assertEquals(12, heading.getClosingMarker().getStartOffset());
        assertEquals(15, heading.getClosingMarker().getEndOffset());
        assertEquals(4, heading.getStartOffset());
        assertEquals(15, heading.getEndOffset());
    }

    @Test
    public void format_level2() {
        assertFormatted(OPTIONS,
                "> Foo\n> ---\n",
                "> Foo\n> ---\n\n",
                "<blockquote>\n<h2>Foo</h2>\n</blockquote>\n");
    }

    @Test
    public void format_level1() {
        assertFormatted(OPTIONS,
                "> Foo\n> ===\n",
                "> Foo\n> ===\n\n",
                "<blockquote>\n<h1>Foo</h1>\n</blockquote>\n");
    }

    @Test
    public void format_equalizesMarkerToTextLength() {
        assertFormatted(OPTIONS,
                "> Heading\n> -\n",
                "> Heading\n> -------\n\n",
                "<blockquote>\n<h2>Heading</h2>\n</blockquote>\n");
    }

    @Test
    public void format_nestedBlockQuote() {
        assertFormatted(OPTIONS,
                "> > Foo\n> > ---\n",
                ">> Foo\n>> ---\n\n",
                "<blockquote>\n<blockquote>\n<h2>Foo</h2>\n</blockquote>\n</blockquote>\n");
    }

    @Test
    public void format_asIsMarker() {
        assertFormatted(NO_EQUALIZE_OPTIONS,
                "> Foo\n> -----\n",
                "> Foo\n> -----\n\n",
                "<blockquote>\n<h2>Foo</h2>\n</blockquote>\n");
    }

    @Test
    public void format_followedByParagraph() {
        assertFormatted(OPTIONS,
                "> Foo\n> ---\n> bar\n",
                "> Foo\n> ---\n>\n> bar\n\n",
                "<blockquote>\n<h2>Foo</h2>\n<p>bar</p>\n</blockquote>\n");
    }
}
