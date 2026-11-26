package com.vladsch.flexmark.util.ast;

import com.vladsch.flexmark.util.sequence.BasedSequence;
import org.jetbrains.annotations.NotNull;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;

public class NodeTakeChildrenTest {
    private static class TestNode extends Node {
        final private String name;

        TestNode(String name) {
            this.name = name;
        }

        @NotNull
        @Override
        public BasedSequence[] getSegments() {
            return EMPTY_SEGMENTS;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    private static TestNode parentOf(String name, TestNode... children) {
        TestNode parent = new TestNode(name);
        for (TestNode child : children) {
            parent.appendChild(child);
        }
        return parent;
    }

    private static List<Node> childrenOf(Node node) {
        List<Node> children = new ArrayList<>();
        for (Node child : node.getChildren()) {
            children.add(child);
        }
        return children;
    }

    private static void assertParentOfChildren(Node parent) {
        for (Node child : parent.getChildren()) {
            assertSame("parent of " + child, parent, child.getParent());
        }
    }

    @Test
    public void takeChildren_reparentsEveryChild() {
        TestNode a = new TestNode("a");
        TestNode b = new TestNode("b");
        TestNode c = new TestNode("c");
        TestNode d = new TestNode("d");
        TestNode source = parentOf("source", a, b, c, d);
        TestNode target = new TestNode("target");

        target.takeChildren(source);

        assertEquals(Arrays.asList(a, b, c, d), childrenOf(target));
        assertParentOfChildren(target);
        assertFalse(source.hasChildren());
    }

    @Test
    public void takeChildren_appendsAfterExistingChildren() {
        TestNode existing = new TestNode("existing");
        TestNode target = parentOf("target", existing);
        TestNode a = new TestNode("a");
        TestNode b = new TestNode("b");
        TestNode c = new TestNode("c");
        TestNode source = parentOf("source", a, b, c);

        target.takeChildren(source);

        assertEquals(Arrays.asList(existing, a, b, c), childrenOf(target));
        assertParentOfChildren(target);
    }

    @Test
    public void takeChildren_editingAroundMovedMiddleChildUpdatesNewParent() {
        // insertBefore() and unlink() go through the child's parent, as the definition list pre-processor does
        // after the task list pre-processor has moved a list item's children to a new TaskListItem
        TestNode a = new TestNode("a");
        TestNode b = new TestNode("b");
        TestNode c = new TestNode("c");
        TestNode source = parentOf("source", a, b, c);
        TestNode target = new TestNode("target");
        target.takeChildren(source);

        a.unlink();
        TestNode inserted = new TestNode("inserted");
        b.insertBefore(inserted);
        b.unlink();
        c.unlink();

        assertEquals(Collections.singletonList(inserted), childrenOf(target));
        assertSame(target, inserted.getParent());
        assertFalse(source.hasChildren());
    }
}
