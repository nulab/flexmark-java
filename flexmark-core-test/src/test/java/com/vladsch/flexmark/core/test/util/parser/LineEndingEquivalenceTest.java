package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * CommonMark 0.29 §2.1: a line ending is {@code \n}, {@code \r\n} or a lone {@code \r}, and the three are
 * equivalent. The same document written with any of them must render to the same HTML.
 */
public class LineEndingEquivalenceTest {
    private static final Parser PARSER = Parser.builder().build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().build();

    private static String render(String markdown) {
        return RENDERER.render(PARSER.parse(markdown));
    }

    /**
     * @param markdown document written with {@code \n} line endings
     * @param expectedHtml expected HTML for every line ending
     */
    private static void assertSameForAllLineEndings(String markdown, String expectedHtml) {
        assertEquals("\\n", expectedHtml, render(markdown));
        assertEquals("\\r\\n", expectedHtml, render(markdown.replace("\n", "\r\n")));
        assertEquals("\\r", expectedHtml, render(markdown.replace("\n", "\r")));
    }

    @Test
    public void fencedCode_blankLines() {
        assertSameForAllLineEndings("```\n\n", "<pre><code>\n</code></pre>\n");
    }

    @Test
    public void fencedCode_blankLinesBetweenText() {
        assertSameForAllLineEndings("```\na\n\n\nb\n```\n", "<pre><code>a\n\n\nb\n</code></pre>\n");
    }

    @Test
    public void indentedCode_blankLines() {
        assertSameForAllLineEndings("    a\n\n\n    b\n", "<pre><code>a\n\n\nb\n</code></pre>\n");
    }

    @Test
    public void htmlBlock_lastLineEnding() {
        assertSameForAllLineEndings("<!--\n\n", "<!--\n\n");
    }

    @Test
    public void htmlBlock_blankLines() {
        assertSameForAllLineEndings("<!--\na\n\n\nb\n-->\n", "<!--\na\n\n\nb\n-->\n");
    }

    @Test
    public void undefinedReference_textAfterLineEnding() {
        assertSameForAllLineEndings("[][\n ]", "<p>[][\n]</p>\n");
    }

    @Test
    public void undefinedImageReference_textAfterLineEnding() {
        assertSameForAllLineEndings("![a\n b][c\n d]", "<p>![a\nb][c\nd]</p>\n");
    }

    @Test
    public void undefinedReference_suffixAfterLineEnding() {
        assertSameForAllLineEndings("[a\n b][\n ]", "<p>[a\nb][\n]</p>\n");
    }

    @Test
    public void linkTitle_lineEnding() {
        assertSameForAllLineEndings("[a](/u \"t\n s\")", "<p><a href=\"/u\" title=\"t\ns\">a</a></p>\n");
    }

    @Test
    public void imageTitleAndAlt_lineEnding() {
        assertSameForAllLineEndings("![a\n b](/u \"t\n s\")", "<p><img src=\"/u\" alt=\"a\nb\" title=\"t\ns\" /></p>\n");
    }

    @Test
    public void referenceTitle_lineEnding() {
        assertSameForAllLineEndings("[x]: /u \"a\n b\"\n\n[x] ![x]",
                "<p><a href=\"/u\" title=\"a\nb\">x</a> <img src=\"/u\" alt=\"x\" title=\"a\nb\" /></p>\n");
    }

    @Test
    public void imageReferenceAlt_lineEnding() {
        assertSameForAllLineEndings("![a\n b][c]\n\n[c]: /u", "<p><img src=\"/u\" alt=\"a\nb\" /></p>\n");
    }
}
