package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.ast.LinkRef;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Emphasis delimiters inside an undefined {@code [...]} must pair the same way wherever the paragraph starts
 * in the document. The straddling check compared paragraph-relative delimiter indices with document offsets.
 */
public class EmphasisInUndefinedReferenceTest {
    private static final Parser PARSER = Parser.builder().build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().build();

    private static String render(String markdown) {
        return RENDERER.render(PARSER.parse(markdown));
    }

    @Test
    public void paragraphAtDocumentStart() {
        assertEquals("<p><em>[</em>]</p>\n", render("*[*]"));
    }

    @Test
    public void paragraphAfterAnotherParagraph() {
        assertEquals("<p>a</p>\n<p><em>[</em>]</p>\n", render("a\n\n*[*]"));
    }

    @Test
    public void secondLineOfParagraph() {
        assertEquals("<p>x\n<em>[</em>]</p>\n", render("x\n*[*]"));
    }

    @Test
    public void blockQuote() {
        assertEquals("<blockquote>\n<p><em>[</em>]</p>\n</blockquote>\n", render("> *[*]"));
        assertEquals("<p>a</p>\n<blockquote>\n<p><em>[</em>]</p>\n</blockquote>\n", render("a\n\n> *[*]"));
    }

    @Test
    public void listItem() {
        assertEquals("<ul>\n<li><em>[</em>]</li>\n</ul>\n", render("- *[*]"));
        assertEquals("<p>a</p>\n<ul>\n<li><em>[</em>]</li>\n</ul>\n", render("a\n\n- *[*]"));
    }

    @Test
    public void delimiterInsideReferenceClosedAfterIt() {
        String expected = "<p>*b [<em>c] d</em></p>\n";
        assertEquals(expected, render("*b [*c] d*"));
        assertEquals("<p>a</p>\n" + expected, render("a\n\n*b [*c] d*"));
    }

    @Test
    public void emphasisClosedInsideReference_keepsReference() {
        // translation placeholders such as [_3_] inside emphasis must stay references at any offset
        String expected = "<p><strong>x [<em>3</em>] y</strong></p>\n";
        assertEquals(expected, render("**x [_3_] y**"));
        assertEquals("<p>" + PADDING + "</p>\n" + expected, render(PADDING + "\n\n**x [_3_] y**"));

        assertEquals("LinkRef[4, 9]", firstLinkRef(PARSER.parse("**x [_3_] y**")));
        int offset = PADDING.length() + 2;
        assertEquals("LinkRef[" + (offset + 4) + ", " + (offset + 9) + "]", firstLinkRef(PARSER.parse(PADDING + "\n\n**x [_3_] y**")));
    }

    @Test
    public void runsOfDifferentLengthsInsideBracketsStraddle() {
        // "**" pairs with only one "*" inside the brackets, the other "*" can pair outside of them
        String expected = render("*x [**a*]b*");
        assertEquals("<p>a</p>\n" + expected, render("a\n\n*x [**a*]b*"));
        assertEquals("<p>" + PADDING + "</p>\n" + expected, render(PADDING + "\n\n*x [**a*]b*"));
        assertEquals("<p>*x [<em><em>a</em>]b</em></p>\n", expected);
    }

    @Test
    public void runsThatCannotPairInsideBracketsStraddle() {
        // the "***" runs inside the brackets can both open and close, so the "multiple of 3" rule keeps them apart
        String expected = render("*x [a***b***c] y*");
        assertEquals("<p>a</p>\n" + expected, render("a\n\n*x [a***b***c] y*"));
        assertEquals("<p>" + PADDING + "</p>\n" + expected, render(PADDING + "\n\n*x [a***b***c] y*"));
        assertEquals("<p><em>x [a</em><strong>b</strong><em>c] y</em></p>\n", expected);
    }

    @Test
    public void crossingRunsInsideBracketsStraddle() {
        // the inner "*" pair removes the "_" opener between its runs, so the "_" before "]" pairs outside of the brackets
        String expected = render("_x [*a _b* c_] y_");
        assertEquals("<p>a</p>\n" + expected, render("a\n\n_x [*a _b* c_] y_"));
        assertEquals("<p>" + PADDING + "</p>\n" + expected, render(PADDING + "\n\n_x [*a _b* c_] y_"));
        assertEquals("<p><em>x [<em>a _b</em> c</em>] y_</p>\n", expected);
    }

    private static final String PADDING = "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaa";

    private static String firstLinkRef(Node node) {
        for (Node child = node.getFirstChild(); child != null; child = child.getNext()) {
            if (child instanceof LinkRef) return child.getNodeName() + "[" + child.getStartOffset() + ", " + child.getEndOffset() + "]";
            String found = firstLinkRef(child);
            if (found != null) return found;
        }
        return null;
    }
}
