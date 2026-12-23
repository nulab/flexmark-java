package com.vladsch.flexmark.integration.test;

import com.vladsch.flexmark.ext.footnotes.FootnoteExtension;
import com.vladsch.flexmark.ext.gfm.strikethrough.StrikethroughExtension;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.Strings;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.data.MutableDataSet;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

/**
 * Deeply nested inline nodes must not overflow a 1 MiB thread stack in parse, HTML render or Formatter with the default
 * options (the default inline nesting limit).
 */
@RunWith(Parameterized.class)
public class NestedInlineStackOverflowTest {
    final private static int STACK_SIZE = 1 << 20;
    final private static String[][] INPUTS = {
            { "asterisks", "*", "a", "*" },
            { "underscores", "_", "a", "_" },
            { "strikethrough", "~~", "a", "~~" },
            { "images", "![", "a", "](/u)" },
            { "image references", "![", "a", "][r]" },
            { "emphasis and strikethrough", "*a ~~b ", "c", " b~~ a*" },
            { "undefined references", "[", "a", "]" },
            { "images and undefined references", "![[", "a", "][x]](/u)" },
            { "footnotes", "[^", "a", "]" },
            { "emphasis and undefined references", "*a [b ", "c", " b][x] a*" },
    };

    final private String input;

    public NestedInlineStackOverflowTest(String name, String input) {
        this.input = input;
    }

    @Parameterized.Parameters(name = "{0}")
    public static List<Object[]> data() {
        List<Object[]> data = new ArrayList<>();
        for (String[] input : INPUTS) {
            String nested = Strings.repeat(input[1], 5000) + input[2] + Strings.repeat(input[3], 5000);
            data.add(new Object[] { input[0], nested + "\n\n[r]: /u\n" });
            data.add(new Object[] { input[0] + " in a table", "| h |\n|---|\n| " + nested + " |\n\n[r]: /u\n" });
        }
        return data;
    }

    @Test
    public void parseRenderAndFormatDoNotOverflow() throws InterruptedException {
        MutableDataSet options = new MutableDataSet()
                .set(Parser.EXTENSIONS, Arrays.asList(TablesExtension.create(), StrikethroughExtension.create(), FootnoteExtension.create()));
        Parser parser = Parser.builder(options).build();
        HtmlRenderer renderer = HtmlRenderer.builder(options).build();
        Formatter formatter = Formatter.builder(options).build();

        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread thread = new Thread(null, () -> {
            try {
                Document document = parser.parse(input);
                renderer.render(document);
                formatter.render(document);
            } catch (Throwable t) {
                thrown.set(t);
            }
        }, "t", STACK_SIZE);

        thread.start();
        thread.join(60_000);

        assertFalse("did not finish within 60 seconds", thread.isAlive());
        assertNull("threw " + thrown.get(), thrown.get());
    }
}
