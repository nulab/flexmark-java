package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.ast.ImageRef;
import com.vladsch.flexmark.ast.LinkRef;
import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.AstCollectingVisitor;
import com.vladsch.flexmark.util.ast.Node;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * An undefined full reference link such as {@code [a][b]} is literal text. Its text must be kept when the
 * reference is followed by an opening bracket that does not start another link label.
 */
public class UndefinedFullReferenceTextTest {
    private static final Parser PARSER = Parser.builder().build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder().build();
    private static final Formatter FORMATTER = Formatter.builder().build();

    private static String render(String markdown) {
        return RENDERER.render(PARSER.parse(markdown));
    }

    private static void assertRenderingAndRoundTrip(String markdown, String expectedHtml) {
        assertEquals(expectedHtml, render(markdown));

        String formatted = FORMATTER.render(PARSER.parse(markdown));
        assertEquals("formatter output: " + formatted, expectedHtml, render(formatted));
    }

    private static String firstInlineAst(String markdown) {
        Node inline = PARSER.parse(markdown).getFirstChild().getFirstChild();
        return new AstCollectingVisitor().collectAndGetAstText(inline);
    }

    @Test
    public void undefinedReference_followedByUnclosedBracket() {
        assertRenderingAndRoundTrip("[a][b][", "<p>[a][b][</p>\n");
    }

    @Test
    public void undefinedReference_withDelimiterText() {
        assertRenderingAndRoundTrip("[*][y][", "<p>[*][y][</p>\n");
    }

    @Test
    public void undefinedReference_withBracketsInText() {
        assertRenderingAndRoundTrip("[[]][1][", "<p>[[]][1][</p>\n");
    }

    @Test
    public void undefinedReference_followedByInvalidLabel() {
        assertRenderingAndRoundTrip("[a][b][[c]]", "<p>[a][b][[c]]</p>\n");
    }

    @Test
    public void undefinedImageReference_followedByUnclosedBracket() {
        assertRenderingAndRoundTrip("![a][b][", "<p>![a][b][</p>\n");
    }

    @Test
    public void definedText_isNotShortcutWhenFollowedByLabel() {
        // spec 0.29: [foo] is not a shortcut reference when followed by a link label, even an undefined one
        assertRenderingAndRoundTrip("[a][b][\n\n[a]: /u\n", "<p>[a][b][</p>\n");
    }

    @Test
    public void definedReference_followedByUnclosedBracket() {
        assertRenderingAndRoundTrip("[a][b][\n\n[b]: /u\n", "<p><a href=\"/u\">a</a>[</p>\n");
    }

    @Test
    public void linkRef_sameAsWithoutTrailingBracket() {
        String ast = firstInlineAst("[a][b][");
        assertTrue(ast, ast.startsWith(LinkRef.class.getSimpleName()));
        assertEquals(firstInlineAst("[a][b]x"), ast);
    }

    @Test
    public void imageRef_sameAsWithoutTrailingBracket() {
        String ast = firstInlineAst("![a][b][");
        assertTrue(ast, ast.startsWith(ImageRef.class.getSimpleName()));
        assertEquals(firstInlineAst("![a][b]x"), ast);
    }
}
