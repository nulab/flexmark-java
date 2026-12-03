package com.vladsch.flexmark.ext.definition;

import com.vladsch.flexmark.ext.autolink.AutolinkExtension;
import com.vladsch.flexmark.ext.gfm.tasklist.TaskListExtension;
import com.vladsch.flexmark.ext.gfm.tasklist.TaskListItem;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.ast.Node;
import com.vladsch.flexmark.util.data.DataHolder;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.misc.Extension;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

/**
 * A definition list in a task list item whose item has more than two children (here: term, definition, term, definition).
 * The task list pre-processor moves those children to a new TaskListItem before the definition pre-processor
 * regroups them into a DefinitionList.
 */
public class DefinitionInTaskListItemTest {
    private static final String CHECKBOX = "<input type=\"checkbox\" class=\"task-list-item-checkbox\" disabled=\"disabled\" readonly=\"readonly\" />&nbsp;";

    private static Document parse(String markdown, Extension... extensions) {
        DataHolder options = new MutableDataSet()
                .set(Parser.EXTENSIONS, Arrays.asList(extensions))
                .toImmutable();
        return Parser.builder(options).build().parse(markdown);
    }

    private static String render(Document document) {
        return HtmlRenderer.builder(document).build().render(document);
    }

    private static void assertLinked(Node node) {
        for (Node child : node.getChildren()) {
            assertSame("parent of " + child + " under " + node, node, child.getParent());
            assertLinked(child);
        }
    }

    private static List<Class<?>> childTypes(Node node) {
        List<Class<?>> types = new ArrayList<>();
        for (Node child : node.getChildren()) {
            types.add(child.getClass());
        }
        return types;
    }

    private static void assertDefinitionListInTaskItem(Document document) {
        assertLinked(document);

        Node item = document.getFirstChild().getFirstChild();
        assertTrue(String.valueOf(item), item instanceof TaskListItem);
        assertEquals(Arrays.asList(DefinitionList.class), childTypes(item));
        assertEquals(Arrays.asList(DefinitionTerm.class, DefinitionItem.class, DefinitionTerm.class, DefinitionItem.class),
                childTypes(item.getFirstChild()));
    }

    @Test
    public void emptyLastDefinition_withAutolink() {
        Document document = parse("- [ ] a\n  : b\n\n  c\n  :",
                TaskListExtension.create(), AutolinkExtension.create(), DefinitionExtension.create());

        assertDefinitionListInTaskItem(document);
        String html = render(document);
        assertTrue(html, html.contains(CHECKBOX + "<dl>\n" +
                "<dt>a</dt>\n" +
                "<dd>b</dd>\n" +
                "<dt>c</dt>\n" +
                "<dd></dd>\n" +
                "</dl>"));
    }

    @Test
    public void nonEmptyLastDefinition_withAutolink() {
        Document document = parse("- [ ] a\n  : b\n\n  c\n  : d",
                TaskListExtension.create(), AutolinkExtension.create(), DefinitionExtension.create());

        assertDefinitionListInTaskItem(document);
        String html = render(document);
        assertTrue(html, html.contains(CHECKBOX + "<dl>\n" +
                "<dt>a</dt>\n" +
                "<dd>b</dd>\n" +
                "<dt>c</dt>\n" +
                "<dd>d</dd>\n" +
                "</dl>"));
    }

    @Test
    public void emptyLastDefinition_keepsAllContent() {
        // without a node post-processor nothing validates the AST, so the broken links lost "a" and "b" silently
        Document document = parse("- [ ] a\n  : b\n\n  c\n  :",
                TaskListExtension.create(), DefinitionExtension.create());

        assertDefinitionListInTaskItem(document);
        String html = render(document);
        assertTrue(html, html.contains(CHECKBOX + "<dl>\n" +
                "<dt>a</dt>\n" +
                "<dd>b</dd>\n" +
                "<dt>c</dt>\n" +
                "<dd></dd>\n" +
                "</dl>"));
    }
}
