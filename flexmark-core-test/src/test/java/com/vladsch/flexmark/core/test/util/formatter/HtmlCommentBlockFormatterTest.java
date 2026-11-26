package com.vladsch.flexmark.core.test.util.formatter;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.formatter.RenderPurpose;
import com.vladsch.flexmark.formatter.TranslationHandler;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Pattern;

import static org.junit.Assert.assertEquals;

/**
 * An HTML comment block (CommonMark HTML block type 2) is not always a single {@code <!--…-->}:
 * it can be unclosed, and then runs to the end of its container, or have text after {@code -->} on its last line.
 * Formatting must keep such a block unchanged.
 */
public class HtmlCommentBlockFormatterTest {
    private static final DataHolder OPTIONS = new MutableDataSet().toImmutable();
    private static final DataHolder LINK_MARKER_OPTIONS = new MutableDataSet()
            .set(Formatter.LINK_MARKER_COMMENT_PATTERN, Pattern.compile("^\\s*@IGNORE PREVIOUS:.*$"))
            .toImmutable();
    private static final DataHolder FORMATTER_TAGS_OPTIONS = new MutableDataSet()
            .set(Formatter.FORMATTER_TAGS_ENABLED, true)
            .toImmutable();
    // same as TranslationFormatterSpecTest
    private static final DataHolder TRANSLATION_OPTIONS = new MutableDataSet()
            .set(Parser.HTML_FOR_TRANSLATOR, true)
            .set(Parser.PARSE_INNER_HTML_COMMENTS, true)
            .set(Formatter.MAX_TRAILING_BLANK_LINES, 0)
            .toImmutable();

    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();

    private static void assertFormatted(DataHolder options, String markdown, String expectedMarkdown) {
        String expectedHtml = RENDERER.render(PARSER.parse(markdown));

        String formatted = Formatter.builder(options).build().render(Parser.builder(options).build().parse(markdown));
        assertEquals("formatted markdown", expectedMarkdown, formatted);
        assertEquals("html of formatted markdown", expectedHtml, RENDERER.render(PARSER.parse(formatted)));
    }

    private static void assertFormatted(String markdown, String expectedMarkdown) {
        assertFormatted(OPTIONS, markdown, expectedMarkdown);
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
    public void textAfterClosingMarker() {
        assertFormatted("<!-- a -->tail\n", "<!-- a -->tail\n");
    }

    @Test
    public void textAfterClosingMarkerFollowedByParagraph() {
        assertFormatted("<!-- a -->tail\nfoo\n", "<!-- a -->tail\nfoo\n");
        assertFormatted("foo\n<!-- a -->tail\nbar\n", "foo\n\n<!-- a -->tail\nbar\n");
    }

    @Test
    public void textAfterClosingMarkerInListItem() {
        assertFormatted("- <!-- a -->tail\n- b\n", "- <!-- a -->tail\n- b\n\n");
    }

    @Test
    public void unclosedEmpty() {
        assertFormatted("<!--\n", "<!--\n");
    }

    @Test
    public void unclosedAtEndOfDocumentWithoutEol() {
        assertFormatted("<!-- hello world", "<!-- hello world\n");
    }

    @Test
    public void unclosedMultiLine() {
        assertFormatted("text\n\n<!-- a\nb\n\nc\n", "text\n\n<!-- a\nb\n\nc\n");
    }

    @Test
    public void unclosedInBlockQuote() {
        assertFormatted("> <!-- a\n\nb\n", "> <!-- a\n\nb\n");
        assertFormatted("> <!-- a\n> b\n", "> <!-- a\n> b\n\n");
    }

    @Test
    public void openAndCloseMarkersOverlap() {
        assertFormatted("<!-->\n", "<!-->\n");
        assertFormatted("<!--->\n", "<!--->\n");
    }

    @Test
    public void wellFormedCommentIsUnchanged() {
        assertFormatted("<!-- a -->\n", "<!-- a -->\n");
        assertFormatted("<!---->\n", "<!---->\n");
        assertFormatted("<!--\na\n-->\n", "<!--\na\n-->\n");
    }

    @Test
    public void linkMarkerAfterReference_unclosed() {
        assertFormatted(LINK_MARKER_OPTIONS,
                "[link1]: https://test\n<!-- @IGNORE PREVIOUS: link\n",
                "[link1]: https://test\n\n<!-- @IGNORE PREVIOUS: link\n");
    }

    @Test
    public void linkMarkerAfterReference_textAfterClosingMarker() {
        assertFormatted(LINK_MARKER_OPTIONS,
                "[link1]: https://test\n<!-- @IGNORE PREVIOUS: link -->tail\n",
                "[link1]: https://test\n\n<!-- @IGNORE PREVIOUS: link -->tail\n");
    }

    @Test
    public void linkMarkerAfterReference_wellFormed() {
        assertFormatted(LINK_MARKER_OPTIONS,
                "[link1]: https://test\n<!-- @IGNORE PREVIOUS: link -->\n",
                "[link1]: https://test\n<!-- @IGNORE PREVIOUS: link -->\n\n");
    }

    @Test
    public void formatterTagsEnabled_unclosed() {
        assertFormatted(FORMATTER_TAGS_OPTIONS, "<!--\n", "<!--\n");
        assertFormatted(FORMATTER_TAGS_OPTIONS, "<!-->\n", "<!-->\n");
        assertFormatted(FORMATTER_TAGS_OPTIONS, "text\n\n<!-- @formatter:off\n", "text\n\n<!-- @formatter:off\n");
    }

    @Test
    public void translation_textAfterClosingMarker() {
        assertEquals("<!-- a -->tail\n\ntext\n", translate("<!-- a -->tail\n\ntext\n", Function.identity()));
        assertEquals("<!-- a -->tail\n\nTEXT\n", translate("<!-- a -->tail\ntext\n", String::toUpperCase));
    }

    @Test
    public void translation_unclosed() {
        assertEquals("text\n\n<!-- a\nb\n", translate("text\n\n<!-- a\nb\n", Function.identity()));
        assertEquals("TEXT\n\n<!-- a\nb\n", translate("text\n\n<!-- a\nb\n", String::toUpperCase));
    }

    @Test
    public void translation_wellFormed() {
        assertEquals("<!-- a -->\ntext\n", translate("<!-- a -->\ntext\n", Function.identity()));
        assertEquals("<!-- A -->\nTEXT\n", translate("<!-- a -->\ntext\n", String::toUpperCase));
    }
}
