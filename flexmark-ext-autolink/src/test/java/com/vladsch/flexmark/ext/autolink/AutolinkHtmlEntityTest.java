package com.vladsch.flexmark.ext.autolink;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;

/**
 * HTML entities next to or inside autolinks: no source text may be lost and entities are decoded exactly once.
 */
public class AutolinkHtmlEntityTest {
    final private static DataHolder OPTIONS = new MutableDataSet()
            .set(Parser.EXTENSIONS, Collections.singleton(AutolinkExtension.create()))
            .toImmutable();
    final private static Parser PARSER = Parser.builder(OPTIONS).build();
    final private static HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();
    final private static Formatter FORMATTER = Formatter.builder(OPTIONS).build();

    private static void assertRendering(String markdown, String expectedHtml) {
        Document document = PARSER.parse(markdown);
        assertEquals(markdown, expectedHtml, RENDERER.render(document));
        // the formatter writes back the source text of the nodes, so text dropped from the AST is missing here
        assertEquals(markdown, markdown + "\n", FORMATTER.render(document));
    }

    @Test
    public void entityInsideLink_isDecodedOnce() {
        assertRendering("h://&amp;x", "<p><a href=\"h://&amp;x\">h://&amp;x</a></p>\n");
        assertRendering("http://a.com/?a=1&amp;b=2&#38;c=3", "<p><a href=\"http://a.com/?a=1&amp;b=2&amp;c=3\">http://a.com/?a=1&amp;b=2&amp;c=3</a></p>\n");
    }

    @Test
    public void entityInsideLink_isDecodedOnce_notAtDocumentStart() {
        assertRendering("foo *bar* http://a.com/?a=1&amp;b=2", "<p>foo <em>bar</em> <a href=\"http://a.com/?a=1&amp;b=2\">http://a.com/?a=1&amp;b=2</a></p>\n");
        assertRendering("para\n\nh://&#65;x", "<p>para</p>\n<p><a href=\"h://Ax\">h://Ax</a></p>\n");
    }

    @Test
    public void entityInMailLink() {
        assertRendering("a&amp;b@c.com", "<p><a href=\"mailto:a&amp;b@c.com\">a&amp;b@c.com</a></p>\n");
        assertRendering("a@b.com&amp;", "<p><a href=\"mailto:a@b.com\">a@b.com</a>&amp;</p>\n");
    }
}
