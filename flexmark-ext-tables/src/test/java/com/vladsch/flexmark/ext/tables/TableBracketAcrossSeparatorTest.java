package com.vladsch.flexmark.ext.tables;

import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.AstCollectingVisitor;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import java.util.Collections;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * A link or link reference whose text contains a column separator keeps the separator as text, see the
 * "Inlines" spec example. An emphasis delimiter in front of the separator must not change this, while the
 * delimiter itself must still not match across the separator (Issue #376).
 */
public class TableBracketAcrossSeparatorTest {
    private static final DataHolder OPTIONS = new MutableDataSet()
            .set(Parser.EXTENSIONS, Collections.singletonList(TablesExtension.create()))
            .toImmutable();
    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();
    private static final Formatter FORMATTER = Formatter.builder(OPTIONS).build();

    private static final String TABLE_START = "a|b\n---|---\n";
    private static final String TABLE_HEAD = "<table>\n" +
            "<thead>\n" +
            "<tr><th>a</th><th>b</th></tr>\n" +
            "</thead>\n" +
            "<tbody>\n";
    private static final String TABLE_END = "</tbody>\n" +
            "</table>\n";

    private static String describe(Node node) {
        return node.getNodeName() + "[" + node.getStartOffset() + ", " + node.getEndOffset() + "]";
    }

    private static void assertNodesInOrder(Node parent, String ast) {
        Node previous = null;
        for (Node child = parent.getFirstChild(); child != null; child = child.getNext()) {
            if (!(parent instanceof Document)) {
                assertTrue(describe(child) + " is outside of its parent " + describe(parent) + "\n" + ast,
                        parent.getStartOffset() <= child.getStartOffset() && child.getEndOffset() <= parent.getEndOffset());
            }
            if (previous != null) {
                assertTrue(describe(child) + " overlaps its previous sibling " + describe(previous) + "\n" + ast,
                        previous.getEndOffset() <= child.getStartOffset());
            }
            assertNodesInOrder(child, ast);
            previous = child;
        }
    }

    private static void assertTable(String markdown, String expectedHtml) {
        Document document = PARSER.parse(markdown);
        assertNodesInOrder(document, new AstCollectingVisitor().collectAndGetAstText(document));
        assertEquals(expectedHtml, RENDERER.render(document));

        String formatted = FORMATTER.render(PARSER.parse(markdown));
        assertEquals("formatter output: " + formatted, expectedHtml, RENDERER.render(PARSER.parse(formatted)));
    }

    @Test
    public void linkRefWithDelimiter_onlySeparatorInRow() {
        // same as for "--:|\n[x|:]": the only separator of the row is inside the link ref, so the row ends the table
        assertTable("--:|\n[*|:]", "<table>\n" +
                "<thead></thead>\n" +
                "<tbody></tbody>\n" +
                "</table>\n" +
                "<p>[*|:]</p>\n");
    }

    @Test
    public void linkRefWithDelimiter() {
        assertTable(TABLE_START + "[*|y]|z", TABLE_HEAD +
                "<tr><td>[*|y]</td><td>z</td></tr>\n" +
                TABLE_END);
    }

    @Test
    public void linkWithDelimiter() {
        assertTable(TABLE_START + "[*x|y](u)|z", TABLE_HEAD +
                "<tr><td><a href=\"u\">*x|y</a></td><td>z</td></tr>\n" +
                TABLE_END);
    }

    @Test
    public void imageWithDelimiter() {
        assertTable(TABLE_START + "![*x|y](u)|z", TABLE_HEAD +
                "<tr><td><img src=\"u\" alt=\"*x|y\" /></td><td>z</td></tr>\n" +
                TABLE_END);
    }

    @Test
    public void delimiterBeforeLink() {
        assertTable(TABLE_START + "*[x|y](u)|z", TABLE_HEAD +
                "<tr><td>*<a href=\"u\">x|y</a></td><td>z</td></tr>\n" +
                TABLE_END);
    }

    @Test
    public void delimitersAroundLinkOpener() {
        assertTable(TABLE_START + "q*[*x|y](u)|z", TABLE_HEAD +
                "<tr><td>q*<a href=\"u\">*x|y</a></td><td>z</td></tr>\n" +
                TABLE_END);
    }

    @Test
    public void emphasisAroundLinkOpener() {
        // the emphasis is matched at the separator and contains the opening bracket, which then cannot start a link
        assertTable(TABLE_START + "*a[b*|c](u)|z", TABLE_HEAD +
                "<tr><td><em>a[b</em></td><td>c](u)</td><td>z</td></tr>\n" +
                TABLE_END);
    }

    @Test
    public void emphasisDoesNotSpanSeparatorInsideLink() {
        assertTable(TABLE_START + "[*x|y*](u)|z", TABLE_HEAD +
                "<tr><td><a href=\"u\">*x|y*</a></td><td>z</td></tr>\n" +
                TABLE_END);
    }
}
