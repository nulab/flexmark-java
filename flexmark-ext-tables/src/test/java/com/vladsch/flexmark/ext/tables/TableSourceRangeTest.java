package com.vladsch.flexmark.ext.tables;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;

import java.util.Arrays;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TableSourceRangeTest {
    private static final DataHolder OPTIONS = new MutableDataSet()
            .set(Parser.EXTENSIONS, Arrays.asList(TablesExtension.create()))
            .toImmutable();
    private static final Parser PARSER = Parser.builder(OPTIONS).build();
    private static final HtmlRenderer RENDERER = HtmlRenderer.builder(OPTIONS).build();

    private static final String EMPTY_HEAD_ONE_EMPTY_CELL = "" +
            "<table>\n" +
            "<thead></thead>\n" +
            "<tbody>\n" +
            "<tr><td></td></tr>\n" +
            "</tbody>\n" +
            "</table>\n";

    private static final String TABLE_AB_CD = "" +
            "<table>\n" +
            "<thead>\n" +
            "<tr><th>a</th><th>b</th></tr>\n" +
            "</thead>\n" +
            "<tbody>\n" +
            "<tr><td>c</td><td>d</td></tr>\n" +
            "</tbody>\n" +
            "</table>\n";

    private static Node parse(String markdown) {
        Node document = PARSER.parse(markdown);
        assertSourceRanges(document);
        return document;
    }

    private static String render(String markdown) {
        return RENDERER.render(parse(markdown));
    }

    // every node lies inside its parent and after its previous sibling, and a table row never spans a line break
    private static void assertSourceRanges(Node parent) {
        Node previous = null;
        for (Node node : parent.getChildren()) {
            assertTrue(describe(node) + " must lie inside its parent " + describe(parent),
                    parent.getStartOffset() <= node.getStartOffset() && node.getEndOffset() <= parent.getEndOffset());
            if (previous != null) {
                assertTrue(describe(node) + " must not overlap its previous sibling " + describe(previous),
                        previous.getEndOffset() <= node.getStartOffset());
            }
            if (node instanceof TableRow) {
                String chars = node.getChars().toString();
                assertTrue(describe(node) + " must not span a line break", chars.indexOf('\n') < 0 && chars.indexOf('\r') < 0);
            }
            assertSourceRanges(node);
            previous = node;
        }
    }

    private static String describe(Node node) {
        String chars = node.getChars().toString().replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t");
        return node.getClass().getSimpleName() + "[" + node.getStartOffset() + ", " + node.getEndOffset() + ") \"" + chars + "\"";
    }

    private static TableRow firstBodyRow(Node document) {
        for (Node node = document.getFirstChild(); node != null; node = node.getFirstChild()) {
            if (node instanceof TableBlock) {
                for (Node section : node.getChildren()) {
                    if (section instanceof TableBody) return (TableRow) section.getFirstChild();
                }
            }
        }
        throw new AssertionError("no table body");
    }

    // A tab indents a row by 4 columns but is a single character: the row must not take the characters in front of it
    // that its column indent would cover if it were indented with spaces.

    @Test
    public void tabIndentedRow_doesNotReachIntoSeparatorLine() {
        assertEquals(EMPTY_HEAD_ONE_EMPTY_CELL, render("|---\n    |"));
        assertEquals(EMPTY_HEAD_ONE_EMPTY_CELL, render("|---\n\t|"));
    }

    @Test
    public void doubleTabIndentedRow_doesNotThrow() {
        assertEquals(EMPTY_HEAD_ONE_EMPTY_CELL, render("|---\n        |"));
        assertEquals(EMPTY_HEAD_ONE_EMPTY_CELL, render("|---\n\t\t|"));
    }

    @Test
    public void tabIndentedBodyRow_keepsItsIndentOnly() {
        assertEquals(TABLE_AB_CD, render("a|b\n---|---\n\tc|d"));
        assertEquals("\tc|d", firstBodyRow(parse("a|b\n---|---\n\tc|d")).getChars().toString());
        assertEquals("    c|d", firstBodyRow(parse("a|b\n---|---\n    c|d")).getChars().toString());
    }

    @Test
    public void tabIndentedRowInBlockQuote_doesNotTakeQuoteMarker() {
        String expected = "<blockquote>\n" + TABLE_AB_CD + "</blockquote>\n";
        assertEquals(expected, render(">a|b\n>---|---\n>   c|d"));
        assertEquals(expected, render(">a|b\n>---|---\n>\tc|d"));
    }

    @Test
    public void tabIndentedRowInListItem_staysOnItsLine() {
        String expected = "<ul>\n<li>\n" + TABLE_AB_CD + "</li>\n</ul>\n";
        assertEquals(expected, render("- a|b\n  ---|---\n    c|d"));
        assertEquals(expected, render("- a|b\n  ---|---\n\tc|d"));
    }
}
