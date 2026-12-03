package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * CommonMark 0.29 6.5: a link destination that is not in pointy brackets may contain parentheses only if
 * they are escaped or balanced. An unbalanced one is not a destination, so the text stays literal.
 */
public class UnbalancedLinkDestinationTest {
    private static String render(String markdown, DataHolder options) {
        return HtmlRenderer.builder(options).build().render(Parser.builder(options).build().parse(markdown));
    }

    private static String render(String markdown) {
        return render(markdown, new MutableDataSet());
    }

    @Test
    public void inlineLink_unbalancedParen_isNotALink() {
        assertEquals("<p>[x](a(b )</p>\n", render("[x](a(b )"));
    }

    @Test
    public void referenceDefinition_unbalancedParen_keepsText() {
        assertEquals("<p>[r]: a(b</p>\n", render("[r]: a(b"));
    }

    @Test
    public void inlineLink_unbalancedParen_isNotTakenAsTitle() {
        assertEquals("<p>[x]( 'a(' )</p>\n", render("[x]( 'a(' )"));
    }

    @Test
    public void inlineLink_unbalancedParen_withSpaceInLinkUrls() {
        assertEquals("<p>[x](a(b c)</p>\n", render("[x](a(b c)", new MutableDataSet().set(Parser.SPACE_IN_LINK_URLS, true)));
    }

    @Test
    public void inlineLink_balancedOrEscapedParen_isALink() {
        assertEquals("<p><a href=\"a(b)\">x</a></p>\n", render("[x](a(b) )"));
        assertEquals("<p><a href=\"a(b\">x</a></p>\n", render("[x](a\\(b )"));
        assertEquals("<p><a href=\"a(b\">x</a></p>\n", render("[x](<a(b> )"));
    }
}
