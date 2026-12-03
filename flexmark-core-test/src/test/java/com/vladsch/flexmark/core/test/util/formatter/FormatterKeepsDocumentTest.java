package com.vladsch.flexmark.core.test.util.formatter;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

/**
 * Formatting must not change the document: the formatted markdown renders to the same HTML as the original,
 * and formatting it again gives the same markdown.
 */
public class FormatterKeepsDocumentTest {
    private static final DataHolder OPTIONS = new MutableDataSet().toImmutable();
    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();
    private static final Formatter FORMATTER = Formatter.builder(OPTIONS).build();

    private static void assertFormatted(String markdown, String expectedMarkdown) {
        String expectedHtml = RENDERER.render(PARSER.parse(markdown));

        String formatted = FORMATTER.render(PARSER.parse(markdown));
        assertEquals("formatted markdown", expectedMarkdown, formatted);
        assertEquals("html of formatted markdown", expectedHtml, RENDERER.render(PARSER.parse(formatted)));
        assertEquals("formatted again", formatted, FORMATTER.render(PARSER.parse(formatted)));
    }

    @Test
    public void imageWithAngleBracketDestination() {
        assertFormatted("![](<>)", "![](<>)\n");
        assertFormatted("![](<> '')", "![](<> '')\n");
        assertFormatted("![](<a>)", "![](<a>)\n");
        assertFormatted("a ![x](<a> \"t\") b", "a ![x](<a> \"t\") b\n");
    }

    @Test
    public void blockQuotesAfterReferenceStayApart() {
        assertFormatted(">- [r]: a\n\n>- b", "> - [r]: a\n\n> - b\n\n");
        assertFormatted("> [r]: a\n\n> b", "> [r]: a\n\n> b\n\n");
        assertFormatted("> > [r]: a\n\n> b", ">> [r]: a\n\n> b\n\n");
    }

    @Test
    public void unterminatedHtmlBlockAtEndOfDocument() {
        assertFormatted("<style", "<style\n");
        assertFormatted("<script\na", "<script\na\n");
        assertFormatted("<?x", "<?x\n");
        assertFormatted("<!X", "<!X\n");
        assertFormatted("<![CDATA[ a", "<![CDATA[ a\n");
        assertFormatted("> <style\n\nb", "> <style\n\nb\n");
    }

    @Test
    public void terminatedHtmlBlockKeepsBlankLineAfterIt() {
        assertFormatted("<style>\na\n</style>\nb", "<style>\na\n</style>\n\nb\n");
        assertFormatted("<!X>\nb", "<!X>\n\nb\n");
        assertFormatted("<div>", "<div>\n\n");
    }

    @Test
    public void blockQuotesAfterHtmlBlockStayApart() {
        assertFormatted("> <div>\n\n> b", "> <div>\n\n> b\n\n");
        assertFormatted("> a\n> <div>\n\n> b", "> a\n>\n> <div>\n\n> b\n\n");
    }

    @Test
    public void emptyBlockQuote() {
        assertFormatted(">", ">\n\n");
        assertFormatted(">\n>", ">\n\n");
        assertFormatted("> >", "> >\n\n");
        assertFormatted("a\n>", "a\n\n>\n\n");
        assertFormatted("> a\n>\n> >", "> a\n>\n> >\n\n");
        assertFormatted("- >", "- > \n\n");
    }

    @Test
    public void firstBlockOfListItemStaysInItem() {
        assertFormatted("3) <u>", "3) <u>\n\n");
        assertFormatted("- # a", "- # a\n\n");
        assertFormatted("5) ---", "5) ---\n\n");
        assertFormatted("- ```\n  a\n  ```", "- ```\n  a\n  ```\n\n");
        assertFormatted("- - # a\n  - b", "- - # a\n  - b\n\n");
        assertFormatted("> - # a\n> - b", "> - # a\n> - b\n\n");
    }

    @Test
    public void lastBlockOfListItemKeepsListTight() {
        assertFormatted("- # a\n- b", "- # a\n- b\n\n");
        assertFormatted("5) ---\n6) b", "5) ---\n6) b\n\n");
        assertFormatted("- a\n- # b\n- c", "- a\n- # b\n- c\n\n");
        assertFormatted("- <u>\n- b", "- <u>\n- b\n\n");
    }

    @Test
    public void lastBlockOfListItemKeepsListLoose() {
        assertFormatted("- # a\n\n- b", "- # a\n\n- b\n\n");
        assertFormatted("- a\n\n- # b\n- c", "- a\n\n- # b\n\n- c\n\n");
        assertFormatted("- a\n\n  # b\n- c", "- a\n\n  # b\n\n- c\n\n");
    }

    @Test
    public void lazyContinuationLineIsNotSetextUnderline() {
        assertFormatted("- _\n=", "- _\n      =\n\n");
        assertFormatted("> a\n=", "> a\n>     =\n\n");
    }

    @Test
    public void indentedContinuationLineDoesNotStartBlock() {
        assertFormatted("a\n    - b", "a\n    - b\n");
        assertFormatted("]\n    -", "]\n    -\n");
        assertFormatted("a\n    # b", "a\n    # b\n");
        assertFormatted("a\n    > b", "a\n    > b\n");
        assertFormatted("a\n    1. b", "a\n    1. b\n");
        assertFormatted("a\n    ***", "a\n    ***\n");
        assertFormatted("a\n    ```", "a\n    ```\n");
        assertFormatted("a\n    <div>", "a\n    <div>\n");
        assertFormatted("a\\\n    - b", "a\\\n    - b\n");
        assertFormatted("*a\n    - b*", "*a\n    - b*\n");
        assertFormatted("Foo\n    - b\n===", "Foo\n    - b\n=======\n\n");
    }

    @Test
    public void continuationLineThatCannotStartBlockIsUnchanged() {
        assertFormatted("a\n2. b", "a\n2. b\n");
        assertFormatted("a\n    <b>x</b>", "a\n<b>x</b>\n");
        assertFormatted("a\n    b", "a\nb\n");
    }

    @Test
    public void whiteSpaceInLinkTextIsKept() {
        assertFormatted("[\t][o]", "[\t][o]\n");
        assertFormatted("[]([ \\]](> '')", "[]([ \\]](> '')\n");
        assertFormatted("[ a ](/u)", "[ a ](/u)\n");
        assertFormatted("[ ](/u)", "[ ](/u)\n");
        assertFormatted("[ a ][b]", "[ a ][b]\n");
        assertFormatted("![ a ][b]", "![ a ][b]\n");
        assertFormatted("[\na\n](/u)", "[\na\n](/u)\n");
        assertFormatted("> [\nfoo\n](/u)", "> [\n> foo\n> ](/u)\n\n");
    }

    @Test
    public void whiteSpaceInReferenceLabelIsKept() {
        assertFormatted("[- ]", "[- ]\n");
        assertFormatted("[\\ ]", "[\\ ]\n");
        assertFormatted("![- ]", "![- ]\n");
        assertFormatted("[a][\\ ]", "[a][\\ ]\n");
        assertFormatted("![ x ]\n\n[ x ]: /u", "![ x ]\n\n[ x ]: /u\n\n");
        assertFormatted("[a][ x ]\n\n[ x ]: /u", "[a][ x ]\n\n[ x ]: /u\n\n");
    }

    @Test
    public void referenceInsideBlockQuoteKeepsPrefixedBlankLine() {
        assertFormatted("> [r]: a\n> b", "> [r]: a\n>\n> b\n\n");
    }
}
