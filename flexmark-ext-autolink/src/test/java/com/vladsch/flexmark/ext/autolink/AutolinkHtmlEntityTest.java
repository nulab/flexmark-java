package com.vladsch.flexmark.ext.autolink;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.formatter.RenderPurpose;
import com.vladsch.flexmark.formatter.TranslationHandler;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Ignore;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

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
    // same as TranslationFormatterSpecTest
    final private static DataHolder TRANSLATION_OPTIONS = new MutableDataSet(OPTIONS)
            .set(Parser.HTML_FOR_TRANSLATOR, true)
            .set(Parser.PARSE_INNER_HTML_COMMENTS, true)
            .set(Formatter.MAX_TRAILING_BLANK_LINES, 0)
            .toImmutable();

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
    public void entityEndingLink_isKeptInLink() {
        assertRendering("h://&#65;", "<p><a href=\"h://A\">h://A</a></p>\n");
        assertRendering("h://&amp;", "<p><a href=\"h://&amp;\">h://&amp;</a></p>\n");
        assertRendering("h://&#5;", "<p><a href=\"h://\u0005\">h://\u0005</a></p>\n");
        assertRendering("www.a.com&amp;", "<p><a href=\"http://www.a.com&amp;\">www.a.com&amp;</a></p>\n");
        assertRendering("h://&amp;&amp;", "<p><a href=\"h://&amp;&amp;\">h://&amp;&amp;</a></p>\n");
        assertRendering("h://a&#x1F600;", "<p><a href=\"h://a\uD83D\uDE00\">h://a\uD83D\uDE00</a></p>\n");
    }

    @Test
    public void entityEndingLink_isKeptInLink_notAtDocumentStart() {
        assertRendering("x http://a.com&amp; y", "<p>x <a href=\"http://a.com&amp;\">http://a.com&amp;</a> y</p>\n");
        assertRendering("foo *bar* http://a.com&amp;", "<p>foo <em>bar</em> <a href=\"http://a.com&amp;\">http://a.com&amp;</a></p>\n");
        assertRendering("para\n\nhttp://a.com&#65;", "<p>para</p>\n<p><a href=\"http://a.comA\">http://a.comA</a></p>\n");
    }

    @Test
    public void entityAfterUrl_isTextAfterLink() {
        assertRendering("http://a.com&#5;", "<p><a href=\"http://a.com\">http://a.com</a>\u0005</p>\n");
        assertRendering("http://a.com&quot; b", "<p><a href=\"http://a.com\">http://a.com</a>&quot; b</p>\n");
        assertRendering("foo *bar* http://a.com&#5;x", "<p>foo <em>bar</em> <a href=\"http://a.com\">http://a.com</a>\u0005x</p>\n");
    }

    @Test
    public void entity_linksLikeItsCharacter() {
        // whether an entity is part of the link is decided on its decoded character, as if that character was typed
        String[][] pairs = {
                { "h://&#65;", "h://A" },
                { "h://&amp;", "h://&" },
                { "h://&#5;", "h://\u0005" },
                { "http://a.com&#5;", "http://a.com\u0005" },
                { "http://a.com&quot; b", "http://a.com\" b" },
                { "x http://a.com&amp; y", "x http://a.com& y" },
                { "foo *bar* http://a.com&#65;b", "foo *bar* http://a.comAb" },
        };
        for (String[] pair : pairs) {
            assertEquals(pair[0], RENDERER.render(PARSER.parse(pair[1])), RENDERER.render(PARSER.parse(pair[0])));
        }
    }

    @Test
    public void entityInMailLink() {
        assertRendering("a&amp;b@c.com", "<p><a href=\"mailto:a&amp;b@c.com\">a&amp;b@c.com</a></p>\n");
        assertRendering("a@b.com&amp;", "<p><a href=\"mailto:a@b.com\">a@b.com</a>&amp;</p>\n");
        assertRendering("a@b.co&#109;", "<p><a href=\"mailto:a@b.com\">a@b.com</a></p>\n");
        assertRendering("x a@b.co&#109; y", "<p>x <a href=\"mailto:a@b.com\">a@b.com</a> y</p>\n");
    }

    @Test
    public void entityInLink_hrefLikeInlineLink() {
        // the href is rendered from the decoded URL like the href of an inline link with the same destination. Both are
        // wrong for "&amp;lt;" (known bug, see entityInLink_hrefIsEscapedPerSpec): the attribute escaping keeps
        // entity-like text, so the href is "&lt;x" where the spec gives "&amp;lt;x"
        String[] urls = { "http://a.com/?a=1&amp;b=2", "http://a.com/&#38;x", "http://a.com/&amp;lt;x" };
        for (String url : urls) {
            String autolink = RENDERER.render(PARSER.parse(url));
            String inlineLink = RENDERER.render(PARSER.parse("[a](" + url + ")"));
            assertEquals(url, linkOpeningTag(inlineLink), linkOpeningTag(autolink));
        }
    }

    private static String linkOpeningTag(String html) {
        int start = html.indexOf("<a ");
        assertNotEquals(html, -1, start);
        return html.substring(start, html.indexOf('>', start) + 1);
    }

    @Ignore("known bug: HtmlAppendableBase escapes attribute values with preserveEntities=true, so the decoded \"&lt;\" is written as is")
    @Test
    public void entityInLink_hrefIsEscapedPerSpec() {
        // "&amp;lt;x" decodes to the URL text "&lt;x" (CommonMark entity references in link destinations), and an HTML
        // attribute must escape that "&" as "&amp;"; otherwise a browser reads the href as "<x"
        String expectedHref = "href=\"http://a.com/&amp;lt;x\"";
        String autolink = RENDERER.render(PARSER.parse("http://a.com/&amp;lt;x"));
        String inlineLink = RENDERER.render(PARSER.parse("[a](http://a.com/&amp;lt;x)"));
        assertEquals("<p><a " + expectedHref + ">http://a.com/&amp;lt;x</a></p>\n", autolink);
        assertEquals("<p><a " + expectedHref + ">a</a></p>\n", inlineLink);
    }

    @Test
    public void escapedEntityInLink_isDecodedOnce() {
        // "&amp;#65;" is the text "&#65;" and links like "http://a.com/&#65;" (the trailing ";" is left out of the link),
        // wherever the paragraph starts
        String html = "<a href=\"http://a.com/&amp;#65\">http://a.com/&amp;#65</a>;";
        assertRendering("http://a.com/&amp;#65;", "<p>" + html + "</p>\n");
        assertRendering("para\n\nhttp://a.com/&amp;#65;", "<p>para</p>\n<p>" + html + "</p>\n");
        assertRendering("foo *bar* http://a.com/&amp;#65;", "<p>foo <em>bar</em> " + html + "</p>\n");
    }

    /**
     * Translation round trip of TranslationFormatterSpecTest with the given translation
     */
    private static String translate(String markdown, Function<String, String> translation) {
        Parser parser = Parser.builder(TRANSLATION_OPTIONS).build();
        Formatter formatter = Formatter.builder(TRANSLATION_OPTIONS).build();
        Document document = parser.parse(markdown);
        TranslationHandler handler = formatter.getTranslationHandler();
        formatter.translationRender(document, handler, RenderPurpose.TRANSLATION_SPANS);

        List<CharSequence> translatedTexts = new ArrayList<>();
        for (String text : handler.getTranslatingTexts()) {
            translatedTexts.add(translation.apply(text));
        }
        handler.setTranslatedTexts(translatedTexts);
        String partial = formatter.translationRender(document, handler, RenderPurpose.TRANSLATED_SPANS);

        Node partialDoc = parser.parse(partial);
        return formatter.translationRender(partialDoc, handler, RenderPurpose.TRANSLATED);
    }

    @Test
    public void entityInLink_keepsSourceInTranslation() {
        // the link is not translated: its source text, entities included, comes back unchanged
        String[] markdowns = {
                "http://a.com/&amp;lt;x",
                "x http://a.com/?a=1&amp;b=2 y",
                "foo *bar* h://&#65;x",
                "<http://a.com/&amp;lt;x>",
                "x a@b.co&#109; y",
                "a&amp;b@c.com",
        };
        for (String markdown : markdowns) {
            assertEquals(markdown, markdown + "\n", translate(markdown, Function.identity()));
        }
    }
}
