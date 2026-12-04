package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.AstCollectingVisitor;
import com.vladsch.flexmark.util.ast.Document;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * A link reference definition may continue on the following lines. Inside a block quote the {@code >} markers of
 * those lines are not part of the definition.
 */
public class ReferenceInBlockQuoteTest {
    private static final Parser PARSER = Parser.builder().build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().build();
    private static final Formatter FORMATTER = Formatter.builder().build();

    private static String render(String markdown) {
        return RENDERER.render(PARSER.parse(markdown));
    }

    private static String ast(String markdown) {
        Document document = PARSER.parse(markdown);
        return new AstCollectingVisitor().collectAndGetAstText(document);
    }

    @Test
    public void destinationOnNextLine() {
        assertEquals("<blockquote>\n</blockquote>\n<p><a href=\"/url\">a</a></p>\n", render(">[a]:\n>/url\n\n[a]"));
    }

    @Test
    public void destinationOnNextLine_withSpaceAfterMarker() {
        assertEquals("<blockquote>\n</blockquote>\n<p><a href=\"/url\">a</a></p>\n", render("> [a]:\n> /url\n\n[a]"));
    }

    @Test
    public void destinationOnLazyContinuationLine() {
        assertEquals("<blockquote>\n</blockquote>\n<p><a href=\"/url\">a</a></p>\n", render("> [a]:\n/url\n\n[a]"));
    }

    @Test
    public void titleOnNextLine() {
        assertEquals("<blockquote>\n</blockquote>\n<p><a href=\"/url\" title=\"title\">a</a></p>\n", render("> [a]: /url\n> 'title'\n\n[a]"));
    }

    @Test
    public void titleSpanningLines() {
        assertEquals("<blockquote>\n</blockquote>\n<p><a href=\"/url\" title=\"t\nu\">a</a></p>\n", render("> [a]: /url\n> 't\n> u'\n\n[a]"));
    }

    @Test
    public void labelSpanningLines() {
        assertEquals("<blockquote>\n</blockquote>\n<p><a href=\"/url\">a b</a></p>\n", render(">[a\n>b]: /url\n\n[a b]"));
    }

    @Test
    public void paragraphAfterDefinition() {
        assertEquals("<blockquote>\n<p>text</p>\n</blockquote>\n<p><a href=\"/url\">a</a></p>\n", render("> [a]:\n> /url\n> text\n\n[a]"));
    }

    @Test
    public void sourcePositions() {
        assertEquals("Document[0, 16]\n" +
                "  BlockQuote[0, 12] marker:[0, 1, \">\"]\n" +
                "    Reference[1, 11] refOpen:[1, 2, \"[\"] ref:[2, 3, \"a\"] refClose:[3, 5, \"]:\"] url:[7, 11, \"/url\"]\n" +
                "  Paragraph[13, 16]\n" +
                "    LinkRef[13, 16] referenceOpen:[13, 14, \"[\"] reference:[14, 15, \"a\"] referenceClose:[15, 16, \"]\"]\n" +
                "      Text[14, 15] chars:[14, 15, \"a\"]\n", ast(">[a]:\n>/url\n\n[a]"));
    }

    @Test
    public void sourcePositions_withParagraphAfterDefinition() {
        assertEquals("Document[0, 25]\n" +
                "  BlockQuote[0, 21] marker:[0, 1, \">\"]\n" +
                "    Reference[2, 13] refOpen:[2, 3, \"[\"] ref:[3, 4, \"a\"] refClose:[4, 6, \"]:\"] url:[9, 13, \"/url\"]\n" +
                "    Paragraph[16, 21]\n" +
                "      Text[16, 20] chars:[16, 20, \"text\"]\n" +
                "  Paragraph[22, 25]\n" +
                "    LinkRef[22, 25] referenceOpen:[22, 23, \"[\"] reference:[23, 24, \"a\"] referenceClose:[24, 25, \"]\"]\n" +
                "      Text[23, 24] chars:[23, 24, \"a\"]\n", ast("> [a]:\n> /url\n> text\n\n[a]"));
    }

    @Test
    public void formatterKeepsHtml() {
        for (String markdown : new String[] {
                ">[a]:\n>/url\n\n[a]",
                "> [a]: /url\n> 'title'\n\n[a]",
                "> [a]: /url\n> 't\n> u'\n\n[a]",
                ">[a\n>b]: /url\n\n[a b]",
        }) {
            String formatted = FORMATTER.render(PARSER.parse(markdown));
            assertEquals("formatter output: " + formatted, render(markdown), render(formatted));
        }
    }
}
