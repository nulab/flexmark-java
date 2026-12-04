package com.vladsch.flexmark.ext.definition;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;

/**
 * Edge cases of definition items found by property tests.
 */
public class DefinitionEdgeCaseTest {
    private static final DataHolder OPTIONS = new MutableDataSet()
            .set(Parser.EXTENSIONS, Collections.singletonList(DefinitionExtension.create()))
            .toImmutable();
    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();
    private static final Formatter FORMATTER = Formatter.builder(OPTIONS).build();
    private static final Parser CORE_PARSER = Parser.builder().build();
    private static final HtmlRenderer CORE_RENDERER = HtmlRenderer.builder().build();

    private static String render(String markdown) {
        return RENDERER.render(PARSER.parse(markdown));
    }

    private static void assertRendersAsWithoutDefinitions(String markdown) {
        assertEquals(CORE_RENDERER.render(CORE_PARSER.parse(markdown)), render(markdown));
    }

    private static void assertFormatterKeepsHtml(String markdown) {
        String formatted = FORMATTER.render(PARSER.parse(markdown));
        assertEquals("formatter output: " + formatted, render(markdown), render(formatted));
    }

    @Test
    public void formatter_emptyDefinition() {
        assertFormatterKeepsHtml("term\n:");
    }

    @Test
    public void formatter_emptyDefinitionInBlockQuote() {
        assertFormatterKeepsHtml(">`\n>:");
    }

    @Test
    public void formatter_definitionWithBlockQuoteInBlockQuote() {
        assertFormatterKeepsHtml(">`\n>: >");
    }

    @Test
    public void formatter_definitionWithBlockQuoteContentInBlockQuote() {
        assertFormatterKeepsHtml("> term\n> : > quoted");
    }

    @Test
    public void formatter_emptyBlockQuoteFollowedByParagraph() {
        assertFormatterKeepsHtml("term\n: >\n\n  c");
        assertFormatterKeepsHtml("> t\n> : >\n>\n>   c");
    }

    @Test
    public void formatter_blockQuoteFollowedByParagraph() {
        assertFormatterKeepsHtml("term\n: > a\n  > b\n\n  c");
    }

    // a definition item after a paragraph that holds only reference definitions has no term: it is not a definition

    @Test
    public void itemAfterReference_isParagraph() {
        assertEquals("<p>: &amp;</p>\n", render("[F]:_\n: &"));
        assertRendersAsWithoutDefinitions("[F]:_\n: &");
    }

    @Test
    public void emptyItemAfterReference_isParagraph() {
        assertRendersAsWithoutDefinitions("[F]: /u\n:");
    }

    @Test
    public void itemWithLazyLineAfterReference_isParagraph() {
        assertRendersAsWithoutDefinitions("[F]: /u\n: a\nb");
    }

    @Test
    public void itemWithContentOnNextLineAfterReference_isParagraph() {
        assertRendersAsWithoutDefinitions("[F]: /u\n:\n  a");
    }

    @Test
    public void itemAfterReferenceInBlockQuote_isParagraph() {
        assertRendersAsWithoutDefinitions(">[F]: /u\n>: a\n>  b");
    }

    @Test
    public void itemAfterReferenceAndBlankLine_isParagraph() {
        assertRendersAsWithoutDefinitions("[F]:_\n\n: &");
        assertRendersAsWithoutDefinitions("a\n\n[F]: /u\n: c");
    }

    @Test
    public void secondItemAfterReference_hasFirstAsTerm() {
        assertEquals("<dl>\n<dt>: a</dt>\n<dd>b</dd>\n</dl>\n", render("[F]: /u\n: a\n: b"));
    }

    @Test
    public void itemAfterReference_formatterKeepsHtml() {
        assertFormatterKeepsHtml("[F]:_\n: &");
        assertFormatterKeepsHtml("[F]: /u\n: a\n: b");
    }
}
