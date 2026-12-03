package com.vladsch.flexmark.core.test.util.html;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * An undefined reference inside an image description is literal text, so the image alt text keeps its
 * brackets and reference label (CommonMark 0.29).
 */
public class ImageAltUndefinedReferenceTest {
    private static final Parser PARSER = Parser.builder().build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().build();

    private static String render(String markdown) {
        return RENDERER.render(PARSER.parse(markdown));
    }

    @Test
    public void shortcutReference() {
        assertEquals("<p><img src=\"\" alt=\"[x]\" /></p>\n", render("![[x]]()"));
    }

    @Test
    public void shortcutReferenceWithEmphasis() {
        assertEquals("<p><img src=\"\" alt=\"[a]\" /></p>\n", render("![[*a*]]()"));
    }

    @Test
    public void fullReferenceWithEscape() {
        assertEquals("<p><img src=\"\" alt=\"[a][b*]\" /></p>\n", render("![[a][b\\*]]()"));
    }

    @Test
    public void collapsedReference() {
        assertEquals("<p><img src=\"\" alt=\"[x][]\" /></p>\n", render("![[x][]]()"));
    }

    @Test
    public void imageReference() {
        assertEquals("<p><img src=\"\" alt=\"![x]\" /></p>\n", render("![![x]]()"));
    }

    @Test
    public void insideImageReference() {
        assertEquals("<p><img src=\"/u\" alt=\"[x]\" /></p>\n", render("![[x]][y]\n\n[y]: /u\n"));
    }

    @Test
    public void definedReference_usesLinkText() {
        assertEquals("<p><img src=\"\" alt=\"x\" /></p>\n", render("![[x]]()\n\n[x]: /u\n"));
    }

    @Test
    public void headingId_unchanged() {
        DataHolder options = new MutableDataSet()
                .set(HtmlRenderer.GENERATE_HEADER_ID, true)
                .set(HtmlRenderer.RENDER_HEADER_ID, true)
                .toImmutable();
        String html = HtmlRenderer.builder(options).build().render(Parser.builder(options).build().parse("# a [b][c] d"));
        assertEquals("<h1 id=\"a-b-d\">a [b][c] d</h1>\n", html);
    }
}
