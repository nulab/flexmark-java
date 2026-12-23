package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.Strings;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

final public class InlineNestingLimitTest {

    private static Node parse(String input, DataHolder options) {
        return Parser.builder(options).build().parse(input);
    }

    private static String render(String input, int limit) {
        DataHolder options = new MutableDataSet().set(Parser.INLINE_NESTING_LIMIT, limit);
        return HtmlRenderer.builder(options).build().render(parse(input, options));
    }

    private static int inlineDepth(Node document) {
        int depth = 0;
        Node paragraph = document.getFirstChild();
        for (Node node = firstContainer(paragraph); node != null; node = firstContainer(node)) depth++;
        return depth;
    }

    private static Node firstContainer(Node parent) {
        for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
            if (child.hasChildren()) return child;
        }
        return null;
    }

    @Test
    public void emphasisBeyondLimitStaysText() {
        assertEquals("<p>**<strong><strong>a</strong></strong>**</p>\n", render("******a******", 2));
        assertEquals("<p>*a <em>b <em>c</em> d</em> e*</p>\n", render("*a *b *c* d* e*", 2));
    }

    @Test
    public void delimitersAfterTheDeepestNodeStillPair() {
        assertEquals("<p>*a <em>b <em>c</em> d</em> e* <em>f</em></p>\n", render("*a *b *c* d* e* *f*", 2));
        assertEquals("<p>*a <em>b <em>c</em></em> <em>d* <em>e</em></em></p>\n",
                render("*a *b *c** _d* *e*_", 2));
    }

    @Test
    public void imageBeyondLimitStaysText() {
        assertEquals("<p>![<img src=\"/2\" alt=\"a\" />](/3)</p>\n",
                render("![![![a](/1)](/2)](/3)", 1));
    }

    @Test
    public void linkWrapsContentAtTheLimitOnce() {
        assertEquals("<p><a href=\"/u\">*a <em>b</em> c*</a></p>\n", render("[*a *b* c*](/u)", 1));
        assertEquals("<p>![<a href=\"/u\"><em>b</em></a>](/u)</p>\n", render("![[*b*](/u)](/u)", 1));
        assertEquals("<p>*a <a href=\"/u\"><em>b</em></a> c*</p>\n", render("*a [*b*](/u) c*", 2));
    }

    @Test
    public void undefinedReferenceIsNotALevel() {
        String content = Strings.repeat("*a ", 100) + "b" + Strings.repeat(" a*", 100);
        // the brackets of the undefined reference and of the first link are text in the end
        for (String input : new String[] { "[[" + content + "]](/u)", "[[x] " + content + "](/u)\n\n[x]: /u" }) {
            assertEquals(render(input, 0), render(input, 100));
        }
    }

    @Test
    public void definedReferenceIsALevel() {
        assertEquals("<p>*a <a href=\"/u\">b</a> c*</p>\n", render("*a [b][r] c*\n\n[r]: /u", 1));
    }

    @Test
    public void limitAppliesToHeadings() {
        assertEquals("<h1>*a <em>b</em> c*</h1>\n", render("# *a *b* c*", 1));
    }

    @Test
    public void defaultLimitIsOneHundred() {
        String input = Strings.repeat("*a ", 150) + "b" + Strings.repeat(" a*", 150);
        assertEquals(100, inlineDepth(parse(input, new MutableDataSet())));
    }

    @Test
    public void zeroDisablesLimit() {
        String input = Strings.repeat("*a ", 150) + "b" + Strings.repeat(" a*", 150);
        assertEquals(150, inlineDepth(parse(input, new MutableDataSet().set(Parser.INLINE_NESTING_LIMIT, 0))));
    }
}
