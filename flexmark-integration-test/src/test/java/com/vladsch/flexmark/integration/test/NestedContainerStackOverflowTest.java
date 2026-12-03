package com.vladsch.flexmark.integration.test;

import com.vladsch.flexmark.ext.autolink.AutolinkExtension;
import com.vladsch.flexmark.ext.definition.DefinitionExtension;
import com.vladsch.flexmark.ext.footnotes.FootnoteExtension;
import com.vladsch.flexmark.ext.gfm.strikethrough.StrikethroughExtension;
import com.vladsch.flexmark.ext.gfm.tasklist.TaskListExtension;
import com.vladsch.flexmark.ext.tables.TablesExtension;
import com.vladsch.flexmark.formatter.Formatter;
import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.test.util.Strings;
import com.vladsch.flexmark.util.ast.Document;
import com.vladsch.flexmark.util.data.MutableDataSet;
import com.vladsch.flexmark.util.misc.Extension;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

/**
 * Deeply nested block containers must not overflow a 1 MiB thread stack in parse, HTML render or Formatter
 * with the default options (the default block nesting limit).
 */
@RunWith(Parameterized.class)
public class NestedContainerStackOverflowTest {
    final private static int STACK_SIZE = 1 << 20;
    final private static int[] DEPTHS = { 10, 49, 50, 51, 100, 101, 1000, 10000 };
    final private static String[][] INPUTS = {
            { "bullet list", "- ", "a" },
            { "block quote", "> ", "" },
            { "ordered list", "1. ", "" },
            { "block quote and list", "> - ", "" },
    };

    final private String pipeline;
    final private String input;

    public NestedContainerStackOverflowTest(String name, String pipeline, String input) {
        this.pipeline = pipeline;
        this.input = input;
    }

    @Parameterized.Parameters(name = "{0}")
    public static List<Object[]> data() {
        List<Object[]> data = new ArrayList<>();
        for (String pipeline : Arrays.asList("core", "gfm", "ext")) {
            for (String[] input : INPUTS) {
                for (int n : DEPTHS) {
                    data.add(new Object[] { pipeline + ": " + input[0] + " x " + n, pipeline, Strings.repeat(input[1], n) + input[2] });
                }
            }
        }
        return data;
    }

    private static List<Extension> extensions(String pipeline) {
        if (pipeline.equals("core")) return Collections.emptyList();

        List<Extension> extensions = new ArrayList<>(Arrays.asList(
                TablesExtension.create(),
                StrikethroughExtension.create(),
                TaskListExtension.create(),
                AutolinkExtension.create()));

        if (pipeline.equals("ext")) {
            extensions.add(FootnoteExtension.create());
            extensions.add(DefinitionExtension.create());
        }
        return extensions;
    }

    @Test
    public void parseRenderAndFormatDoNotOverflow() throws InterruptedException {
        MutableDataSet options = new MutableDataSet().set(Parser.EXTENSIONS, extensions(pipeline));
        Parser parser = Parser.builder(options).build();
        HtmlRenderer renderer = HtmlRenderer.builder(options).build();
        Formatter formatter = Formatter.builder(options).build();

        AtomicReference<Throwable> thrown = new AtomicReference<>();
        Thread thread = new Thread(null, () -> {
            try {
                Document document = parser.parse(input);
                renderer.render(document);
                String formatted = formatter.render(document);

                Document formattedDocument = parser.parse(formatted);
                renderer.render(formattedDocument);
                formatter.render(formattedDocument);
            } catch (Throwable t) {
                thrown.set(t);
            }
        }, "t", STACK_SIZE);

        thread.start();
        thread.join(60_000);

        assertTrue("did not finish within 60 seconds", !thread.isAlive());
        assertNull("threw " + thrown.get(), thrown.get());
    }
}
