package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.Strings;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

final public class BlockNestingLimitTest {

    private static String render(String input, int limit) {
        DataHolder options = new MutableDataSet().set(Parser.BLOCK_NESTING_LIMIT, limit);
        return HtmlRenderer.builder(options).build().render(Parser.builder(options).build().parse(input));
    }

    private static int count(String text, String part) {
        int count = 0;
        for (int i = text.indexOf(part); i != -1; i = text.indexOf(part, i + 1)) count++;
        return count;
    }

    @Test
    public void blockQuoteBeyondLimitStaysParagraphText() {
        assertEquals("" +
                        "<blockquote>\n<blockquote>\n<blockquote>\n" +
                        "<p>&gt; &gt; a</p>\n" +
                        "</blockquote>\n</blockquote>\n</blockquote>\n",
                render("> > > > > a", 3));
    }

    @Test
    public void listBeyondLimitStaysParagraphText() {
        // a list item costs two levels: the list and the item
        assertEquals("" +
                        "<ul>\n<li>\n<ul>\n" +
                        "<li>- a</li>\n" +
                        "</ul>\n</li>\n</ul>\n",
                render("- - - a", 4));
    }

    @Test
    public void siblingItemAtLimitStaysSibling() {
        assertEquals("" +
                        "<ul>\n<li>\n<ul>\n" +
                        "<li>a</li>\n" +
                        "<li>b</li>\n" +
                        "</ul>\n</li>\n</ul>\n",
                render("- - a\n  - b", 4));
    }

    @Test
    public void siblingListAtLimitIsNotRejected() {
        // the new list closes the old one and goes into the document, so it is not nested in it
        assertEquals("" +
                        "<ul>\n<li>a</li>\n</ul>\n" +
                        "<ul>\n<li>b</li>\n</ul>\n",
                render("- a\n+ b", 2));
        assertEquals("" +
                        "<ol>\n<li>a</li>\n</ol>\n" +
                        "<ul>\n<li>b</li>\n</ul>\n",
                render("1. a\n- b", 2));
        assertEquals("" +
                        "<blockquote>\n<ul>\n<li>a</li>\n</ul>\n" +
                        "<ul>\n<li>b</li>\n</ul>\n</blockquote>\n",
                render("> - a\n> + b", 3));
    }

    @Test
    public void leafBlocksStartAtLimit() {
        assertEquals("" +
                        "<blockquote>\n<blockquote>\n" +
                        "<h1>h</h1>\n" +
                        "<pre><code>code\n</code></pre>\n" +
                        "</blockquote>\n</blockquote>\n",
                render("> > # h\n> > ```\n> > code\n> > ```", 2));
    }

    @Test
    public void lazyContinuationAtLimit() {
        assertEquals("" +
                        "<blockquote>\n<blockquote>\n" +
                        "<p>&gt; a\nb</p>\n" +
                        "</blockquote>\n</blockquote>\n",
                render("> > > a\nb", 2));
    }

    @Test
    public void defaultLimitIsOneHundred() {
        String html = render(Strings.repeat("> ", 150) + "a", Parser.BLOCK_NESTING_LIMIT.getDefaultValue());
        assertEquals(100, count(html, "<blockquote>"));
    }

    @Test
    public void zeroDisablesLimit() {
        String html = render(Strings.repeat("> ", 150) + "a", 0);
        assertEquals(150, count(html, "<blockquote>"));
    }
}
