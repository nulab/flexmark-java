package com.vladsch.flexmark.core.test.util.parser;

import com.vladsch.flexmark.html.HtmlRenderer;
import com.vladsch.flexmark.parser.Parser;
import org.junit.Test;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class InlineRegexStackOverflowTest {
    // The default thread stack size differs per platform, so the tests pin one to stay deterministic.
    private static final long STACK_SIZE_BYTES = 512 * 1024;

    private static String renderOnSmallStack(String markdown) throws InterruptedException {
        AtomicReference<String> html = new AtomicReference<>();
        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread thread = new Thread(null, () -> {
            try {
                html.set(HtmlRenderer.builder().build().render(Parser.builder().build().parse(markdown)));
            } catch (Throwable t) {
                failure.set(t);
            }
        }, "inline-regex-stack-overflow-test", STACK_SIZE_BYTES);
        thread.start();
        thread.join();

        assertNull("rendering must not fail: " + failure.get(), failure.get());
        return html.get();
    }

    @Test
    public void longLinkTitle() throws InterruptedException {
        String title = "a".repeat(100_000);
        assertEquals("<p><a href=\"/u\" title=\"" + title + "\">x</a></p>\n", renderOnSmallStack("[x](/u \"" + title + "\")"));
    }

    @Test
    public void linkTitle_closedOnlyByEscapedQuote() throws InterruptedException {
        assertEquals("<p><a href=\"/u\" title=\"a\\\">x</a></p>\n", renderOnSmallStack("[x](/u \"a\\\")"));
    }

    @Test
    public void emailAutolinkWithManyDomainLabels() throws InterruptedException {
        String address = "a@a" + ".a".repeat(50_000);
        assertEquals("<p><a href=\"mailto:" + address + "\">" + address + "</a></p>\n", renderOnSmallStack("<" + address + ">"));
    }
}
