package com.vladsch.flexmark.ext.autolink.internal;

import com.vladsch.flexmark.ast.*;
import com.vladsch.flexmark.ext.autolink.AutolinkExtension;
import com.vladsch.flexmark.parser.Parser;
import com.vladsch.flexmark.parser.block.NodePostProcessor;
import com.vladsch.flexmark.parser.block.NodePostProcessorFactory;
import com.vladsch.flexmark.util.ast.*;
import com.vladsch.flexmark.util.misc.Pair;
import com.vladsch.flexmark.util.sequence.*;
import org.jetbrains.annotations.NotNull;
import org.nibor.autolink.LinkExtractor;
import org.nibor.autolink.LinkSpan;
import org.nibor.autolink.LinkType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutolinkNodePostProcessor extends NodePostProcessor {
    final static private Pattern URI_PREFIX = Pattern.compile("\\b([a-z][a-z0-9+.-]*://)(?:\\s|$)");

    final private Pattern ignoredLinks;
    final private boolean intellijDummyIdentifier;

    final private LinkExtractor linkExtractor = LinkExtractor.builder()
            .linkTypes(EnumSet.of(LinkType.URL, LinkType.WWW, LinkType.EMAIL))
            .build();

    public AutolinkNodePostProcessor(Document document) {
        String ignoreLinks = AutolinkExtension.IGNORE_LINKS.get(document);
        ignoredLinks = ignoreLinks.isEmpty() ? null : Pattern.compile(ignoreLinks);
        intellijDummyIdentifier = Parser.INTELLIJ_DUMMY_IDENTIFIER.get(document);
    }

    public boolean isIgnoredLinkPrefix(CharSequence url) {
        if (ignoredLinks != null) {
            Matcher matcher = ignoredLinks.matcher(url);
            return matcher.matches();
        }
        return false;
    }

    private static class DummyLinkSpan implements LinkSpan {
        final private LinkType linkType;
        final private int beginIndex;
        final private int endIndex;

        public DummyLinkSpan(LinkType linkType, int beginIndex, int endIndex) {
            this.linkType = linkType;
            this.beginIndex = beginIndex;
            this.endIndex = endIndex;
        }

        @Override
        public LinkType getType() {
            return linkType;
        }

        @Override
        public int getBeginIndex() {
            return beginIndex;
        }

        @Override
        public int getEndIndex() {
            return endIndex;
        }
    }

    /**
     * Fast pre-check that the text cannot contain a link, so the node can be skipped without unescaping and scanning it.
     * <p>
     * The link extractor only finds a link at a {@code ':'} (URL), {@code '@'} (e-mail) or {@code "www."} (WWW), and
     * {@link #URI_PREFIX} needs {@code "://"}. The text is scanned before it is unescaped, so it may contain a link if
     * it has {@code '&'} (an HTML entity can decode to any of these characters) or, when IntelliJ dummy identifiers are
     * removed, the U+001F character (removing one can join {@code "www"}). A backslash escape only removes the backslash
     * before ASCII punctuation, so it cannot create {@code ':'}, {@code '@'} or {@code "www"}.
     *
     * @param chars text before unescaping
     * @return true if the text has no character from which a link can be found
     */
    private boolean cannotContainLink(BasedSequence chars) {
        int iMax = chars.length();
        int wCount = 0;

        for (int i = 0; i < iMax; i++) {
            char c = chars.charAt(i);
            switch (c) {
                case ':':
                case '@':
                case '&':
                    return false;
                case 'w':
                    if (++wCount == 3) return false;
                    continue;
                case '\u001f':
                    if (intellijDummyIdentifier) return false;
                    break;
                default:
                    break;
            }
            wCount = 0;
        }
        return true;
    }

    @Override
    public void process(@NotNull NodeTracker state, @NotNull Node node) {
        // TODO: figure our why optimization does not work after AutoLink inserted by inline parser
        // Checked first: it walks only the ancestors, while the scan below walks the whole text, which is long in code blocks.
        if (node.getAncestorOfType(DoNotDecorate.class, DoNotLinkDecorate.class) != null) return;

        // when the node is not combined with the next nodes, skip it before the more costly checks below if it cannot contain a link
        if (!(node.getNext() instanceof TypographicText || node.getNext() instanceof HtmlEntity) && cannotContainLink(node.getChars())) return;

        BasedSequence combined = node.getChars();
        BasedSequence original = combined;
        Node firstNode = node;
        Node lastNode = node;
        ArrayList<Range> htmlEntities = new ArrayList<>();

        if (node.getNext() instanceof TypographicText || node.getNext() instanceof HtmlEntity) {
            // we absorb this, just in case it is part of the link
            if (node.getNext().getChars().isContinuationOf(combined)) {
                Node typoGraphic = node.getNext();
                ArrayList<BasedSequence> combinedSequences = new ArrayList<>();
                combinedSequences.add(combined);

                while (typoGraphic instanceof TypographicText || typoGraphic instanceof HtmlEntity || typoGraphic instanceof Text) {
                    if (!typoGraphic.getChars().isContinuationOf(combined) || typoGraphic.getChars().startsWith(" ") || combined.endsWith(" ")) break;
                    combined = typoGraphic.getChars();
                    if (typoGraphic instanceof HtmlEntity) {
                        htmlEntities.add(Range.of(combined.getStartOffset(), combined.getEndOffset()));
                    }
                    combinedSequences.add(combined);
                    lastNode = typoGraphic;
                    typoGraphic = typoGraphic.getNext();
                }

                original = SegmentedSequence.create(node.getChars(), combinedSequences);
            }
        }

        ReplacedTextMapper textMapper = new ReplacedTextMapper(original);

        // decodes the absorbed HTML entities too, they must not be decoded before this or "&amp;#65;" becomes "A"
        BasedSequence literal = Escaping.unescape(original, textMapper);

        if (intellijDummyIdentifier) {
            literal = Escaping.removeAll(literal, "\u001f", textMapper);
        }

        Iterable<LinkSpan> links = linkExtractor.extractLinks(literal);
        ArrayList<LinkSpan> linksList = new ArrayList<>();

        for (LinkSpan link : links) {
            linksList.add(link);
        }

        // URI_PREFIX can only match where there is "://", the regex is costly to run on text without it
        Matcher matcher = literal.indexOf("://") == -1 ? null : URI_PREFIX.matcher(literal);
        while (matcher != null && matcher.find()) {
            int start = matcher.start(1);
            int end = matcher.end(1);

            if (linksList.isEmpty()) {
                linksList.add(new DummyLinkSpan(LinkType.URL, start, end));
            } else {
                int iMax = linksList.size();
                boolean skip = false;

                for (int i = 0; i < iMax; i++) {
                    LinkSpan link = linksList.get(i);
                    if (end < link.getBeginIndex()) {
                        // insert here
                        linksList.add(i, new DummyLinkSpan(LinkType.URL, start, end));
                        skip = true;
                        break;
                    } else if (start >= link.getBeginIndex() && end <= link.getEndIndex()) {
                        // overlap, skip
                        skip = true;
                        break;
                    }
                }

                if (!skip) {
                    linksList.add(new DummyLinkSpan(LinkType.URL, start, end));
                }
            }
        }

        int lastEscaped = 0;
        boolean wrapInTextBase = !(node.getParent() instanceof TextBase);
        TextBase textBase = wrapInTextBase || !(node.getParent() instanceof TextBase) ? null : (TextBase) node.getParent();
        boolean processedNode = false;

        for (LinkSpan link : linksList) {
            BasedSequence linkText = literal.subSequence(link.getBeginIndex(), link.getEndIndex()).trimEnd();
            if (isIgnoredLinkPrefix(linkText)) continue;

            int startOffset = textMapper.originalOffset(link.getBeginIndex());
            // the link can end with a decoded HTML entity character, which has no source offset of its own,
            // so the source end of the link is mapped from the end index and includes all of the entity's source text
            int endOffset = textMapper.originalOffset(link.getBeginIndex() + linkText.length());
            processedNode = true;

            if (lastEscaped == 0 && firstNode != lastNode) {
                // need to see if we need to abort because the first link is not in the first text node
                if (startOffset >= node.getChars().length()) {
                    // skip this, it will be processed by next Text node processor
                    return;
                }
            }

            if (wrapInTextBase) {
                wrapInTextBase = false;
                textBase = new TextBase(original);
                node.insertBefore(textBase);
                state.nodeAdded(textBase);
            }

            if (startOffset > lastEscaped) {
                BasedSequence escapedChars = original.subSequence(lastEscaped, startOffset);
                Node node1 = new Text(escapedChars);
                if (textBase != null) {
                    textBase.appendChild(node1);
                } else {
                    node.insertBefore(node1);
                }
                state.nodeAdded(node1);
            }

            BasedSequence linkSource = original.subSequence(startOffset, endOffset);
            BasedSequence linkChars = linkSource.baseSubSequence(linkSource.getStartOffset(), linkSource.getEndOffset());
            Text contentNode = new Text(linkChars);
            LinkNode linkNode;

            if (link.getType() == LinkType.EMAIL) {
                linkNode = new MailLink();
                ((MailLink) linkNode).setText(linkChars);
            } else {
                linkNode = new AutoLink();
                ((AutoLink) linkNode).setText(decodeHtmlEntities(linkChars, htmlEntities));
                ((AutoLink) linkNode).setUrlChars(linkChars);
            }

            linkNode.setCharsFromContent();
            linkNode.appendChild(contentNode);
            if (textBase != null) {
                textBase.appendChild(linkNode);
            } else {
                node.insertBefore(linkNode);
            }
            state.nodeAddedWithChildren(linkNode);

            lastEscaped = endOffset;
        }

        if (lastEscaped > 0) {
            if (firstNode != lastNode) {
                // remove all typographic nodes already processed and truncate sequence to exclude ones not processed
                Node removeNode = firstNode.getNext();
                int length = node.getChars().length();

                while (removeNode != null) {
                    if (length >= lastEscaped) {
                        // we are done, the rest should be excluded
                        original = original.subSequence(0, length);
                        break;
                    }

                    length += removeNode.getChars().length();
                    Node next = removeNode.getNext();
                    removeNode.unlink();
                    state.nodeRemoved(removeNode);

                    if (removeNode == lastNode) break;

                    removeNode = next;
                }
            }

            if (lastEscaped < original.length()) {
                BasedSequence escapedChars = original.subSequence(lastEscaped, original.length());
                Node node1 = new Text(escapedChars);
                if (textBase != null) {
                    textBase.appendChild(node1);
                } else {
                    node.insertBefore(node1);
                }
                state.nodeAdded(node1);
            }
        }

        if (processedNode) {
            node.unlink();
            state.nodeRemoved(node);
        }
    }

    /**
     * The HTML renderer escapes AutoLink text without decoding it, so the HtmlEntity nodes absorbed into the link are
     * decoded here, otherwise {@code &amp;} in a link is rendered as {@code &amp;amp;}. Only the HtmlEntity source
     * ranges are decoded, backslash escapes are kept as before. MailLink text is not decoded here because its renderer
     * unescapes it.
     *
     * @param linkChars    source characters of the link
     * @param htmlEntities source ranges of the absorbed HtmlEntity nodes, in source order
     * @return link text with HTML entities decoded, covering the source range of linkChars
     */
    private static BasedSequence decodeHtmlEntities(BasedSequence linkChars, List<Range> htmlEntities) {
        int startOffset = linkChars.getStartOffset();
        ArrayList<Range> linkEntities = new ArrayList<>();

        for (Range entity : htmlEntities) {
            if (entity.isContainedBy(startOffset, linkChars.getEndOffset())) {
                linkEntities.add(entity.shiftLeft(startOffset));
            }
        }

        if (linkEntities.isEmpty()) return linkChars;

        BasedSequence decoded = Escaping.unescapeHtml(linkChars, linkEntities, new ReplacedTextMapper(linkChars));
        // a decoded character has no source offset, the empty suffix keeps the end offset when the link ends with an entity
        return SegmentedSequence.create(linkChars, Arrays.asList(decoded, linkChars.getEmptySuffix()));
    }

    public static class Factory extends NodePostProcessorFactory {
        public Factory() {
            super(false);
            // TODO: figure our why optimization does not work after AutoLink inserted by inline parser
            //addNodeWithExclusions(Text.class, DoNotDecorate.class, DoNotLinkDecorate.class);
            addNodes(Text.class);
        }

        @NotNull
        @Override
        public NodePostProcessor apply(@NotNull Document document) {
            return new AutolinkNodePostProcessor(document);
        }
    }
}
