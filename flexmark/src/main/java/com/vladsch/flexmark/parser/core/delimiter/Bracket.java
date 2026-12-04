package com.vladsch.flexmark.parser.core.delimiter;

import com.vladsch.flexmark.ast.Text;
import com.vladsch.flexmark.util.sequence.BasedSequence;

import com.vladsch.flexmark.parser.delimiter.DelimiterProcessor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/**
 * Opening bracket for links (<code>[</code>) or images (<code>![</code>).
 */
public class Bracket {
    final private Text node;
    final private int index;
    final private boolean image;

    /**
     * Previous bracket.
     */
    final private Bracket previous;

    /**
     * Previous delimiter (emphasis, etc) before this bracket.
     */
    final private Delimiter previousDelimiter;

    /**
     * Whether this bracket is allowed to form a link/image (also known as "active").
     */
    private boolean allowed = true;

    /**
     * Whether there is an unescaped bracket (opening or closing) anywhere after this opening bracket.
     * determined by next != null
     */
    private boolean bracketAfter = false;

    public boolean isAllowed() {
        return allowed;
    }

    public void setAllowed(boolean allowed) {
        this.allowed = allowed;
    }

    public boolean isBracketAfter() {
        return bracketAfter;
    }

    public void setBracketAfter(boolean bracketAfter) {
        this.bracketAfter = bracketAfter;
    }

    public Bracket getPrevious() {
        return previous;
    }

    public boolean isImage() {
        return image;
    }

    public Delimiter getPreviousDelimiter() {
        return previousDelimiter;
    }

    public int getStartIndex() {
        return index;
    }

    public int getEndIndex() {
        return image ? index + 2 : index + 1;
    }

    public Text getNode() {
        return node;
    }

    public static Bracket link(BasedSequence input, Text node, int index, Bracket previous, Delimiter previousDelimiter) {
        return new Bracket(input, node, index, previous, previousDelimiter, false);
    }

    public static Bracket image(BasedSequence input, Text node, int index, Bracket previous, Delimiter previousDelimiter) {
        return new Bracket(input, node, index, previous, previousDelimiter, true);
    }

    private Bracket(BasedSequence input, Text node, int index, Bracket previous, Delimiter previousDelimiter, boolean image) {
        this.node = node;
        this.index = index;
        this.image = image;
        this.previous = previous;
        this.previousDelimiter = previousDelimiter;
    }

    public boolean isStraddling(BasedSequence nodeChars) {
        return isStraddling(nodeChars, Collections.emptyMap());
    }

    /**
     * Whether a delimiter in the region of nodeChars pairs with one outside of it.
     *
     * @param nodeChars           region of the reference
     * @param delimiterProcessors delimiter processors by delimiter character, which decide whether two runs inside the
     *                            region can pair; a run without a processor is taken to pair outside of the region
     * @return true if the region straddles delimiters
     */
    public boolean isStraddling(BasedSequence nodeChars, Map<Character, DelimiterProcessor> delimiterProcessors) {
        int startOffset = nodeChars.getStartOffset();
        int endOffset = nodeChars.getEndOffset();
        Delimiter inner = previousDelimiter == null ? null : previousDelimiter.getNext();
        // unpaired openers in the region, in order, and how many of them there are by delimiter character
        ArrayList<Delimiter> openers = new ArrayList<>();
        HashMap<Character, Integer> openerCounts = new HashMap<>();
        while (inner != null) {
            // delimiter indices are relative to the inline input, nodeChars offsets are absolute
            int innerOffset = inner.getInput().subSequence(inner.getStartIndex(), inner.getEndIndex()).getEndOffset();
            if (innerOffset >= endOffset) break;
            if (innerOffset >= startOffset && !inner.isMatched()) {
                // inside our region, delimiter runs that pair with each other inside the region do not straddle it
                char delimiterChar = inner.getDelimiterChar();
                if (inner.canClose() && openerCounts.getOrDefault(delimiterChar, 0) > 0) {
                    // the closer pairs with the last opener of its character: when other openers came after that one,
                    // the pairs cross, and processing the inner pair removes those openers, so take it as straddling
                    Delimiter opener = openers.get(openers.size() - 1);
                    if (opener.getDelimiterChar() != delimiterChar || !pairsFully(opener, inner, delimiterProcessors)) return true;
                    openers.remove(openers.size() - 1);
                    openerCounts.merge(delimiterChar, -1, Integer::sum);
                } else {
                    if (!inner.canOpen()) return true;
                    openers.add(inner);
                    openerCounts.merge(delimiterChar, 1, Integer::sum);
                }
            }
            inner = inner.getNext();
        }
        // an opener left unpaired in the region would pair outside of it
        return !openers.isEmpty();
    }

    /**
     * Runs that use up each other: of the same length, which only open and only close, so the "multiple of 3" rule of
     * emphasis does not apply, and accepted by their delimiter processor. Otherwise delimiters could be left over, or
     * not pair, and match outside of the region.
     */
    private static boolean pairsFully(Delimiter opener, Delimiter closer, Map<Character, DelimiterProcessor> delimiterProcessors) {
        if (opener.getNumDelims() != closer.getNumDelims() || opener.canClose() || closer.canOpen()) return false;
        DelimiterProcessor delimiterProcessor = delimiterProcessors.get(opener.getDelimiterChar());
        return delimiterProcessor != null && delimiterProcessor.getDelimiterUse(opener, closer) > 0;
    }
}
